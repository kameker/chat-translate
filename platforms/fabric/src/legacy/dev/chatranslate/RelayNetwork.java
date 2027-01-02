package dev.chatranslate;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.*;
import net.fabricmc.fabric.api.networking.v1.*;
import net.minecraft.server.level.ServerPlayer;
public final class RelayNetwork implements ModInitializer {
    static boolean normal(ServerPlayer player,net.minecraft.network.chat.ChatType.Bound type) { return Original.normal(player.level().registryAccess(),type); }
    static boolean available(ServerPlayer player) { return ServerPlayNetworking.canSend(player,Original.ID); }
    static void send(ServerPlayer player,Original data) {
        var buf=PacketByteBufs.create();
        data.write(buf);
        ServerPlayNetworking.send(player,Original.ID,buf);
    }
    @Override public void onInitialize() {
        ServerPlayNetworking.registerGlobalReceiver(Original.ID,(server,player,handler,buf,reply)->{
            var data=Original.read(buf);
            server.execute(()->OriginalRelay.receive(data,player));
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server->OriginalRelay.stop());
        ServerTickEvents.END_SERVER_TICK.register(server->{ if (server.getTickCount()%100==0) OriginalRelay.expire(); });
    }
}
