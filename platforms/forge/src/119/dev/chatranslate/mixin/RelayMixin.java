package dev.chatranslate.mixin;

import dev.chatranslate.OriginalRelay;
import net.minecraft.network.chat.*;
import net.minecraft.network.protocol.game.ServerboundChatPacket;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(ServerGamePacketListenerImpl.class)
abstract class RelayMixin {
    @Inject(method="getSignedMessage",at=@At("RETURN"))
    private void chatranslate$bind(ServerboundChatPacket packet,CallbackInfoReturnable<PlayerChatMessage> ci) {
        OriginalRelay.bind(((ServerGamePacketListenerImpl)(Object)this).player,packet.salt(),ci.getReturnValue());
    }

    @Inject(method="send(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketSendListener;)V",at=@At("HEAD"))
    private void chatranslate$deliver(net.minecraft.network.protocol.Packet<?> packet,
            net.minecraft.network.PacketSendListener listener,CallbackInfo ci) {
        if (packet instanceof net.minecraft.network.protocol.game.ClientboundPlayerChatPacket chat) {
            var player=((ServerGamePacketListenerImpl)(Object)this).player;
            var type=chat.resolveChatType(player.level.registryAccess()).orElse(null);
            if (type!=null) OriginalRelay.deliver(player,chat.message(),type);
        }
    }
}
