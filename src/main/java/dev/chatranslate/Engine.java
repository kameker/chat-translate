package dev.chatranslate;

import java.io.IOException;
import java.nio.file.Path;

enum Engine {
    QWEN("Qwen3 4B","GPU","Vulkan · Windows x64 · 2,5 ГБ"),
    HUIHUI("Huihui Qwen3 4B","GPU","Vulkan · Windows x64 · 2,5 ГБ"),
    HY_MT2("Hy-MT2 1.8B Abliterated","GPU","Vulkan · Windows x64 · 1,13 ГБ"),
    GEMMA_SUB("Translate Gemma 4 Sub E2B","GPU","Vulkan · Windows x64 · 3,18 ГБ"),
    WMT19("WMT19","CPU","INT8 602 МБ · резерв 2,35 ГБ"),
    OPUS("OPUS-MT","CPU","Процессор · английский ↔ русский · 228 МБ"),
    CUSTOM("Свой GGUF","GPU","Локальный файл · Windows x64 · Vulkan");

    volatile ModelDownload download;
    volatile int progress;
    final String label, device, detail;
    Engine(String label,String device,String detail) {
        this.label=label;
        this.device=device;
        this.detail=detail;
    }

    boolean usesContext() { return this!=OPUS && this!=WMT19; }

    void start(Path root) { start(root,null); }

    void start(Path root,Path custom) {
        switch(this) {
            case QWEN,HUIHUI,HY_MT2,GEMMA_SUB,CUSTOM -> Qwen.start(root.resolve("qwen"),this,custom);
            case OPUS -> Models.start(root.resolve("models"));
            case WMT19 -> Wmt.start(root.resolve("wmt19"));
        }
    }

    String status() {
        return switch(this) {
            case QWEN,HUIHUI,HY_MT2,GEMMA_SUB,CUSTOM -> Qwen.selected==this ? Qwen.status : "Не запущена";
            case OPUS -> Models.status;
            case WMT19 -> Wmt.status;
        };
    }

    boolean ready() {
        return switch(this) {
            case QWEN,HUIHUI,HY_MT2,GEMMA_SUB,CUSTOM -> Qwen.selected==this && Qwen.ready();
            case OPUS -> Models.ready!=null;
            case WMT19 -> Wmt.ready();
        };
    }

    boolean failed() {
        return switch(this) {
            case QWEN,HUIHUI,HY_MT2,GEMMA_SUB,CUSTOM -> Qwen.selected==this && Qwen.failed;
            case OPUS -> Models.failed;
            case WMT19 -> Wmt.failed;
        };
    }

    String translate(String text,String target,ChatContext.Request request) throws IOException,InterruptedException {
        return translate(text,target,request,null);
    }

    String translate(String text,String target,ChatContext.Request request,Alternatives options) throws IOException,InterruptedException {
        return switch(this) {
            case QWEN,HUIHUI,HY_MT2,GEMMA_SUB,CUSTOM -> Qwen.translate(this,text,target,request,options);
            case OPUS -> LocalTranslation.translate(text,target,options);
            case WMT19 -> Wmt.translate(text,target,options);
        };
    }
}
