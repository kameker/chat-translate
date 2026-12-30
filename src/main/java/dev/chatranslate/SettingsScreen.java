package dev.chatranslate;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.function.Predicate;

final class SettingsScreen extends Screen {
    private int languagePage = -1;
    private static final Locale RU = Locale.forLanguageTag("ru");
    private final Screen parent;
    private final Predicate<SettingsScreen> save;
    boolean enabled, server, outgoing, offline;
    Engine engine;
    private String incomingPrompt, outgoingPrompt;
    private int depth;
    private boolean editOutgoing;
    ChatContext.Settings context() { return new ChatContext.Settings(incomingPrompt,outgoingPrompt,depth); }
    String lang, outLang, inApi, outApi;
    private int left, top, page;
    private boolean error;
    private Button apply, language;

    SettingsScreen(Screen parent, boolean enabled, boolean server, String lang, boolean outgoing,
                   String outLang, String inApi, String outApi, boolean offline, Engine engine, ChatContext.Settings context, Predicate<SettingsScreen> save) {
        super(Component.literal("Перевод чата"));
        this.parent = parent;
        this.offline = offline;
        this.engine = engine;
        incomingPrompt=context.incoming();
        outgoingPrompt=context.outgoing();
        depth=context.depth();
        this.enabled = enabled;
        this.server = server;
        this.lang = lang;
        this.outgoing = outgoing;
        this.outLang = outLang;
        this.inApi = inApi;
        this.outApi = outApi;
        this.save = save;
    }

    private Button button(int x, int y, int w, String label, Button.OnPress action) {
        return addRenderableWidget(Button.builder(Component.literal(label), action)
                .bounds(left+x, top+y, w, 20).build());
    }

    private Component state(boolean on) {
        return Component.literal(on ? "§aВкл." : "§7Выкл.");
    }

    @Override protected void init() {
        left = width/2 - 140;
        top = height/2 - 108;
        if (languagePage>=0) {
            languagePicker();
            return;
        }
        String[] tabs = {"Входящие", "Исходящие", "Переводчик", "Контекст"};
        for (int i=0; i<tabs.length; i++) {
            int tab = i;
            button(i*71, 25, 67, (i==page ? "§b" : "")+tabs[i], b -> {
                page = tab;
                rebuildWidgets();
            });
        }
        button(0, 189, 137, "Отмена", b -> onClose());
        apply = button(143, 189, 137, "Сохранить", b -> {
            if (save.test(this)) onClose();
            else error = true;
        });
        if (page == 3) {
            contextControls();
        } else if (page == 2) {
            button(0,51,280,offline ? "Режим · §bОфлайн" : "Режим · §eОнлайн API", b -> {
                offline = !offline;
                checkLanguages();
                rebuildWidgets();
            });
            if (offline) {
                button(0, 76, 280, "Модель · §b"+engine.label+"  /  "+engine.device+"  ›", b -> {
                    engine = engine.next();
                    checkLanguages();
                    rebuildWidgets();
                });
                button(0, 153, 280, "Сохранить и запустить / повторить", b -> {
                    if (problem().isEmpty() && save.test(this)) onClose();
                    else error = true;
                });
            } else {
                endpoint(87, true);
                endpoint(122, false);
            button(0, 145, 280, "Сбросить адреса · MyMemory", b -> {
                inApi = outApi = Translator.DEFAULT;
                rebuildWidgets();
            });
            }
        } else {
            boolean input = page == 0;
            button(206, 54, 74, "", b -> b.setMessage(state(input ? (enabled = !enabled) : (outgoing = !outgoing))))
                    .setMessage(state(input ? enabled : outgoing));
            var code = new EditBox(font, left+244, top+82, 35, 18, Component.literal("Код языка"));
            code.setMaxLength(2);
            code.setFilter(s -> s.matches("[A-Za-z]{0,2}"));
            language = button(118, 81, 120, "", b -> {
                languagePage=Math.max(0, Languages.COMMON.indexOf(input ? lang : outLang)/10);
                rebuildWidgets();
            });
            addRenderableWidget(code);
            code.setResponder(s -> {
                if (input) lang = s.toLowerCase(Locale.ROOT);
                else outLang = s.toLowerCase(Locale.ROOT);
                update();
            });
            code.setValue(input ? lang : outLang);
            if (input) button(206, 108, 74, "", b -> b.setMessage(state(server = !server))).setMessage(state(server));
        }
        update();
    }

    private void checkLanguages() {
        if (!Languages.allowed(lang,offline,engine)) lang="ru";
        if (!Languages.allowed(outLang,offline,engine)) outLang="en";
    }

    private List<String> choices() {
        return offline && !engine.usesContext() ? Languages.PAIR : Languages.COMMON;
    }

    private void languagePicker() {
        var list=choices();
        String selected=page==0 ? lang : outLang;
        for(int i=0;i<10 && languagePage*10+i<list.size();i++) {
            String code=list.get(languagePage*10+i);
            String label=(selected.equals(code)?"§b":"")+Languages.name(code,RU)+" · "+code;
            button(i%2*143,51+i/2*24,137,label,b -> {
                if(page==0) lang=code; else outLang=code;
                languagePage=-1;
                rebuildWidgets();
            });
        }
        button(0,184,55,"‹",b->{languagePage--;rebuildWidgets();}).active=languagePage>0;
        button(60,184,160,"Назад",b->onClose());
        button(225,184,55,"›",b->{languagePage++;rebuildWidgets();}).active=(languagePage+1)*10<list.size();
    }

    private void contextControls() {
        button(0, 52, 138, (editOutgoing ? "" : "§b")+"Для входящих", b -> {
            editOutgoing=false;
            rebuildWidgets();
        });
        button(142, 52, 138, (editOutgoing ? "§b" : "")+"Для исходящих", b -> {
            editOutgoing=true;
            rebuildWidgets();
        });
        var editor=addRenderableWidget(ChatEditor.create(
                font,left,top+77,273,51,Component.literal(editOutgoing
                ? "Например, переводи кратко, сохраняя мой тон."
                : "Например, используй игровой сленг и сохраняй ники."),Component.literal("Инструкция для перевода")));
        editor.setCharacterLimit(ChatContext.MAX_INSTRUCTION);
        editor.setValue(editOutgoing ? outgoingPrompt : incomingPrompt);
        editor.setValueListener(value -> {
            if (editOutgoing) outgoingPrompt=value;
            else incomingPrompt=value;
        });
        button(189,144,24,"−",b -> depth=Math.max(0,depth-1));
        button(256,144,24,"+",b -> depth=Math.min(ChatContext.MAX_HISTORY,depth+1));
    }

    private void endpoint(int y, boolean input) {
        var box = addRenderableWidget(new EditBox(font,left+1,top+y,278,18,
                Component.literal(input ? "API входящих" : "API исходящих")));
        box.setMaxLength(2048);
        box.setValue(input ? inApi : outApi);
        box.moveCursorToStart(false);
        box.setResponder(s -> {
            if (input) inApi = s.strip();
            else outApi = s.strip();
            update();
        });
    }

    private String problem() {
        var codes = Arrays.asList(Locale.getISOLanguages());
        if (!codes.contains(lang)) return "Проверьте язык входящих";
        if (!codes.contains(outLang)) return "Проверьте язык исходящих";
        if (offline) return choices().contains(lang) && choices().contains(outLang) ? "" : "Язык недоступен для выбранной модели";
        if (!Translator.valid(inApi)) return "Проверьте адрес API входящих";
        if (!Translator.valid(outApi)) return "Проверьте адрес API исходящих";
        return "";
    }

    private void update() {
        error = false;
        apply.active = problem().isEmpty();
        if (page < 2) {
            String code = page == 0 ? lang : outLang;
            String label = Locale.forLanguageTag(code).getDisplayLanguage(RU);
            language.setMessage(Component.literal(font.plainSubstrByWidth(label, 96) + "  ›"));
        }
    }

    @Override public void onClose() {
        if(languagePage>=0) { languagePage=-1; rebuildWidgets(); }
        else minecraft.setScreen(parent);
    }

    private void row(GuiGraphics g, int y, String text, int color) {
        g.drawString(font, text, left, top+y, color | 0xFF000000);
    }

    @Override public void renderBackground(GuiGraphics g, int x, int y, float ticks) {
        super.renderBackground(g, x, y, ticks);
        g.fill(left-10, top-3, left+290, top+217, 0xEB10171E);
        g.fill(left-10, top-3, left+290, top-1, 0xFF49DCC4);
        row(g, 8, "Перевод чата", 0xFFFFFF);
        g.drawString(font, "Chat Translate", left+280-font.width("Chat Translate"), top+8, 0xFF68E6D2);
        int white = 0xFFFFFF, hint = 0xBBCEDD;
        if(languagePage>=0) {
            row(g,31,page==0 ? "Язык входящих" : "Язык исходящих",white);
            g.drawString(font,(languagePage+1)+" / "+((choices().size()+9)/10),left+245,top+31,0xFF68E6D2);
            return;
        }
        if (page == 3) {
            row(g,150,"История чата · 0–20 реплик",white);
            g.drawCenteredString(font,Integer.toString(depth),left+234,top+150,0xFF68E6D2);
            row(g,167,offline && engine.usesContext() ? "Для обеих Qwen · 0 отключает историю" : "Работает только с Qwen3 и Huihui",hint);
        } else if (page == 2) {
            if (offline) {
                row(g, 104, engine.detail, white);
                row(g, 118, engine.ready() ? "Модель доступна на компьютере." : "Загрузка начнётся после сохранения.", hint);
                row(g, 134, font.plainSubstrByWidth(engine.status(),278),
                        engine.failed() ? 0xFF8888 : 0x68E6D2);
            } else {
                row(g, 75, "API входящих", white);
                row(g, 110, "API исходящих", white);
                row(g, 168, "LibreTranslate или GET с {text} и {target}", hint);
            }
        } else {
            row(g, 60, page == 0 ? "Перевод чата игроков" : "Перевод моих сообщений", white);
            row(g, 87, "Язык перевода", white);
            if (page == 0) {
                row(g, 114, "Сообщения сервера", white);
                row(g, 137, "Строки сервера могут включать личный чат.", server ? 0xFFCF75 : hint);
                row(g, 150, "Наведите на [T], чтобы прочитать оригинал.", hint);
            } else {
                row(g, 112, "В чат отправится только перевод.", 0xFFCF75);
                row(g, 125, "При ошибке сообщение не отправится.", hint);
                row(g, 138, "Команды и ссылки идут без перевода.", hint);
                row(g, 151, "Язык можно выбрать или ввести код справа.", hint);
            }
            String api = page == 0 ? inApi : outApi;
            if (offline) row(g, 165, font.plainSubstrByWidth(engine.label+" · "+engine.status(),278), 0x68E6D2);
            else if (Translator.valid(api)) row(g, 165, font.plainSubstrByWidth("Текст получит " + java.net.URI.create(
                    api.replace("{text}","q").replace("{target}","en")).getHost(), 278), 0x68E6D2);
        }
        if (error || !apply.active) row(g, 177, error ? "Ошибка записи настроек" : problem(), 0xFF8888);
    }
}
