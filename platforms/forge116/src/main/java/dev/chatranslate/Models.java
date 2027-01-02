package dev.chatranslate;
import java.io.*;
import java.net.*;
import java.nio.file.*;
import java.security.*;
import net.minecraftforge.fml.loading.FMLPaths;

final class Models extends OpusAssets {
    static volatile Path ready;
    static volatile String status="OPUS";
    static volatile boolean running,paused,cancel;

    static synchronized void start() {
        if (ready!=null || running) return;
        running=true;
        paused=cancel=false;
        Thread worker=new Thread(()->{
            Path dir=FMLPaths.GAMEDIR.get().resolve("chatranslate").resolve("models");
            try {
                Files.createDirectories(dir);
                for (int i=0;i<FILES.length;i++) {
                    Asset asset=FILES[i];
                    Path target=dir.resolve(asset.hash);
                    status="OPUS "+(i+1)+"/5";
                    if (!valid(target,asset)) fetch(asset,target,i);
                    if (cancel) return;
                }
                ready=dir;
                status="OPUS · EN ↔ RU";
            } catch (Exception failure) {
                status="OPUS · /ct retry";
                org.apache.logging.log4j.LogManager.getLogger("ChatTranslate").warn("OPUS download failed",failure);
            } finally { if (cancel) status="OPUS · /ct retry"; running=false; }
        },"Chat Translate Models");
        worker.setDaemon(true);
        worker.start();
    }

    private static void fetch(Asset asset,Path dest,int index) throws Exception {
        Path tmp=dest.resolveSibling(asset.hash+".part116");
        HttpURLConnection c=(HttpURLConnection)new URL("https://huggingface.co/Xenova/opus-mt-"+asset.repo+asset.name).openConnection();
        c.setConnectTimeout(15000);
        c.setReadTimeout(30000);
        try {
            try (InputStream in=c.getInputStream(); OutputStream out=Files.newOutputStream(tmp)) {
                byte[] bytes=new byte[65536];
                long total=0;
                for (int n;(n=in.read(bytes))!=-1;) {
                    while (paused && !cancel) Thread.sleep(100);
                    if (cancel) return;
                    total+=n;
                    if (total>asset.size) throw new IOException("Unexpected model size");
                    out.write(bytes,0,n);
                    status="OPUS "+(index+1)+"/5 · "+(100*total/asset.size)+"%";
                }
            }
            if (!valid(tmp,asset)) throw new IOException("Invalid OPUS checksum");
            Files.move(tmp,dest,StandardCopyOption.REPLACE_EXISTING);
        } finally { c.disconnect(); Files.deleteIfExists(tmp); }
    }

    private static boolean valid(Path path,Asset asset) throws Exception {
        if (!Files.isRegularFile(path) || Files.size(path)!=asset.size) return false;
        MessageDigest digest=MessageDigest.getInstance("SHA-256");
        try (InputStream in=new DigestInputStream(Files.newInputStream(path),digest)) {
            byte[] buf=new byte[65536];
            while (in.read(buf)!=-1) {}
        }
        StringBuilder result=new StringBuilder();
        for (byte b:digest.digest()) result.append(String.format("%02x",b&255));
        return asset.hash.equals(result.toString());
    }
    static String file(int index) { return ready.resolve(FILES[index].hash).toAbsolutePath().toString(); }
}
