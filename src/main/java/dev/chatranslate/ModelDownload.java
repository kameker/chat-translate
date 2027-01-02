package dev.chatranslate;

import java.io.*;
import java.net.URI;
import java.net.http.*;
import java.nio.ByteBuffer;
import java.nio.file.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import java.util.function.IntConsumer;
import java.util.concurrent.Flow.Subscription;

final class ModelDownload {
    static final int CHUNK=4*1024*1024, WORKERS=16;
    private static final Semaphore SLOTS=new Semaphore(WORKERS,true);
    private final URI url;
    private final long size;
    private final String hash;
    private final IntConsumer progress;
    private final AtomicLong received=new AtomicLong();
    private volatile long started,completed,remainingFiles;
    private volatile long lastSample,sampleBytes;
    private volatile double speed;
    private volatile boolean paused,cancelled;
    private ExecutorService pool;

    ModelDownload(URI url,long size,String hash,IntConsumer progress) {
        this.url=url;
        this.size=size;
        this.hash=hash;
        this.progress=progress;
    }

    boolean paused() { return paused; }
    boolean cancelled() { return cancelled; }

    synchronized void toggle() {
        if (cancelled) return;
        paused=!paused;
        if (paused && pool!=null) pool.shutdownNow();
        notifyAll();
    }

    synchronized void cancel() {
        cancelled=true;
        if (pool!=null) pool.shutdownNow();
        notifyAll();
    }

    String stats() {
        if (cancelled) return "Отмена…";
        if (paused) return "Пауза";
        long now=System.nanoTime(),bytes=received.get();
        if (started==0 || bytes==0) return "Подключение…";
        double elapsed=(now-lastSample)/1e9;
        if (elapsed>=1) {
            double current=Math.max(0,bytes-sampleBytes)/elapsed;
            speed=speed==0?current:0.65*speed+0.35*current;
            sampleBytes=bytes;
            lastSample=now;
        }
        if (speed<1024) return "Оценка скорости…";
        long eta=(long)Math.ceil((size-completed+remainingFiles)/speed);
        return String.format(Locale.ROOT,"%.2f МБ/с · ~%d:%02d",speed/1e6,eta/60,eta%60);
    }

    Path fetch(Path dest,Path partial) throws Exception { return fetch(dest,partial,null,0); }

    Path fetch(Path dest,Path partial,Engine engine,long remaining) throws Exception {
        remainingFiles=remaining;
        Object fileLock=engine==null ? new Object() : engine;
        Path map=partial.resolveSibling(partial.getFileName()+".blocks");
        // Never allow two successive launches of the same model to mutate one partial file.
        synchronized (fileLock) {
            if (Thread.interrupted()) throw new InterruptedException();
            try {
                if (engine!=null) engine.download=this;
                transfer(partial,map);
                if (cancelled) throw new CancellationException();
                if (engine!=null) engine.download=null;
                if (!Models.valid(partial,hash)) {
                    Files.deleteIfExists(partial);
                    Files.deleteIfExists(map);
                    throw new IOException("Model checksum mismatch");
                }
                Files.move(partial,dest,StandardCopyOption.REPLACE_EXISTING);
                Files.deleteIfExists(map);
                return dest;
            } finally {
                if (engine!=null) engine.download=null;
                if (cancelled) {
                    Files.deleteIfExists(partial);
                    Files.deleteIfExists(map);
                }
            }
        }
    }

    private void transfer(Path partial,Path map) throws Exception {
        int count=(int)((size+CHUNK-1)/CHUNK);
        var client=RuntimeSupport.Downloads.CLIENT;
        try (var file=new RandomAccessFile(partial.toFile(),"rw")) {
            BitSet done=new BitSet(count);
            long length=file.length();
            if (Files.exists(map)) {
                if (Files.size(map)<4096) done.or(BitSet.valueOf(Files.readAllBytes(map)));
            } else if (length<=size) {
                // Older versions wrote a contiguous prefix.
                done.set(0,length==size ? count : (int)(length/CHUNK));
            }
            if (length>size) { file.setLength(0); done.clear(); }
            for (int i=0;i<count;i++) {
                long end=Math.min(size,(long)(i+1)*CHUNK);
                if (end>length) done.clear(i);
                if (done.get(i)) completed+=end-(long)i*CHUNK;
            }
            Files.write(map,done.toByteArray());
            progress.accept((int)(completed*100/size));
            while (completed<size) {
                var cursor=new AtomicInteger();
                var failure=new AtomicReference<Exception>();
                ExecutorService workers;
                synchronized (this) {
                    while (paused && !cancelled) wait();
                    if (cancelled) throw new CancellationException();
                    received.set(0);
                    sampleBytes=0;
                    speed=0;
                    started=lastSample=System.nanoTime();
                    workers=pool=Executors.newFixedThreadPool(Math.min(count,WORKERS),
                            RuntimeSupport.threads("Model download-"));
                }
                try {
                    for (int w=0;w<Math.min(count,WORKERS);w++) {
                        if (workers.isShutdown()) break;
                        workers.execute(() -> {
                            try {
                                while (!Thread.currentThread().isInterrupted() && !paused && !cancelled && failure.get()==null) {
                                    int block=cursor.getAndIncrement();
                                    if (block>=count) return;
                                    synchronized (file) { if (done.get(block)) continue; }
                                    long offset=(long)block*CHUNK;
                                    SLOTS.acquire();
                                    byte[] data;
                                    try { data=chunk(client,offset); }
                                    finally { SLOTS.release(); }
                                    synchronized (file) {
                                        file.seek(offset);
                                        file.write(data);
                                        done.set(block);
                                        Files.write(map,done.toByteArray());
                                        completed+=data.length;
                                        progress.accept((int)(completed*100/size));
                                    }
                                }
                            } catch (Exception ex) {
                                if (!paused && !cancelled && !(ex instanceof InterruptedException))
                                    failure.compareAndSet(null,ex);
                                workers.shutdownNow();
                            }
                        });
                    }
                } catch (RejectedExecutionException stopped) {
                    if (!workers.isShutdown()) throw stopped;
                }
                workers.shutdown();
                try {
                    while (!workers.awaitTermination(1,TimeUnit.SECONDS)) { }
                } catch (InterruptedException ex) {
                    workers.shutdownNow();
                    while (!workers.awaitTermination(1,TimeUnit.SECONDS)) { }
                    throw ex;
                }
                if (cancelled) throw new CancellationException();
                if (failure.get()!=null) throw failure.get();
            }
        }
    }

    private byte[] chunk(HttpClient client,long offset) throws Exception {
        long end=Math.min(size,offset+CHUNK)-1;
        var req=HttpRequest.newBuilder(url).timeout(Duration.ofSeconds(90))
                .header("Range","bytes="+offset+"-"+end).build();
        for (int attempt=0;;attempt++) {
            try {
                var response=client.send(req,info -> {
                    int code=info.statusCode();
                    boolean whole=code==200 && offset==0 && size<=CHUNK;
                    if (!whole && code!=206) return HttpResponse.BodySubscribers.replacing(new byte[0]);
                    return new Meter(end-offset+1);
                });
                String range=response.headers().firstValue("Content-Range").orElse("");
                if (response.body().length!=end-offset+1 || (response.statusCode()==206 &&
                        !range.equals("bytes "+offset+"-"+end+"/"+size)))
                    throw new IOException("Bad range, HTTP "+response.statusCode());
                return response.body();
            } catch (IOException ex) {
                if (attempt>=4) throw ex;
                Thread.sleep(1000L*(attempt+1));
            }
        }
    }

    private final class Meter implements HttpResponse.BodySubscriber<byte[]> {
        final HttpResponse.BodySubscriber<byte[]> sink=HttpResponse.BodySubscribers.ofByteArray();
        long left;
        Subscription subscription;
        Meter(long length) { left=length; }
        public CompletionStage<byte[]> getBody() { return sink.getBody(); }
        public void onSubscribe(Subscription s) { subscription=s; sink.onSubscribe(s); }
        public void onNext(List<ByteBuffer> buffers) {
            for (var buffer:buffers) {
                left-=buffer.remaining();
                if (left<0) {
                    subscription.cancel();
                    sink.onError(new IOException("Oversized block"));
                    return;
                }
                received.addAndGet(buffer.remaining());
            }
            sink.onNext(buffers);
        }
        public void onError(Throwable error) { sink.onError(error); }
        public void onComplete() { sink.onComplete(); }
    }
}
