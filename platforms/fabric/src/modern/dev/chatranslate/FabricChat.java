package dev.chatranslate;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.network.chat.*;
final class FabricChat {
    static void register(ChatTranslate client) {
        FabricInput.key(client);
        ClientPlayNetworking.registerGlobalReceiver(Original.TYPE,(data,ctx)->OriginalRelay.receive(data,null));
    }
    static boolean normal(ChatType.Bound bound) { return bound.chatType().is(ChatType.CHAT); }
    static boolean available() { return ClientPlayNetworking.canSend(Original.TYPE); }
    static void share(long salt,String translation,String original) {
        ClientPlayNetworking.send(new Original(new java.util.UUID(0,0),salt,0,translation,original));
    }
    static String take(PlayerChatMessage msg) { return OriginalRelay.take(msg); }
    static void clear() { OriginalRelay.clearClient(); }
}
