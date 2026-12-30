package dev.chatranslate;

import java.io.IOException;
import java.nio.file.Path;

enum Engine {
    QWEN("Qwen3 4B","GPU","Vulkan · Windows x64 · 2,5 ГБ"),
    HUIHUI("Huihui Qwen3 4B","GPU","Vulkan · Windows x64 · 2,5 ГБ"),
    WMT19("WMT19","CPU","EN ↔ RU · загрузка 2,35 ГБ · INT8 602 МБ"),
    OPUS("OPUS-MT","CPU","Процессор · английский ↔ русский · 228 МБ");

    final String label, device, detail;
    Engine(String label,String device,String detail) {
        this.label=label;
        this.device=device;
        this.detail=detail;
    }

    boolean usesContext() { return this==QWEN || this==HUIHUI; }

    Engine next() { return values()[(ordinal()+1)%values().length]; }

    void start(Path root) {
        switch(this) {
            case QWEN,HUIHUI -> Qwen.start(root.resolve("qwen"),this);
            case OPUS -> Models.start(root.resolve("models"));
            case WMT19 -> Wmt.start(root.resolve("wmt19"));
        }
    }

    String status() {
        return switch(this) {
            case QWEN,HUIHUI -> Qwen.selected==this ? Qwen.status : "Не запущена";
            case OPUS -> Models.status;
            case WMT19 -> Wmt.status;
        };
    }

    boolean ready() {
        return switch(this) {
            case QWEN,HUIHUI -> Qwen.selected==this && Qwen.ready();
            case OPUS -> Models.ready!=null;
            case WMT19 -> Wmt.ready();
        };
    }

    boolean failed() {
        return switch(this) {
            case QWEN,HUIHUI -> Qwen.selected==this && Qwen.failed;
            case OPUS -> Models.failed;
            case WMT19 -> Wmt.failed;
        };
    }

    String translate(String text,String target,ChatContext.Request request) throws IOException,InterruptedException {
        return switch(this) {
            case QWEN,HUIHUI -> Qwen.translate(this,text,target,request);
            case OPUS -> LocalTranslation.translate(text,target);
            case WMT19 -> Wmt.translate(text,target);
        };
    }
}
