package dev.chatranslate;

import java.io.*;
import java.net.URI;
import java.net.http.*;
import java.nio.file.*;
import java.time.Duration;
import java.util.concurrent.*;


record ModelDownload(URI url, long size, String hash, java.util.function.IntConsumer progress) {
    private static final int CHUNK = 16*1024*1024;

    Path fetch(Path dest, Path partial) throws Exception {
        long start = Files.exists(partial) ? Files.size(partial) : 0;
        if (start>size) start=0;
        if (start!=size) start -= start%CHUNK;
        try (var client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(15))
                .followRedirects(HttpClient.Redirect.NORMAL).build();
             var file = new RandomAccessFile(partial.toFile(),"rw")) {
            file.setLength(start);
            file.seek(start);
            progress.accept(0);
            var pool = Executors.newFixedThreadPool(4, Thread.ofPlatform().daemon().name("Model download-",0).factory());
            var queue = new java.util.ArrayDeque<Future<byte[]>>();
            try {
                for (long pos=start;pos<size || !queue.isEmpty();) {
                    while (queue.size()<4 && pos<size) {
                        long offset = pos;
                        queue.add(pool.submit(() -> chunk(client,offset)));
                        pos+=CHUNK;
                    }
                    byte[] data = queue.remove().get();
                    file.write(data);
                    progress.accept((int)(file.length()*100/size));
                }
            } finally { pool.shutdownNow(); }
        }
        progress.accept(100);
        if (!Models.valid(partial,hash)) {
            Files.deleteIfExists(partial);
            throw new IOException("Model checksum mismatch");
        }
        Files.move(partial,dest,StandardCopyOption.REPLACE_EXISTING);
        return dest;
    }

    private byte[] chunk(HttpClient client,long offset) throws Exception {
        long end = Math.min(size,offset+CHUNK)-1;
        var req = HttpRequest.newBuilder(url).timeout(Duration.ofSeconds(60))
                .header("Range","bytes="+offset+"-"+end).build();
        for (int attempt=0;;attempt++) {
            try {
                var response=client.send(req, info -> info.statusCode()==206 ?
                        HttpResponse.BodySubscribers.ofByteArray() : HttpResponse.BodySubscribers.replacing(new byte[0]));
                if (response.body().length!=end-offset+1) throw new IOException("Bad range, HTTP "+response.statusCode());
                return response.body();
            } catch (IOException ex) {
                if (attempt>=4) throw ex;
                Thread.sleep(1000L*(attempt+1));
            }
        }
    }
}
