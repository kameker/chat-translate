package dev.chatranslate;

import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.GuiMessage;
import net.minecraft.network.chat.*;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Properties;
import java.util.concurrent.*;
import java.util.regex.Pattern;


import static dev.chatranslate.Ui.tr;

public final class ChatTranslate {
    private static final Pattern VANILLA = Pattern.compile("^(?:<([A-Za-z0-9_]{1,16})>|([A-Za-z0-9_]{1,16}):) (.+)$");
    private final Path config = ClientPlatform.config().resolve("chatranslate.properties");
    private final ThreadPoolExecutor worker = new ThreadPoolExecutor(1, 1, 30, TimeUnit.SECONDS,
            new ArrayBlockingQueue<>(20), RuntimeSupport.threads("Chat Translate"));
    private final Translator translator = new Translator();
    final net.minecraft.client.KeyMapping key = ClientKeys.settings();
    private final Translator sender = new Translator();
    private final SentMessages sent=new SentMessages();
    private final ThreadPoolExecutor outgoingWorker = new ThreadPoolExecutor(1, 1, 30, TimeUnit.SECONDS,
            new ArrayBlockingQueue<>(5), RuntimeSupport.threads("Chat Translate Send"));
    private final ChatContext history=new ChatContext();
    private ChatContext.Settings context=new ChatContext.Settings("","",5);
    private boolean openRequested,share;
    private TranslationPreview suggestions;
    private int variants=3;
    private boolean offline = true;
    private ModelLibrary library=new ModelLibrary();
    private Engine engine = LlamaRuntime.DEFAULT;
    private void download() { engine.start(ClientPlatform.game().resolve("chatranslate"),library.selected); }
    private boolean enabled = true, server, outgoing, sending;
    private String outLang = "en", inApi = Translator.DEFAULT, outApi = Translator.DEFAULT;
    private String lang = "ru";
    private volatile int generation;
    private volatile long retryAt;
    private long lastWarning;

    ChatTranslate() {
        var settings = new Properties();
        if (Files.exists(config)) {
            try (var in = Files.newInputStream(config)) {
                settings.load(in);
                context=ChatContext.Settings.load(settings);
                variants=Alternatives.count(settings);
                share=Boolean.parseBoolean(settings.getProperty("shareOriginal","false"));
                library.load(settings);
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
    }

    boolean mouse(double x,double y,int button) {
        return suggestions!=null && suggestions.click(x,y,button);
    }
    void closing(net.minecraft.client.gui.screens.Screen screen) {
        if (suggestions!=null && suggestions.owns(screen)) clearSuggestions();
    }

    void login() {
        if (offline && !engine.ready()) say(Ui.status(engine));
        if (!enabled) {
            var button = Component.literal("["+tr("settings")+"]").withStyle(s -> s.withColor(ChatFormatting.GREEN)
                    .withUnderlined(true).withClickEvent(ChatActions.settings()));
            show(Component.literal(tr("title")+" · /ct ").append(button));
        }
    }

    void logout() {
        reset();
    }

    private void clearSuggestions() {
        if (suggestions!=null) suggestions.clear();
        suggestions=null;
    }

    private void reset() {
        clearSuggestions();
        history.clear();
        sent.clear();
        ClientPlatform.clearRelay();
        generation++;
        worker.getQueue().clear();
        outgoingWorker.getQueue().clear();
        retryAt = 0;
    }

    <S> void commands(com.mojang.brigadier.CommandDispatcher<S> dispatcher) {
        java.util.function.Function<String,com.mojang.brigadier.builder.LiteralArgumentBuilder<S>> cmd=
                com.mojang.brigadier.builder.LiteralArgumentBuilder::literal;
        for (String alias : new String[]{"chatranslate", "ct"}) {
            dispatcher.register(cmd.apply(alias).executes(c -> open())
                    .then(cmd.apply("gui").executes(c -> open()))
                    .then(cmd.apply("help").executes(c -> help()))
                    .then(cmd.apply("retry").executes(c -> { download(); say(Ui.status(engine)); return 1; }))
                    .then(cmd.apply("clear").executes(c -> { history.clear(); say(tr("cleared")); return 1; }))
                    .then(cmd.apply("test").executes(c -> demo()))
                    .then(cmd.apply("on").executes(c -> { enabled = true; return save(); }))
                    .then(cmd.apply("off").executes(c -> { enabled = false; outgoing = false; return save(); }))
                    .then(cmd.apply("out")
                            .then(cmd.apply("on").executes(c -> { outgoing = true; return save(); }))
                            .then(cmd.apply("off").executes(c -> { outgoing = false; return save(); })))
                    .then(cmd.apply("server")
                            .then(cmd.apply("on").executes(c -> { server = true; return save(); }))
                            .then(cmd.apply("off").executes(c -> { server = false; return save(); })))
                    .then(cmd.apply("lang").then(com.mojang.brigadier.builder.RequiredArgumentBuilder.<S,String>argument("code", StringArgumentType.word()).executes(c -> {
                        String code = StringArgumentType.getString(c, "code").toLowerCase(Locale.ROOT);
                        if (!java.util.Arrays.asList(Locale.getISOLanguages()).contains(code)) {
                            say(tr("invalid_lang"));
                            return 0;
                        }
                        if (!Languages.allowed(code,offline,engine)) { say(tr("unsupported")); return 0; }
                        lang = code;
                        return save();
                    }))));
        }
    }

    SettingsScreen screen(net.minecraft.client.gui.screens.Screen parent) {
        return new SettingsScreen(parent, enabled, server, lang, outgoing, outLang, inApi, outApi, offline, engine, library, context, variants, share, s -> {
            variants=s.variants;
            share=s.share;
            library=new ModelLibrary(s.library);
            context=s.context();
            if (engine==Engine.WMT19 && (!s.offline || s.engine!=engine)) RuntimeSupport.start("WMT release",Wmt::release);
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

    void tick() {
        if (suggestions!=null) suggestions.openIfScheduled();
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

    boolean intercept(String raw) {
        var mc = Minecraft.getInstance();
        var connection = mc.getConnection();
        String text = raw.strip();
        if (!outgoing || sending || connection == null || text.isEmpty() || text.startsWith("/")
                || !text.codePoints().anyMatch(Character::isLetter)) return false;
        if (Translator.containsLink(text)) return false;
        if (text.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 500) {
            say(tr("too_long"));
            return true;
        }
        if (!eligible(text, outLang)) {
            return false;
        }
        int id=generation;
        Engine selected=offline?engine:null;
        var request=snapshot(true);
        String target=outLang,api=offline?null:outApi;
        int k=variants;
        java.util.function.Consumer<String> deliver=message->{
            if (id!=generation || mc.getConnection()!=connection || !Alternatives.safe(message)) return;
            sending=true;
            try {
                if (share && !message.equals(text)) pending=new Outbound(message,text);
                ClientPlatform.send(message);
                if (!message.equals(text)) sent.remember(message,text,System.nanoTime());
            } finally { pending=null; sending=false; }
        };
        var preview=k==0?null:new TranslationPreview(text,k,deliver);
        if (preview!=null) {
            clearSuggestions();
            suggestions=preview;
            preview.schedule();
        }
        try {
            outgoingWorker.execute(()->{
                try {
                    if (id!=generation || preview!=null && preview.closed()) return;
                    long deadline=System.nanoTime()+30_000_000_000L;
                    var choices=k>1?new Alternatives():null;
                    var seen=new java.util.HashSet<String>();
                    java.util.List<String> results=api==null?null:sender.options(text,target,api,k);
                    for (int attempt=0;attempt<Math.max(1,k*3);attempt++) {
                        if (id!=generation || preview!=null && preview.closed()) break;
                        if (attempt>0 && System.nanoTime()-deadline>=0) break;
                        String result;
                        if (results!=null) {
                            if (attempt>=results.size()) break;
                            result=results.get(attempt);
                        } else {
                            if (attempt>0 && (choices==null || !choices.advance())) break;
                            try { result=selected.translate(text,target,request,choices); }
                            catch (IOException ex) { if (attempt==0) throw ex; else continue; }
                        }
                        String message=result.isEmpty()?text:result.strip();
                        if (!Alternatives.safe(message)) {
                            if (preview==null) throw new IOException("Invalid outgoing message");
                            continue;
                        }
                        if (!seen.add(Alternatives.key(message))) continue;
                        if (preview==null) { mc.execute(()->deliver.accept(message)); break; }
                        mc.execute(()->{ if (generation==id && suggestions==preview) preview.add(message); });
                        if (seen.size()>=k || result.isEmpty()) break;
                    }
                } catch (IOException | RuntimeException ex) {
                    mc.execute(()->{
                        if (id==generation && preview==null)
                            say(selected!=null && !selected.ready()?Ui.status(selected):Ui.tr("send_failed"));
                    });
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                } finally {
                    if (preview!=null) mc.execute(preview::finish);
                }
            });
        } catch (RejectedExecutionException ex) {
            if (preview!=null) preview.finish();
            say(Ui.tr("queue"));
        }
        return true;
    }

    private record Outbound(String translation,String source) {}
    private static Outbound pending;
    public static void attachOriginal(net.minecraft.network.protocol.game.ServerboundChatPacket packet) {
        var current=pending;
        if (current==null || !current.translation.equals(packet.message())) return;
        pending=null;
        var connection=Minecraft.getInstance().getConnection();
        if (connection!=null && ClientPlatform.supportsRelay()) ClientPlatform.share(packet.salt(),current.translation,current.source);
    }
    private int open() {
        openRequested=true;
        return 1;
    }

    private int demo() {
        if (!enabled) {
            say(tr("first_enable"));
            return 0;
        }
        String text = lang.equals("en") ? "Где находится деревня?" : "Where is the village?";
        Component original = Component.literal("<AlexBot> " + text);
        show(original);
        submit(original, "AlexBot", text, lang, generation, snapshot(false),original);
        return 1;
    }

    private int help() {
        status();
        say("/ct — "+tr("settings")+" · /ct test — "+tr("translator")+"\n/ct on / off — "+tr("incoming")
                +"\n/ct out on / off — "+tr("outgoing")+"\n/ct lang ru — "+tr("in_lang")
                +"\n/ct server on / off — "+tr("server")+" · "+tr("private")
                +"\n/ct retry — "+tr("retry")+"\n/ct clear — "+tr("history"));
        return 1;
    }

    private void status() {
        say((offline ? new ModelLibrary.Entry(engine,library.selected).name() : "API")
                +" · "+tr("incoming")+" "+(enabled?lang:tr("off"))
                +" · "+tr("outgoing")+" "+(outgoing?outLang:tr("off"))
                +" · "+tr("server")+" "+tr(server?"on":"off"));
    }

    private int save() {
        reset();
        if (Minecraft.getInstance().player != null) status();
        var settings = new Properties();
        context.save(settings);
        settings.setProperty("variants",Integer.toString(variants));
        settings.setProperty("shareOriginal",Boolean.toString(share));
        library.save(settings);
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
            if (Minecraft.getInstance().player != null) say(tr("save_error"));
            return 0;
        }
        return 1;
    }

    private ChatContext.Request snapshot(boolean sending) {
        return offline && engine.usesContext() ? history.snapshot(context,sending) : ChatContext.Request.EMPTY;
    }

    static final class Incoming {
        Component message;
        final java.util.UUID sender;
        final String playerName,text,source;
        Incoming(Component message,java.util.UUID sender,String playerName,String text,String source) {
            this.message=message;
            this.sender=sender;
            this.playerName=playerName;
            this.text=text;
            this.source=source;
        }
    }

    void receive(Incoming event) {
        var mc = Minecraft.getInstance();
        if (mc.player==null) return;
        Component shared=null;
        boolean self=mc.player.getUUID().equals(event.sender);
        var request=snapshot(false);
        String name, text;
        if (event.playerName!=null) {
            name=event.playerName;
            text=event.text;
            if (!event.message.getString().contains(text)) return;
            if (self) {
                showSent(event,name,text);
                return;
            }
            String source=event.source;
            if (source!=null) {
                shared=Component.literal(source);
                event.message=ChatLine.translated(shared,name,text);
            }
            if (offline && engine.usesContext() && (enabled || outgoing)) history.remember(name,text,context.depth());
            if (!enabled) return;
        } else {
            text = event.message.getString();
            var match = VANILLA.matcher(text);
            if (match.matches()) {
                name = match.group(1) != null ? match.group(1) : match.group(2);
                text = match.group(3);
                if (name.equalsIgnoreCase(mc.player.getName().getString())) {
                    if (self || event.sender==null || event.sender.equals(new java.util.UUID(0,0)))
                        showSent(event,name,text);
                    return;
                }
            } else {
                name = tr("server");
            }
            if (!enabled || self || !server) return;
        }
        if (eligible(text.strip(), lang)) {
            // Unique identity even when a server reuses the same component for repeated messages.
            Component original = event.message.copy();
            event.message=original;
            submit(original, name, text.strip(), lang, generation,request,shared==null?original:shared);
        }
    }

    private void showSent(Incoming event,String name,String text) {
        String original=sent.take(text,System.nanoTime());
        if (offline && engine.usesContext())
            history.remember("Me",original==null?text:original,context.depth(),true);
        if (original!=null) event.message=ChatLine.translated(Component.literal(original),name,text);
    }

    private static void replace(Component original, String name, String result,Component hover) {
        replaceLine(original,ChatLine.translated(hover,name,result));
    }

    static void replaceLine(Component original,Component translated) {
        var chat = Minecraft.getInstance().gui.getChat();
        var messages = ChatHistory.messages(chat).listIterator();
        while (messages.hasNext()) {
            GuiMessage line = messages.next();
            if (line.content() != original) continue;
            messages.set(new GuiMessage(line.addedTime(), translated, line.signature(), line.tag()));
            int scroll = ChatHistory.scroll(chat);
            chat.rescaleChat();
            if (scroll > 0) chat.scrollChat(scroll);
            return;
        }
    }

    private void submit(Component original, String name, String text, String target, int id,ChatContext.Request request,Component hover) {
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
                            replace(original, name, result,hover);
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
                                say(!engine.ready() ? Ui.status(engine) : tr("failed"));
                            }
                        });
                        return;
                    }
                    retryAt = System.currentTimeMillis() + 30000;
                    mc.execute(() -> {
                        if (generation == id) say(tr("api_fail"));
                    });
                }
            });
        } catch (RejectedExecutionException ex) {
            if (System.currentTimeMillis() - lastWarning > 30000) {
                lastWarning = System.currentTimeMillis();
                say(tr("fast"));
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
