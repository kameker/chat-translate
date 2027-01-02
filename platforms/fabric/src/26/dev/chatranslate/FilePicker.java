package dev.chatranslate;
final class FilePicker {
    static String open(String title) {
        if (java.awt.GraphicsEnvironment.isHeadless()) return null;
        var dialog=new java.awt.FileDialog((java.awt.Frame)null,title);
        try {
            dialog.setFile("*.gguf");
            dialog.setVisible(true);
            return dialog.getFile()==null?null:new java.io.File(dialog.getDirectory(),dialog.getFile()).getPath();
        } finally { dialog.dispose(); }
    }
}
