package dev.chatranslate;

import ai.onnxruntime.*;
import com.google.gson.JsonParser;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.regex.Pattern;

final class Wmt {
    static volatile String status="Не загружена";
    static volatile boolean failed;
    private static volatile Path directory;
    private static volatile Thread loader;
    static boolean loading() { return loader!=null; }
    private static final Map<String,Wmt> active=new HashMap<>();
    private final Map<String,Integer> vocab=new HashMap<>(), merges=new HashMap<>();
    private final String[] words;
    private final OrtEnvironment env=OrtEnvironment.getEnvironment();
    private final OrtSession encoder,decoder;
    private static final Pattern TOKENS=Pattern.compile("[\\p{L}\\p{M}\\p{N}]+|\\.{2,}|[^\\s]");

    static boolean ready() { return directory!=null; }

    static synchronized void start(Path dir) {
        if (loader!=null || ready()) return;
        failed=false;
        loader=RuntimeSupport.start("WMT19 models",() -> {
            try {
                for (String pair:List.of("en-ru","ru-en")) WmtFiles.prepare(dir,pair,s -> status=s);
                directory=dir;
                status="Готова · INT8 · EN ↔ RU";
            } catch (java.util.concurrent.CancellationException ex) {
                Engine.WMT19.progress=0;
                status="Загрузка отменена";
            } catch (Exception ex) {
                failed=true;
                status="Ошибка WMT19 · /ct retry";
                System.getLogger("ChatTranslate").log(System.Logger.Level.WARNING,status,ex);
            } finally { synchronized(Wmt.class) { loader=null; } }
        });
    }

    private Wmt(String pair) throws IOException,OrtException {
        try(var src=WmtFiles.reader(pair.substring(0,2)+".json");
            var tgt=WmtFiles.reader(pair.substring(3)+".json");
            var ranks=WmtFiles.reader(pair+"-merges.txt")) {
            JsonParser.parseReader(src).getAsJsonObject().entrySet().forEach(e->vocab.put(e.getKey(),e.getValue().getAsInt()));
            var target=JsonParser.parseReader(tgt).getAsJsonObject();
            words=new String[target.size()];
            target.entrySet().forEach(e->words[e.getValue().getAsInt()]=e.getKey());
            for(String line;(line=ranks.readLine())!=null;) merges.put(line,merges.size());
        }
        try(var options=new OrtSession.SessionOptions()) {
            options.setIntraOpNumThreads(3);
            options.setInterOpNumThreads(1);
            options.setMemoryPatternOptimization(false);
            options.setCPUArenaAllocator(false);
            encoder=env.createSession(directory.resolve(pair+"-encoder.onnx").toAbsolutePath().toString(),options);
            try { decoder=env.createSession(directory.resolve(pair+"-decoder.onnx").toAbsolutePath().toString(),options); }
            catch (OrtException ex) { encoder.close(); throw ex; }
        }
    }

    private long[] encode(String text) throws IOException {
        var tokens=TOKENS.matcher(text.replace('’','\'').replace('“','"').replace('”','"'));
        var ids=new ArrayList<Long>();
        while(tokens.find()) {
            String word=switch(tokens.group()) {
                case "&" -> "&amp;"; case "'" -> "&apos;"; case "\"" -> "&quot;";
                case "<" -> "&lt;"; case ">" -> "&gt;"; case "|" -> "&#124;";
                case "[" -> "&#91;"; case "]" -> "&#93;"; default -> tokens.group();
            };
            var pieces=new ArrayList<String>();
            word.codePoints().forEach(c->pieces.add(Character.toString(c)));
            pieces.set(pieces.size()-1,pieces.get(pieces.size()-1)+"</w>");
            while(pieces.size()>1) {
                int best=Integer.MAX_VALUE, at=-1;
                for(int i=1;i<pieces.size();i++) {
                    int rank=merges.getOrDefault(pieces.get(i-1)+" "+pieces.get(i),Integer.MAX_VALUE);
                    if(rank<best) { best=rank; at=i; }
                }
                if(at<0) break;
                String first=pieces.get(at-1),second=pieces.get(at);
                for(int i=1;i<pieces.size();i++)
                    if(pieces.get(i-1).equals(first) && pieces.get(i).equals(second)) {
                        pieces.set(i-1,first+second);
                        pieces.remove(i);
                    }
            }
            for(String part:pieces) ids.add(vocab.getOrDefault(part,3).longValue());
        }
        if(ids.size()>160 || ids.isEmpty()) throw new IOException("WMT19 token limit");
        ids.add(2L);
        return ids.stream().mapToLong(Long::longValue).toArray();
    }

    private OnnxTensor positions(int length) throws OrtException {
        long[] positions=new long[length];
        for(int i=0;i<length;i++) positions[i]=i+2;
        return OnnxTensor.createTensor(env,positions);
    }

    private String run(String text,Alternatives alternatives) throws OrtException, IOException, InterruptedException {
        long[] input=encode(text);
        try(var ids=OnnxTensor.createTensor(env,input);
            var pos=positions(input.length);
            var hidden=encoder.run(Map.of("ids",ids,"positions",pos))) {
            var output=new StringBuilder();
            long[] prefix={2};
            long deadline=System.nanoTime()+15_000_000_000L;
            for(int n=1;n<Math.min(180,input.length*3+12);n++) {
                if (Thread.interrupted()) throw new InterruptedException();
                if (System.nanoTime()>deadline) break;
                float[][] mask=new float[n][n];
                for(int i=0;i<n;i++) Arrays.fill(mask[i],i+1,n,-10000f);
                try(var tokens=OnnxTensor.createTensor(env,prefix);
                    var positions=positions(n);
                    var causal=OnnxTensor.createTensor(env,mask);
                    var result=decoder.run(Map.of("ids",tokens,"positions",positions,"mask",causal,
                            "hidden",(OnnxTensor)hidden.get(0)))) {
                    var logits=((OnnxTensor)result.get(0)).getFloatBuffer();
                    int next=n==1 ? 4 : 2;
                    for(int i=4;i<words.length;i++) if(logits.get(i)>logits.get(next)) next=i;
                    if (alternatives!=null && next!=2) next=alternatives.pick(n,next,logits,4,words.length);
                    if(next==2) {
                        String value=output.toString().replace("</w>"," ").strip().replace(" @-@ ","-")
                            .replaceAll(" +([,.:;!?%)\\]])","$1").replaceAll("([(\\[]) +","$1")
                            .replace("&apos;","'").replace("&quot;","\"").replace("&lt;","<").replace("&gt;",">")
                            .replace("&#124;","|").replace("&#91;","[").replace("&#93;","]").replace("&amp;","&")
                            .replaceAll(" '(s|re|ve|m|ll|d|t)\\b","'$1").replace('§',' ').strip();
                        if(value.isEmpty()) break;
                        return value;
                    }
                    output.append(words[next]);
                    prefix=Arrays.copyOf(prefix,n+1);
                    prefix[n]=next;
                }
            }
        }
        throw new IOException("WMT19 incomplete sentence");
    }

    private static String expandChat(String text) {
        return text.replaceAll("(?i)\\b(?:pls|plz)\\b","please")
                .replaceAll("(?i)\\bdias?\\b","diamonds")
                .replaceAll("(?i)\\btp\\b","teleport")
                .replaceAll("(?i)\\bbro\\b","friend")
                .replaceAll("(?i)\\b(?:im|i'm|i am) low\\b","I have very little health left,")
                .replaceAll("(?i)\\bcover me\\b","protect me")
                .replaceAll("(?i)\\bdrop me\\b","give me");
    }

    static synchronized String translate(String text,String target) throws IOException,InterruptedException {
        return translate(text,target,null);
    }

    static synchronized String translate(String text,String target,Alternatives alternatives) throws IOException,InterruptedException {
        if(!ready()) throw new IOException(status);
        boolean russian=target.equals("ru");
        if(text.codePoints().noneMatch(c -> Character.UnicodeScript.of(c)==(russian ?
                Character.UnicodeScript.LATIN : Character.UnicodeScript.CYRILLIC))) return "";
        String pair=russian?"en-ru":"ru-en";
        try {
            Wmt model=active.get(pair);
            if(model==null) { model=new Wmt(pair); active.put(pair,model); }
            String result=model.run(russian ? expandChat(text) : text,alternatives);
            if (russian && text.matches("(?i).*\\bpickaxes?\\b.*")) {
                result=result.replaceAll("(?iU)\\bпикап\\b","кирка")
                        .replaceAll("(?iU)\\bпикапы\\b","кирки")
                        .replaceAll("(?iU)\\bнужен кирка\\b","нужна кирка");
            }
            if (russian && text.matches("(?i).*\\b(?:diamonds?|dias?)\\b.*"))
                result=result.replaceAll("(?iU)\\bбриллиант","алмаз");
            if (russian && result.codePoints().noneMatch(c -> Character.UnicodeScript.of(c)==Character.UnicodeScript.CYRILLIC))
                throw new IOException("No Russian translation");
            return result;
        } catch(OrtException | LinkageError ex) { throw new IOException("WMT19 inference failed",ex); }
    }

    static synchronized void release() {
        for(Wmt model:active.values()) {
            try { model.encoder.close(); model.decoder.close(); }
            catch(OrtException ignored) {}
        }
        active.clear();
    }
}
