package dev.chatranslate.mixin;
import net.minecraft.client.GuiMessage;
import net.minecraft.client.gui.components.ChatComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(ChatComponent.class)
public interface HistoryAccess {
    @Accessor("allMessages") java.util.List<GuiMessage> chatranslate$messages();
    @Accessor("chatScrollbarPos") int chatranslate$scroll();
}
