package dev.chatranslate;

import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.GuiMessage;
import net.minecraft.network.chat.*;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.common.NeoForge;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Properties;
import java.util.concurrent.*;
import java.util.regex.Pattern;

import static net.minecraft.commands.Commands.*;

@Mod(value = "chatranslate", dist = Dist.CLIENT)
public final class ChatTranslate {
    private static final Pattern VANILLA = Pattern.compile("^(?:<([A-Za-z0-9_]{1,16})>|([A-Za-z0-9_]{1,16}):) (.+)$");
    private final Path config = FMLPaths.CONFIGDIR.get().resolve("chatranslate.properties");
    private final ThreadPoolExecutor worker = new ThreadPoolExecutor(1, 1, 30, TimeUnit.SECONDS,
            new ArrayBlockingQueue<>(20), Thread.ofPlatform().daemon().name("Chat Translate").factory());
    private final Translator translator = new Translator();
    private final net.minecraft.client.KeyMapping key = ClientKeys.settings();
    private final Translator sender = new Translator();
    private final ThreadPoolExecutor outgoingWorker = new ThreadPoolExecutor(1, 1, 30, TimeUnit.SECONDS,
            new ArrayBlockingQueue<>(5), Thread.ofPlatform().daemon().name("Chat Translate Send").factory());
    private final ChatContext history=new ChatContext();
    private ChatContext.Settings context=new ChatContext.Settings("","",5);
    private boolean openRequested;
    private boolean offline = true;
    private Engine engine = LlamaRuntime.DEFAULT;
    private void download() { engine.start(FMLPaths.GAMEDIR.get().resolve("chatranslate")); }
    private boolean enabled = true, server, outgoing, sending;
    private String outLang = "en", inApi = Translator.DEFAULT, outApi = Translator.DEFAULT;
    private String lang = "ru";
    private volatile int generation;
    private volatile long retryAt;
    private long lastWarning;

    public ChatTranslate(net.neoforged.fml.ModContainer container, net.neoforged.bus.api.IEventBus modBus) {
        modBus.addListener((RegisterKeyMappingsEvent event) -> event.register(key));
        container.registerExtensionPoint(net.neoforged.neoforge.client.gui.IConfigScreenFactory.class,
                (mod, parent) -> screen(parent));
        var settings = new Properties();
        if (Files.exists(config)) {
            try (var in = Files.newInputStream(config)) {
                settings.load(in);
                context=ChatContext.Settings.load(settings);
                String legacy=Boolean.parseBoolean(settings.getProperty("qwen","true")) ? "QWEN" : "OPUS";
                engine=Engine.valueOf(settings.getProperty("engine",legacy));
                offline = Boolean.parseBoolean(settings.getProperty("offline", "true"));
                enabled = Boolean.parseBoolean(settings.getProperty("enabled"));
                server = Boolean.parseBoolean(settings.getProperty("server"));
                outgoing = Boolean.parseBoolean(settings.getProperty("outgoing"));
                outLang = settings.getProperty("outLang", "en");
                if (!outLang.matches("[a-z]{2}")) outLang = "en";
                inApi = settings.getProperty("inApi", Translator.DEFAULT);
                outApi = settings.getProperty("outApi", Translator.DEFAULT);
                String saved = settings.getProperty("lang", "ru");
                if (saved.matches("[a-z]{2}")) lang = saved;
            } catch (IOException | IllegalArgumentException ignored) {
                enabled = false;
            }
        }
        if (offline) {
            if (!Languages.allowed(lang,true,engine)) { lang = "ru"; enabled = false; }
            if (!Languages.allowed(outLang,true,engine)) { outLang = "en"; outgoing = false; }
            download();
        }
        var bus = NeoForge.EVENT_BUS;
        bus.addListener(this::commands);
        bus.addListener(this::tick);
        bus.addListener(EventPriority.LOWEST, this::send);
        bus.addListener(EventPriority.LOWEST, this::receive);
        bus.addListener(this::logout);
        bus.addListener(this::login);
    }

    private void login(ClientPlayerNetworkEvent.LoggingIn event) {
        if (offline && !engine.ready()) say(engine.status());
        if (!enabled) {
            var button = Component.literal("[Настройки]").withStyle(s -> s.withColor(ChatFormatting.GREEN)
                    .withUnderlined(true).withClickEvent(ChatActions.settings()));
            show(Component.literal("Перевод чата · /ct ").append(button));
        }
    }

    private void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        reset();
    }

    private void reset() {
        history.clear();
        generation++;
        worker.getQueue().clear();
        outgoingWorker.getQueue().clear();
        retryAt = 0;
    }

    private void commands(RegisterClientCommandsEvent event) {
        for (String alias : new String[]{"chatranslate", "ct"}) {
            event.getDispatcher().register(literal(alias).executes(c -> open())
                    .then(literal("gui").executes(c -> open()))
                    .then(literal("help").executes(c -> help()))
                    .then(literal("retry").executes(c -> { download(); say(engine.status()); return 1; }))
                    .then(literal("clear").executes(c -> { history.clear(); say("История перевода очищена."); return 1; }))
                    .then(literal("test").executes(c -> demo()))
                    .then(literal("on").executes(c -> { enabled = true; return save(); }))
                    .then(literal("off").executes(c -> { enabled = false; outgoing = false; return save(); }))
                    .then(literal("out")
                            .then(literal("on").executes(c -> { outgoing = true; return save(); }))
                            .then(literal("off").executes(c -> { outgoing = false; return save(); })))
                    .then(literal("server")
                            .then(literal("on").executes(c -> { server = true; return save(); }))
                            .then(literal("off").executes(c -> { server = false; return save(); })))
                    .then(literal("lang").then(argument("code", StringArgumentType.word()).executes(c -> {
                        String code = StringArgumentType.getString(c, "code").toLowerCase(Locale.ROOT);
                        if (!java.util.Arrays.asList(Locale.getISOLanguages()).contains(code)) {
                            say("Укажите код языка, например ru, en, de или fr.");
                            return 0;
                        }
                        if (!Languages.allowed(code,offline,engine)) { say("Язык недоступен для этой модели. Откройте /ct."); return 0; }
                        lang = code;
                        return save();
                    }))));
        }
    }

    SettingsScreen screen(net.minecraft.client.gui.screens.Screen parent) {
        return new SettingsScreen(parent, enabled, server, lang, outgoing, outLang, inApi, outApi, offline, engine, context, s -> {
            context=s.context();
            if (engine==Engine.WMT19 && (!s.offline || s.engine!=engine)) Thread.startVirtualThread(Wmt::release);
            engine = s.engine;
            offline = s.offline;
            if (!offline || !engine.usesContext()) Qwen.stop();
            if (offline) download();
            enabled = s.enabled;
            server = s.server;
            lang = s.lang;
            outgoing = s.outgoing;
            outLang = s.outLang;
            inApi = s.inApi;
            outApi = s.outApi;
            return save() == 1;
        });
    }

    private void tick(ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance();
        if (openRequested) {
            openRequested=false;
            if (mc.player!=null) mc.setScreen(screen(null));
        }
        while (key.consumeClick()) {
            if (mc.player != null && mc.screen == null) mc.setScreen(screen(null));
        }
    }

    private boolean eligible(String text,String target) {
        // Other Cyrillic languages must also reach the multilingual translator.
        return Translator.eligible(text, offline && !engine.usesContext() ? target : "");
    }

    private void send(ClientChatEvent event) {
        var mc = Minecraft.getInstance();
        var connection = mc.getConnection();
        String text = event.getMessage().strip();
        if (!outgoing || sending || connection == null || text.isEmpty() || text.startsWith("/")
                || !text.codePoints().anyMatch(Character::isLetter)) return;
        if (Translator.containsLink(text)) return;
        event.setCanceled(true);
        if (text.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 500) {
            say("Сообщение не отправлено. Для перевода нужно до 500 байт.");
            return;
        }
        if (!eligible(text, outLang)) {
            event.setCanceled(false);
            return;
        }
        int id = generation;
        Engine selected = offline ? engine : null;
        var request=snapshot(true);
        String target = outLang, api = offline ? null : outApi;
        try {
            outgoingWorker.execute(() -> {
                if (id != generation) return;
                try {
                    String result = selected != null ? selected.translate(text,target,request) : sender.translate(text, target, api);
                    String message = result.isEmpty() ? text : result;
                    if (message.startsWith("/") || message.length() > 256)
                        throw new IOException("Invalid outgoing message");
                    mc.execute(() -> {
                        if (id != generation || mc.getConnection() != connection) return;
                        sending = true;
                        try {
                            connection.sendChat(message);
                        } finally {
                            sending = false;
                        }
                    });
                } catch (IOException | RuntimeException ex) {
                    mc.execute(() -> {
                        if (id == generation && api == null) say("Не отправлено. " + (!engine.ready() ? engine.status() : "Проверьте язык и длину сообщения."));
                        else if (id == generation) say("Не отправлено. Проверьте API и длину перевода. Стрелка вверх вернёт исходный текст.");
                    });
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                }
            });
        } catch (RejectedExecutionException ex) {
            say("Не отправлено. Очередь переводов заполнена.");
        }
    }
    private int open() {
        openRequested=true;
        return 1;
    }

    private int demo() {
        if (!enabled) {
            say("Сначала включите перевод в /ct.");
            return 0;
        }
        String text = lang.equals("en") ? "Где находится деревня?" : "Where is the village?";
        Component original = Component.literal("<AlexBot> " + text);
        show(original);
        submit(original, "AlexBot", text, lang, generation, snapshot(false));
        return 1;
    }

    private int help() {
        status();
        say("/ct — настройки · /ct test — тест перевода\n/ct on — входящие · /ct off — отключить всё\n/ct out on или off — перевод моих сообщений\n/ct lang ru — язык перевода\n/ct server on или off — включить строки сервера, включая личные сообщения.\n/ct retry — повторить загрузку моделей.\n/ct clear — очистить историю перевода.");
        return 1;
    }

    private void status() {
        say((offline ? engine.label+" · " : "API · ") + "Входящие · перевод " + (enabled ? "включён" : "выключен") + " · язык " + lang
                + " · исходящие " + (outgoing ? outLang : "выкл.") + " · строки сервера " + (server ? "вкл." : "выкл."));
    }

    private int save() {
        reset();
        if (Minecraft.getInstance().player != null) status();
        var settings = new Properties();
        context.save(settings);
        settings.setProperty("engine", engine.name());
        settings.setProperty("offline", Boolean.toString(offline));
        settings.setProperty("enabled", Boolean.toString(enabled));
        settings.setProperty("server", Boolean.toString(server));
        settings.setProperty("lang", lang);
        settings.setProperty("outgoing", Boolean.toString(outgoing));
        settings.setProperty("outLang", outLang);
        settings.setProperty("inApi", inApi);
        settings.setProperty("outApi", outApi);
        try (var out = Files.newOutputStream(config)) {
            settings.store(out, "Chat Translate");
        } catch (IOException ex) {
            if (Minecraft.getInstance().player != null) say("Не удалось сохранить настройки на диск.");
            return 0;
        }
        return 1;
    }

    private ChatContext.Request snapshot(boolean sending) {
        return offline && engine.usesContext() ? history.snapshot(context,sending) : ChatContext.Request.EMPTY;
    }

    private void receive(ClientChatReceivedEvent event) {
        var mc = Minecraft.getInstance();
        if (mc.player==null || (!enabled && !outgoing)) return;
        boolean self=mc.player.getUUID().equals(event.getSender());
        var request=snapshot(false);
        String name, text;
        var bound = event.getBoundChatType();
        if (event instanceof ClientChatReceivedEvent.Player player) {
            if (bound == null || !bound.chatType().is(ChatType.CHAT)
                    || !player.getPlayerChatMessage().filterMask().isEmpty()) return;
            name = bound.name().getString();
            text = player.getPlayerChatMessage().decoratedContent().getString();
            if (!event.getMessage().getString().contains(text)) return;
            if (offline && engine.usesContext()) history.remember(self ? "Me" : name,text,context.depth());
            if (!enabled || self) return;
        } else {
            if (!enabled || self || !server || (event instanceof ClientChatReceivedEvent.System system && system.isOverlay())) return;
            text = event.getMessage().getString();
            var match = VANILLA.matcher(text);
            if (match.matches()) {
                name = match.group(1) != null ? match.group(1) : match.group(2);
                if (name.equalsIgnoreCase(mc.player.getName().getString())) return;
                text = match.group(3);
            } else {
                name = "Сервер";
            }
        }
        if (eligible(text.strip(), lang)) {
            // Unique identity even when a server reuses the same component for repeated messages.
            Component original = event.getMessage().copy();
            event.setMessage(original);
            submit(original, name, text.strip(), lang, generation,request);
        }
    }

    private static void replace(Component original, String name, String result) {
        var chat = Minecraft.getInstance().gui.getChat();
        var messages = chat.allMessages.listIterator();
        while (messages.hasNext()) {
            GuiMessage line = messages.next();
            if (line.content() != original) continue;
            var translated = ChatLine.translated(original, name, result);
            messages.set(new GuiMessage(line.addedTime(), translated, line.signature(), line.tag()));
            int scroll = chat.chatScrollbarPos;
            chat.rescaleChat();
            if (scroll > 0) chat.scrollChat(scroll);
            return;
        }
    }

    private void submit(Component original, String name, String text, String target, int id,ChatContext.Request request) {
        var mc = Minecraft.getInstance();
        Engine selected = offline ? engine : null;
        String api = offline ? null : inApi;
        try {
            worker.execute(() -> {
                if (generation != id || System.currentTimeMillis() < retryAt) return;
                try {
                    String result = selected != null ? selected.translate(text,target,request) : translator.translate(text, target, api);
                    if (result.isBlank() || result.equalsIgnoreCase(text)) return;
                    mc.execute(() -> {
                        if (generation == id && mc.player != null) {
                            replace(original, name, result);
                        }
                    });
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                } catch (IOException | RuntimeException ex) {
                    if (id != generation) return;
                    if (api == null) {
                        mc.execute(() -> {
                            if (generation == id && System.currentTimeMillis()-lastWarning>15000) {
                                lastWarning = System.currentTimeMillis();
                                say(!engine.ready() ? engine.status() : "Не удалось перевести офлайн. Проверьте язык и длину сообщения.");
                            }
                        });
                        return;
                    }
                    retryAt = System.currentTimeMillis() + 30000;
                    mc.execute(() -> {
                        if (generation == id) say("API недоступен или исчерпан лимит. Пауза 30 секунд.");
                    });
                }
            });
        } catch (RejectedExecutionException ex) {
            if (System.currentTimeMillis() - lastWarning > 30000) {
                lastWarning = System.currentTimeMillis();
                say("Чат слишком быстрый. Часть переводов пропущена.");
            }
        }
    }

    private static void say(String text) {
        show(Component.literal(text));
    }

    private static void show(Component message) {
        Minecraft.getInstance().gui.getChat().addMessage(message);
    }
}
