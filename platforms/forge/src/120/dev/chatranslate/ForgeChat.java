package dev.chatranslate;
import net.minecraft.client.Minecraft;
import net.minecraftforge.client.event.ClientChatReceivedEvent;
final class ForgeChat {
    static boolean available() {
        var c=Minecraft.getInstance().getConnection();
        return c!=null && RelayNetwork.CHANNEL.isRemotePresent(c.getConnection());
    }
    static void send(String message) { Minecraft.getInstance().getConnection().sendChat(message); }
    static void share(long salt,String translation,String original) {
        RelayNetwork.CHANNEL.sendToServer(new Original(new java.util.UUID(0,0),salt,0,translation,original));
    }
    static void clear() { OriginalRelay.clearClient(); }
    static ChatTranslate.Incoming wrap(ClientChatReceivedEvent e) {
            ChatTranslate.Incoming incoming;
            if (e instanceof ClientChatReceivedEvent.Player player) {
                var bound=e.getBoundChatType();
                var msg=player.getPlayerChatMessage();
                if (bound==null || !Original.normal(Minecraft.getInstance().getConnection().registryAccess(),bound) || !msg.filterMask().isEmpty()) return null;
                String text=msg.decoratedContent().getString();
                incoming=new ChatTranslate.Incoming(e.getMessage(),e.getSender(),bound.name().getString(),text,
                        text.equals(msg.signedContent())?OriginalRelay.take(msg):null);
            } else {
                if (e instanceof ClientChatReceivedEvent.System system && system.isOverlay()) return null;
                incoming=new ChatTranslate.Incoming(e.getMessage(),e.getSender(),null,null,null);
            }
        return incoming;
    }
}
