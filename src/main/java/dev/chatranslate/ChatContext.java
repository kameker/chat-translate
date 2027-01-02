package dev.chatranslate;

import java.util.ArrayDeque;
import java.util.List;
import java.util.Properties;

final class ChatContext {
    static final int MAX_HISTORY=20, MAX_INSTRUCTION=384;
    record Settings(String incoming,String outgoing,int depth) {
        Settings {
            incoming=clip(incoming,MAX_INSTRUCTION);
            outgoing=clip(outgoing,MAX_INSTRUCTION);
            depth=RuntimeSupport.clamp(depth,0,MAX_HISTORY);
        }
        static Settings load(Properties p) {
            int depth=5;
            try { depth=Integer.parseInt(p.getProperty("context.depth","5")); }
            catch (NumberFormatException ignored) {}
            return new Settings(p.getProperty("context.in",""),p.getProperty("context.out",""),depth);
        }
        void save(Properties p) {
            p.setProperty("context.in",incoming);
            p.setProperty("context.out",outgoing);
            p.setProperty("context.depth",Integer.toString(depth));
        }
    }

    record Request(String instruction,List<String> history) {
        static final Request EMPTY=new Request("",List.of());
        Request { history=List.copyOf(history); }
    }

    private record Line(boolean self,String value) {}
    private final ArrayDeque<Line> messages=new ArrayDeque<>();
    private static String clip(String value,int max) {
        if (value.length()<=max) return value;
        return value.substring(0,Character.isHighSurrogate(value.charAt(max-1))?max-1:max);
    }

    // Only the Minecraft thread mutates history. Workers receive a snapshot from before the current message.
    void remember(String author,String text,int depth) {
        remember(author,text,depth,false);
    }

    void remember(String author,String text,int depth,boolean self) {
        text=text.strip();
        if (depth<=0 || text.isEmpty() || text.startsWith("/") || Translator.containsLink(text)) return;
        messages.addLast(new Line(self,clip(author,24)+": "+clip(text.replaceAll("[\\p{Cntrl}]"," "),256)));
        while(messages.size()>depth) messages.removeFirst();
    }

    Request snapshot(Settings settings,boolean outgoing) {
        List<String> history=messages.stream().skip(Math.max(0,messages.size()-settings.depth()))
                .filter(line -> !outgoing || !line.self()).map(Line::value).toList();
        return new Request(outgoing?settings.outgoing():settings.incoming(),history);
    }

    void clear() { messages.clear(); }
}
