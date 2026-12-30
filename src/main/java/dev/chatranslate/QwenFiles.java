package dev.chatranslate;

import java.io.*;
import java.net.URI;
import java.net.http.*;
import java.nio.file.*;
import java.time.Duration;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicLong;

final class QwenFiles {
    static final URI URL = URI.create("https://huggingface.co/unsloth/Qwen3-4B-Instruct-2507-GGUF/resolve/a06e946bb6b655725eafa393f4a9745d460374c9/Qwen3-4B-Instruct-2507-Q4_K_M.gguf");
    static final String HASH = "3605803b982cb64aead44f6c1b2ae36e3acdb41d8e46c8a94c6533bc4c67e597";
    static final long SIZE = 2497281120L;


    static final URI HUI_URL=URI.create("https://huggingface.co/mradermacher/Huihui-Qwen3-4B-Instruct-2507-abliterated-GGUF/resolve/c9e90669eeb205d5af35c28a3e9983fc9293c2ec/Huihui-Qwen3-4B-Instruct-2507-abliterated.Q4_K_M.gguf");
    static final String HUI_HASH="b1324e2f1bd2e0610d591f54f93e38d90b187f69d1f215f4cace349eade678d7";

    static Path install(Path dir,boolean hui,java.util.function.Consumer<String> status) throws Exception {
        Files.createDirectories(dir);
        Path dest = dir.resolve(hui ? "huihui-qwen3-4b-2507-q4_k_m.gguf" : "qwen3-4b-instruct-2507-q4_k_m.gguf");
        status.accept("Проверка модели");
        String hash=hui?HUI_HASH:HASH;
        if (Models.valid(dest,hash)) return dest;
        Path partial = dir.resolve(hui?"huihui.part":"qwen3.part");
        return new ModelDownload(hui?HUI_URL:URL,hui?2497281312L:SIZE,hash,n -> status.accept("Загрузка · "+n+"% из 2,5 ГБ")).fetch(dest,partial);
    }
}
