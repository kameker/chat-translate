package dev.chatranslate;

import java.util.List;
import java.util.Locale;

final class Languages {
    static final List<String> PAIR = List.of("ru", "en");
    static final List<String> COMMON = List.of(
            "ru","en","uk","pl","de","fr","es","it","pt","tr",
            "zh","ja","ko","ar","hi","id","vi","th","fa","he",
            "nl","sv","fi","cs","ro","hu","bg","el","kk","be");

    private static final List<String> HY_LANGUAGES = COMMON.stream()
            .filter(code -> !List.of("sv","fi","ro","hu","bg","el","be").contains(code)).toList();

    static List<String> choices(Engine engine) {
        if (engine==Engine.HY_MT2) return HY_LANGUAGES;
        return engine.usesContext() ? COMMON : PAIR;
    }

    static boolean allowed(String code, boolean offline, Engine engine) {
        if (offline) return choices(engine).contains(code);
        return java.util.Arrays.asList(Locale.getISOLanguages()).contains(code);
    }

    static String name(String code, Locale locale) {
        String name=Locale.forLanguageTag(code).getDisplayLanguage(locale);
        return name.isEmpty()?code:name.substring(0,1).toUpperCase(locale)+name.substring(1);
    }
}
