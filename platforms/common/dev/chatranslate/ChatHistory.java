package dev.chatranslate;
import dev.chatranslate.mixin.HistoryAccess;
import net.minecraft.client.GuiMessage;
import net.minecraft.client.gui.components.ChatComponent;
final class ChatHistory {
    static java.util.List<GuiMessage> messages(ChatComponent chat) { return ((HistoryAccess)(Object)chat).chatranslate$messages(); }
    static int scroll(ChatComponent chat) { return ((HistoryAccess)(Object)chat).chatranslate$scroll(); }
}
