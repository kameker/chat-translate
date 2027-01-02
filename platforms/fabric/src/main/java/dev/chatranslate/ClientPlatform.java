package dev.chatranslate;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.*;
import net.fabricmc.fabric.api.client.networking.v1.*;
import net.fabricmc.fabric.api.client.screen.v1.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.network.chat.*;
import java.nio.file.Path;

public final class ClientPlatform implements ClientModInitializer {
    static Path config() { return FabricLoader.getInstance().getConfigDir(); }
    static Path game() { return FabricLoader.getInstance().getGameDir(); }
    static boolean supportsRelay() { return Minecraft.getInstance().getConnection()!=null && FabricChat.available(); }
    static void send(String message) { Minecraft.getInstance().getConnection().sendChat(message); }
    static void share(long salt,String translation,String original) { FabricChat.share(salt,translation,original); }
    static void clearRelay() { FabricChat.clear(); }
    @Override public void onInitializeClient() {
        var client=new ChatTranslate();
        FabricChat.register(client);
        ClientCommandRegistrationCallback.EVENT.register((dispatcher,registry)->client.commands(dispatcher));
        // Fabric fires CHAT before vanilla inserts the signed line into history.
        // Defer both submission and replacement to preserve the signature and tag.
        var pending=new java.util.ArrayDeque<ChatTranslate.Incoming>();
        ClientTickEvents.END_CLIENT_TICK.register(mc->{
            while (!pending.isEmpty()) {
                var incoming=pending.removeFirst();
                var line=incoming.message;
                client.receive(incoming);
                if (line!=incoming.message) ChatTranslate.replaceLine(line,incoming.message);
            }
            client.tick();
        });
        ClientPlayConnectionEvents.JOIN.register((handler,sender,mc)->client.login());
        ClientPlayConnectionEvents.DISCONNECT.register((handler,mc)->{ pending.clear(); client.logout(); });
        ScreenEvents.AFTER_INIT.register((mc,screen,w,h)->{
            if (screen instanceof ChatScreen) {
                FabricInput.listen(screen,client);
                ScreenEvents.remove(screen).register(client::closing);
            }
        });
        ClientSendMessageEvents.ALLOW_CHAT.register(text->!client.intercept(text));
        ClientReceiveMessageEvents.MODIFY_GAME.register((message,overlay)->{
            if (overlay) return message;
            var incoming=new ChatTranslate.Incoming(message,null,null,null,null);
            client.receive(incoming);
            return incoming.message;
        });
        ClientReceiveMessageEvents.CHAT.register((message,msg,sender,bound,time)->{
            if (msg==null || !msg.filterMask().isEmpty() || !FabricChat.normal(bound)) return;
            String text=msg.decoratedContent().getString();
            var incoming=new ChatTranslate.Incoming(message,msg.sender(),bound.name().getString(),text,
                    text.equals(msg.signedContent())?FabricChat.take(msg):null);
            if (pending.size()<100) pending.addLast(incoming);
        });
    }
}
