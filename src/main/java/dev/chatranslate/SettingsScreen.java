package dev.chatranslate;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;


import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.function.Predicate;
import static dev.chatranslate.Ui.tr;

final class SettingsScreen extends Screen {
    private final Locale locale=Ui.locale();
    private static final int TEXT=0xFFF2F7FC, MUTED=0xFFADBFD1, MINT=0xFF63E6CB,
            GOLD=0xFFFFCF80, RED=0xFFFF9595, PANEL=0xFA101922, CARD=0xFF1B2937;
    private static final int ROWS=6, STEP=18, LIST=60;
    private final String[] TABS={tr("chat"),tr("models"),tr("context"),"API",tr("sending")};
    int variants;
    boolean share;
    private final Screen parent;
    private final Predicate<SettingsScreen> save;
    final ModelLibrary library;
    boolean enabled,server,outgoing,offline;
    Engine engine;
    String lang,outLang,inApi,outApi;
    private String incomingPrompt,outgoingPrompt;
    private int depth;
    private boolean editOutgoing;
    ChatContext.Settings context() { return new ChatContext.Settings(incomingPrompt,outgoingPrompt,depth); }

    private int left,top,w,page,first=-1,grab;
    private boolean error,dragging,pressed,changed;
    private Engine lastBuiltIn;
    private ModelLibrary.Entry applied;
    private String notice="";
    private List<ModelLibrary.Entry> entries;
    private final List<Boolean> installed=new ArrayList<>();
    private final List<Button> rows=new ArrayList<>();
    private final List<Button> buttons=new ArrayList<>();
    private Button apply,close,pause,cancel,remove;
    private int picker=-1,offset;
    private List<String> filtered=List.of();
    private final List<Button> languages=new ArrayList<>();
    private Button prev,next;
    private String query="";

    SettingsScreen(Screen parent,boolean enabled,boolean server,String lang,boolean outgoing,
                   String outLang,String inApi,String outApi,boolean offline,Engine engine,
                   ModelLibrary library,ChatContext.Settings context,int variants,boolean share,Predicate<SettingsScreen> save) {
        super(Component.literal(tr("title")));
        this.parent=parent;
        this.offline=offline;
        this.variants=variants;
        this.share=share;
        this.engine=engine;
        lastBuiltIn=engine==Engine.CUSTOM?LlamaRuntime.DEFAULT:engine;
        this.library=new ModelLibrary(library);
        applied=offline?selected():null;
        incomingPrompt=context.incoming();
        outgoingPrompt=context.outgoing();
        depth=context.depth();
        this.enabled=enabled;
        this.server=server;
        this.lang=lang;
        this.outgoing=outgoing;
        this.outLang=outLang;
        this.inApi=inApi;
        this.outApi=outApi;
        this.save=save;
    }

    private Button button(int x,int y,int width,String label,Button.OnPress action) {
        // Keep Minecraft's keyboard navigation and narration; the panel draws the button states.
        var b=addWidget(Button.builder(Component.literal(label),action)
                .bounds(left+x,top+y,width,18).build());
        buttons.add(b);
        return b;
    }

    private void label(Button b,String text) {
        if (!text.equals(b.getMessage().getString())) b.setMessage(Component.literal(text));
    }

    private ModelLibrary.Entry selected() { return new ModelLibrary.Entry(engine,engine==Engine.CUSTOM?library.selected:null); }
    private void go(int tab) {
        page=tab;
        notice="";
        rebuildWidgets();
    }

    @Override protected void init() {
        w=Math.min(width-36,364);
        left=(width-w)/2;
        top=(height-224)/2;
        buttons.clear();
        rows.clear();
        languages.clear();
        apply=close=pause=cancel=remove=null;
        if (picker>=0) { languagePicker(); return; }
        for (int i=0;i<TABS.length;i++) {
            int tab=i;
            button(i*w/TABS.length,17,(i+1)*w/TABS.length-i*w/TABS.length-1,TABS[i],b->go(tab));
        }
        switch (page) {
            case 0 -> chatControls();
            case 1 -> modelControls();
            case 2 -> contextControls();
            case 3 -> apiControls();
            case 4 -> sendControls();
        }
        int split=w/3;
        close=button(0,201,split-3,tr("close"),b->onClose());
        apply=button(split+2,201,w-split-2,tr("save"),b->{
            notice="";
            error=!save.test(this);
            if (error) return;
            changed=false;
            applied=offline?selected():null;
            if (page!=1) onClose();
            else sync();
        });
        if (page==1) {
            pause=button(split+2,201,split-3,tr("pause"),b->{
                var d=engine.download;
                if (d!=null) d.toggle();
                sync();
            });
            cancel=button(2*split+3,201,w-2*split-3,tr("cancel_download"),b->{
                var d=engine.download;
                if (d!=null) d.cancel();
                sync();
            });
        }
        sync();
    }

    private void sendControls() {
        button(w-88,47,26,"−",b->{variants--; changed=true; rebuildWidgets();}).active=variants>0;
        button(w-26,47,26,"+",b->{variants++; changed=true; rebuildWidgets();}).active=variants<Alternatives.MAX;
        toggle(111,share,b->share=!share);
    }

    private void chatControls() {
        for (int i=0;i<2;i++) {
            boolean input=i==0;
            int y=50+38*i;
            String code=input?lang:outLang;
            button(w-181,y,115,fit(Languages.name(code,locale),90)+"  ›",b->{
                picker=input?0:1;
                offset=Math.max(0,choices().indexOf(code)/10*10);
                query="";
                rebuildWidgets();
            });
            toggle(y,input?enabled:outgoing,b->{
                if (input) enabled=!enabled; else outgoing=!outgoing;
            });
        }
        toggle(126,server,b->server=!server);
        button(0,166,w,offline?tr("model")+"   ·   "+selected().name()+"   ›":tr("via_api"),b->go(offline?1:3));
    }

    private void toggle(int y,boolean initial,Button.OnPress change) {
        button(w-60,y,54,initial?tr("on"):tr("off"),b->{
            change.onPress(b);
            label(b,b.getMessage().getString().equals(tr("on"))?tr("off"):tr("on"));
            changed=true;
            sync();
        });
    }

    private void choose(ModelLibrary.Entry entry) {
        engine=entry.engine();
        if (engine!=Engine.CUSTOM) lastBuiltIn=engine;
        library.selected=entry.file();
        offline=true;
        changed=true;
        notice="";
        checkLanguages();
        rebuildWidgets();
    }

    private void modelControls() {
        entries=library.entries();
        if (first<0) first=Math.max(0,entries.indexOf(selected())-ROWS+1);
        first=Math.min(first,entries.size()-ROWS);
        installed.clear();
        Path root=ClientPlatform.game().resolve("chatranslate");
        for (var entry:entries) installed.add(entry.installed(root));
        for (int i=0;i<ROWS;i++) {
            var entry=entries.get(first+i);
            rows.add(button(0,LIST+i*STEP,w-10,entry.name(),b->choose(entry)));
        }
        button(w-132,39,85,tr("add"),b->{
            String file=FilePicker.open(tr("file"));
            if (file!=null) onFilesDrop(List.of(Path.of(file)));
        });
        remove=button(w-44,39,44,tr("remove"),b->{
            library.files.remove(library.selected);
            first=-1;
            choose(new ModelLibrary.Entry(lastBuiltIn,null));
            notice=tr("removed");
        });
        remove.active=engine==Engine.CUSTOM;
    }

    @Override public void tick() {
        super.tick();
        if (picker<0) sync();
    }

    private void sync() {
        if (apply==null) return;
        apply.active=problem().isEmpty();
        label(close,changed?tr("cancel"):tr("close"));
        if (page!=1) return;
        var d=engine.download;
        apply.visible=d==null;
        pause.visible=cancel.visible=d!=null;
        if (d!=null) {
            pause.active=cancel.active=!d.cancelled();
            label(pause,d.paused()?tr("resume"):tr("pause"));
            label(close,tr("close"));
        } else {
            var item=selected();
            boolean running=offline && item.equals(applied) && item.active() && engine.ready();
            int index=entries.indexOf(item);
            boolean local=(index>=0 && installed.get(index)) || (item.active() && engine.ready());
            if (!offline) apply.active=false;
            String action=!offline?tr("select"):running?tr("save"):item.active() && engine.failed()?tr("retry"):
                    local || engine==Engine.CUSTOM?tr("apply"):tr("download_start");
            label(apply,action);
        }
    }

    @Override public void onFilesDrop(List<Path> paths) {
        if (page!=1 || picker>=0 || paths.isEmpty()) return;
        for (Path path:paths) {
            if (!ModelLibrary.valid(path)) {
                notice=tr("invalid_file");
                return;
            }
        }
        paths.forEach(library::add);
        first=-1;
        choose(new ModelLibrary.Entry(Engine.CUSTOM,library.selected));
    }

    private void scrollTo(int index) {
        int next=RuntimeSupport.clamp(index,0,entries.size()-ROWS);
        if (next!=first) {
            first=next;
            rebuildWidgets();
        }
    }

    @Override public boolean mouseScrolled(double x,double y,double horizontal,double vertical) {
        if (picker>=0 && vertical!=0) {
            moveLanguages(-(int)Math.signum(vertical));
            return true;
        }
        if (page!=1 || x<left || x>left+w || y<top+LIST || y>top+LIST+STEP*ROWS)
            return super.mouseScrolled(x,y,horizontal,vertical);
        scrollTo(first-(int)Math.signum(vertical));
        return true;
    }

    private void checkLanguages() {
        if (!Languages.allowed(lang,offline,engine) || !Languages.allowed(outLang,offline,engine))
            notice=tr("reset_lang");
        if (!Languages.allowed(lang,offline,engine)) lang="ru";
        if (!Languages.allowed(outLang,offline,engine)) outLang="en";
    }

    private List<String> choices() { return offline?Languages.choices(engine):Languages.COMMON; }

    private void languagePicker() {
        var search=addRenderableWidget(new EditBox(font,left+2,top+24,w-4,18,Component.literal(tr("search"))));
        search.setHint(Component.literal(tr("hint")));
        search.setValue(query);
        for (int i=0;i<10;i++) {
            int index=i;
            languages.add(button(i%2*(w/2+2),53+i/2*24,w/2-2,"",b->{
                String code=filtered.get(offset+index);
                if (picker==0) lang=code; else outLang=code;
                changed=true;
                onClose();
            }));
        }
        prev=button(0,178,48,"‹",b->moveLanguages(-1));
        next=button(w-48,178,48,"›",b->moveLanguages(1));
        button(0,201,w,tr("back"),b->onClose());
        search.setResponder(value->{query=value; offset=0; filterLanguages();});
        filterLanguages();
        setInitialFocus(search);
    }

    private void moveLanguages(int delta) {
        offset=RuntimeSupport.clamp(offset+10*delta,0,Math.max(0,(filtered.size()-1)/10*10));
        filterLanguages();
    }

    private void filterLanguages() {
        String q=query.strip().toLowerCase(Locale.ROOT);
        filtered=choices().stream().filter(c->c.contains(q) ||
                Languages.name(c,locale).toLowerCase(Locale.ROOT).contains(q) ||
                Languages.name(c,Locale.ENGLISH).toLowerCase(Locale.ROOT).contains(q)).toList();
        if (q.length()==2 && Languages.allowed(q,offline,engine))
            filtered=List.of(q);
        for (int i=0;i<languages.size();i++) {
            var b=languages.get(i);
            b.visible=offset+i<filtered.size();
            if (b.visible) {
                String code=filtered.get(offset+i);
                label(b,Languages.name(code,locale)+" · "+code);
            }
        }
        prev.active=offset>0;
        next.active=offset+10<filtered.size();
    }

    private void contextControls() {
        for (int i=0;i<2;i++) {
            boolean out=i==1;
            button(i*(w/2+2),47,w/2-2,out?tr("out_prompt"):tr("in_prompt"),b->{
                editOutgoing=out;
                rebuildWidgets();
            });
        }
        var editor=addRenderableWidget(ChatEditor.create(font,left,top+74,w-7,57,
                Component.literal(editOutgoing?tr("out_hint"):tr("in_hint")),
                Component.literal(tr("instruction"))));
        editor.setCharacterLimit(ChatContext.MAX_INSTRUCTION);
        editor.setValue(editOutgoing?outgoingPrompt:incomingPrompt);
        editor.setValueListener(value->{
            if (editOutgoing) outgoingPrompt=value;
            else incomingPrompt=value;
            changed=true;
        });
        button(w-88,146,26,"−",b->{depth=Math.max(0,depth-1); changed=true;});
        button(w-26,146,26,"+",b->{depth=Math.min(ChatContext.MAX_HISTORY,depth+1); changed=true;});
    }

    private void apiControls() {
        button(w-125,44,125,offline?tr("api_on"):tr("offline_on"),b->{
            offline=!offline;
            changed=true;
            checkLanguages();
            rebuildWidgets();
        });
        endpoint(83,true);
        endpoint(124,false);
        button(0,151,115,tr("reset_api"),b->{
            inApi=outApi=Translator.DEFAULT;
            changed=true;
            rebuildWidgets();
        });
    }

    private void endpoint(int y,boolean input) {
        var box=addRenderableWidget(new EditBox(font,left+1,top+y,w-2,18,
                Component.literal(input?tr("in_api"):tr("out_api"))));
        box.setMaxLength(2048);
        box.setValue(input?inApi:outApi);
        box.moveCursorToStart(false);
        box.setResponder(s->{
            if (input) inApi=s.strip(); else outApi=s.strip();
            changed=true;
            sync();
        });
    }

    private String problem() {
        if (!Languages.allowed(lang,offline,engine)) return tr("check_in");
        if (!Languages.allowed(outLang,offline,engine)) return tr("check_out");
        if (!offline && !Translator.valid(inApi)) return tr("check_in_url");
        if (!offline && !Translator.valid(outApi)) return tr("check_out_url");
        return "";
    }

    @Override public void onClose() {
        if (picker>=0) { picker=-1; rebuildWidgets(); }
        else minecraft.setScreen(parent);
    }

    private String fit(String text,int width) {
        return font.width(text)<=width?text:font.plainSubstrByWidth(text,width-font.width("…"))+"…";
    }

    private void box(GuiGraphics g,int x,int y,int width,int h,int color) {
        g.fill(left+x,top+y,left+x+width,top+y+h,color);
    }

    private void text(GuiGraphics g,int x,int y,String value,int color) {
        g.drawString(font,value,left+x,top+y,color,false);
    }

    private void right(GuiGraphics g,int x,int y,String value,int color) {
        text(g,x-font.width(value),y,value,color);
    }

    private boolean hover(Button b,int x,int y) {
        return b.isMouseOver(x,y) || (b.isFocused() && minecraft.getLastInputType().isKeyboard());
    }

    private void drawButton(GuiGraphics g,Button b,int index,int x,int y) {
        if (!b.visible || rows.contains(b)) return;
        int bx=b.getX()-left,by=b.getY()-top,bw=b.getWidth();
        String value=b.getMessage().getString();
        boolean tab=picker<0 && index<TABS.length;
        boolean selected=tab && index==page || picker<0 && page==2 && index==TABS.length+(editOutgoing?1:0)
                || value.equals(tr("on")) || picker>=0 && languages.contains(b) && value.endsWith("· "+(picker==0?lang:outLang));
        boolean hot=b.active && hover(b,x,y);
        int bg=!b.active?0xFF1A2530:b==apply?(hot?0xFF99F7E5:MINT):
                hot?0xFF365268:selected?0xFF194841:tab?0xFF15212C:0xFF263747;
        box(g,bx,by,bw,18,bg);
        if (selected && tab) box(g,bx,by+16,bw,2,MINT);
        int ink=!b.active?0xFF718393:b==apply?0xFF092C29:b==cancel || b==remove?RED:
                selected?MINT:value.equals(tr("off"))?MUTED:TEXT;
        String line=fit(value,bw-6);
        text(g,bx+(bw-font.width(line))/2,by+5,line,ink);
    }

    private void drawModels(GuiGraphics g,int x,int y) {
        text(g,4,44,fit(tr("model"),43),MUTED);
        text(g,50,44,(first+1)+"–"+(first+ROWS)+tr("of")+entries.size(),MUTED);
        int max=entries.size()-ROWS,track=ROWS*STEP-1,thumb=Math.max(12,track*ROWS/entries.size());
        int offset=max==0?0:first*(track-thumb)/max;
        boolean down=minecraft.mouseHandler.isLeftPressed();
        if (!down) dragging=false;
        if (down && !pressed && x>=left+w-9 && x<=left+w && y>=top+LIST && y<top+LIST+track) {
            dragging=true;
            grab=y-top-LIST-offset;
            if (grab<0 || grab>=thumb) grab=thumb/2;
        }
        pressed=down;
        if (dragging && max>0) scrollTo(Math.round((y-top-LIST-grab)*(float)max/(track-thumb)));
        if (max>0) {
            box(g,w-6,LIST,5,track,0xFF314251);
            box(g,w-6,LIST+offset,5,thumb,MINT);
        }
        var current=selected();
        for (int i=0;i<ROWS;i++) {
            int idx=first+i,yy=LIST+i*STEP;
            var item=entries.get(idx);
            var e=item.engine();
            boolean picked=item.equals(current),live=item.active(),hot=hover(rows.get(i),x,y);
            boolean inUse=item.equals(applied) && live && e.ready();
            if (live && e.ready()) installed.set(idx,true);
            box(g,0,yy,w-10,17,hot?0xFF314859:picked?0xFF19443F:CARD);
            if (picked) box(g,0,yy,3,17,MINT);
            String size=switch(e) {
                case QWEN,HUIHUI -> "2,5 GB";
                case HY_MT2 -> "1,13 GB";
                case GEMMA_SUB -> "3,18 GB";
                case WMT19 -> "602 MB";
                case OPUS -> "228 MB";
                case CUSTOM -> "GGUF";
            };
            var d=e.download;
            String badge=inUse?tr("active"):d!=null?(d.paused()?tr("pause"):e.progress+"%"):
                    live && e.failed()?tr("error"):installed.get(idx)?tr("installed"):item.file()!=null?tr("missing"):tr("download");
            text(g,8,yy+5,fit(item.name(),w-150),picked?MINT:TEXT);
            text(g,w-137,yy+5,e.device,e.usesContext()?0xFF96C8FF:0xFFD0B6FF);
            right(g,w-70,yy+5,size,MUTED);
            right(g,w-16,yy+5,fit(badge,52),inUse?MINT:d!=null?GOLD:
                    badge.equals(tr("error")) || badge.equals(tr("missing"))?RED:MUTED);
        }
        var d=engine.download;
        boolean live=current.active();
        String status=d!=null?current.name():live?Ui.status(engine):Ui.detail(engine);
        if (current.file()!=null && !live) status=current.file().toString();
        if (!notice.isEmpty()) status=notice;
        int color=live && engine.failed()?RED:MUTED;
        if (d!=null) {
            String stats=Ui.stats(d.stats())+"   "+engine.progress+"%";
            text(g,0,173,fit(status,w-font.width(stats)-8),TEXT);
            right(g,w,173,stats,MINT);
            box(g,0,186,w,4,0xFF344451);
            box(g,0,186,w*engine.progress/100,4,d.paused()?GOLD:MINT);
        } else {
            text(g,1,173,fit(status,w-2),color);
            String hint=engine==Engine.CUSTOM?tr("keep_file"):
                    engine.usesContext()?(live?tr("gpu_info"):tr("context_hint")):
                    engine==Engine.OPUS?tr("no_context"):tr("pair");
            if (!offline) hint=tr("pick_local");
            text(g,1,186,fit(hint,w-2),MUTED);
        }
    }

    @Override public void renderBackground(GuiGraphics g,int x,int y,float ticks) {
        super.renderBackground(g,x,y,ticks);
        box(g,-10,-6,w+20,232,PANEL);
        box(g,-10,-6,w+20,2,MINT);
        text(g,0,1,picker>=0?(picker==0?tr("in_lang"):tr("out_lang")):tr("title"),TEXT);
        right(g,w,1,offline?tr("offline"):tr("online"),offline?MINT:GOLD);
        if (picker>=0) {
            text(g,0,13,tr("search_hint"),MUTED);
            String count=filtered.isEmpty()?tr("no_lang"):(offset/10+1)+" / "+((filtered.size()+9)/10);
            text(g,(w-font.width(count))/2,183,count,MUTED);
        } else if (page==0) {
            String[] names={tr("incoming"),tr("outgoing"),tr("server")};
            String[] notes={tr("players"),tr(variants==0?"auto_short":"preview_short"),tr("private")};
            for (int i=0;i<3;i++) {
                int yy=42+38*i;
                box(g,0,yy,w,34,CARD);
                text(g,7,yy+6,names[i],TEXT);
                text(g,7,yy+19,fit(notes[i],i==2?w-75:w-194),i==2 && server?GOLD:MUTED);
            }
            text(g,1,155,tr("translator"),MUTED);
            String hint=offline?selected().active()?Ui.status(engine):tr("after_save"):tr("service");
            boolean showTip=offline && selected().active() && engine.ready() && w>=340;
            if (showTip)
                right(g,w,188,tr("hover"),MUTED);
            text(g,1,188,fit(hint,showTip?w-204:w-2),MUTED);
        } else if (page==1) drawModels(g,x,y);
        else if (page==2) {
            text(g,0,151,tr("history"),TEXT);
            String n=Integer.toString(depth);
            text(g,w-44-font.width(n)/2,151,n,TEXT);
            text(g,0,170,tr("zero"),MUTED);
            text(g,0,184,offline && engine.usesContext()?tr("with_context"):tr("gpu_context"),MUTED);
        } else if (page==4) {
            text(g,0,52,fit(tr("variants"),w-94),TEXT);
            text(g,w-47,52,Integer.toString(variants),MINT);
            text(g,0,74,fit(tr(variants==0?"auto":"click_send"),w),MUTED);
            text(g,0,88,fit(tr("fewer"),w),MUTED);
            text(g,0,116,fit(tr("share"),w-66),TEXT);
            text(g,0,136,fit(tr("privacy"),w),GOLD);
            text(g,0,150,fit(tr("recipients"),w),MUTED);
            var connection=minecraft.getConnection();
            boolean supported=ClientPlatform.supportsRelay();
            text(g,0,174,fit(tr(supported?"connected":"unavailable"),w),supported?MINT:MUTED);
        } else {
            text(g,0,49,offline?tr("api_disabled"):tr("api_enabled"),offline?MUTED:GOLD);
            text(g,0,70,tr("in_url"),TEXT);
            text(g,0,111,tr("out_url"),TEXT);
            text(g,123,156,fit(tr("api_info"),w-123),MUTED);
            text(g,0,181,fit(tr("api_warning"),w),GOLD);
        }
        if (picker<0 && (error || !problem().isEmpty())) {
            box(g,0,184,w,15,PANEL);
            text(g,0,187,error?tr("save_error"):problem(),RED);
        }
        for (int i=0;i<buttons.size();i++) drawButton(g,buttons.get(i),i,x,y);
    }
}
