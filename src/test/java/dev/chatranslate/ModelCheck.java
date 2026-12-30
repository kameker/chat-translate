package dev.chatranslate;
public class ModelCheck {
 public static void main(String[] args) throws Exception {
    Models.install(java.nio.file.Path.of("run/chatranslate/models"));
    for (String phrase:new String[]{"Where is the village?","Где находится деревня?","Hello, how are you?","Я нашёл алмазы!","Can you help me build a house?"}) {
        String lang=phrase.charAt(0)<128?"ru":"en";
        String output=LocalTranslation.translate(phrase,lang);
        System.out.println(phrase+" -> "+output);
        assert output.matches(lang.equals("ru")?".*[а-яА-Я].*":".*[A-Za-z].*");
    }
 }
}
