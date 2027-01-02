package dev.chatranslate;

import java.nio.FloatBuffer;
import java.util.*;

// Record likely branching points on the greedy pass. Each retry changes one token
// at a known prefix, then decodes normally. One instance per outgoing message.
final class Alternatives {
    static final int MAX=5;
    private static final class Branch {
        final int position,token;
        final float cost;
        Branch(int position,int token,float cost) { this.position=position; this.token=token; this.cost=cost; }
    }
    private final PriorityQueue<Branch> choices=new PriorityQueue<>(Comparator.comparingDouble(b->b.cost));
    private Branch forced;

    int pick(int position,int best,FloatBuffer scores,int start,int end) {
        if (forced!=null) return forced.position==position ? forced.token : best;
        float top=scores.get(best);
        int second=-1,third=-1;
        for (int j=start;j<end;j++) {
            if (j==best || !Float.isFinite(scores.get(j))) continue;
            if (second<0 || scores.get(j)>scores.get(second)) { third=second; second=j; }
            else if (third<0 || scores.get(j)>scores.get(third)) third=j;
        }
        for (int id:new int[]{second,third}) {
            if (id>=0 && top-scores.get(id)<=6) choices.add(new Branch(position,id,top-scores.get(id)));
        }
        return best;
    }

    boolean advance() { forced=choices.poll(); return forced!=null; }
    boolean first() { return forced==null; }
    int forcedToken(int position,int best) { return forced.position==position?forced.token:best; }

    static boolean safe(String line) {
        return !line.isBlank() && line.length()<=256 && !line.stripLeading().startsWith("/")
                && !line.matches("(?s).*[\\p{Cntrl}§\uFFFD].*");
    }
    static String key(String text) {
        return text.strip().replace("’","'").toLowerCase(Locale.ROOT).replaceAll("\\s+"," ").replaceAll("[.!。！]+$","");
    }
    static int count(Properties props) {
        try { return RuntimeSupport.clamp(Integer.parseInt(props.getProperty("variants","3")),0,MAX); }
        catch (NumberFormatException ignored) { return 3; }
    }
}
