package dev.chatranslate;
import java.nio.file.*;
public class WmtCheck {
    public static void main(String[] args) throws Exception {
        Wmt.start(Path.of("run/chatranslate/wmt19"));
        while(!Wmt.ready() && !Wmt.failed) Thread.sleep(250);
        if(!Wmt.ready()) throw new IllegalStateException(Wmt.status);
        try {
            for(String text:new String[]{"Where is the village?","Где находится деревня?","Hello, how are you?",
                    "Я нашёл алмазы!","Can you help me build a house?","Давай встретимся у реки.",
                    "I need a pickaxe.","Как попасть на сервер?","bro drop me some dia pls","im low cover me"}) {
                long time=System.currentTimeMillis();
                String target=text.charAt(0)<128?"ru":"en";
                String result=Wmt.translate(text,target);
                System.out.println(text+" -> "+result+" "+(System.currentTimeMillis()-time)+"ms");
                assert result.matches(target.equals("ru")?".*[а-яА-Я].*":".*[A-Za-z].*");
                if(text.contains("pickaxe")) assert result.contains("кирк");
                if(text.contains("dia pls")) assert result.contains("алмаз");
                if(text.startsWith("Where")) assert result.contains("деревн");
                if(text.startsWith("Где")) assert result.contains("village");
            }
        } finally { Wmt.release(); }
    }
}
