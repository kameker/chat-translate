package dev.chatranslate;

import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

final class RelayId {
    static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> type() {
        return new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath("chatranslate","original"));
    }
}
