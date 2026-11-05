package com.github.olympus.mneme.client;

import com.github.olympus.mneme.core.macro.Trigger;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.ItemStack;

public final class MacroEvents {
    public interface Sink {
        void fire(Trigger trigger, Map<String, Object> variables);
    }

    private static final int NIGHT = 13000;

    private static boolean started;
    private static Screen screen;
    private static AbstractContainerMenu menu;
    private static boolean menuOpen;
    private static String menuTitle = "";
    private static int menuSlots;
    private static ItemStack tradeResult = ItemStack.EMPTY;
    private static int tradeHoldings;
    private static boolean countsValid;
    private static Map<String, Integer> counts = new HashMap<>();
    private static final Map<String, String> NAMES = new HashMap<>();
    private static String held = "";
    private static int free = -1;
    private static float health = -1f;
    private static int food = -1;
    private static int level = -1;
    private static String mode = "";
    private static String dimension = "";
    private static Entity vehicle;
    private static String vehicleName = "";
    private static long time = -1L;
    private static boolean raining;

    private MacroEvents() {
    }

    public static void reset() {
        started = false;
        countsValid = false;
        counts.clear();
        NAMES.clear();
    }

    public static void poll(Minecraft minecraft, Set<Trigger> used, Sink sink) {
        LocalPlayer player = minecraft.player;
        if (player == null || minecraft.level == null) {
            reset();
            return;
        }
        Screen current = Compat.screen(minecraft);
        boolean first = !started;
        started = true;

        if (!first && current != screen) {
            if (screen != null) {
                sink.fire(Trigger.SCREEN_CLOSE, screenVariables(screen));
            }
            if (current != null) {
                sink.fire(Trigger.SCREEN_OPEN, screenVariables(current));
            }
        }
        screen = current;

        pollMenu(player, current, first, sink);
        pollItems(player, current, first, used, sink);
        pollBody(minecraft, player, first, sink);
        pollWorld(minecraft, first, sink);
    }

    private static Map<String, Object> screenVariables(Screen target) {
        Map<String, Object> variables = new HashMap<>();
        variables.put("screen", target.getClass().getSimpleName());
        variables.put("title", target.getTitle().getString());
        return variables;
    }

    private static void pollMenu(LocalPlayer player, Screen current, boolean first, Sink sink) {
        AbstractContainerMenu now = player.containerMenu;
        boolean open = now != player.inventoryMenu;
        if (now != menu) {
            if (!first && menuOpen) {
                sink.fire(Trigger.CONTAINER_CLOSE, containerVariables(menuTitle, menuSlots));
            }
            if (open) {
                menuTitle = current == null ? "" : current.getTitle().getString();
                menuSlots = Math.max(0, now.slots.size() - 36);
                if (!first) {
                    sink.fire(Trigger.CONTAINER_OPEN, containerVariables(menuTitle, menuSlots));
                }
            }
            menu = now;
            menuOpen = open;
            tradeResult = ItemStack.EMPTY;
        }
        if (now instanceof MerchantMenu) {
            ItemStack result = now.getSlot(2).getItem();
            int holdings = holdings(player, now, result.isEmpty() ? tradeResult : result);
            if (!tradeResult.isEmpty() && result.isEmpty() && holdings - tradeHoldings >= tradeResult.getCount()) {
                Map<String, Object> variables = itemVariables(tradeResult);
                variables.put("count", (double) tradeResult.getCount());
                sink.fire(Trigger.TRADE, variables);
            }
            tradeResult = result.isEmpty() ? ItemStack.EMPTY : result.copy();
            tradeHoldings = holdings(player, now, tradeResult);
        }
    }

    private static int holdings(LocalPlayer player, AbstractContainerMenu open, ItemStack like) {
        if (like.isEmpty()) {
            return 0;
        }
        int total = 0;
        Inventory inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (ItemStack.isSameItem(stack, like)) {
                total += stack.getCount();
            }
        }
        ItemStack carried = open.getCarried();
        if (ItemStack.isSameItem(carried, like)) {
            total += carried.getCount();
        }
        return total;
    }

    private static Map<String, Object> containerVariables(String title, int slots) {
        Map<String, Object> variables = new HashMap<>();
        variables.put("container", title);
        variables.put("slots", (double) slots);
        return variables;
    }

    private static Map<String, Object> itemVariables(ItemStack stack) {
        Map<String, Object> variables = new HashMap<>();
        variables.put("item", ItemInfo.id(stack));
        variables.put("name", ItemInfo.name(stack));
        variables.put("id", ItemInfo.fullId(stack));
        return variables;
    }

    private static void pollItems(LocalPlayer player, Screen current, boolean first, Set<Trigger> used, Sink sink) {
        ItemStack hand = player.getMainHandItem();
        String id = ItemInfo.fullId(hand);
        if (!first && !id.equals(held)) {
            sink.fire(Trigger.HELD_ITEM, itemVariables(hand));
        }
        held = id;

        boolean watching = used.contains(Trigger.ITEM_PICKUP) || used.contains(Trigger.ITEM_LOST)
                || used.contains(Trigger.INVENTORY_FULL);
        if (!watching || current != null) {
            countsValid = false;
            return;
        }
        Map<String, Integer> now = new HashMap<>();
        Map<String, ItemStack> samples = new HashMap<>();
        Inventory inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (!stack.isEmpty()) {
                String key = ItemInfo.fullId(stack);
                now.merge(key, stack.getCount(), Integer::sum);
                samples.putIfAbsent(key, stack);
            }
        }
        int slots = GameInfo.freeSlots(player);
        if (countsValid) {
            for (Map.Entry<String, Integer> entry : now.entrySet()) {
                int before = counts.getOrDefault(entry.getKey(), 0);
                if (entry.getValue() > before) {
                    sink.fire(Trigger.ITEM_PICKUP, change(samples.get(entry.getKey()), entry.getValue() - before,
                            entry.getValue()));
                }
            }
            for (Map.Entry<String, Integer> entry : counts.entrySet()) {
                int after = now.getOrDefault(entry.getKey(), 0);
                if (after < entry.getValue()) {
                    ItemStack sample = samples.get(entry.getKey());
                    Map<String, Object> variables = sample == null ? lostVariables(entry.getKey())
                            : change(sample, entry.getValue() - after, after);
                    sink.fire(Trigger.ITEM_LOST, variables);
                }
            }
            if (free > 0 && slots == 0) {
                sink.fire(Trigger.INVENTORY_FULL, new HashMap<>());
            }
        }
        for (Map.Entry<String, ItemStack> entry : samples.entrySet()) {
            NAMES.put(entry.getKey(), ItemInfo.name(entry.getValue()));
        }
        counts = now;
        free = slots;
        countsValid = true;
    }

    private static Map<String, Object> change(ItemStack stack, int count, int total) {
        Map<String, Object> variables = itemVariables(stack);
        variables.put("count", (double) count);
        variables.put("total", (double) total);
        return variables;
    }

    private static Map<String, Object> lostVariables(String fullId) {
        Map<String, Object> variables = new HashMap<>();
        int colon = fullId.indexOf(':');
        variables.put("item", colon < 0 ? fullId : fullId.substring(colon + 1));
        variables.put("name", NAMES.getOrDefault(fullId, ""));
        variables.put("id", fullId);
        variables.put("count", (double) counts.getOrDefault(fullId, 0));
        variables.put("total", 0.0);
        return variables;
    }

    private static void pollBody(Minecraft minecraft, LocalPlayer player, boolean first, Sink sink) {
        float nowHealth = player.getHealth();
        if (!first && nowHealth < health - 0.01f) {
            Map<String, Object> variables = new HashMap<>();
            variables.put("damage", (double) (health - nowHealth));
            variables.put("health", (double) nowHealth);
            variables.put("previous", (double) health);
            sink.fire(Trigger.DAMAGE, variables);
            sink.fire(Trigger.LOW_HEALTH, variables);
        } else if (!first && nowHealth > health + 0.01f) {
            Map<String, Object> variables = new HashMap<>();
            variables.put("amount", (double) (nowHealth - health));
            variables.put("health", (double) nowHealth);
            sink.fire(Trigger.HEAL, variables);
        }
        health = nowHealth;

        int nowFood = player.getFoodData().getFoodLevel();
        if (!first && nowFood < food) {
            Map<String, Object> variables = new HashMap<>();
            variables.put("food", (double) nowFood);
            variables.put("previous", (double) food);
            sink.fire(Trigger.LOW_FOOD, variables);
        }
        food = nowFood;

        int nowLevel = player.experienceLevel;
        if (!first && nowLevel > level) {
            Map<String, Object> variables = new HashMap<>();
            variables.put("level", (double) nowLevel);
            sink.fire(Trigger.LEVEL_UP, variables);
        }
        level = nowLevel;

        String nowMode = GameInfo.mode(player);
        if (!first && !nowMode.equals(mode)) {
            Map<String, Object> variables = new HashMap<>();
            variables.put("from", mode);
            variables.put("to", nowMode);
            sink.fire(Trigger.GAMEMODE, variables);
        }
        mode = nowMode;

        Entity nowVehicle = player.getVehicle();
        if (!first && vehicle == null && nowVehicle != null) {
            Map<String, Object> variables = new HashMap<>();
            variables.put("vehicle", nowVehicle.getName().getString());
            sink.fire(Trigger.MOUNT, variables);
        } else if (!first && vehicle != null && nowVehicle == null) {
            Map<String, Object> variables = new HashMap<>();
            variables.put("vehicle", vehicleName);
            sink.fire(Trigger.DISMOUNT, variables);
        }
        vehicle = nowVehicle;
        vehicleName = nowVehicle == null ? "" : nowVehicle.getName().getString();

        String nowDimension = GameInfo.dimension(minecraft);
        if (!first && !dimension.isEmpty() && !nowDimension.equals(dimension)) {
            Map<String, Object> variables = new HashMap<>();
            variables.put("from", dimension);
            variables.put("to", nowDimension);
            sink.fire(Trigger.DIMENSION, variables);
        }
        dimension = nowDimension;
    }

    private static void pollWorld(Minecraft minecraft, boolean first, Sink sink) {
        long now = Compat.dayTime(minecraft.level) % 24000L;
        if (!first && time >= 0) {
            if (time < NIGHT && now >= NIGHT) {
                sink.fire(Trigger.NIGHT, new HashMap<>());
            } else if (time >= NIGHT && now < NIGHT) {
                sink.fire(Trigger.DAY, new HashMap<>());
            }
        }
        time = now;
        boolean rain = minecraft.level.isRaining();
        if (!first && rain != raining) {
            sink.fire(rain ? Trigger.RAIN_START : Trigger.RAIN_STOP, new HashMap<>());
        }
        raining = rain;
    }
}
