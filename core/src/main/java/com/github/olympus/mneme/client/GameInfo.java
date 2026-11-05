package com.github.olympus.mneme.client;

import com.github.olympus.mneme.core.macro.Env;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

public final class GameInfo {
    private GameInfo() {
    }

    public static String coordinates() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.level == null) {
            return null;
        }
        return minecraft.player.getBlockX() + " " + minecraft.player.getBlockY() + " "
                + minecraft.player.getBlockZ() + " (" + dimension(minecraft) + ")";
    }

    public static String dimension(Minecraft minecraft) {
        return minecraft.level == null ? "" : Compat.dimension(minecraft.level);
    }

    public static String mode(LocalPlayer player) {
        if (player.isSpectator()) {
            return "spectator";
        }
        if (player.isCreative()) {
            return "creative";
        }
        return player.getAbilities().mayBuild ? "survival" : "adventure";
    }

    public static int freeSlots(LocalPlayer player) {
        Inventory inventory = player.getInventory();
        int free = 0;
        for (int i = 0; i < 36; i++) {
            if (inventory.getItem(i).isEmpty()) {
                free++;
            }
        }
        return free;
    }

    public static int count(LocalPlayer player, String wanted) {
        Inventory inventory = player.getInventory();
        int total = 0;
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (ItemInfo.matches(stack, wanted)) {
                total += stack.getCount();
            }
        }
        return total;
    }

    public static Env env(Minecraft minecraft) {
        return new Env() {
            @Override
            public Object lookup(String name) {
                return value(minecraft, name);
            }

            @Override
            public Object call(String name, List<Object> args) {
                if (minecraft.player != null && name.equals("count") && !args.isEmpty()) {
                    return (double) count(minecraft.player, String.valueOf(args.get(0)));
                }
                return null;
            }
        };
    }

    private static Object value(Minecraft minecraft, String name) {
        LocalPlayer player = minecraft.player;
        Level level = minecraft.level;
        if (player == null || level == null) {
            return null;
        }
        return switch (name) {
            case "x" -> (double) player.getBlockX();
            case "y" -> (double) player.getBlockY();
            case "z" -> (double) player.getBlockZ();
            case "dimension" -> dimension(minecraft);
            case "player" -> player.getName().getString();
            case "health" -> (double) player.getHealth();
            case "food" -> (double) player.getFoodData().getFoodLevel();
            case "armor" -> (double) player.getArmorValue();
            case "air" -> (double) player.getAirSupply();
            case "level" -> (double) player.experienceLevel;
            case "gamemode" -> mode(player);
            case "time" -> (double) (Compat.dayTime(level) % 24000L);
            case "day" -> (double) (Compat.dayTime(level) / 24000L);
            case "raining" -> level.isRaining();
            case "thundering" -> level.isThundering();
            case "sneaking" -> player.isShiftKeyDown();
            case "sprinting" -> player.isSprinting();
            case "flying" -> player.getAbilities().flying;
            case "swimming" -> player.isSwimming();
            case "underwater" -> player.isUnderWater();
            case "riding" -> player.getVehicle() != null;
            case "yaw" -> (double) player.getYRot();
            case "pitch" -> (double) player.getXRot();
            case "held" -> ItemInfo.id(player.getMainHandItem());
            case "held_count" -> (double) player.getMainHandItem().getCount();
            case "offhand" -> ItemInfo.id(player.getOffhandItem());
            case "free_slots" -> (double) freeSlots(player);
            case "players" -> minecraft.getConnection() == null ? 1.0
                    : (double) minecraft.getConnection().getOnlinePlayers().size();
            case "server" -> minecraft.getCurrentServer() == null ? "singleplayer" : minecraft.getCurrentServer().ip;
            default -> null;
        };
    }
}
