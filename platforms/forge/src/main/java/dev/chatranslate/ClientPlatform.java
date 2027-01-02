package dev.chatranslate;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.ChatType;
import java.nio.file.Path;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.client.event.*;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;

final class ClientPlatform {
    static Path config() { return FMLPaths.CONFIGDIR.get(); }
    static Path game() { return FMLPaths.GAMEDIR.get(); }
    static boolean supportsRelay() { return ForgeChat.available(); }
    static void send(String message) { ForgeChat.send(message); }
    static void share(long salt,String translation,String original) { ForgeChat.share(salt,translation,original); }
    static void clearRelay() { ForgeChat.clear(); }

    static void register(net.minecraftforge.eventbus.api.IEventBus modBus) {
        var client=new ChatTranslate();
        modBus.addListener((RegisterKeyMappingsEvent event)->event.register(client.key));
        var bus=MinecraftForge.EVENT_BUS;
        bus.addListener((ScreenEvent.MouseButtonPressed.Pre event)->{
            if (client.mouse(event.getMouseX(),event.getMouseY(),event.getButton())) event.setCanceled(true);
        });
        bus.addListener((ScreenEvent.Closing e)->client.closing(e.getScreen()));
        bus.addListener((RegisterClientCommandsEvent e)->client.commands(e.getDispatcher()));
        bus.addListener((TickEvent.ClientTickEvent e)->{ if (e.phase==TickEvent.Phase.END) client.tick(); });
        bus.addListener((ClientPlayerNetworkEvent.LoggingOut e)->client.logout());
        bus.addListener((ClientPlayerNetworkEvent.LoggingIn e)->client.login());
        bus.addListener(EventPriority.LOWEST,(ClientChatEvent e)->{
            if (client.intercept(e.getMessage())) e.setCanceled(true);
        });
        bus.addListener(EventPriority.LOWEST,(ClientChatReceivedEvent e)->{
            var incoming=ForgeChat.wrap(e);
            if (incoming==null) return;
            client.receive(incoming);
            e.setMessage(incoming.message);
        });
    }
}
