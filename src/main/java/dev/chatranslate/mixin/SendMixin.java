package dev.chatranslate.mixin;

import dev.chatranslate.ChatTranslate;
import net.minecraft.client.multiplayer.ClientCommonPacketListenerImpl;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ServerboundChatPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientCommonPacketListenerImpl.class)
abstract class SendMixin {
    @Inject(method="send(Lnet/minecraft/network/protocol/Packet;)V",at=@At("HEAD"))
    private void chatranslate$send(Packet<?> packet,CallbackInfo ci) {
        if (packet instanceof ServerboundChatPacket chat) ChatTranslate.attachOriginal(chat);
    }
}
