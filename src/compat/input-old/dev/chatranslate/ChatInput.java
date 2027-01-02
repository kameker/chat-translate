package dev.chatranslate;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.network.chat.Style;

final class ChatInput {
    static ChatScreen open() { return new ChatScreen(""); }
    static Style styleAt(Minecraft mc,double x,double y) {
        return mc.gui.getChat().getClickedComponentStyleAt(x,y);
    }
}
