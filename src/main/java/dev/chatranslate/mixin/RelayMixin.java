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
    private void chatranslate$bind(ServerboundChatPacket packet,LastSeenMessages seen,CallbackInfoReturnable<PlayerChatMessage> ci) {
        OriginalRelay.bind(((ServerGamePacketListenerImpl)(Object)this).player,packet.salt(),ci.getReturnValue());
    }

    @Inject(method="sendPlayerChatMessage",at=@At("HEAD"))
    private void chatranslate$deliver(PlayerChatMessage message,ChatType.Bound type,CallbackInfo ci) {
        OriginalRelay.deliver(((ServerGamePacketListenerImpl)(Object)this).player,message,type);
    }
}
