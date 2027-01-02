package dev.chatranslate;

import java.util.List;
import java.util.regex.Pattern;

// Include only terms present in the current line, never the entire glossary.
final class MinecraftTerms {
    private record Term(Pattern pattern,String translation) {
        Term(String expression,String translation) {
            this(Pattern.compile("(?iuU)\\b(?:"+expression+")\\b"),translation);
        }
    }

    private static final List<Term> EN=List.of(
            new Term("[её]бну их|их [её]бну","I'll fuck them up"),
            new Term("тп|тпш\\p{L}*","teleport"),
            new Term("эндер[ -]сундук\\p{L}*","Ender Chest"),
            new Term("редстоун\\p{L}*","redstone"),
            new Term("незерит\\p{L}*","netherite"),
            new Term("незер[аеу]?","the Nether"),
            new Term("стак[аиоу]?","stack"),
            new Term("воронк\\p{L}*","hopper"),
            new Term("булыг\\p{L}*","cobblestone"),
            new Term("гэпп?л\\p{L}*","golden apple"),
            new Term("ливни|ливай\\p{L}*","leave the game"),
            new Term("кд","cooldown"),
            new Term("ресну\\p{L}*|реснись","respawn"),
            new Term("деф|дефай(?:те)?|дефить|дефим","defend"),
            new Term("шмот\\p{L}*","gear"),
            new Term("байтит","is baiting"),
            new Term("починк\\p{L}*","Mending"),
            new Term("слили|слил","killed"),
            new Term("спавн\\p{L}*","spawn"));
    private static final List<Term> RU=List.of(
            new Term("tp","телепортироваться"),
            new Term("chunk","чанк"),
            new Term("nether","Незер"),
            new Term("elytra","элитры"),
            new Term("mine straight down","копать прямо под собой"),
            new Term("one tap","на один удар"),
            new Term("pops? (?:a|another) totem","активирует тотем"),
            new Term("shield","щит"),
            new Term("cooldown","перезарядка"),
            new Term("gaps|gapples?","золотые яблоки"),
            new Term("pearl out","сбежать с помощью эндер-жемчуга"),
            new Term("cover me","прикрой меня"),
            new Term("blaze rods?","стержни ифрита"),
            new Term("stacks?","стак"),
            new Term("logs","брёвна"),
            new Term("planks","доски"),
            new Term("spawn","спавн"),
            new Term("brb","скоро вернусь"));

    static String hints(String text,String target) {
        if (!Languages.PAIR.contains(target)) return "";
        StringBuilder hints=new StringBuilder();
        for (Term term:target.equals("en") ? EN : RU) {
            var match=term.pattern.matcher(text);
            if (match.find()) {
                if (hints.isEmpty()) hints.append("Reference the following translations:\n");
                hints.append(match.group()).append(" translates to ").append(term.translation).append("\n");
                if (hints.length()>350) break;
            }
        }
        return hints.toString();
    }
}
