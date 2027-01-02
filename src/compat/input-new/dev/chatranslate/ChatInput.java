package dev.chatranslate;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.network.chat.Style;

final class ChatInput {
    static ChatScreen open() { return new ChatScreen("",false); }
    static Style styleAt(Minecraft mc,double x,double y) {
        var finder=new net.minecraft.client.gui.ActiveTextCollector.ClickableStyleFinder(mc.font,(int)x,(int)y);
        mc.gui.getChat().captureClickableText(finder,mc.getWindow().getGuiScaledHeight(),mc.gui.getGuiTicks(),true);
        return finder.result();
    }
}
