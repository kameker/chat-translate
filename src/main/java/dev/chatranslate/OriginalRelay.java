package dev.chatranslate;

import net.minecraft.network.chat.*;
import net.minecraft.server.level.ServerPlayer;
import java.util.*;

public final class OriginalRelay {
    private record Pending(Original data,long at) {}
    private record Key(UUID sender,long salt,long time,String text) {}
    private static final Map<ServerPlayer,Pending> waiting=new WeakHashMap<>();
    private static final Map<SignedMessageBody,Pending> verified=new IdentityHashMap<>();
    private static final Map<Key,Pending> received=new LinkedHashMap<>();
    private static final long TTL=30_000_000_000L;

    static void receive(Original p,ServerPlayer player) {
        if (!Alternatives.safe(p.original()) || !Alternatives.safe(p.translation())
                || p.original().equals(p.translation()) || Translator.containsLink(p.original())) return;
        if (player!=null) {
            if (!player.isTextFilteringEnabled()) waiting.put(player,new Pending(p,System.nanoTime()));
        } else {
            if (received.size()>=256) received.remove(received.keySet().iterator().next());
            received.put(new Key(p.sender(),p.salt(),p.time(),p.translation()),new Pending(p,System.nanoTime()));
        }
    }
    static void stop() { waiting.clear(); verified.clear(); }
    static void expire() {
        waiting.values().removeIf(OriginalRelay::expired);
        verified.values().removeIf(OriginalRelay::expired);
    }

    private static boolean expired(Pending p) { return p==null || System.nanoTime()-p.at>TTL; }

    // Bind to the actual decoded message, even when offline-mode strips the client's salt.
    public static void bind(ServerPlayer player,long packetSalt,PlayerChatMessage msg) {
        Pending p=waiting.remove(player);
        if (expired(p) || p.data.salt()!=packetSalt || !p.data.translation().equals(msg.signedContent())
                || !player.getUUID().equals(msg.sender()) || verified.size()>=2048) return;
        verified.put(msg.signedBody(),p);
    }

    // Called only on the real delivery path, after recipient selection and chat filtering.
    public static void deliver(ServerPlayer recipient,PlayerChatMessage msg,ChatType.Bound type) {
        Pending p=verified.get(msg.signedBody());
        if (expired(p) || !RelayNetwork.normal(recipient,type) || !msg.filterMask().isEmpty()
                || recipient.isTextFilteringEnabled() || recipient.getUUID().equals(msg.sender())
                || !RelayNetwork.available(recipient)
                || !msg.decoratedContent().getString().equals(p.data.translation())) return;
        RelayNetwork.send(recipient,new Original(msg.sender(),msg.salt(),msg.timeStamp().toEpochMilli(),
                msg.signedContent(),p.data.original()));
    }

    static String take(PlayerChatMessage msg) {
        var p=received.remove(new Key(msg.sender(),msg.salt(),msg.timeStamp().toEpochMilli(),msg.signedContent()));
        return expired(p)?null:p.data.original();
    }
    static void clearClient() { received.clear(); }
}
