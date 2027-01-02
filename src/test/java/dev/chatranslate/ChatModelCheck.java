package dev.chatranslate;

import java.io.IOException;
import java.nio.file.*;
import java.util.List;
import java.util.Locale;

public final class ChatModelCheck {
    public static void main(String[] args) throws Exception {
        Path input=Path.of(args[0]);
        var lines=Files.readAllLines(input).stream().map(s -> s.replace("\uFEFF","").strip())
                .filter(s -> !s.isEmpty()).toList();
        if (lines.isEmpty()) throw new IllegalArgumentException("Empty chat file");
        var models=switch(args[1].toUpperCase(Locale.ROOT)) {
            case "BOTH" -> List.of(Engine.HY_MT2,Engine.GEMMA_SUB);
            case "ALL" -> List.of(Engine.OPUS,Engine.WMT19,Engine.HY_MT2,Engine.GEMMA_SUB,Engine.HUIHUI,Engine.QWEN);
            default -> java.util.Arrays.stream(args[1].split(",")).map(s->Engine.valueOf(s.strip().toUpperCase(Locale.ROOT))).toList();
        };
        Path reports=Files.createDirectories(Path.of("build/chat-tests"));
        int errors=0;
        for (Engine model:models) {
            Path custom=model==Engine.CUSTOM?Path.of(args[2]):null;
            Path report=reports.resolve(input.getFileName()+"-"+model+".tsv");
            try {
                model.start(Path.of("run/chatranslate"),custom);
                for (int i=0;!model.ready() && !model.failed() && i<3600;i++) {
                    if (i%10==0) System.out.println(model+" "+model.status());
                    Thread.sleep(1000);
                }
                if (!model.ready()) throw new IOException(model.status());
                try (var writer=Files.newBufferedWriter(report)) {
                    writer.write("target\tms\tstatus\tinput\toutput\n");
                    for (String line:lines) {
                        String lang=line.matches(".*[А-Яа-яЁё].*") ? "en" : "ru";
                        long start=System.nanoTime();
                        String output,status="OK";
                        try {
                            if (Boolean.getBoolean("variants")) {
                                var variants=new Alternatives();
                                var choices=new java.util.LinkedHashMap<String,String>();
                                for (int attempt=0;attempt<9;attempt++) {
                                    if (attempt>0 && !variants.advance()) break;
                                    String value=model.translate(line,lang,ChatContext.Request.EMPTY,variants);
                                    if (Alternatives.safe(value)) choices.putIfAbsent(Alternatives.key(value),value);
                                    if (choices.size()>=3) break;
                                }
                                output=String.join(" | ",choices.values());
                                if (choices.isEmpty()) throw new IOException("No safe translation");
                            } else output=model.translate(line,lang,ChatContext.Request.EMPTY);
                            if (!output.matches(lang.equals("ru") ? ".*[А-Яа-яЁё].*" : ".*[A-Za-z].*"))
                                status="CHECK_LANGUAGE";
                        } catch (IOException ex) {
                            ex.printStackTrace();
                            output=ex.toString();
                            status="ERROR";
                        }
                        if (!status.equals("OK")) errors++;
                        long ms=(System.nanoTime()-start)/1_000_000;
                        String row=String.join("\t",lang,Long.toString(ms),status,line.replace('\t',' '),
                                output.replaceAll("[\\r\\n\\t]"," "));
                        writer.write(row+"\n");
                        writer.flush();
                        System.out.println(model+" "+row);
                    }
                }
            } catch (IOException ex) {
                System.err.println(model+" "+ex);
                errors++;
            } finally { Qwen.stop(); if (model==Engine.WMT19) Wmt.release(); }
        }
        if (errors>0) throw new AssertionError(errors+" failures, inspect "+reports);
    }
}
