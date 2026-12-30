package dev.chatranslate;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.MultiLineEditBox;
import net.minecraft.network.chat.Component;

final class ChatEditor {
    static MultiLineEditBox create(Font font,int x,int y,int width,int height,Component hint,Component label) {
        return MultiLineEditBox.builder().setX(x).setY(y).setPlaceholder(hint).build(font,width,height,label);
    }
}
