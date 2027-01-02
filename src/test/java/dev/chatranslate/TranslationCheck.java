package dev.chatranslate;

public class TranslationCheck {
    public static void main(String[] args) throws Exception {
        // A real HoverEvent loads game registries on older clients. Check style propagation without FML.
        String original = "<AlexBot> Where is the village?";
        var base = net.minecraft.network.chat.Style.EMPTY.withInsertion(original);
        var line = ChatLine.format("AlexBot", "Где деревня?", base);
        assert line.getString().equals("AlexBot [T]: Где деревня?");
        var visited = new StringBuilder();
        line.visit((style, part) -> {
            assert original.equals(style.getInsertion()) : part;
            visited.append(part);
            return java.util.Optional.empty();
        }, net.minecraft.network.chat.Style.EMPTY);
        assert visited.toString().equals(line.getString());
        assert !Translator.eligible("Привет!", "ru");
        assert !Translator.eligible("/login secret", "ru");
        assert !Translator.eligible("https://example.com", "ru");
        assert !Translator.eligible("123 !", "ru");
        assert !Translator.eligible("é".repeat(251), "ru");
        assert Translator.eligible("Привет", "en");
        assert Translator.eligible("你好", "ru");
        assert Translator.parse("""
            {"responseStatus":200,"responseData":{"detectedLanguage":"ru","translatedText":"тест"}}
            """, "ru").isEmpty();
        try {
            Translator.parse("{\"responseStatus\":429}", "ru");
            throw new AssertionError();
        } catch (java.io.IOException expected) {}
        assert Languages.COMMON.size()==30;
        for (String code: Languages.COMMON) {
            assert Languages.allowed(code,true,Engine.HUIHUI);
            assert Languages.allowed(code,true,Engine.QWEN);
            assert Languages.allowed(code,false,Engine.OPUS);
            assert Languages.allowed(code,true,Engine.WMT19)==Languages.PAIR.contains(code);
            String prompt=Qwen.prompt("Test",code,ChatContext.Request.EMPTY).toString();
            assert prompt.contains(Languages.name(code,java.util.Locale.ENGLISH));
        }
        var prefs=new java.util.Properties();
        assert Alternatives.count(prefs)==3;
        prefs.setProperty("variants","99");
        assert Alternatives.count(prefs)==5;
        prefs.setProperty("variants","0");
        assert Alternatives.count(prefs)==0;
        assert !Alternatives.safe(" /op test") && !Alternatives.safe("a".repeat(257));
        assert Alternatives.key("Hello!").equals(Alternatives.key("hello."));
        var variants=new Alternatives();
        var scores=java.nio.FloatBuffer.wrap(new float[]{2,5,4,-10});
        assert variants.pick(0,1,scores,0,4)==1;
        assert variants.advance() && variants.pick(0,1,scores,0,4)==2;
        assert variants.advance() && variants.pick(0,1,scores,0,4)==0;
        assert !variants.advance();
        GpuPromptCheck.main(new String[0]);
        outgoing();
        downloadProgress();
        ParallelDownloadCheck.run();
        customApi();
        context();
        if (args.length > 0) {
            var service = new Translator();
            String result = service.translate("Where is the village?", "ru", Translator.DEFAULT);
            System.out.println(result);
            assert result.matches(".*[А-Яа-я].*");
            assert result.equals(service.translate("Where is the village?", "ru", Translator.DEFAULT));
        }
    }
    private static void context() {
        var settings=new ChatContext.Settings("Входящие\nВторая строка","Исходящие",2);
        var props=new java.util.Properties();
        settings.save(props);
        assert ChatContext.Settings.load(props).equals(settings);
        var chat=new ChatContext();
        chat.remember("A","one",2);
        chat.remember("B","two",2);
        chat.remember("C","three",2);
        chat.remember("D","/msg secret",2);
        chat.remember("D","https://example.com",2);
        var in=chat.snapshot(settings,false);
        assert in.history().equals(java.util.List.of("B: two","C: three"));
        assert in.instruction().equals(settings.incoming());
        assert chat.snapshot(settings,true).instruction().equals(settings.outgoing());
        assert chat.snapshot(new ChatContext.Settings("","",0),true).history().isEmpty();
        chat.clear();
        assert chat.snapshot(settings,true).history().isEmpty();
        assert in.history().size()==2;
        chat.remember("Me","cover me",2);
        chat.remember("Me","ща приду",2,true);
        assert chat.snapshot(settings,true).history().equals(java.util.List.of("Me: cover me"));
        assert chat.snapshot(settings,false).history().equals(java.util.List.of("Me: cover me","Me: ща приду"));
        var messages=Qwen.prompt("today","ru",in).getAsJsonArray("messages");
        String system=messages.get(0).getAsJsonObject().get("content").getAsString();
        String user=messages.get(1).getAsJsonObject().get("content").getAsString();
        assert system.contains(settings.incoming()) && !system.contains(settings.outgoing());
        assert !system.contains("three") && user.contains("today") && user.contains("three");
        assert Engine.QWEN.usesContext() && Engine.HUIHUI.usesContext();
        assert !Engine.WMT19.usesContext() && !Engine.OPUS.usesContext();
    }
    private static void outgoing() {
        var sent=new SentMessages();
        sent.remember("Hi","Привет",1);
        sent.remember("Hi","Здорово",2);
        sent.remember("Wait","Подожди",3);
        assert sent.take("Bye",4)==null;
        assert sent.take("Wait",5).equals("Подожди");
        assert sent.take("Hi",6).equals("Привет");
        assert sent.take("Hi",7).equals("Здорово");
        assert sent.take("Hi",8)==null;
        sent.remember("Hi","Привет",9);
        assert sent.take("Hi",61_000_000_000L)==null;
        sent.remember("Hi","Привет",62_000_000_000L);
        sent.clear();
        assert sent.take("Hi",62_000_000_001L)==null;
    }

    private static void downloadProgress() throws Exception {
        var file=java.nio.file.Files.createTempFile("chat-model-",".gguf");
        var partial=file.resolveSibling(file.getFileName()+".part");
        var http=com.sun.net.httpserver.HttpServer.create(new java.net.InetSocketAddress("127.0.0.1",0),0);
        byte[] data=new byte[128];
        System.arraycopy("GGUF".getBytes(java.nio.charset.StandardCharsets.US_ASCII),0,data,0,4);
        http.createContext("/model",exchange -> {
            exchange.getResponseHeaders().set("Content-Range","bytes 0-127/128");
            exchange.sendResponseHeaders(206,data.length);
            try (var stream=exchange.getResponseBody()) { stream.write(data); }
        });
        http.start();
        try {
            assert !ModelLibrary.valid(file);
            var events=new java.util.ArrayList<Integer>();
            var hash=java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(data));
            var url=java.net.URI.create("http://127.0.0.1:"+http.getAddress().getPort()+"/model");
            new ModelDownload(url,data.length,hash,events::add).fetch(file,partial);
            assert events.getFirst()==0 && events.getLast()==100;
            assert ModelLibrary.valid(file);
        } finally {
            http.stop(0);
            java.nio.file.Files.deleteIfExists(file);
            java.nio.file.Files.deleteIfExists(partial);
        }
    }

    private static void customApi() throws Exception {
        assert !Translator.valid("http://example.org/translate");
        assert !Translator.valid("https://example.org/?q={text}");
        assert !Translator.valid("file:///example");
        var http = com.sun.net.httpserver.HttpServer.create(new java.net.InetSocketAddress("127.0.0.1",0),0);
        http.createContext("/translate", exchange -> {
            boolean post = exchange.getRequestMethod().equals("POST");
            String input = new String(exchange.getRequestBody().readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
            boolean valid = post ? input.contains("\"q\":\"Привет мир\"") && input.contains("\"target\":\"en\"")
                    : "q=Привет мир&to=en".equals(exchange.getRequestURI().getQuery());
            byte[] data = ("{\"translatedText\":\"" + (post ? "Hello world" : "Hi world") + "\"}").getBytes();
            if (input.contains("\"alternatives\":2"))
                data="{\"translatedText\":\"Hello world\",\"alternatives\":[\"Hi world\",\"Hey world\"]}".getBytes();
            exchange.sendResponseHeaders(valid ? 200 : 400, data.length);
            try (var out = exchange.getResponseBody()) { out.write(data); }
        });
        http.start();
        try {
            var service = new Translator();
            String url = "http://127.0.0.1:" + http.getAddress().getPort() + "/translate";
            assert service.translate("Привет мир","en",url).equals("Hello world");
            assert service.options("Привет мир","en",url,3).equals(java.util.List.of("Hello world","Hi world","Hey world"));
            assert service.translate("Привет мир","en",url+"?q={text}&to={target}").equals("Hi world");
        } finally { http.stop(0); }
    }
}
