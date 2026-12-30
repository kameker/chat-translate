package dev.chatranslate;
import net.minecraft.network.chat.*;

final class ChatActions {
    static ClickEvent settings() { return new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/chatranslate gui"); }
    static HoverEvent original(Component text) { return new HoverEvent(HoverEvent.Action.SHOW_TEXT, text); }
}
