package dev.chatranslate;

import java.util.List;
import java.util.Locale;

final class Languages {
    static final List<String> PAIR = List.of("ru", "en");
    static final List<String> COMMON = List.of(
            "ru","en","uk","pl","de","fr","es","it","pt","tr",
            "zh","ja","ko","ar","hi","id","vi","th","fa","he",
            "nl","sv","fi","cs","ro","hu","bg","el","kk","be");

    static boolean allowed(String code, boolean offline, Engine engine) {
        if (offline) return (engine.usesContext() ? COMMON : PAIR).contains(code);
        return java.util.Arrays.asList(Locale.getISOLanguages()).contains(code);
    }

    static String name(String code, Locale locale) {
        return Locale.forLanguageTag(code).getDisplayLanguage(locale);
    }
}
