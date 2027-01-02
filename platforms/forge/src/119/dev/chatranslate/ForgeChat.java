package dev.chatranslate;
import net.minecraft.client.Minecraft;
import net.minecraftforge.client.event.ClientChatReceivedEvent;
final class ForgeChat {
    static boolean available() {
        var c=Minecraft.getInstance().getConnection();
        return c!=null && RelayNetwork.CHANNEL.isRemotePresent(c.getConnection());
    }
    static void send(String message) { Minecraft.getInstance().player.chatSigned(message,null); }
    static void share(long salt,String translation,String original) {
        RelayNetwork.CHANNEL.sendToServer(new Original(new java.util.UUID(0,0),salt,0,translation,original));
    }
    static void clear() { OriginalRelay.clearClient(); }
    static ChatTranslate.Incoming wrap(ClientChatReceivedEvent e) {
            ChatTranslate.Incoming incoming;
            if (e.getPlayerChatMessage()!=null) {
                var bound=e.getBoundChatType();
                var msg=e.getPlayerChatMessage();
                if (bound==null || !Original.normal(Minecraft.getInstance().getConnection().registryAccess(),bound) || !msg.filterMask().isEmpty()) return null;
                String text=msg.serverContent().getString();
                incoming=new ChatTranslate.Incoming(e.getMessage(),msg.signer().profileId(),bound.name().getString(),text,
                        text.equals(msg.signedContent().plain())?OriginalRelay.take(msg):null);
            } else {
                if (e instanceof ClientChatReceivedEvent.System system && system.isOverlay()) return null;
                incoming=new ChatTranslate.Incoming(e.getMessage(),null,null,null,null);
            }
        return incoming;
    }
}
