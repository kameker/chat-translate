package dev.chatranslate;

import com.google.gson.JsonArray;
import com.sun.jna.*;
import java.io.IOException;
import java.nio.file.*;
import java.util.Map;
import static java.nio.charset.StandardCharsets.UTF_8;

/** Win64 C ABI of the pinned llama.cpp b13810 release. Only the GPU worker owns these handles. */
public final class NativeLlama implements AutoCloseable {
    private static final int CONTEXT=4096, BATCH=256, LIMIT=256;
    private static final Map<String,?> OPTIONS=Map.of(Library.OPTION_STRING_ENCODING,"UTF-8");
    private static Ggml ggml;
    private static Api api;
    private static Pointer gpu;
    private Pointer model,ctx,vocab;
    private final Memory devices=new Memory(16);
    private String template;

    // Preserve all unmodified fields from llama_*_default_params, including padding.
    // In b13810 the model struct is 80 bytes and context is 200 on Windows x64.
    @Structure.FieldOrder({"devices","overrides","layers","splitMode","rest"})
    public static class ModelParams extends Structure implements Structure.ByValue {
        public Pointer devices,overrides;
        public int layers,splitMode;
        public long[] rest=new long[7];
    }
    @Structure.FieldOrder({"ctx","batch","ubatch","sequences","rest"})
    public static class ContextParams extends Structure implements Structure.ByValue {
        public int ctx,batch,ubatch,sequences;
        public long[] rest=new long[23];
    }
    @Structure.FieldOrder({"count","tokens","embeddings","positions","nSeq","seq","logits"})
    public static class Batch extends Structure implements Structure.ByValue {
        public int count;
        public Pointer tokens,embeddings,positions,nSeq,seq,logits;
    }

    interface Ggml extends Library {
        Pointer ggml_backend_load(String path);
        Pointer ggml_backend_dev_by_name(String name);
    }
    interface LogCallback extends Callback {
        void log(int level,Pointer text,Pointer data);
    }
    // llama.cpp otherwise prints thousands of tensor diagnostics on every model switch.
    private static final LogCallback LOG=(level,text,data) -> {
        if (level!=2 && level!=3 && level!=4) return;
        String line=text.getString(0,"UTF-8").strip();
        if (level==2 && !line.contains("offloaded")) return;
        if (!line.isEmpty()) System.getLogger("ChatTranslate").log(
                level==2?System.Logger.Level.INFO:System.Logger.Level.WARNING,line);
    };

    interface Api extends Library {
        void llama_log_set(LogCallback callback,Pointer data);
        void llama_backend_init();
        ModelParams llama_model_default_params();
        ContextParams llama_context_default_params();
        Pointer llama_model_load_from_file(String file,ModelParams params);
        Pointer llama_init_from_model(Pointer model,ContextParams params);
        Pointer llama_model_get_vocab(Pointer model);
        String llama_model_chat_template(Pointer model,Pointer name);
        int llama_chat_apply_template(String template,Pointer messages,long count,byte assistant,byte[] buf,int size);
        Pointer llama_get_memory(Pointer ctx);
        void llama_memory_clear(Pointer memory,byte data);
        int llama_tokenize(Pointer vocab,byte[] text,int size,Pointer out,int cap,byte special,byte parse);
        int llama_decode(Pointer ctx,Batch batch);
        Pointer llama_sampler_init_greedy();
        int llama_vocab_n_tokens(Pointer vocab);
        Pointer llama_get_logits_ith(Pointer ctx,int index);
        int llama_sampler_sample(Pointer sampler,Pointer ctx,int index);
        byte llama_vocab_is_eog(Pointer vocab,int token);
        int llama_detokenize(Pointer vocab,int[] tokens,int n,byte[] text,int size,byte remove,byte special);
        void llama_sampler_free(Pointer sampler);
        void llama_free(Pointer ctx);
        void llama_model_free(Pointer model);
    }

    private NativeLlama() {}

    private static Pointer require(Pointer value,String what) throws IOException {
        if (value==null) throw new IOException("llama.cpp: "+what);
        return value;
    }

    private static void init(Path root) throws IOException {
        if (api!=null) return;
        // A shared cache verified against the JAR avoids leaving a fresh set of locked DLLs on every game exit.
        Path bin=Files.createDirectories(root.toAbsolutePath().resolve("native/b13810-win-x64"));
        for (String file:new String[]{"libomp.dll","ggml-base.dll","ggml.dll","ggml-cpu-x64.dll","ggml-vulkan.dll","llama.dll"}) {
            Path target=bin.resolve(file);
            try (var in=NativeLlama.class.getResourceAsStream("/chatranslate-vulkan/"+file)) {
                if (in==null) throw new IOException("Missing bundled "+file);
                byte[] bytes=in.readAllBytes();
                if (!Files.isRegularFile(target,LinkOption.NOFOLLOW_LINKS) || Files.size(target)!=bytes.length ||
                        !java.util.Arrays.equals(bytes,Files.readAllBytes(target))) {
                    Path temp=Files.createTempFile(bin,"native-",".tmp");
                    try {
                        Files.write(temp,bytes);
                        Files.move(temp,target,StandardCopyOption.REPLACE_EXISTING);
                    } finally { Files.deleteIfExists(temp); }
                }
            }
        }
        // Load dependencies by absolute path. Never scan the game folder for plugins.
        System.load(bin.resolve("libomp.dll").toString());
        System.load(bin.resolve("ggml-base.dll").toString());
        if (ggml==null) ggml=Native.load(bin.resolve("ggml.dll").toString(),Ggml.class,OPTIONS);
        if (ggml.ggml_backend_dev_by_name("CPU")==null)
            require(ggml.ggml_backend_load(bin.resolve("ggml-cpu-x64.dll").toString()),"CPU backend");
        if (ggml.ggml_backend_dev_by_name("Vulkan0")==null)
            require(ggml.ggml_backend_load(bin.resolve("ggml-vulkan.dll").toString()),"Vulkan backend");
        gpu=require(ggml.ggml_backend_dev_by_name("Vulkan0"),"Vulkan0 unavailable");
        Api loaded=Native.load(bin.resolve("llama.dll").toString(),Api.class,OPTIONS);
        loaded.llama_log_set(LOG,null);
        loaded.llama_backend_init();
        api=loaded;
    }

    static NativeLlama open(Path root,Path file) throws IOException {
        init(root);
        var session=new NativeLlama();
        try {
            session.devices.setPointer(0,gpu);
            session.devices.setPointer(8,null);
            var mp=api.llama_model_default_params();
            mp.devices=session.devices;
            mp.layers=-1;
            session.model=require(api.llama_model_load_from_file(file.toAbsolutePath().toString(),mp),"model");
            session.vocab=require(api.llama_model_get_vocab(session.model),"vocabulary");
            session.template=api.llama_model_chat_template(session.model,null);
            var cp=api.llama_context_default_params();
            cp.ctx=CONTEXT;
            cp.batch=BATCH;
            cp.ubatch=128;
            session.ctx=require(api.llama_init_from_model(session.model,cp),"context");
            return session;
        } catch (IOException | RuntimeException | Error ex) {
            session.close();
            throw ex;
        }
    }

    @Override public void close() {
        if (ctx!=null) { api.llama_free(ctx); ctx=null; }
        if (model!=null) { api.llama_model_free(model); model=null; }
        devices.close();
    }

    private byte[] render(JsonArray messages) throws IOException {
        String user=messages.get(messages.size()-1).getAsJsonObject().get("content").getAsString();
        String system=messages.size()>1?messages.get(0).getAsJsonObject().get("content").getAsString():"";
        // The native formatter does not interpret arbitrary Jinja. Match the GGUF control tokens.
        if (template!=null && template.contains("<｜hy_User｜>"))
            return ("<｜hy_begin▁of▁sentence｜>"+(system.isEmpty()?"":system+"<｜hy_place▁holder▁no▁3｜>")+
                    "<｜hy_User｜>"+user+"<｜hy_Assistant｜>").getBytes(UTF_8);
        if (template!=null && template.contains("<|turn>model"))
            return ("<|turn>system\n"+system+"<turn|>\n<|turn>user\n"+user+"<turn|>\n<|turn>model\n").getBytes(UTF_8);
        try (Memory strings=new Memory(32768); Memory entries=new Memory(16L*messages.size())) {
            long offset=0;
            for (int i=0;i<messages.size();i++) {
                for (String key:new String[]{"role","content"}) {
                    byte[] data=messages.get(i).getAsJsonObject().get(key).getAsString().getBytes(UTF_8);
                    if (offset+data.length>=strings.size()) throw new IOException("Message too long");
                    entries.setPointer(i*16L+(key.equals("role")?0:8),strings.share(offset));
                    strings.write(offset,data,0,data.length);
                    offset+=data.length;
                    strings.setByte(offset++,(byte)0);
                }
            }
            byte[] buf=new byte[32768];
            int len=api.llama_chat_apply_template(template,entries,messages.size(),(byte)1,buf,buf.length);
            if (len<=0 || len>buf.length) throw new IOException("Unsupported GGUF chat template");
            return java.util.Arrays.copyOf(buf,len);
        }
    }

    String generate(JsonArray messages,long deadline,Alternatives options) throws IOException,InterruptedException {
        byte[] text=render(messages);
        try (Memory tokens=new Memory(CONTEXT*4L)) {
            int n=api.llama_tokenize(vocab,text,text.length,tokens,CONTEXT,(byte)1,(byte)1);
            if (n<=0 || n>CONTEXT-LIMIT) throw new IOException("Prompt exceeds context");
            api.llama_memory_clear(require(api.llama_get_memory(ctx),"memory"),(byte)0);
            Batch batch=new Batch();
            for (int pos=0;pos<n;pos+=BATCH)
                decode(batch,tokens.share(pos*4L),Math.min(n-pos,BATCH),deadline);
            Pointer sampler=require(api.llama_sampler_init_greedy(),"sampler");
            try {
                int[] output=new int[LIMIT];
                for (int i=0;i<LIMIT;i++) {
                    int id=api.llama_sampler_sample(sampler,ctx,-1);
                    if (id<0) throw new IOException("Invalid token");
                    if (api.llama_vocab_is_eog(vocab,id)!=0) {
                        if (i==0) throw new IOException("Empty output");
                        byte[] bytes=new byte[16384];
                        int size=api.llama_detokenize(vocab,output,i,bytes,bytes.length,(byte)0,(byte)0);
                        if (size<=0 || size>bytes.length) throw new IOException("Invalid output length");
                        return new String(bytes,0,size,UTF_8).strip();
                    }
                    if (options!=null) {
                        if (options.first()) {
                            int count=api.llama_vocab_n_tokens(vocab);
                            var logits=require(api.llama_get_logits_ith(ctx,-1),"logits")
                                    .getByteBuffer(0,4L*count).order(java.nio.ByteOrder.nativeOrder()).asFloatBuffer();
                            options.pick(i,id,logits,0,count);
                        } else {
                            id=options.forcedToken(i,id);
                            if (api.llama_vocab_is_eog(vocab,id)!=0) throw new IOException("Truncated variant");
                        }
                    }
                    output[i]=id;
                    tokens.setInt(0,id);
                    decode(batch,tokens,1,deadline);
                }
                throw new IOException("Translation exceeded token limit");
            } finally { api.llama_sampler_free(sampler); }
        }
    }

    private void decode(Batch batch,Pointer tokens,int count,long deadline) throws IOException,InterruptedException {
        if (Thread.interrupted()) throw new InterruptedException();
        if (System.nanoTime()-deadline>=0) throw new IOException("Translation timeout");
        batch.count=count;
        batch.tokens=tokens;
        if (api.llama_decode(ctx,batch)!=0) throw new IOException("llama_decode failed");
    }
}
