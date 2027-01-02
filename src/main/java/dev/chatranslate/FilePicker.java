package dev.chatranslate;

final class FilePicker {
    static String open(String title) {
        try (var stack=org.lwjgl.system.MemoryStack.stackPush()) {
            var filter=stack.pointers(stack.UTF8("*.gguf"));
            return org.lwjgl.util.tinyfd.TinyFileDialogs.tinyfd_openFileDialog(title,null,filter,"GGUF",false);
        }
    }
}
