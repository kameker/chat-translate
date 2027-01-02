package dev.chatranslate;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.*;
final class FabricChat {
    static void register(ChatTranslate client) {
        FabricInput.key(client);
        ClientPlayNetworking.registerGlobalReceiver(Original.ID,(mc,handler,buf,reply)->{
            var data=Original.read(buf);
            mc.execute(()->{ if (mc.getConnection()==handler) OriginalRelay.receive(data,null); });
        });
    }
    static boolean normal(ChatType.Bound bound) { return Original.normal(Minecraft.getInstance().getConnection().registryAccess(),bound); }
    static boolean available() { return ClientPlayNetworking.canSend(Original.ID); }
    static void share(long salt,String translation,String original) {
        var buf=PacketByteBufs.create();
        new Original(new java.util.UUID(0,0),salt,0,translation,original).write(buf);
        ClientPlayNetworking.send(Original.ID,buf);
    }
    static String take(PlayerChatMessage msg) { return OriginalRelay.take(msg); }
    static void clear() { OriginalRelay.clearClient(); }
}
