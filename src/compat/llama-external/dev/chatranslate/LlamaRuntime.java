package dev.chatranslate;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;

final class LlamaRuntime {
    static final Engine DEFAULT = Engine.OPUS;

    static Path prepare() throws Exception {
        Path bin = Path.of(System.getProperty("user.home"), "ChatTranslate", "llama-b13810");
        var digest = java.security.MessageDigest.getInstance("SHA-256");
        try (var stream = LlamaRuntime.class.getResourceAsStream("/llama-b13810.sha256");
             var reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            for (String line : reader.lines().toList()) {
                Path file = bin.resolve(line.substring(66));
                if (!Files.isRegularFile(file)) throw new FileNotFoundException(file.toString());
                try (var input = new java.security.DigestInputStream(Files.newInputStream(file), digest)) {
                    input.transferTo(OutputStream.nullOutputStream());
                }
                if (!java.util.HexFormat.of().formatHex(digest.digest()).equals(line.substring(0, 64)))
                    throw new IOException("Unexpected llama.cpp b13810 file: " + file.getFileName());
            }
        }
        return bin;
    }

    // The player owns the external installation.
    static void cleanup(Path bin) {}
}
