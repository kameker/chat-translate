package dev.chatranslate;
import java.nio.file.*;
public class QwenCheck {
    public static void main(String[] args) throws Exception {
        try {
            Engine model=args.length>0 ? Engine.HUIHUI : Engine.QWEN;
            Qwen.start(Path.of("run/chatranslate/qwen"),model);
            for(int i=0;!Qwen.ready() && !Qwen.failed && i<600;i++){
                if(i%5==0) System.out.println(Qwen.status);
                Thread.sleep(1000);
            }
            System.out.println(Qwen.status);
            for (String phrase:new String[]{"Where is the village?","Где находится деревня?","bro drop me some dia pls","Я нашёл алмазы!","im low cover me"}) {
                long time=System.nanoTime();
                String lang=phrase.charAt(0)<128?"ru":"en";
                String output=Qwen.translate(model,phrase,lang,ChatContext.Request.EMPTY);
                System.out.println(phrase+" -> "+output+" "+(System.nanoTime()-time)/1000000+"ms");
                assert output.matches(lang.equals("ru")?".*[а-яА-Я].*":".*[A-Za-z].*");
            }
        } finally { Qwen.stop(); }
    }
}
