package dev.chatranslate;

import java.net.URI;
import java.util.function.Consumer;
import java.nio.file.*;

final class QwenFiles {
    static final URI URL = URI.create("https://huggingface.co/unsloth/Qwen3-4B-Instruct-2507-GGUF/resolve/a06e946bb6b655725eafa393f4a9745d460374c9/Qwen3-4B-Instruct-2507-Q4_K_M.gguf");
    static final String HASH = "3605803b982cb64aead44f6c1b2ae36e3acdb41d8e46c8a94c6533bc4c67e597";
    static final long SIZE = 2497281120L;
    static final URI HUI_URL=URI.create("https://huggingface.co/mradermacher/Huihui-Qwen3-4B-Instruct-2507-abliterated-GGUF/resolve/c9e90669eeb205d5af35c28a3e9983fc9293c2ec/Huihui-Qwen3-4B-Instruct-2507-abliterated.Q4_K_M.gguf");
    static final String HUI_HASH="b1324e2f1bd2e0610d591f54f93e38d90b187f69d1f215f4cace349eade678d7";

    private record Asset(URI url,String file,String partial,long size,String hash) {}

    private static Asset asset(Engine engine) {
        return switch(engine) {
            case QWEN -> new Asset(URL,"qwen3-4b-instruct-2507-q4_k_m.gguf","qwen3.part",SIZE,HASH);
            case HUIHUI -> new Asset(HUI_URL,"huihui-qwen3-4b-2507-q4_k_m.gguf","huihui.part",2497281312L,HUI_HASH);
            case HY_MT2 -> new Asset(URI.create("https://huggingface.co/youtonghy/Hy-MT2-1.8B-abliterated-GGUF/resolve/a0d11a1cf0ea2da26097eecc77e25c2e5dbb545e/Hy-MT2-1.8B-abliterated-Q4_K_M.gguf"),
                    "Hy-MT2-1.8B-abliterated-Q4_K_M.gguf","hy-mt2.part",1133080672L,
                    "9e45c91d5d0815d2710e1c23514bbab199f607a2da13440aaa33bd1c27143f0e");
            case GEMMA_SUB -> new Asset(URI.create("https://huggingface.co/17slever17/translate-gemma-4-sub-e2b-GGUF/resolve/dc7285667d34af7679d4d6b824d6565e7b69ec84/translate_gemma4_sub-E2B-Q4_K_XL.gguf"),
                    "translate_gemma4_sub-E2B-Q4_K_XL.gguf","gemma-sub.part",3184494816L,
                    "ade14eaefcd3f70051f87a359b48e284b456d757b3d63ce7c8b397991b5b9d8d");
            default -> throw new IllegalArgumentException(engine.name());
        };
    }

    static boolean installed(Path dir,Engine engine) {
        var asset=asset(engine);
        return dir.resolve(asset.file).toFile().length()==asset.size;
    }

    static Path install(Path dir,Engine engine,Consumer<String> status,java.util.function.IntConsumer progress) throws Exception {
        Asset asset=asset(engine);
        Files.createDirectories(dir);
        Path dest=dir.resolve(asset.file);
        status.accept("Проверка модели");
        if (Models.valid(dest,asset.hash)) { progress.accept(100); return dest; }
        String size=String.format(java.util.Locale.forLanguageTag("ru"),"%.2f",asset.size/1e9);
        return new ModelDownload(asset.url,asset.size,asset.hash,n -> {
            progress.accept(n);
            status.accept(n==100 ? "Проверка SHA-256" : "Загрузка · "+size+" ГБ");
        })
                .fetch(dest,dir.resolve(asset.partial),engine,0);
    }
}
