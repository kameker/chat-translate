package dev.chatranslate;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;

final class LlamaRuntime {
    static final Engine DEFAULT = Engine.QWEN;
    private static InputStream resource(String name) throws IOException {
        var stream=Qwen.class.getResourceAsStream("/"+name);
        if (stream==null) throw new IOException("Missing "+name);
        return stream;
    }

    static Path prepare() throws IOException {
        Path bin=Files.createTempDirectory("chatranslate-");
        bin.toFile().deleteOnExit();
        try (var files=new BufferedReader(new InputStreamReader(resource("llama-files.txt"),StandardCharsets.UTF_8))) {
            for (String file:files.lines().toList()) {
                Path target=bin.resolve(file);
                try (var input=resource("chatranslate-vulkan/"+file)) { Files.copy(input,target); }
                target.toFile().deleteOnExit();
            }
        }
        return bin;
    }
    static void cleanup(Path bin) {
            try (var files=Files.list(bin)) {
                for (Path path:files.toList()) Files.deleteIfExists(path);
            } catch (IOException ignored) {}
            try { Files.deleteIfExists(bin); } catch (IOException ignored) {}
    }
}
