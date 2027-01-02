package dev.chatranslate;

import com.google.gson.JsonParser;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.regex.Pattern;

final class Translator {
    private static final Pattern LINK = Pattern.compile("(?i)https?://|www\\.");
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    private final LinkedHashMap<String, String> cache = new LinkedHashMap<>();

    static boolean containsLink(String text) { return LINK.matcher(text).find(); }

    static boolean eligible(String text, String lang) {
        if (text.isBlank() || text.startsWith("/") || containsLink(text)
                || text.getBytes(StandardCharsets.UTF_8).length > 500) return false;
        return text.codePoints().anyMatch(c -> Character.isLetter(c)
                && !(lang.equals("ru") && Character.UnicodeScript.of(c) == Character.UnicodeScript.CYRILLIC));
    }

    static final String DEFAULT = "https://api.mymemory.translated.net/get";

    static boolean valid(String api) {
        try {
            if (api.length() > 2048 || api.contains("{text}") != api.contains("{target}")) return false;
            URI uri = URI.create(api.replace("{text}", "sample").replace("{target}", "en"));
            String host = uri.getHost();
            if (host == null || uri.getRawUserInfo() != null || uri.getFragment() != null
                    || uri.getPort() > 65535 || uri.getPort() == 0) return false;
            if (!api.startsWith(uri.getScheme() + "://" + uri.getRawAuthority())) return false;
            return "https".equals(uri.getScheme()) || ("http".equals(uri.getScheme())
                    && java.util.Set.of("localhost","127.0.0.1","[::1]").contains(host));
        } catch (IllegalArgumentException ex) { return false; }
    }

    static HttpRequest request(String api, String text, String lang) {
        return request(api,text,lang,0);
    }

    private static HttpRequest request(String api,String text,String lang,int count) {
        if (!valid(api) || !lang.matches("[a-z]{2}")) throw new IllegalArgumentException();
        var builder = HttpRequest.newBuilder().timeout(Duration.ofSeconds(8));
        if (api.equals(DEFAULT)) api += "?langpair=autodetect%7C{target}&q={text}";
        if (api.contains("{text}")) {
            String url = api.replace("{target}", lang)
                    .replace("{text}", URLEncoder.encode(text, StandardCharsets.UTF_8).replace("+", "%20"));
            return builder.uri(URI.create(url)).GET().build();
        }
        var body = new com.google.gson.JsonObject();
        body.addProperty("q", text);
        body.addProperty("source", "auto");
        body.addProperty("target", lang);
        body.addProperty("format", "text");
        if (count>1) body.addProperty("alternatives",count-1);
        return builder.uri(URI.create(api)).header("Content-Type","application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body.toString())).build();
    }

    String translate(String text, String lang, String api) throws IOException, InterruptedException {
        String key = api + "\n" + lang + ":" + text;
        if (cache.containsKey(key)) return cache.get(key);
        String result;
        if (api == null) {
            result = LocalTranslation.translate(text,lang);
        } else {
            var response = http.send(request(api, text, lang), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() != 200) throw new IOException("HTTP " + response.statusCode());
            result = parse(response.body(), lang);
        }
        if (cache.size() >= 256) cache.remove(cache.keySet().iterator().next());
        cache.put(key, result);
        return result;
    }

    java.util.List<String> options(String text,String lang,String api,int count) throws IOException,InterruptedException {
        if (count<2 || api.equals(DEFAULT) || api.contains("{text}"))
            return java.util.List.of(translate(text,lang,api));
        var response=http.send(request(api,text,lang,count),HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        if (response.statusCode()==400 || response.statusCode()==422) return java.util.List.of(translate(text,lang,api));
        if (response.statusCode()!=200) throw new IOException("HTTP "+response.statusCode());
        var values=new java.util.ArrayList<String>();
        values.add(parse(response.body(),lang));
        var more=JsonParser.parseString(response.body()).getAsJsonObject().get("alternatives");
        if (more!=null && more.isJsonArray()) for (var item:more.getAsJsonArray()) {
            if (item.isJsonPrimitive() && item.getAsJsonPrimitive().isString() && !item.getAsString().isBlank())
                values.add(item.getAsString());
        }
        return values;
    }

    static String parse(String json, String lang) throws IOException {
        var root = JsonParser.parseString(json).getAsJsonObject();
        if (root.has("error") || (root.has("responseStatus") && root.get("responseStatus").getAsInt() != 200))
            throw new IOException("Translation unavailable");
        var data = root.has("responseData") ? root.getAsJsonObject("responseData") : root;
        if (data.has("detectedLanguage") && data.get("detectedLanguage").isJsonPrimitive()
                && data.get("detectedLanguage").getAsString().toLowerCase(Locale.ROOT).split("-")[0].equals(lang)) return "";
        var value = data.get("translatedText");
        if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isString())
            throw new IOException("Missing translatedText");
        String translated = value.getAsString().replaceAll("[\\p{Cntrl}§]", " ").strip();
        if (translated.isEmpty() || translated.length() > 4096) throw new IOException("Invalid translation");
        return translated;
    }
}
