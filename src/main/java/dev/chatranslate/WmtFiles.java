package dev.chatranslate;
import java.nio.file.*;
import java.net.URI;
import java.io.*;
import java.nio.*;
import java.nio.charset.StandardCharsets;
final class WmtFiles {
    static final String RELEASE="https://github.com/kameker/chat-translate/releases/download/wmt19-int8-v1/";
    static final long RAW_SIZE=1172813064L;

    static Path weights(Path dir, String pair, java.util.function.IntConsumer progress) throws Exception {
        boolean ru=pair.equals("en-ru");
        String revision=ru?"834cdada94e68977b9d6c1224ca43a37390936ef":"683f21ae88f6f8f4f1d27933591ed6309f0bee1f";
        String hash=ru?"ee0ce2988699b06bb7cd8a0152807f93638b66d653c76fb09e1f28aa4791398d":"7fb494a444e3c67e01a960bc904e88028dc7ec4915fa43e1ec818838ae680a8f";
        URI uri=URI.create("https://huggingface.co/facebook/wmt19-"+pair+"/resolve/"+revision+"/model.safetensors");
        Path dest=dir.resolve(pair+".safetensors");
        if (Models.valid(dest,hash)) return dest;
        return new ModelDownload(uri,RAW_SIZE,hash,progress).fetch(dest,dir.resolve(pair+".part"),Engine.WMT19,ru ? RAW_SIZE : 0);
    }
    private static boolean compact(Path dir,String pair,Path bin,String expected,int base,
                                   java.util.function.Consumer<String> status) throws InterruptedException {
        // Keep existing progress from installations started before the INT8 release.
        if (Files.exists(dir.resolve(pair+".part")) || Files.exists(dir.resolve(pair+".safetensors"))) return false;
        URI url=URI.create(RELEASE+pair+".bin");
        long size=301053536L;
        try {
            status.accept("Проверка INT8 · "+pair);
            {
                var client=RuntimeSupport.Downloads.CLIENT;
                var request=java.net.http.HttpRequest.newBuilder(url).timeout(java.time.Duration.ofSeconds(8))
                        .method("HEAD",java.net.http.HttpRequest.BodyPublishers.noBody()).build();
                var response=client.send(request,java.net.http.HttpResponse.BodyHandlers.discarding());
                if (response.statusCode()!=200) return false;
            }
            status.accept("INT8 · "+pair);
            new ModelDownload(url,size,expected,n -> Engine.WMT19.progress=base+n/2)
                    .fetch(bin,dir.resolve(pair+".int8.part"),Engine.WMT19,base==0 ? size : 0);
            return true;
        } catch (java.util.concurrent.CancellationException | InterruptedException ex) {
            throw ex;
        } catch (Exception ex) {
            System.getLogger("ChatTranslate").log(System.Logger.Level.WARNING,"WMT19 INT8 unavailable",ex);
            return false;
        }
    }

    static InputStream resource(String name) throws IOException {
        var stream=WmtFiles.class.getResourceAsStream("/wmt/"+name);
        if (stream==null) throw new IOException("Missing WMT19 resource "+name);
        return stream;
    }

    static BufferedReader reader(String name) throws IOException {
        return new BufferedReader(new InputStreamReader(resource(name),StandardCharsets.UTF_8));
    }

    static void prepare(Path dir,String pair,java.util.function.Consumer<String> status) throws Exception {
        Files.createDirectories(dir);
        String expected=pair.equals("en-ru")?"c17040e44aba688b2c219530dae843ac151fa2cc70a26691a58ff7607ddd3733":"42dba7c2d5074bc4548591c24585579e2f93c8f317a94146a0f4541dfe005dfe";
        Path bin=dir.resolve(pair+".bin");
        int base=pair.equals("en-ru") ? 0 : 50;
        Engine.WMT19.progress=base;
        status.accept("Проверка "+pair);
        if (!Models.valid(bin,expected) && !compact(dir,pair,bin,expected,base,status)) {
            Path raw=weights(dir,pair,n -> { Engine.WMT19.progress=base+n/2; status.accept("Загрузка "+pair); });
            status.accept("Сжатие "+pair+" · INT8");
            Path temp=dir.resolve(pair+".tmp");
            convert(raw,temp,pair);
            if (!Models.valid(temp,expected)) throw new IOException("WMT19 INT8 checksum mismatch");

            Files.move(temp,bin,StandardCopyOption.REPLACE_EXISTING);
            Files.deleteIfExists(raw);

        }
        Engine.WMT19.progress=base+50;
        for (String part:new String[]{"encoder","decoder"}) {
            String name=pair+"-"+part+".onnx";
            try(var src=resource(name)) { Files.copy(src,dir.resolve(name),StandardCopyOption.REPLACE_EXISTING); }
        }
    }

    // One scale per matrix row. The layout belongs to the exact verified safetensors revision.
    static void convert(Path raw,Path dest,String pair) throws IOException {
        try(var layout=reader(pair+".layout");
            var input=new DataInputStream(new BufferedInputStream(Files.newInputStream(raw),1<<20));
            var output=new BufferedOutputStream(Files.newOutputStream(dest),1<<20)) {
            int position=0;
            byte[] buffer=new byte[32768], quant=new byte[8192];
            FloatBuffer row=ByteBuffer.wrap(buffer).order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer();
            for(String line;(line=layout.readLine())!=null;) {
                String[] fields=line.split(" ");
                int start=Integer.parseInt(fields[0]), bytes=Integer.parseInt(fields[1]), width=Integer.parseInt(fields[2]);
                input.skipNBytes(start-position);
                position=start+bytes;
                if (width==0) {
                    for(int i=0;i<bytes;i+=buffer.length) {
                        int n=Math.min(buffer.length,bytes-i);
                        input.readFully(buffer,0,n);
                        output.write(buffer,0,n);
                    }
                    continue;
                }
                ByteBuffer scales=ByteBuffer.allocate(bytes/width).order(ByteOrder.LITTLE_ENDIAN);
                for (int i=0;i<bytes;i+=width*4) {
                    input.readFully(buffer,0,width*4);
                    float max=0;
                    for(int j=0;j<width;j++) max=Math.max(max,Math.abs(row.get(j)));
                    // Avoid saturating intermediate AVX2 pairwise sums for uint8 x int8.
                    float scale=max==0 ? 1f : max/63f;
                    scales.putFloat(scale);
                    for(int j=0;j<width;j++) quant[j]=(byte)Math.round(row.get(j)/scale);
                    output.write(quant,0,width);
                }
                output.write(scales.array());
            }
        }
    }
}
