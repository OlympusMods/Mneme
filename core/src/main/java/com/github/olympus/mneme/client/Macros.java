package com.github.olympus.mneme.client;

import com.github.olympus.mneme.core.macro.ChatSource;
import com.github.olympus.mneme.core.macro.Env;
import com.github.olympus.mneme.core.macro.Macro;
import com.github.olympus.mneme.core.macro.Script;
import com.github.olympus.mneme.core.macro.ScriptRun;
import com.github.olympus.mneme.core.macro.Trigger;
import com.github.olympus.proteus.client.ui.ToastOverlay;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

public final class Macros {
    private record Active(ScriptRun run, Macro macro) {
    }

    private record Sent(String text, int expires) {
    }

    private static final Map<String, Active> RUNNING = new HashMap<>();
    private static final List<Macro> QUEUED = new ArrayList<>();
    private static final Set<String> HELD = new HashSet<>();
    private static final Map<String, Integer> COUNTERS = new HashMap<>();
    private static final List<Sent> SENT = new ArrayList<>();
    private static final Map<String, Integer> CHAT_STARTS = new HashMap<>();
    private static final int JOIN_DELAY = 40;
    private static final int ECHO_WINDOW = 200;
    private static final int CHAT_COOLDOWN = 20;

    private static boolean echoing;
    private static boolean acting;
    private static boolean inWorld;
    private static boolean dead;
    private static int joinCountdown;
    private static int ticks;

    private Macros() {
    }

    public static void tick(Minecraft minecraft) {
        ticks++;
        SENT.removeIf(sent -> sent.expires() < ticks);
        if (minecraft.player != null) {
            pollKeys(minecraft);
            pollEvents(minecraft);
        } else {
            inWorld = false;
            dead = false;
            joinCountdown = 0;
            COUNTERS.clear();
            MacroEvents.reset();
        }
        Iterator<Map.Entry<String, Active>> iterator = RUNNING.entrySet().iterator();
        Env env = GameInfo.env(minecraft);
        while (iterator.hasNext()) {
            Active active = iterator.next().getValue();
            active.run().tick(new GameActions(minecraft, active.macro().name()), env);
            if (active.run().done()) {
                iterator.remove();
            }
        }
        if (!QUEUED.isEmpty()) {
            List<Macro> queued = new ArrayList<>(QUEUED);
            QUEUED.clear();
            for (Macro macro : queued) {
                start(macro);
            }
        }
    }

    public static void start(Macro macro) {
        start(macro, Map.of());
    }

    public static void stop(Macro macro) {
        Active active = RUNNING.remove(macro.id());
        if (active != null) {
            active.run().stop();
        }
    }

    public static boolean running(Macro macro) {
        return RUNNING.containsKey(macro.id());
    }

    public static void chat(String message, ChatSource source) {
        if (echoing || acting || Minecraft.getInstance().player == null) {
            return;
        }
        String lower = message.toLowerCase(Locale.ROOT);
        if (source == ChatSource.RECEIVED) {
            Iterator<Sent> echoes = SENT.iterator();
            while (echoes.hasNext()) {
                if (lower.contains(echoes.next().text())) {
                    echoes.remove();
                    return;
                }
            }
        }
        Map<String, Object> variables = Map.of("message", message, "source", source.name().toLowerCase(Locale.ROOT));
        for (Macro macro : MnemeData.macros().all()) {
            String pattern = macro.pattern().toLowerCase(Locale.ROOT);
            if (macro.trigger() == Trigger.CHAT && macro.enabled() && macro.listensTo(source)
                    && !pattern.isEmpty() && lower.contains(pattern)
                    && ticks - CHAT_STARTS.getOrDefault(macro.id(), -CHAT_COOLDOWN) >= CHAT_COOLDOWN) {
                CHAT_STARTS.put(macro.id(), ticks);
                start(macro, variables);
            }
        }
    }

    private static void start(Macro macro, Map<String, Object> variables) {
        if (RUNNING.containsKey(macro.id())) {
            return;
        }
        Script script = Script.parse(macro.script());
        if (!script.steps().isEmpty()) {
            RUNNING.put(macro.id(), new Active(new ScriptRun(script, variables), macro));
        }
    }

    private static void fire(Trigger trigger, Map<String, Object> variables) {
        for (Macro macro : MnemeData.macros().all()) {
            if (macro.trigger() == trigger && macro.enabled() && accepts(macro, variables)) {
                start(macro, variables);
            }
        }
    }

    private static boolean accepts(Macro macro, Map<String, Object> variables) {
        Trigger trigger = macro.trigger();
        switch (trigger.setting()) {
            case FILTER -> {
                String wanted = macro.pattern().strip().toLowerCase(Locale.ROOT);
                if (wanted.isEmpty()) {
                    return true;
                }
                for (String name : trigger.filterOn()) {
                    Object value = variables.get(name);
                    if (value != null && value.toString().toLowerCase(Locale.ROOT).contains(wanted)) {
                        return true;
                    }
                }
                return false;
            }
            case AMOUNT -> {
                String name = trigger == Trigger.LOW_FOOD ? "food" : "health";
                Object now = variables.get(name);
                Object before = variables.get("previous");
                return now instanceof Double current && before instanceof Double previous
                        && previous >= macro.amount() && current < macro.amount();
            }
            default -> {
                return true;
            }
        }
    }

    private static void pollEvents(Minecraft minecraft) {
        if (!inWorld) {
            inWorld = true;
            joinCountdown = JOIN_DELAY;
        }
        if (joinCountdown > 0 && --joinCountdown == 0) {
            fire(Trigger.JOIN, new HashMap<>());
        }
        boolean dying = minecraft.player.isDeadOrDying();
        if (dying && !dead) {
            fire(Trigger.DEATH, new HashMap<>());
        } else if (!dying && dead) {
            fire(Trigger.RESPAWN, new HashMap<>());
        }
        dead = dying;
        Set<Trigger> used = EnumSet.noneOf(Trigger.class);
        for (Macro macro : MnemeData.macros().all()) {
            if (!macro.enabled()) {
                continue;
            }
            used.add(macro.trigger());
            if (macro.trigger() == Trigger.INTERVAL) {
                int ticks = COUNTERS.merge(macro.id(), 1, Integer::sum);
                if (ticks >= macro.interval() * 20) {
                    COUNTERS.put(macro.id(), 0);
                    start(macro);
                }
            }
        }
        MacroEvents.poll(minecraft, used, Macros::fire);
    }

    private static void pollKeys(Minecraft minecraft) {
        for (Macro macro : MnemeData.macros().all()) {
            if (macro.trigger() != Trigger.KEY || macro.key() <= 0 || !macro.enabled()) {
                continue;
            }
            boolean down = KeyInput.down(minecraft, macro.key());
            boolean was = HELD.contains(macro.id());
            if (down && !was && Compat.screen(minecraft) == null) {
                start(macro);
            }
            if (down) {
                HELD.add(macro.id());
            } else {
                HELD.remove(macro.id());
            }
        }
    }

    private record GameActions(Minecraft minecraft, String name) implements ScriptRun.Actions {
        @Override
        public void say(String text) {
            if (minecraft.player != null) {
                if (!text.isBlank()) {
                    SENT.add(new Sent(text.strip().toLowerCase(Locale.ROOT), ticks + ECHO_WINDOW));
                }
                acting = true;
                try {
                    minecraft.player.connection.sendChat(text);
                } finally {
                    acting = false;
                }
            }
        }

        @Override
        public void command(String text) {
            if (minecraft.player != null) {
                acting = true;
                try {
                    minecraft.player.connection.sendCommand(text);
                } finally {
                    acting = false;
                }
            }
        }

        @Override
        public void sound(String sound, float volume, float pitch) {
            Compat.playSound(minecraft, SoundNames.resolve(sound), volume, pitch);
        }

        @Override
        public void echo(String text) {
            if (minecraft.player != null) {
                echoing = true;
                try {
                    Compat.echo(minecraft, text);
                } finally {
                    echoing = false;
                }
            }
        }

        @Override
        public void toast(String text) {
            ToastOverlay.show(Component.translatable("mneme.screen.title").getString(), text, "writable_book");
        }

        @Override
        public void copy(String text) {
            minecraft.keyboardHandler.setClipboard(text);
        }

        @Override
        public void run(String target) {
            for (Macro macro : MnemeData.macros().all()) {
                if (macro.name().equalsIgnoreCase(target.strip())) {
                    QUEUED.add(macro);
                    return;
                }
            }
        }

        @Override
        public void error(String message) {
            String label = name.isBlank() ? Component.translatable("mneme.macros.unnamed").getString() : name;
            echo(Component.translatable("mneme.macros.error", label, message).getString());
        }
    }
}
