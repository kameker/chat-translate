package dev.chatranslate;

import java.nio.file.Path;

public class ContextCheck {
    public static void main(String[] args) throws Exception {
        try {
            for(String arg:args) {
                Engine engine=Engine.valueOf(arg);
                engine.start(Path.of("run/chatranslate"));
                for(int i=0;i<180 && !engine.ready() && !engine.failed();i++) Thread.sleep(500);
                if (!engine.ready()) throw new IllegalStateException(engine.status());
                var settings=new ChatContext.Settings("Переводи village как поселение.","Translate деревня as settlement.",3);
                var chat=new ChatContext();
                chat.remember("Alex","I found some diamonds",3);
                chat.remember("Sam","Meet me near the river.",3);
                String in=engine.translate("Where is the village?","ru",chat.snapshot(settings,false));
                String out=engine.translate("Где находится деревня?","en",chat.snapshot(settings,true));
                System.out.println(engine+" in: "+in);
                System.out.println(engine+" out: "+out);
                assert in.contains("поселен") && !in.contains("Alex");
                assert out.contains("settlement") && !out.contains("Sam");
                System.out.println(engine+" without history: "+engine.translate("Can you help me?","ru",ChatContext.Request.EMPTY));
            }
        } finally { Qwen.stop(); }
    }
}
