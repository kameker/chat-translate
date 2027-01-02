package dev.chatranslate;

import java.io.IOException;
import java.nio.file.*;
import java.util.*;

final class ModelLibrary {
    record Entry(Engine engine,Path file) {
        String name() { return file==null ? engine.label : file.getFileName().toString(); }
        boolean installed(Path root) {
            return switch (engine) {
                case CUSTOM -> file!=null && Files.isRegularFile(file);
                case OPUS -> Models.installed(root.resolve("models"));
                case WMT19 -> root.resolve("wmt19/en-ru.bin").toFile().length()==301053536L
                        && root.resolve("wmt19/ru-en.bin").toFile().length()==301053536L;
                default -> QwenFiles.installed(root.resolve("qwen"),engine);
            };
        }
        boolean active() {
            return engine.usesContext() ? Qwen.selected==engine && Objects.equals(file,Qwen.customFile)
                    : engine.ready() || engine.failed() || engine.download!=null ||
                    (engine==Engine.OPUS ? Models.running : Wmt.loading()) || engine.status().equals("Загрузка отменена");
        }
    }

    final List<Path> files=new ArrayList<>();
    Path selected;

    ModelLibrary() {}
    ModelLibrary(ModelLibrary source) {
        files.addAll(source.files);
        selected=source.selected;
    }

    List<Entry> entries() {
        var list=new ArrayList<Entry>();
        for (Engine e:Engine.values()) if (e!=Engine.CUSTOM) list.add(new Entry(e,null));
        for (Path file:files) list.add(new Entry(Engine.CUSTOM,file));
        return list;
    }

    static boolean valid(Path path) {
        if (path==null || !path.toString().toLowerCase(Locale.ROOT).endsWith(".gguf")) return false;
        try {
            if (!Files.isRegularFile(path) || Files.size(path)<24) return false;
            try (var in=Files.newInputStream(path)) {
                return Arrays.equals(in.readNBytes(4),new byte[]{'G','G','U','F'});
            }
        } catch (IOException | SecurityException ex) { return false; }
    }

    void add(Path file) {
        selected=file.toAbsolutePath().normalize();
        if (!files.contains(selected)) files.add(selected);
    }

    void load(Properties settings) {
        for (int i=0;settings.containsKey("gguf."+i);i++) {
            try {
                Path file=Path.of(settings.getProperty("gguf."+i));
                if (file.isAbsolute() && file.getFileName()!=null && !files.contains(file)) files.add(file);
                if (Integer.toString(i).equals(settings.getProperty("gguf.selected")) && files.contains(file)) selected=file;
            } catch (InvalidPathException ignored) {}
        }
    }

    void save(Properties settings) {
        for (int i=0;i<files.size();i++) settings.setProperty("gguf."+i,files.get(i).toString());
        if (selected!=null) settings.setProperty("gguf.selected",Integer.toString(files.indexOf(selected)));
    }
}
