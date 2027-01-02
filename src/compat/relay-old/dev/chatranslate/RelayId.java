package dev.chatranslate;

import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

final class RelayId {
    static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> type() {
        return new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath("chatranslate","original"));
    }
}
