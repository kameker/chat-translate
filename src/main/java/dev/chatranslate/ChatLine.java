package dev.chatranslate;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;

final class ChatLine {
    static Component translated(Component original, String name, String result) {
        return format(name, result, Style.EMPTY.withHoverEvent(ChatActions.original(original)));
    }

    static Component format(String name, String result, Style style) {
        return Component.literal(name + " ").setStyle(style)
                .append(Component.literal("[T]").withStyle(ChatFormatting.AQUA))
                .append(": " + result);
    }
}
