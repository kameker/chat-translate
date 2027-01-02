package dev.chatranslate;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.atomic.AtomicInteger;

final class RuntimeSupport {
    static int clamp(int value,int min,int max) {
        return Math.max(min,Math.min(max,value));
    }
    static ThreadFactory threads(String name) {
        AtomicInteger seq=new AtomicInteger();
        return task->{
            Thread thread=new Thread(task,name+"-"+seq.incrementAndGet());
            thread.setDaemon(true);
            return thread;
        };
    }
    static Thread start(String name,Runnable task) {
        Thread thread=threads(name).newThread(task);
        thread.start();
        return thread;
    }

    // Java 17 HTTP clients manage their own lifecycle. Reuse a single connection pool.
    static final class Downloads {
        static final HttpClient CLIENT=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(15))
                .followRedirects(HttpClient.Redirect.NORMAL).build();
    }
}
