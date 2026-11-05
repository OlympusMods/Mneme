package com.github.olympus.mneme.core.macro;

import java.util.List;
import java.util.Locale;

public enum Trigger {
    KEY(Category.GENERAL, Setting.KEY),
    INTERVAL(Category.GENERAL, Setting.INTERVAL),
    JOIN(Category.GENERAL, Setting.NONE),
    CHAT(Category.CHAT, Setting.CHAT, "message", "source"),
    DEATH(Category.PLAYER, Setting.NONE),
    RESPAWN(Category.PLAYER, Setting.NONE),
    DAMAGE(Category.PLAYER, Setting.NONE, "damage", "health"),
    HEAL(Category.PLAYER, Setting.NONE, "amount", "health"),
    LOW_HEALTH(Category.PLAYER, Setting.AMOUNT, 6, "health"),
    LOW_FOOD(Category.PLAYER, Setting.AMOUNT, 6, "food"),
    LEVEL_UP(Category.PLAYER, Setting.NONE, "level"),
    GAMEMODE(Category.PLAYER, Setting.FILTER, List.of("to"), "from", "to"),
    MOUNT(Category.PLAYER, Setting.FILTER, List.of("vehicle"), "vehicle"),
    DISMOUNT(Category.PLAYER, Setting.FILTER, List.of("vehicle"), "vehicle"),
    ITEM_PICKUP(Category.ITEMS, Setting.FILTER, List.of("item", "name", "id"), "item", "name", "id", "count", "total"),
    ITEM_LOST(Category.ITEMS, Setting.FILTER, List.of("item", "name", "id"), "item", "name", "id", "count", "total"),
    HELD_ITEM(Category.ITEMS, Setting.FILTER, List.of("item", "name", "id"), "item", "name", "id"),
    INVENTORY_FULL(Category.ITEMS, Setting.NONE),
    TRADE(Category.ITEMS, Setting.FILTER, List.of("item", "name", "id"), "item", "name", "id", "count"),
    SCREEN_OPEN(Category.SCREENS, Setting.FILTER, List.of("screen", "title"), "screen", "title"),
    SCREEN_CLOSE(Category.SCREENS, Setting.FILTER, List.of("screen", "title"), "screen", "title"),
    CONTAINER_OPEN(Category.SCREENS, Setting.FILTER, List.of("container"), "container", "slots"),
    CONTAINER_CLOSE(Category.SCREENS, Setting.FILTER, List.of("container"), "container", "slots"),
    DIMENSION(Category.WORLD, Setting.FILTER, List.of("to"), "from", "to"),
    DAY(Category.WORLD, Setting.NONE),
    NIGHT(Category.WORLD, Setting.NONE),
    RAIN_START(Category.WORLD, Setting.NONE),
    RAIN_STOP(Category.WORLD, Setting.NONE);

    public enum Category {
        GENERAL,
        CHAT,
        PLAYER,
        ITEMS,
        SCREENS,
        WORLD
    }

    public enum Setting {
        NONE,
        KEY,
        INTERVAL,
        CHAT,
        FILTER,
        AMOUNT
    }

    private final Category category;
    private final Setting setting;
    private final int defaultAmount;
    private final List<String> filterOn;
    private final List<String> variables;

    Trigger(Category category, Setting setting, String... variables) {
        this(category, setting, 0, List.of(), variables);
    }

    Trigger(Category category, Setting setting, int defaultAmount, String... variables) {
        this(category, setting, defaultAmount, List.of(), variables);
    }

    Trigger(Category category, Setting setting, List<String> filterOn, String... variables) {
        this(category, setting, 0, filterOn, variables);
    }

    Trigger(Category category, Setting setting, int defaultAmount, List<String> filterOn, String... variables) {
        this.category = category;
        this.setting = setting;
        this.defaultAmount = defaultAmount;
        this.filterOn = filterOn;
        this.variables = List.of(variables);
    }

    public Category category() {
        return category;
    }

    public Setting setting() {
        return setting;
    }

    public int defaultAmount() {
        return defaultAmount;
    }

    public List<String> filterOn() {
        return filterOn;
    }

    public List<String> variables() {
        return variables;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }
}
