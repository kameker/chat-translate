package dev.chatranslate;

import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.network.*;
import net.minecraftforge.network.simple.SimpleChannel;

final class RelayNetwork {
    static final SimpleChannel CHANNEL=NetworkRegistry.ChannelBuilder.named(Original.ID)
            .networkProtocolVersion(()->"1").clientAcceptedVersions(NetworkRegistry.acceptMissingOr("1"))
            .serverAcceptedVersions(NetworkRegistry.acceptMissingOr("1")).simpleChannel();

    static void register() {
        CHANNEL.messageBuilder(Original.class,0).encoder(Original::write).decoder(Original::read)
                .consumerMainThread((p,ctx)->{
                    var sender=ctx.get().getSender();
                    if (sender!=null || ctx.get().getDirection()==NetworkDirection.PLAY_TO_CLIENT)
                        OriginalRelay.receive(p,sender);
                }).add();
        MinecraftForge.EVENT_BUS.addListener((ServerStoppedEvent e)->OriginalRelay.stop());
        MinecraftForge.EVENT_BUS.addListener((TickEvent.ServerTickEvent e)->{
            if (e.phase==TickEvent.Phase.END && e.getServer().getTickCount()%100==0) OriginalRelay.expire();
        });
    }
    static boolean normal(ServerPlayer player,net.minecraft.network.chat.ChatType.Bound type) { return Original.normal(player.level().registryAccess(),type); }
    static boolean available(ServerPlayer player) { return CHANNEL.isRemotePresent(player.connection.connection); }
    static void send(ServerPlayer player,Original data) { CHANNEL.send(PacketDistributor.PLAYER.with(()->player),data); }
}
