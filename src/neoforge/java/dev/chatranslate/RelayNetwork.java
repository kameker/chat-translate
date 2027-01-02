package dev.chatranslate;

import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;

@Mod("chatranslate")
public final class RelayNetwork {
    static boolean normal(ServerPlayer player,net.minecraft.network.chat.ChatType.Bound type) { return type.chatType().is(net.minecraft.network.chat.ChatType.CHAT); }
    static boolean available(ServerPlayer player) { return player.connection.hasChannel(Original.TYPE); }
    static void send(ServerPlayer player, Original data) { player.connection.send(data); }
    public RelayNetwork(IEventBus bus) {
        RelayHandlers.register(bus);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(
                (net.neoforged.neoforge.event.server.ServerStoppedEvent e)->OriginalRelay.stop());
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(
                (net.neoforged.neoforge.event.tick.ServerTickEvent.Post e)->{
                    if (e.getServer().getTickCount()%100==0) OriginalRelay.expire();
                });
    }
}
