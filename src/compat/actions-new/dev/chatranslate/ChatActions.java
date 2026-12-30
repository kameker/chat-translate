package dev.chatranslate;
import net.minecraft.network.chat.*;

final class ChatActions {
    static ClickEvent settings() { return new ClickEvent.RunCommand("/chatranslate gui"); }
    static HoverEvent original(Component text) { return new HoverEvent.ShowText(text); }
}
