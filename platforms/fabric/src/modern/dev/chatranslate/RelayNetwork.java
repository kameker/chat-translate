package dev.chatranslate;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.*;
import net.fabricmc.fabric.api.networking.v1.*;
import net.minecraft.server.level.ServerPlayer;

public final class RelayNetwork implements ModInitializer {
    static boolean normal(ServerPlayer player,net.minecraft.network.chat.ChatType.Bound type) { return type.chatType().is(net.minecraft.network.chat.ChatType.CHAT); }
    static boolean available(ServerPlayer player) { return ServerPlayNetworking.canSend(player,Original.TYPE); }
    static void send(ServerPlayer player,Original data) { ServerPlayNetworking.send(player,data); }
    @Override public void onInitialize() {
        PayloadTypeRegistry.playC2S().register(Original.TYPE,Original.CODEC);
        PayloadTypeRegistry.playS2C().register(Original.TYPE,Original.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(Original.TYPE,(data,ctx)->OriginalRelay.receive(data,ctx.player()));
        ServerLifecycleEvents.SERVER_STOPPED.register(server->OriginalRelay.stop());
        ServerTickEvents.END_SERVER_TICK.register(server->{ if (server.getTickCount()%100==0) OriginalRelay.expire(); });
    }
}
