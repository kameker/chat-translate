package dev.chatranslate;
import java.nio.file.*;
import java.net.URI;
import java.io.*;
import java.nio.*;
import java.nio.charset.StandardCharsets;
final class WmtFiles {
    static Path weights(Path dir, String pair, java.util.function.IntConsumer progress) throws Exception {
        boolean ru=pair.equals("en-ru");
        String revision=ru?"834cdada94e68977b9d6c1224ca43a37390936ef":"683f21ae88f6f8f4f1d27933591ed6309f0bee1f";
        String hash=ru?"ee0ce2988699b06bb7cd8a0152807f93638b66d653c76fb09e1f28aa4791398d":"7fb494a444e3c67e01a960bc904e88028dc7ec4915fa43e1ec818838ae680a8f";
        URI uri=URI.create("https://huggingface.co/facebook/wmt19-"+pair+"/resolve/"+revision+"/model.safetensors");
        Path dest=dir.resolve(pair+".safetensors");
        if (Models.valid(dest,hash)) return dest;
        return new ModelDownload(uri,1172813064L,hash,progress).fetch(dest,dir.resolve(pair+".part"));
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
        status.accept("Проверка "+pair);
        if (!Models.valid(bin,expected)) {
            Path raw=weights(dir,pair,n -> status.accept("Загрузка "+pair+" · "+n+"%"));
            status.accept("Сжатие "+pair+" · INT8");
            Path temp=dir.resolve(pair+".tmp");
            convert(raw,temp,pair);
            if (!Models.valid(temp,expected)) throw new IOException("WMT19 INT8 checksum mismatch");

            Files.move(temp,bin,StandardCopyOption.REPLACE_EXISTING);
            Files.deleteIfExists(raw);

        }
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
