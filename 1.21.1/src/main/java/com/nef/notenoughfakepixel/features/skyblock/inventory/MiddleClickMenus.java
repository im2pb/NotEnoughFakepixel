package com.nef.notenoughfakepixel.features.skyblock.inventory;

import com.nef.notenoughfakepixel.config.ClientConfig;
import com.nef.notenoughfakepixel.serverdata.SkyblockData;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ingame.GenericContainerScreen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.Formatting;
import org.lwjgl.glfw.GLFW;

import java.util.Locale;
import java.util.Set;

public final class MiddleClickMenus {
    private static final Set<String> MENUS = Set.of("skyblock menu", "chronomatron", "experiment over", "ultrasequencer",
            "superpairs", "coop bank account", "booster cookie", "pets", "storage", "your museum", "museum",
            "settings", "autopet", "quest log", "trades", "profiles");
    private static final Set<String> BUTTONS = Set.of("go back", "close", "enable favorites", "disable favorites", "click me");

    private MiddleClickMenus() {}

    public static int mouseButton(MinecraftClient client, HandledScreen<?> screen, int syncId, int slot, int button,
                                  SlotActionType action) {
        if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT || action != SlotActionType.PICKUP
                || !SkyblockData.isSkyblock() || !ClientConfig.configuration().qol.qolMiddleClickChests
                || client.player == null || client.currentScreen != screen || !(screen instanceof GenericContainerScreen menu)) return button;

        var handler = menu.getScreenHandler();
        if (handler != client.player.currentScreenHandler || syncId != handler.syncId || !handler.getCursorStack().isEmpty()
                || slot < 0 || slot >= handler.getInventory().size()) return button;

        var stack = handler.getSlot(slot).getStack();
        // A pickup with button 2 is the 1.8.9 menu click. The creative clone action is different.
        return qualifies(menu.getTitle().getString(), stack) ? GLFW.GLFW_MOUSE_BUTTON_MIDDLE : button;
    }

    static boolean qualifies(String title, ItemStack stack) {
        if (stack.isEmpty()) return false;
        String menu = plain(title);
        if (MENUS.stream().anyMatch(name -> menu.equals(name) || menu.startsWith(name + " (")
                || menu.startsWith(name + " [") || menu.startsWith(name + " - "))) return true;

        String text = plain(stack.getName().getString());
        if (BUTTONS.contains(text) || text.startsWith("go back to ") || PagedMenuScan.navigation(stack) != null) return true;
        if (stack.isOf(Items.BLACK_STAINED_GLASS_PANE) && text.isBlank()) return true;
        return menu.startsWith("chocolate factory") && (text.contains("chocolate") || text.contains("rabbit"));
    }

    private static String plain(String text) {
        return Formatting.strip(text).strip().toLowerCase(Locale.ROOT);
    }
}
