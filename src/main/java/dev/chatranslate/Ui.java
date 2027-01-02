package dev.chatranslate;

import net.minecraft.client.resources.language.I18n;
import java.util.Locale;

final class Ui {
    static String tr(String key) { return I18n.get("chatranslate."+key); }
    static String stats(String text) {
        if (locale().getLanguage().equals("ru")) return text;
        if (text.startsWith("Пауза")) return tr("pause");
        if (text.startsWith("Отмена")) return tr("cancel")+"…";
        return text.contains("МБ/с")?text.replace("МБ/с","MB/s"):tr("loading")+"…";
    }
    static String detail(Engine engine) {
        if (locale().getLanguage().equals("ru")) return engine.detail;
        return engine.usesContext()?"Windows x64 · Vulkan":engine==Engine.WMT19?"INT8 · 602 MB / 2.35 GB":"CPU · EN ↔ RU · 228 MB";
    }
    static String status(Engine engine) {
        if (locale().getLanguage().equals("ru")) return engine.status();
        if (engine.ready()) return tr("ready")+" · "+(engine.usesContext()?"GPU Vulkan":"CPU · EN ↔ RU");
        if (engine.failed()) return tr("error")+" · /ct retry";
        if (engine.download!=null) return tr(engine.download.paused()?"pause":"loading")+" "+engine.progress+"%";
        return tr(engine.status().matches("Не .*|Остановлена|Загрузка отменена")?"stopped":"loading");
    }
    static Locale locale() {
        return Locale.forLanguageTag(net.minecraft.client.Minecraft.getInstance().getLanguageManager()
                .getSelected().replace('_','-'));
    }
}
