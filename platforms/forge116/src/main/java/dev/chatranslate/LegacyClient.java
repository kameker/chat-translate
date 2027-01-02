package dev.chatranslate;

import com.mojang.blaze3d.matrix.MatrixStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ChatLine;
import net.minecraft.client.gui.NewChatGui;
import net.minecraft.client.gui.screen.*;
import net.minecraft.client.gui.widget.button.Button;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.util.text.*;
import net.minecraft.util.text.event.*;
import net.minecraftforge.client.event.*;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.common.ObfuscationReflectionHelper;
import net.minecraftforge.fml.loading.FMLPaths;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.regex.*;

final class LegacyClient {
    private static final Pattern CHAT=Pattern.compile("^<([A-Za-z0-9_]{1,16})> (.+)$");
    private final Minecraft mc=Minecraft.getInstance();
    private final KeyBinding key=new KeyBinding("key.chatranslate.settings",75,"key.categories.misc");
    private final Path config=FMLPaths.CONFIGDIR.get().resolve("chatranslate-116.properties");
    private final ThreadPoolExecutor jobs=new ThreadPoolExecutor(1,1,1,TimeUnit.MINUTES,
            new ArrayBlockingQueue<Runnable>(20),task->{
                Thread t=new Thread(task,"Chat Translate");
                t.setDaemon(true);
                return t;
            });
    private final SentMessages sent=new SentMessages();
    private boolean incoming,outgoing,sending,settings;
    private int variants;
    private volatile int generation;
    private Preview preview;

    LegacyClient() {
        Properties p=new Properties();
        if (Files.exists(config)) try (InputStream in=Files.newInputStream(config)) { p.load(in); }
        catch (IOException ignored) {}
        incoming=Boolean.parseBoolean(p.getProperty("enabled","true"));
        outgoing=Boolean.parseBoolean(p.getProperty("outgoing","false"));
        variants=Alternatives.count(p);
        ClientRegistry.registerKeyBinding(key);
        MinecraftForge.EVENT_BUS.addListener(this::tick);
        MinecraftForge.EVENT_BUS.addListener(this::receive);
        MinecraftForge.EVENT_BUS.addListener(this::submit);
        MinecraftForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggedOutEvent e)->reset());
        Models.start();
    }

    private void reset() {
        generation++;
        jobs.getQueue().clear();
        sent.clear();
        settings=false;
        if (preview!=null) preview.clear();
    }
    private static IFormattableTextComponent tr(String name) { return new TranslationTextComponent("chatranslate."+name); }
    private void show(ITextComponent line) { mc.gui.getChat().addMessage(line); }
    private void tick(TickEvent.ClientTickEvent e) {
        if (e.phase!=TickEvent.Phase.END || mc.player==null) return;
        if (settings || (key.consumeClick() && mc.screen==null)) {
            settings=false;
            mc.setScreen(new Options());
        } else if (preview!=null && !preview.open) {
            preview.open=true;
            mc.setScreen(preview);
            preview.update();
        }
    }

    private List<ChatLine<ITextComponent>> history() {
        return ObfuscationReflectionHelper.getPrivateValue(NewChatGui.class,mc.gui.getChat(),"field_146252_h");
    }
    private void replace(ITextComponent old,ITextComponent next) {
        ListIterator<ChatLine<ITextComponent>> it=history().listIterator();
        while (it.hasNext()) {
            ChatLine<ITextComponent> line=it.next();
            if (line.getMessage()!=old) continue;
            if (next==null) it.remove();
            else it.set(new ChatLine<>(line.getAddedTime(),next,line.getId()));
            mc.gui.getChat().rescaleChat();
            break;
        }
    }
    private ITextComponent translated(String name,String text,String original) {
        return new StringTextComponent(name+" §b[T]§r: "+text).withStyle(s->s.withHoverEvent(
                new HoverEvent(HoverEvent.Action.SHOW_TEXT,new StringTextComponent(original))));
    }
    private void receive(ClientChatReceivedEvent e) {
        if (mc.player==null || e.getType()==ChatType.GAME_INFO) return;
        Matcher match=CHAT.matcher(e.getMessage().getString());
        if (!match.matches()) return;
        String name=match.group(1),text=match.group(2);
        if (mc.player.getUUID().equals(e.getSenderUUID())) {
            String source=sent.take(text,System.nanoTime());
            if (source!=null) e.setMessage(translated(name,text,source));
            return;
        }
        if (!incoming || Models.ready==null || text.length()>256) return;
        final int request=generation;
        ITextComponent old=e.getMessage();
        try {
            jobs.execute(()->{
                try {
                    String result=LocalTranslation.translate(text,"ru");
                    if (!result.isEmpty()) mc.execute(()->{
                        if (request==generation) replace(old,translated(name,result,text));
                    });
                } catch (IOException ignored) {}
                catch (InterruptedException stopped) { Thread.currentThread().interrupt(); }
            });
        } catch (RejectedExecutionException ignored) {}
    }
    private void send(String text,String source) {
        if (mc.player==null || !Alternatives.safe(text)) return;
        sending=true;
        try {
            sent.remember(text,source,System.nanoTime());
            mc.player.chat(text);
        } finally { sending=false; }
    }
    private void submit(ClientChatEvent e) {
        if (sending || mc.player==null) return;
        String text=e.getMessage().trim();
        if (text.equals("/ct") || text.equals("/chatranslate") || text.equals("/ct retry")) {
            e.setCanceled(true);
            if (text.endsWith("retry")) Models.start();
            settings=true;
            return;
        }
        if (!outgoing || !Alternatives.safe(text) || text.contains("://") ||
                text.codePoints().noneMatch(c->Character.UnicodeScript.of(c)==Character.UnicodeScript.CYRILLIC)) return;
        e.setCanceled(true);
        if (Models.ready==null) { show(new StringTextComponent(Models.status)); return; }
        if (preview!=null) preview.clear();
        final int request=generation, limit=variants;
        final Preview draft=limit==0?null:new Preview(text);
        preview=draft;
        try {
            jobs.execute(()->{
                Set<String> seen=new HashSet<>();
                Alternatives choices=new Alternatives();
                try {
                    for (int i=0;i<Math.max(1,limit*3) && generation==request;i++) {
                        if (draft!=null && draft.closed || i>0 && !choices.advance()) break;
                        String result=LocalTranslation.translate(text,"en",choices);
                        if (!Alternatives.safe(result) || !seen.add(Alternatives.key(result))) continue;
                        mc.execute(()->{
                            if (generation!=request) return;
                            if (draft==null) send(result,text);
                            else if (!draft.closed) { draft.add(result); draft.update(); }
                        });
                        if (seen.size()>=limit) break;
                    }
                } catch (IOException ignored) {}
                catch (InterruptedException stopped) { Thread.currentThread().interrupt(); }
                finally {
                    mc.execute(()->{
                        if (generation!=request) return;
                        if (draft!=null) { draft.done=true; draft.update(); }
                        else if (seen.isEmpty()) show(tr("send_failed"));
                    });
                }
            });
        } catch (RejectedExecutionException full) {
            if (draft!=null) draft.clear();
            show(tr("queue"));
        }
    }

    private final class Preview extends ChatScreen {
        private final String source;
        private final Map<ClickEvent,String> lines=new LinkedHashMap<>();
        private ITextComponent block;
        private boolean open,done;
        volatile boolean closed;
        Preview(String source) { super(""); this.source=source; }
        void add(String line) { lines.put(new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND,line),line); }
        void update() {
            if (closed || !open) return;
            IFormattableTextComponent next=tr("choose").withStyle(TextFormatting.AQUA);
            int i=0;
            for (Map.Entry<ClickEvent,String> item:lines.entrySet()) {
                next.append(new StringTextComponent("\n["+(++i)+"] "+item.getValue()).withStyle(s->
                        s.withColor(TextFormatting.WHITE).withClickEvent(item.getKey())));
            }
            if (!done || lines.isEmpty()) next.append("\n").append(tr(done?"no_variants":"generating"));
            if (block==null) {
                history().add(0,new ChatLine<>(mc.gui.getGuiTicks(),next,0));
                mc.gui.getChat().rescaleChat();
            } else replace(block,next);
            block=next;
        }
        void clear() {
            closed=true;
            if (preview==this) preview=null;
            if (block!=null) replace(block,null);
        }
        @Override public void removed() { clear(); super.removed(); }
        @Override public boolean mouseClicked(double x,double y,int button) {
            Style style=mc.gui.getChat().getClickedComponentStyleAt(x,y);
            if (!closed && button==0 && style!=null) {
                for (Map.Entry<ClickEvent,String> item:lines.entrySet()) {
                    if (item.getKey()!=style.getClickEvent()) continue;
                    mc.setScreen(null);
                    send(item.getValue(),source);
                    return true;
                }
            }
            return super.mouseClicked(x,y,button);
        }
    }

    private final class Options extends Screen {
        Options() { super(tr("title")); }
        private ITextComponent state(String name,boolean active) {
            return tr(name).append(" · ").append(tr(active?"on":"off"));
        }
        @Override protected void init() {
            int x=width/2-110,y=height/2-58;
            addButton(new Button(x,y,220,20,state("incoming",incoming),b->b.setMessage(state("incoming",incoming=!incoming))));
            addButton(new Button(x,y+24,220,20,state("outgoing",outgoing),b->b.setMessage(state("outgoing",outgoing=!outgoing))));
            addButton(new Button(x,y+48,220,20,tr("variants").append(" · "+variants),b->{
                variants=(variants+1)%6;
                b.setMessage(tr("variants").append(" · "+variants));
            }));
            addButton(new Button(x,y+72,108,20,tr(Models.running?(Models.paused?"resume":"pause"):"retry"),b->{
                if (Models.running) Models.paused=!Models.paused; else Models.start();
                b.setMessage(tr(Models.paused?"resume":"pause"));
            }));
            addButton(new Button(x+112,y+72,108,20,tr("cancel_download"),b->Models.cancel=true));
            addButton(new Button(x,y+96,220,20,tr("save"),b->onClose()));
        }
        @Override public void onClose() {
            Properties p=new Properties();
            p.setProperty("enabled",""+incoming);
            p.setProperty("outgoing",""+outgoing);
            p.setProperty("variants",""+variants);
            try (OutputStream out=Files.newOutputStream(config)) { p.store(out,"Chat Translate"); }
            catch (IOException ex) { show(new StringTextComponent(ex.getMessage())); }
            reset();
            super.onClose();
        }
        @Override public void render(MatrixStack stack,int x,int y,float ticks) {
            renderBackground(stack);
            drawCenteredString(stack,font,title,width/2,height/2-87,0xFFFFFF);
            drawCenteredString(stack,font,Models.status,width/2,height/2-73,0x63E6CB);
            super.render(stack,x,y,ticks);
        }
    }
}
