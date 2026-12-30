package dev.chatranslate;
import net.minecraft.client.KeyMapping;
import org.lwjgl.glfw.GLFW;

final class ClientKeys {
    static KeyMapping settings() {
        return new KeyMapping("key.chatranslate.settings", GLFW.GLFW_KEY_K, KeyMapping.Category.MISC);
    }
}
