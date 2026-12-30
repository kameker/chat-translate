package dev.chatranslate;

import java.io.*;
import java.net.URI;
import java.net.http.*;
import java.nio.file.*;
import java.security.*;
import java.time.Duration;
import java.util.HexFormat;

final class Models {
    private static final String EN = "en-ru/resolve/e050376e960175e8ddc5cff85025dc8436cddd68/";
    private static final String RU = "ru-en/resolve/afe8c6c738ec81b6d033fd8f44f9678a639a7c67/";
    private record Asset(String repo,String name,String hash) {}
    private static final Asset[] FILES = {
        new Asset(EN,"tokenizer.json","981cd3d9fef6bb4dda8082afda716b65deb6717cb3ef35ac0b57002c09dec2bb"),
        new Asset(EN,"onnx/encoder_model_quantized.onnx","97f28d8295d231b7da721ded06fa8c034787df2122cd8f85b904abdc4d15bd53"),
        new Asset(EN,"onnx/decoder_model_quantized.onnx","7e4e602c31130176b086cd4bf31d6d08d44a6a367617e910870e0ea3e5408574"),
        new Asset(RU,"onnx/encoder_model_quantized.onnx","c10df0466540534bb70c4402d539c349b8bfa9968184cad89f51408cf13e7eb7"),
        new Asset(RU,"onnx/decoder_model_quantized.onnx","d880abf58612013815554ef55c98d0f28b68190b2cb6f65c39d6e834f51dda8c")
    };
    static volatile String status = "Подготовка моделей";
    static volatile Path ready;
    static volatile boolean failed;
    private static boolean running;

    static synchronized void start(Path dir) {
        if (running || ready != null) return;
        running = true;
        failed = false;
        Thread.ofPlatform().daemon().name("Chat Translate Models").start(() -> {
            try { install(dir); }
            catch (Exception ex) {
                System.getLogger("ChatTranslate").log(System.Logger.Level.WARNING,"Model download failed",ex);
                status = "Ошибка загрузки · /ct retry";
                failed = true;
            } finally { synchronized (Models.class) { running = false; } }
        });
    }

    static boolean valid(Path path,String expected) throws Exception {
        if (!Files.isRegularFile(path)) return false;
        var digest = MessageDigest.getInstance("SHA-256");
        try (var stream = new DigestInputStream(Files.newInputStream(path),digest)) {
            stream.transferTo(OutputStream.nullOutputStream());
        }
        return HexFormat.of().formatHex(digest.digest()).equals(expected);
    }

    static void install(Path dir) throws Exception {
        Files.createDirectories(dir);
        try (var client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(15))
                .followRedirects(HttpClient.Redirect.NORMAL).build()) {
            for (int i=0;i<FILES.length;i++) {
                var asset = FILES[i];
                Path dest = dir.resolve(asset.hash);
                status = "Проверка моделей " + (i+1) + "/5";
                if (valid(dest,asset.hash)) continue;
                var uri = URI.create("https://huggingface.co/Xenova/opus-mt-"+asset.repo+asset.name);
                for (int attempt=1; ; attempt++) {
                    status = "Загрузка " + (i+1) + "/5 · 228 МБ всего";
                    Path temp = Files.createTempFile(dir,"model-", ".part");
                    try {
                        var req = HttpRequest.newBuilder(uri).timeout(Duration.ofMinutes(8)).GET().build();
                        var response = client.send(req,HttpResponse.BodyHandlers.ofFile(temp));
                        if (response.statusCode()!=200 || !valid(temp,asset.hash))
                            throw new IOException("Model " + i + " failed validation, HTTP " + response.statusCode());
                        Files.move(temp,dest,StandardCopyOption.REPLACE_EXISTING);
                        break;
                    } catch (IOException ex) {
                        if (attempt>=3) throw ex;
                        Thread.sleep(1500L*attempt);
                    } finally { Files.deleteIfExists(temp); }
                }
            }
        }
        ready = dir;
        status = "Модели готовы · EN ↔ RU";
    }

    static String file(int index) { return ready.resolve(FILES[index].hash).toAbsolutePath().toString(); }
}
