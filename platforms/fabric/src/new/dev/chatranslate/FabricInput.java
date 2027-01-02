package dev.chatranslate;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.gui.screens.Screen;
final class FabricInput {
    static void key(ChatTranslate client) { KeyBindingHelper.registerKeyBinding(client.key); }
    static void listen(Screen screen,ChatTranslate client) {
        ScreenMouseEvents.allowMouseClick(screen).register((s,event)->!client.mouse(event.x(),event.y(),event.button()));
    }
}
