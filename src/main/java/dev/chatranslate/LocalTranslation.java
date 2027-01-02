package dev.chatranslate;

import ai.onnxruntime.*;
import com.google.gson.JsonParser;
import java.io.*;
import java.nio.file.*;
import java.text.Normalizer;
import java.util.*;

final class LocalTranslation {
    private static final String[] pieces = new String[62518];
    private static final double[] scores = new double[pieces.length];
    private static final Map<String,Integer> ids = new HashMap<>();
    private static final OrtSession[] sessions = new OrtSession[5];
    private static int longest;

    private static synchronized void loadVocabulary() throws IOException {
        if (longest != 0) return;
        try (BufferedReader reader = Files.newBufferedReader(Paths.get(Models.file(0)))) {
            com.google.gson.JsonArray words = new JsonParser().parse(reader).getAsJsonObject().getAsJsonObject("model").getAsJsonArray("vocab");
            int max = 0;
            for (int i=0;i<pieces.length;i++) {
                com.google.gson.JsonArray item = words.get(i).getAsJsonArray();
                pieces[i] = item.get(0).getAsString();
                scores[i] = item.get(1).getAsDouble();
                if (i>1 && i<62517) {
                    ids.put(pieces[i],i);
                    max = Math.max(max,pieces[i].length());
                }
            }
            longest = max;
        }
    }

    // Highest-scoring segmentation of normalized text with the shared OPUS Unigram vocabulary.
    private static long[] encode(String text) throws IOException {
        String input = "▁"+Normalizer.normalize(text.trim(),Normalizer.Form.NFKC).replaceAll("\\s+","▁");
        int n = input.length();
        double[] best = new double[n+1];
        Arrays.fill(best,Double.NEGATIVE_INFINITY);
        best[0]=0;
        int[] token = new int[n+1], previous = new int[n+1];
        for (int i=0;i<n;i++) {
            for (int j=i+1;j<=Math.min(n,i+longest);j++) {
                Integer id = ids.get(input.substring(i,j));
                if (id==null && j>i+1) continue;
                double score = best[i]+(id==null ? -100 : scores[id]);
                if (score>best[j]) {
                    best[j]=score;
                    token[j]=id==null ? 1 : id;
                    previous[j]=i;
                }
            }
        }
        long[] result = new long[n+1];
        int start=n;
        for (int j=n;j>0;j=previous[j]) result[--start]=token[j];
        if (n-start>180) throw new IOException("Too many tokens");
        return Arrays.copyOfRange(result,start,n+1);
    }

    private static synchronized OrtSession session(OrtEnvironment env,int index) throws OrtException {
        if (sessions[index]==null) {
            try (OrtSession.SessionOptions options = new OrtSession.SessionOptions()) {
                options.setIntraOpNumThreads(2);
                options.setInterOpNumThreads(1);
                options.setMemoryPatternOptimization(false);
                sessions[index]=env.createSession(Models.file(index),options);
            }
        }
        return sessions[index];
    }

    static String translate(String text,String target) throws IOException, InterruptedException {
        return translate(text,target,null);
    }

    static String translate(String text,String target,Alternatives options) throws IOException, InterruptedException {
        boolean ru = target.equals("ru");
        if (!ru && !target.equals("en")) throw new IOException("Unsupported offline language");
        if (!text.codePoints().anyMatch(c -> ru ? (c>='a' && c<='z' || c>='A' && c<='Z')
                : Character.UnicodeScript.of(c)==Character.UnicodeScript.CYRILLIC)) return "";
        if (Models.ready==null) throw new IOException(Models.status);
        loadVocabulary();
        long[] source=encode(text);
        long[] mask=new long[source.length];
        Arrays.fill(mask,1);
        try {
            OrtEnvironment env=OrtEnvironment.getEnvironment();
            OrtSession encoder=session(env,ru?1:3);
            OrtSession decoder=session(env,ru?2:4);
            try (OnnxTensor input=OnnxTensor.createTensor(env,new long[][]{source});
                 OnnxTensor attention=OnnxTensor.createTensor(env,new long[][]{mask});
                 OrtSession.Result encoded=encoder.run(com.google.common.collect.ImmutableMap.of("input_ids",input,"attention_mask",attention))) {
                OnnxTensor hidden=(OnnxTensor)encoded.get(0);
                StringBuilder output=new StringBuilder();
                long[] prefix={62517};
                long deadline=System.nanoTime()+15_000_000_000L;
                for (int i=0;i<Math.min(128,source.length*3+12);i++) {
                    if (Thread.interrupted()) throw new InterruptedException();
                    if (System.nanoTime()>deadline) break;
                    try (OnnxTensor tokens=OnnxTensor.createTensor(env,new long[][]{prefix});
                         OrtSession.Result decoded=decoder.run(com.google.common.collect.ImmutableMap.of("input_ids",tokens,"encoder_attention_mask",attention,
                                 "encoder_hidden_states",hidden),Collections.singleton("logits"))) {
                        java.nio.FloatBuffer logits=((OnnxTensor)decoded.get(0)).getFloatBuffer();
                        int offset=i*pieces.length, next=0;
                        for (int j=1;j<62517;j++)
                            if (logits.get(offset+j)>logits.get(offset+next)) next=j;
                        if (options!=null && next>1)
                            next=options.pick(i,next,((java.nio.FloatBuffer)logits.position(offset)).slice(),2,62517);
                        if (next==0) {
                            String translated=output.toString().replace('▁',' ').replace('§',' ').trim();
                            if (translated.isEmpty()) break;
                            return translated;
                        }
                        if (next==1) break;
                        output.append(pieces[next]);
                        prefix=Arrays.copyOf(prefix,i+2);
                        prefix[i+1]=next;
                    }
                }
            }
        } catch (OrtException | LinkageError ex) { throw new IOException("ONNX unavailable",ex); }
        throw new IOException("Incomplete translation");
    }
}
