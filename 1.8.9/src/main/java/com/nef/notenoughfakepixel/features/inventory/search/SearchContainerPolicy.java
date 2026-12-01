package com.nef.notenoughfakepixel.features.inventory.search;

import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.inventory.GuiChest;
import net.minecraft.client.gui.inventory.GuiInventory;
import net.minecraft.inventory.ContainerChest;
import net.minecraft.inventory.IInventory;
import net.minecraft.util.IChatComponent;

import java.util.Locale;
import java.util.regex.Pattern;

public final class SearchContainerPolicy {

    public enum Kind {
        NONE,
        PLAYER_INVENTORY,
        STORAGE,
        ITEM_LIST,
        VANILLA_CHEST
    }

    private static final Pattern TITLE_SEPARATORS = Pattern.compile("[^a-z0-9]+");
    private static final Pattern NUMBERED_PAGE = Pattern.compile("(?:item list|storage) (?:page )?[0-9]+(?: [0-9]+)?");
    private static final String[] INTERACTIVE_MENU_MARKERS = {
            "auction", "bazaar", "shop", "menu", "confirm", "confirmation", "select", "selection", "choose",
            "upgrade", "pet", "pets", "wardrobe", "accessory", "accessories", "reforge", "enchant", "salvage",
            "collection", "collections", "slayer", "dungeon", "dungeons", "party", "profile", "quest", "quests",
            "experiment", "experimentation", "rune", "essence", "kuudra", "museum", "npc", "click", "teleport",
            "warp", "travel", "buy", "sell", "manage", "recipe", "craft", "abiphone", "chocolate", "composter",
            "garden", "community", "trade", "bestiary", "reward", "rewards", "settings", "options", "terminal", "terminals"
    };

    private SearchContainerPolicy() {}

    public static Kind resolve(GuiScreen screen) {
        if (screen instanceof GuiInventory) return Kind.PLAYER_INVENTORY;
        if (!(screen instanceof GuiChest)) return Kind.NONE;

        try {
            GuiChest chest = (GuiChest) screen;
            if (!(chest.inventorySlots instanceof ContainerChest)) return Kind.NONE;
            ContainerChest container = (ContainerChest) chest.inventorySlots;
            IInventory inventory = container.getLowerChestInventory();
            IChatComponent displayName = inventory == null ? null : inventory.getDisplayName();
            if (displayName == null) return Kind.NONE;
            return classifyTitle(displayName.getUnformattedText());
        } catch (RuntimeException ignored) {
            return Kind.NONE;
        }
    }

    static Kind classifyTitle(String rawTitle) {
        String title = normalizeTitle(rawTitle);
        if (title.isEmpty()) return Kind.NONE;

        String padded = " " + title + " ";
        for (String marker : INTERACTIVE_MENU_MARKERS) {
            if (containsTerm(padded, marker)) return Kind.NONE;
        }

        if (title.equals("item list")) return Kind.ITEM_LIST;
        if (NUMBERED_PAGE.matcher(title).matches()) {
            return title.startsWith("item list") ? Kind.ITEM_LIST : Kind.STORAGE;
        }
        if (containsTerm(padded, "ender chest") || containsTerm(padded, "vault")
                || containsTerm(padded, "backpack")) {
            return Kind.STORAGE;
        }

        if (title.equals("chest") || title.equals("large chest")
                || title.equals("trapped chest") || title.equals("barrel")) {
            return Kind.VANILLA_CHEST;
        }
        return Kind.NONE;
    }

    private static boolean containsTerm(String paddedTitle, String term) {
        return paddedTitle.contains(" " + term + " ");
    }

    private static String normalizeTitle(String rawTitle) {
        if (rawTitle == null || rawTitle.isEmpty()) return "";
        StringBuilder clean = new StringBuilder(rawTitle.length());
        for (int i = 0; i < rawTitle.length(); i++) {
            char c = rawTitle.charAt(i);
            if (c == '\u00a7' && i + 1 < rawTitle.length()) {
                i++;
                continue;
            }
            clean.append(c);
        }

        return TITLE_SEPARATORS.matcher(clean.toString().toLowerCase(Locale.ROOT)).replaceAll(" ").trim();
    }
}
