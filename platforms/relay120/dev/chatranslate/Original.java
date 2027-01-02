package dev.chatranslate;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.ChatType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import java.util.UUID;

record Original(UUID sender,long salt,long time,String translation,String original) {
    static final ResourceLocation ID=new ResourceLocation("chatranslate","original");
    static boolean normal(RegistryAccess access,ChatType.Bound bound) {
        return access.registryOrThrow(Registries.CHAT_TYPE).get(ChatType.CHAT)==bound.chatType();
    }
    void write(FriendlyByteBuf buf) {
        buf.writeUUID(sender);
        buf.writeLong(salt);
        buf.writeLong(time);
        buf.writeUtf(translation,256);
        buf.writeUtf(original,256);
    }
    static Original read(FriendlyByteBuf buf) {
        return new Original(buf.readUUID(),buf.readLong(),buf.readLong(),buf.readUtf(256),buf.readUtf(256));
    }
}
