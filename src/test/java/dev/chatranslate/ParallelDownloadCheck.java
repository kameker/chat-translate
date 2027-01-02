package dev.chatranslate;

import com.sun.net.httpserver.HttpServer;
import java.net.*;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

final class ParallelDownloadCheck {
    static void run() throws Exception {
        Path dir=Files.createTempDirectory("parallel-check");
        Path dest=dir.resolve("model"),part=dir.resolve("test.part"),map=dir.resolve("test.part.blocks");
        var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),64);
        int length=ModelDownload.CHUNK;
        long size=17L*length;
        byte[] data=new byte[length];
        var digest=MessageDigest.getInstance("SHA-256");
        for (int i=0;i<17;i++) digest.update(data);
        String hash=HexFormat.of().formatHex(digest.digest());
        var firstWave=new CountDownLatch(16);
        var secondDone=new CountDownLatch(1);
        var allow=new CountDownLatch(1);
        var calls=new AtomicIntegerArray(17);
        var pool=Executors.newVirtualThreadPerTaskExecutor();
        server.setExecutor(pool);
        server.createContext("/", exchange -> {
            try (exchange) {
                String range=exchange.getRequestHeaders().getFirst("Range").substring(6);
                int index=Integer.parseInt(range.split("-")[0])/length;
                calls.incrementAndGet(index);
                firstWave.countDown();
                if (index!=1) allow.await(20,TimeUnit.SECONDS);
                exchange.getResponseHeaders().set("Content-Range","bytes "+range+"/"+size);
                exchange.sendResponseHeaders(206,length);
                exchange.getResponseBody().write(data);
            } catch (InterruptedException ex) { Thread.currentThread().interrupt(); }
        });
        server.start();
        try {
            var url=URI.create("http://127.0.0.1:"+server.getAddress().getPort()+"/");
            var transfer=new ModelDownload(url,size,hash,n->{if (n>0) secondDone.countDown();});
            var job=pool.submit(()->transfer.fetch(dest,part));
            assert firstWave.await(10,TimeUnit.SECONDS);
            assert secondDone.await(5,TimeUnit.SECONDS);
            assert Files.size(part)==2L*length;
            transfer.toggle();
            assert transfer.paused();
            Thread.sleep(400);
            if (job.isDone()) throw new AssertionError("early completion "+job.get());
            allow.countDown();
            transfer.toggle();
            assert job.get(20,TimeUnit.SECONDS).equals(dest);
            assert calls.get(1)==1 && Files.size(dest)==size;
            assert !Files.exists(part) && !Files.exists(map);
            var cancel=new ModelDownload(url,size,hash,n->{});
            cancel.toggle();
            var stopped=pool.submit(()->cancel.fetch(dest,part));
            for (int i=0;!Files.exists(map) && i<100;i++) Thread.sleep(10);
            cancel.cancel();
            try {
                stopped.get(5,TimeUnit.SECONDS);
                throw new AssertionError("cancel ignored");
            } catch (ExecutionException ex) { assert ex.getCause() instanceof CancellationException; }
            assert Files.exists(dest) && !Files.exists(part) && !Files.exists(map);
        } finally {
            allow.countDown();
            server.stop(0);
            pool.shutdownNow();
            pool.close();
            for (var path:new Path[]{dest,part,map,dir}) Files.deleteIfExists(path);
        }
    }
}
