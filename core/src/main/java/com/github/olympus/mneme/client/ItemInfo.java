package com.github.olympus.mneme.client;

import java.util.Locale;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;

public final class ItemInfo {
    private ItemInfo() {
    }

    public static String fullId(ItemStack stack) {
        return BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
    }

    public static String id(ItemStack stack) {
        String full = fullId(stack);
        int colon = full.indexOf(':');
        return colon < 0 ? full : full.substring(colon + 1);
    }

    public static String name(ItemStack stack) {
        return stack.isEmpty() ? "" : stack.getHoverName().getString();
    }

    public static boolean matches(ItemStack stack, String wanted) {
        if (stack.isEmpty() || wanted.isBlank()) {
            return false;
        }
        String lower = wanted.strip().toLowerCase(Locale.ROOT);
        return id(stack).equals(lower) || fullId(stack).equals(lower) || name(stack).toLowerCase(Locale.ROOT).equals(lower);
    }
}
