package dev.chatranslate;

import java.util.ArrayDeque;
import java.util.concurrent.TimeUnit;

// Only the client thread accesses this queue. Identical translations consume originals in send order.
final class SentMessages {
    private static final class Entry {
        final String message,original;
        final long at;
        Entry(String message,String original,long at) { this.message=message; this.original=original; this.at=at; }
    }
    private final ArrayDeque<Entry> pending=new ArrayDeque<>();

    void remember(String message,String original,long now) {
        if (pending.size()>=64) pending.removeFirst();
        pending.addLast(new Entry(message,original,now));
    }

    String take(String message,long now) {
        while (!pending.isEmpty() && now-pending.getFirst().at>TimeUnit.SECONDS.toNanos(60))
            pending.removeFirst();
        java.util.Iterator<Entry> it=pending.iterator();
        while (it.hasNext()) {
            Entry entry=it.next();
            if (entry.message.equals(message)) {
                it.remove();
                return entry.original;
            }
        }
        return null;
    }

    void clear() { pending.clear(); }
}
