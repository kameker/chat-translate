package dev.chatranslate;
import net.minecraft.client.GuiMessage;
import net.minecraft.client.gui.components.ChatComponent;
final class ChatHistory {
    static java.util.List<GuiMessage> messages(ChatComponent chat) { return chat.allMessages; }
    static int scroll(ChatComponent chat) { return chat.chatScrollbarPos; }
}
