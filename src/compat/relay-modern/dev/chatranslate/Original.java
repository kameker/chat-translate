package dev.chatranslate;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.*;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import java.util.*;

public record Original(UUID sender,long salt,long time,String translation,String original) implements CustomPacketPayload {
        static final Type<Original> TYPE=RelayId.type();
        static final StreamCodec<FriendlyByteBuf,Original> CODEC=StreamCodec.of((buf,p)->{
            buf.writeUUID(p.sender);
            buf.writeLong(p.salt);
            buf.writeLong(p.time);
            buf.writeUtf(p.translation,256);
            buf.writeUtf(p.original,256);
        },buf->new Original(buf.readUUID(),buf.readLong(),buf.readLong(),buf.readUtf(256),buf.readUtf(256)));
        @Override public Type<Original> type() { return TYPE; }
    }
