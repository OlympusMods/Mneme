package com.github.olympus.mneme.client.ui;

import com.github.olympus.mneme.client.KeyInput;
import com.github.olympus.mneme.client.Macros;
import com.github.olympus.mneme.core.macro.ChatSource;
import com.github.olympus.mneme.core.macro.Macro;
import com.github.olympus.mneme.core.macro.MacroStore;
import com.github.olympus.mneme.core.macro.Trigger;
import com.github.olympus.proteus.client.ui.ButtonKind;
import com.github.olympus.proteus.client.ui.FadeCanvas;
import com.github.olympus.proteus.client.ui.Gui;
import com.github.olympus.proteus.client.ui.Theme;
import com.github.olympus.proteus.client.ui.code.Language;
import java.util.List;
import java.util.Locale;
import net.minecraft.network.chat.Component;

final class MacrosPage {
    private static final int GAP = 6;
    private static final int ROW = 20;
    private static final int ENTRY = 32;
    private static final int CHOICE = 28;
    private static final String NAME = "macro-name";
    private static final String BODY = "macro-script";
    private static final String INTERVAL = "macro-interval";
    private static final String PATTERN = "macro-pattern";
    private static final String AMOUNT = "macro-amount";

    private final Gui gui;
    private final FadeCanvas fade;
    private final MacroStore store;
    private Macro current;
    private Language language;
    private boolean capturing;
    private boolean picking;

    MacrosPage(Gui gui, FadeCanvas fade, MacroStore store) {
        this.gui = gui;
        this.fade = fade;
        this.store = store;
    }

    boolean editing() {
        return current != null;
    }

    boolean capturing() {
        return capturing;
    }

    void capture(int code, boolean escape) {
        current.setKey(escape ? 0 : code);
        store.markDirty();
        capturing = false;
    }

    boolean escape() {
        if (picking) {
            picking = false;
            return true;
        }
        if (current != null) {
            back();
            return true;
        }
        return false;
    }

    void back() {
        current = null;
        capturing = false;
        picking = false;
        store.flush();
        gui.blur();
    }

    void render(int ix, int y, int iw, int ch) {
        if (current == null) {
            renderList(ix, y, iw, ch);
        } else {
            renderEditor(ix, y, iw, ch);
        }
    }

    private void open(Macro macro) {
        current = macro;
        language = MacroLanguage.create();
        capturing = false;
        picking = false;
        gui.setField(NAME, macro.name());
        gui.setField(INTERVAL, Integer.toString(macro.interval()));
        gui.setField(PATTERN, macro.pattern());
        gui.setField(AMOUNT, Integer.toString(macro.amount()));
        gui.setTextArea(BODY, macro.script());
        gui.blur();
    }

    private void renderList(int ix, int y, int iw, int ch) {
        Theme theme = gui.theme();
        if (gui.button("macro-new", ix, y, iw, ROW, text("mneme.macros.new"), ButtonKind.PRIMARY, false, true,
                text("mneme.macros.new.tooltip"))) {
            open(store.add());
            return;
        }
        y += ROW + GAP;
        int listHeight = ch - ROW - GAP;
        List<Macro> macros = store.all();
        if (macros.isEmpty()) {
            gui.centered(text("mneme.macros.empty"), ix + iw / 2, y + listHeight / 2 - 4, theme.textSecondary());
            return;
        }
        float scroll = gui.scrollBegin("macro-list", ix, y, iw, listHeight);
        int top = y - Math.round(scroll);
        int ry = top;
        int width = iw - 8;
        for (Macro macro : macros) {
            String id = "macro:" + macro.id();
            gui.rowBackground(id, ix, ry, width, ENTRY, false);
            if (gui.hit(id + "#hit", ix, ry, width, ENTRY, true, null)) {
                open(macro);
            }
            String name = macro.name().isBlank() ? text("mneme.macros.unnamed") : macro.name();
            int color = macro.enabled() ? theme.titleColor() : theme.textDisabled();
            gui.text(gui.fit(name, width - 24), ix + 10, ry + 5, color);
            gui.text(gui.fit(describe(macro), width - 24), ix + 10, ry + 17, theme.textSecondary());
            ry += ENTRY + 2;
        }
        gui.scrollEnd(ry - top);
    }

    private void renderEditor(int ix, int y, int iw, int ch) {
        int top = y;
        int back = 28;
        int run = 50;
        int delete = 62;
        if (gui.iconButton("macro-back", ix, y, back, ROW, "left", ButtonKind.NORMAL, true,
                text("mneme.macros.back"))) {
            if (picking) {
                picking = false;
            } else {
                back();
                return;
            }
        }
        String name = gui.field(NAME, ix + back + GAP, y, iw - back - run - delete - 3 * GAP, ROW,
                text("mneme.macros.name_hint"), 40);
        if (!name.equals(current.name())) {
            current.setName(name);
            store.markDirty();
        }
        boolean running = Macros.running(current);
        if (gui.button("macro-run", ix + iw - run - delete - GAP, y, run, ROW,
                text(running ? "mneme.macros.stop" : "mneme.macros.run"), running ? ButtonKind.PRIMARY : ButtonKind.NORMAL,
                running, true, text(running ? "mneme.macros.stop.tooltip" : "mneme.macros.run.tooltip"))) {
            if (running) {
                Macros.stop(current);
            } else {
                Macros.start(current);
            }
        }
        if (gui.button("macro-delete", ix + iw - delete, y, delete, ROW, text("mneme.macros.delete"),
                ButtonKind.DANGER, false, true, text("mneme.macros.delete.tooltip"))) {
            Macros.stop(current);
            store.remove(current);
            back();
            return;
        }
        y += ROW + GAP;

        if (picking) {
            renderChoices(ix, y, iw, ch - (y - top));
            return;
        }

        int switchWidth = Math.min(130, iw / 4);
        if (gui.switchRow("macro-enabled", ix + 2, y, switchWidth, ROW, text("mneme.macros.enabled"),
                current.enabled(), true, text("mneme.macros.enabled.tooltip"), text("mneme.state.on"),
                text("mneme.state.off"))) {
            current.setEnabled(!current.enabled());
            store.markDirty();
        }
        Trigger trigger = current.trigger();
        int pickX = ix + switchWidth + 18;
        if (gui.button("macro-trigger", pickX, y, ix + iw - pickX, ROW,
                text("mneme.macros.trigger.pick", text("mneme.macros.trigger." + trigger.id())), ButtonKind.NORMAL, false,
                true, text("mneme.macros.trigger.pick.tooltip"))) {
            picking = true;
            capturing = false;
        }
        y += ROW + GAP;

        int rows = renderTriggerSettings(ix, y, iw);
        y += rows * (ROW + GAP);

        if (!trigger.variables().isEmpty()) {
            StringBuilder names = new StringBuilder();
            for (String variable : trigger.variables()) {
                names.append('{').append(variable).append("} ");
            }
            gui.text(gui.fit(text("mneme.macros.vars", names.toString().strip()), iw - 4), ix + 2,
                    gui.textY(y, ROW - 6), gui.theme().textSecondary());
            y += ROW - 4;
        }

        int bodyHeight = ch - (y - top);
        String body = gui.codeEditor(BODY, ix, y, iw, bodyHeight, language, text("mneme.macros.script_hint"), 6000);
        if (!body.equals(current.script())) {
            current.setScript(body);
            store.markDirty();
        }
    }

    private void renderChoices(int ix, int y, int iw, int height) {
        Theme theme = gui.theme();
        float scroll = gui.scrollBegin("macro-triggers", ix, y, iw, height);
        int top = y - Math.round(scroll);
        int ry = top;
        int width = iw - 8;
        Trigger.Category last = null;
        for (Trigger trigger : Trigger.values()) {
            if (trigger.category() != last) {
                last = trigger.category();
                ry += 4;
                gui.text(text("mneme.macros.category." + last.name().toLowerCase(Locale.ROOT)), ix + 4, ry,
                        theme.textSecondary());
                ry += 14;
            }
            String id = "trigger:" + trigger.id();
            boolean chosen = trigger == current.trigger();
            gui.rowBackground(id, ix, ry, width, CHOICE, chosen);
            if (gui.hit(id + "#hit", ix, ry, width, CHOICE, true, null)) {
                if (trigger != current.trigger()) {
                    current.setTrigger(trigger);
                    gui.setField(AMOUNT, Integer.toString(current.amount()));
                    store.markDirty();
                }
                picking = false;
                capturing = false;
            }
            gui.text(gui.fit(text("mneme.macros.trigger." + trigger.id()), width - 20), ix + 10, ry + 4,
                    chosen ? theme.titleColor() : theme.textPrimary());
            gui.text(gui.fit(text("mneme.macros.trigger." + trigger.id() + ".tooltip"), width - 20), ix + 10, ry + 16,
                    theme.textSecondary());
            ry += CHOICE + 2;
        }
        gui.scrollEnd(ry - top);
    }

    private int renderTriggerSettings(int ix, int y, int iw) {
        Theme theme = gui.theme();
        Trigger trigger = current.trigger();
        switch (trigger.setting()) {
            case KEY -> {
                String label = capturing ? text("mneme.macros.key.press")
                        : current.key() == 0 ? text("mneme.macros.key.none")
                        : keyName(current.key());
                if (gui.button("macro-key", ix, y, Math.min(iw, 220), ROW, label,
                        capturing ? ButtonKind.PRIMARY : ButtonKind.NORMAL, capturing, true,
                        text("mneme.macros.key.tooltip"))) {
                    capturing = !capturing;
                }
            }
            case INTERVAL -> {
                gui.text(text("mneme.macros.interval"), ix + 2, gui.textY(y, ROW), theme.textSecondary());
                int labelWidth = gui.canvas().textWidth(text("mneme.macros.interval")) + 10;
                String value = gui.field(INTERVAL, ix + labelWidth, y, 70, ROW, "60", 6);
                try {
                    int seconds = Integer.parseInt(value.trim());
                    if (seconds != current.interval() && seconds > 0) {
                        current.setInterval(seconds);
                        store.markDirty();
                    }
                } catch (NumberFormatException exception) {
                    current.interval();
                }
                gui.text(text("mneme.macros.seconds"), ix + labelWidth + 78, gui.textY(y, ROW), theme.textSecondary());
            }
            case AMOUNT -> {
                String label = text("mneme.macros.amount.below");
                gui.text(label, ix + 2, gui.textY(y, ROW), theme.textSecondary());
                int labelWidth = gui.canvas().textWidth(label) + 10;
                String value = gui.field(AMOUNT, ix + labelWidth, y, 70, ROW, "6", 4);
                try {
                    int amount = Integer.parseInt(value.trim());
                    if (amount != current.amount() && amount >= 0) {
                        current.setAmount(amount);
                        store.markDirty();
                    }
                } catch (NumberFormatException exception) {
                    current.amount();
                }
                gui.text(text("mneme.macros.amount." + trigger.id()), ix + labelWidth + 78, gui.textY(y, ROW),
                        theme.textSecondary());
            }
            case FILTER -> {
                String value = gui.field(PATTERN, ix, y, iw, ROW, text("mneme.macros.filter." + trigger.id()), 120);
                if (!value.equals(current.pattern())) {
                    current.setPattern(value);
                    store.markDirty();
                }
            }
            case CHAT -> {
                String value = gui.field(PATTERN, ix, y, iw, ROW, text("mneme.macros.pattern_hint"), 120);
                if (!value.equals(current.pattern())) {
                    current.setPattern(value);
                    store.markDirty();
                }
                renderSources(ix, y + ROW + GAP, iw);
                return 2;
            }
            case NONE -> gui.text(text("mneme.macros.trigger." + trigger.id() + ".tooltip"), ix + 2,
                    gui.textY(y, ROW), theme.textSecondary());
        }
        return 1;
    }

    private void renderSources(int ix, int y, int iw) {
        ChatSource[] sources = ChatSource.values();
        int width = (iw - (sources.length - 1) * GAP) / sources.length;
        for (int i = 0; i < sources.length; i++) {
            ChatSource source = sources[i];
            String key = source.name().toLowerCase();
            boolean on = current.listensTo(source);
            if (gui.button("macro-source" + i, ix + i * (width + GAP), y, width, ROW,
                    text("mneme.macros.source." + key), on ? ButtonKind.PRIMARY : ButtonKind.NORMAL, on, true,
                    text("mneme.macros.source." + key + ".tooltip"))) {
                current.setListensTo(source, !on);
                store.markDirty();
            }
        }
    }

    private static String describe(Macro macro) {
        Trigger trigger = macro.trigger();
        String summary = "mneme.macros.trigger." + trigger.id() + ".summary";
        String base = switch (trigger.setting()) {
            case KEY -> macro.key() == 0 ? text("mneme.macros.key.none") : keyName(macro.key());
            case INTERVAL -> text(summary, macro.interval());
            case CHAT -> text(summary, macro.pattern());
            case AMOUNT -> text(summary, macro.amount());
            case FILTER -> macro.pattern().isBlank() ? text(summary) : text(summary) + " - " + macro.pattern();
            case NONE -> text(summary);
        };
        return macro.enabled() ? base : text("mneme.macros.disabled", base);
    }

    private static String keyName(int key) {
        return KeyInput.name(key);
    }

    private static String text(String key, Object... arguments) {
        return Component.translatable(key, arguments).getString();
    }
}
