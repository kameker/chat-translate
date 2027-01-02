package dev.chatranslate;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.ChatType;
import java.nio.file.Path;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.common.NeoForge;

@Mod(value="chatranslate",dist=Dist.CLIENT)
public final class ClientPlatform {
    static Path config() { return FMLPaths.CONFIGDIR.get(); }
    static Path game() { return FMLPaths.GAMEDIR.get(); }
    static boolean supportsRelay() {
        var c=Minecraft.getInstance().getConnection();
        return c!=null && c.hasChannel(Original.TYPE);
    }
    static void send(String message) { Minecraft.getInstance().getConnection().sendChat(message); }
    static void share(long salt,String translation,String original) {
        Minecraft.getInstance().getConnection().send(new Original(new java.util.UUID(0,0),salt,0,translation,original));
    }
    static void clearRelay() { OriginalRelay.clearClient(); }

    public ClientPlatform(net.neoforged.fml.ModContainer container,net.neoforged.bus.api.IEventBus modBus) {
        var client=new ChatTranslate();
        modBus.addListener((RegisterKeyMappingsEvent event)->event.register(client.key));
        container.registerExtensionPoint(net.neoforged.neoforge.client.gui.IConfigScreenFactory.class,
                (mod,parent)->client.screen(parent));
        var bus=NeoForge.EVENT_BUS;
        bus.addListener((ScreenEvent.MouseButtonPressed.Pre event)->{
            if (client.mouse(event.getMouseX(),event.getMouseY(),event.getButton())) event.setCanceled(true);
        });
        bus.addListener((ScreenEvent.Closing e)->client.closing(e.getScreen()));
        bus.addListener((RegisterClientCommandsEvent e)->client.commands(e.getDispatcher()));
        bus.addListener((ClientTickEvent.Post e)->client.tick());
        bus.addListener((ClientPlayerNetworkEvent.LoggingOut e)->client.logout());
        bus.addListener((ClientPlayerNetworkEvent.LoggingIn e)->client.login());
        bus.addListener(EventPriority.LOWEST,(ClientChatEvent e)->{
            if (client.intercept(e.getMessage())) e.setCanceled(true);
        });
        bus.addListener(EventPriority.LOWEST,(ClientChatReceivedEvent e)->{
            ChatTranslate.Incoming incoming;
            if (e instanceof ClientChatReceivedEvent.Player player) {
                var bound=e.getBoundChatType();
                var msg=player.getPlayerChatMessage();
                if (bound==null || !bound.chatType().is(ChatType.CHAT) || !msg.filterMask().isEmpty()) return;
                String text=msg.decoratedContent().getString();
                incoming=new ChatTranslate.Incoming(e.getMessage(),e.getSender(),bound.name().getString(),text,
                        text.equals(msg.signedContent())?OriginalRelay.take(msg):null);
            } else {
                if (e instanceof ClientChatReceivedEvent.System system && system.isOverlay()) return;
                incoming=new ChatTranslate.Incoming(e.getMessage(),e.getSender(),null,null,null);
            }
            client.receive(incoming);
            e.setMessage(incoming.message);
        });
    }
}
