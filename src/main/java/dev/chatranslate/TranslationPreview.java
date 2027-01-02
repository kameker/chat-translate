package dev.chatranslate;

import net.minecraft.client.GuiMessage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.network.chat.*;


import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import static dev.chatranslate.Ui.tr;

/** One transient local message in the normal chat, never sent or logged as chat. */
final class TranslationPreview {
    private record Choice(String text, ClickEvent click) {}
    private final List<Choice> options=new ArrayList<>();
    private final ClickEvent cancel=ChatActions.suggestion("");
    private final Minecraft mc=Minecraft.getInstance();
    private final ChatScreen chatScreen=ChatInput.open();
    private final String source;
    private final int limit;
    private final Consumer<String> send;
    private volatile boolean closed;
    private Component block;

    TranslationPreview(String source,int limit,Consumer<String> send) {
        this.source=source;
        this.limit=limit;
        this.send=send;
    }

    private boolean scheduled, finished;
    void schedule() { scheduled=true; }
    void openIfScheduled() {
        if (!scheduled || closed) return;
        scheduled=false;
        // Vanilla closes the submitting screen after Enter unless it was replaced.
        mc.setScreen(chatScreen);
        if (mc.screen!=chatScreen) { closed=true; return; }
        update(finished);
    }

    boolean closed() { return closed; }
    boolean owns(net.minecraft.client.gui.screens.Screen screen) { return screen==chatScreen; }

    void add(String line) {
        if (closed || options.size()>=limit) return;
        options.add(new Choice(line,ChatActions.suggestion(line)));
        update(options.size()==limit);
    }

    void finish() {
        if (!closed && options.size()<limit) update(true);
    }

    private void update(boolean done) {
        finished=done;
        if (scheduled) return;
        var chat=mc.gui.getChat();
        MutableComponent message=Component.empty()
                .append(Component.literal(tr("choose")).withStyle(s->s.withColor(0x63E6CB)
                        .withHoverEvent(ChatActions.original(Component.literal(source)))))
                .append(Component.literal("  "+options.size()+"/"+limit+"   ").withColor(0xA1B3C5))
                .append(Component.literal("["+tr("cancel")+"]").withStyle(s->s.withColor(0xFF9898).withClickEvent(cancel)));
        for (int i=0;i<options.size();i++) {
            Choice choice=options.get(i);
            message.append("\n").append(Component.literal("["+(i+1)+"] ").withColor(0x63E6CB)
                    .append(Component.literal(choice.text).withColor(0xFFFFFF))
                    .withStyle(s->s.withClickEvent(choice.click)));
        }
        if (!done || options.isEmpty()) {
            message.append("\n").append(Component.literal(tr(done?"no_variants":"generating")).withColor(0xA1B3C5));
        }
        int scroll=ChatHistory.scroll(chat);
        var line=new GuiMessage(mc.gui.getGuiTicks(),message,null,null);
        if (block==null) ChatHistory.messages(chat).add(0,line);
        else {
            int index=0;
            while (index<ChatHistory.messages(chat).size() && ChatHistory.messages(chat).get(index).content()!=block) index++;
            if (index==ChatHistory.messages(chat).size()) { closed=true; return; }
            ChatHistory.messages(chat).set(index,line);
        }
        block=message;
        chat.rescaleChat();
        if (scroll>0) chat.scrollChat(scroll);
    }

    boolean click(double x,double y,int button) {
        if (closed || button!=0 || !owns(mc.screen)) return false;
        Style style=ChatInput.styleAt(mc,x,y);
        if (style==null || style.getClickEvent()==null) return false;
        ClickEvent action=style.getClickEvent();
        if (action==cancel) {
            clear();
            return true;
        }
        for (Choice choice:options) {
            if (action!=choice.click) continue;
            clear();
            if (chatScreen.children().stream().noneMatch(c->c instanceof EditBox box && !box.getValue().isEmpty()))
                mc.setScreen(null);
            send.accept(choice.text);
            return true;
        }
        return false;
    }

    void clear() {
        closed=true;
        var chat=mc.gui.getChat();
        int scroll=ChatHistory.scroll(chat);
        if (block!=null && ChatHistory.messages(chat).removeIf(line->line.content()==block)) {
            chat.rescaleChat();
            if (scroll>0) chat.scrollChat(scroll);
        }
    }
}