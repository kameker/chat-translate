package dev.chatranslate;
// Minecraft Forge includes JNA 5.10, before Memory implemented Closeable.
final class OwnedMemory extends com.sun.jna.Memory implements AutoCloseable {
    OwnedMemory(long bytes) { super(bytes); }
    @Override public void close() { dispose(); }
}
