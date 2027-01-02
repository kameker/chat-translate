package dev.chatranslate;

import java.io.*;
import java.net.URI;
import java.nio.file.*;
import java.security.*;
import java.util.HexFormat;

final class Models extends OpusAssets {
    static volatile String status = "Не загружена";
    static volatile Path ready;
    static volatile boolean failed;
    static volatile boolean running;

    static synchronized void start(Path dir) {
        if (running || ready != null) return;
        running = true;
        status="Подготовка моделей";
        failed = false;
        RuntimeSupport.start("Chat Translate Models",() -> {
            try { install(dir); }
            catch (java.util.concurrent.CancellationException ex) {
                Engine.OPUS.progress=0;
                status="Загрузка отменена";
            } catch (Exception ex) {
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
        long total=java.util.Arrays.stream(FILES).mapToLong(a->a.size).sum();
        long complete=0;
        for (int i=0;i<FILES.length;i++) {
            var asset=FILES[i];
            Path dest=dir.resolve(asset.hash);
            status="Проверка моделей "+(i+1)+"/5";
            Engine.OPUS.progress=(int)(complete*100/total);
            if (!valid(dest,asset.hash)) {
                var uri=URI.create("https://huggingface.co/Xenova/opus-mt-"+asset.repo+asset.name);
                status="OPUS "+(i+1)+"/5";
                long base=complete;
                new ModelDownload(uri,asset.size,asset.hash,
                        n -> Engine.OPUS.progress=(int)((base*100+asset.size*n)/total))
                        .fetch(dest,dir.resolve(asset.hash+".part"),Engine.OPUS,total-base-asset.size);
            }
            complete+=asset.size;
        }
        Engine.OPUS.progress=100;
        ready = dir;
        status = "Модели готовы · EN ↔ RU";
    }

    static boolean installed(Path dir) {
        for (var asset:FILES) if (dir.resolve(asset.hash).toFile().length()!=asset.size) return false;
        return true;
    }

    static String file(int index) { return ready.resolve(FILES[index].hash).toAbsolutePath().toString(); }
}
