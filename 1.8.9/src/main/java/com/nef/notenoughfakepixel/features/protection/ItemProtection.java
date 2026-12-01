package com.nef.notenoughfakepixel.features.protection;

import com.nef.notenoughfakepixel.config.gui.Config;
import com.nef.notenoughfakepixel.env.registers.RegisterEvents;
import com.nef.notenoughfakepixel.env.registers.RegisterKeybind;
import com.nef.notenoughfakepixel.events.SlotClickEvent;
import com.nef.notenoughfakepixel.utils.ChatUtils;
import com.nef.notenoughfakepixel.utils.ItemUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.inventory.ContainerChest;
import net.minecraft.inventory.IInventory;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.lwjgl.input.Keyboard;

import java.io.IOException;
import java.util.UUID;

@RegisterEvents
public class ItemProtection {
    private static final ProtectedItemStore STORE = new ProtectedItemStore();
    private static final Minecraft MC = Minecraft.getMinecraft();
    private static final String DROP_ACTION = "drop protected item";
    private static long lastBlockMessage;

    @RegisterKeybind
    public static final KeyBinding PROTECT_KEY = new KeyBinding("Protect Item", Keyboard.KEY_NONE, "NotEnoughFakepixel");

    public static ProtectedItemStore getStore() {
        return STORE;
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        STORE.load();
        if (MC.thePlayer == null) return;
        if (PROTECT_KEY.isPressed()) toggleHoveredItem();
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onSlotClick(SlotClickEvent event) {
        if (blocksClick(event.guiContainer, event.slot, event.slotId, event.clickedButton, event.clickType)) {
            event.setCanceled(true);
        }
    }

    public static boolean blocksDrop(ItemStack stack) {
        if (!enabled() || !isProtected(stack)) return false;
        notifyBlocked(DROP_ACTION);
        return true;
    }

    public static boolean blocksClick(GuiContainer gui, Slot slot, int slotId, int button, int clickType) {
        if (!enabled() || MC.thePlayer == null) return false;
        ItemStack cursor = MC.thePlayer.inventory.getItemStack();
        boolean outsideDrop = slotId == -999 && (clickType == 0 || clickType == 1 || clickType == 4);
        if (slot == null && !outsideDrop && clickType != 5) return false;

        boolean protectedCursor = isProtected(cursor);
        boolean protectedSlot = slot != null && isProtected(slot.getStack());
        if ((outsideDrop && protectedCursor) || (clickType == 4 && protectedSlot)
                || (clickType == 4 && slot != null && protectedCursor)) {
            notifyBlocked(DROP_ACTION);
            return true;
        }

        boolean hotbarSwap = clickType == 2 && button >= 0 && button < 9
                && isProtected(MC.thePlayer.inventory.getStackInSlot(button));
        if (!protectedCursor && !protectedSlot && !hotbarSwap && clickType != 6) return false;
        if (!isDangerousContainer(gui)) return false;

        if (clickType == 2) {
            notifyBlocked("unsafe hotbar swap");
        } else if (clickType == 5 && protectedCursor) {
            notifyBlocked("drag protected item");
        } else if (clickType == 6 && containsProtectedItem(gui)) {
            notifyBlocked("unsafe inventory collect");
        } else if (protectedSlot || protectedCursor) {
            notifyBlocked("unsafe inventory action");
        } else {
            return false;
        }
        return true;
    }

    private static boolean enabled() {
        return Config.feature != null && Config.feature.protection.enabled;
    }

    public static boolean isProtected(ItemStack stack) {
        return STORE.contains(ProtectionUtils.getItemUuid(stack));
    }

    public static boolean toggle(ItemStack stack) {
        UUID uuid = ProtectionUtils.getItemUuid(stack);
        if (uuid == null) return false;
        boolean now;
        try {
            now = STORE.toggle(uuid);
        } catch (IOException error) {
            ChatUtils.notifyChat("§c[NEF] Could not save item protection.");
            return true;
        }
        if (Config.feature.protection.showChatNotifications) {
            ChatUtils.notifyChat(now ? "§a[NEF] Item protected." : "§e[NEF] Item unprotected.");
        }
        return true;
    }

    private void toggleHoveredItem() {
        if (!(MC.currentScreen instanceof GuiContainer)) return;
        Slot slot;
        try {
            slot = ((GuiContainer) MC.currentScreen).getSlotUnderMouse();
        } catch (Throwable ignored) {
            return;
        }
        ItemStack stack = slot == null ? null : slot.getStack();
        if (stack == null) return;
        if (!toggle(stack) && Config.feature.protection.showChatNotifications) {
            ChatUtils.notifyChat("§c[NEF] This item has no SkyBlock UUID and cannot be protected.");
        }
    }

    private static boolean isDangerousContainer(GuiContainer gui) {
        if (gui == null || !(gui.inventorySlots instanceof ContainerChest)) return false;
        ContainerChest chest = (ContainerChest) gui.inventorySlots;
        IInventory inventory = chest.getLowerChestInventory();
        if (inventory == null) return false;
        String title = "";
        try {
            title = ProtectionUtils.cleanText(inventory.getDisplayName().getUnformattedText());
        } catch (RuntimeException ignored) {
        }
        if (title.contains("trading") || title.equals("trade") || title.contains("trade with")
                || title.contains("salvage") || title.contains("sell item") || title.contains("sell offer")
                || title.contains("create auction") || title.contains("create bin") || title.contains("buyback")) {
            return true;
        }

        for (Slot slot : chest.inventorySlots) {
            if (slot == null || slot.inventory != inventory) continue;
            ItemStack stack = slot.getStack();
            if (stack == null) continue;
            String name = ProtectionUtils.cleanText(stack.getDisplayName());
            if (name.equals("sell item") || name.contains("sell offer") || name.contains("buyback")
                    || name.equals("salvage") || name.contains("confirm trade")
                    || name.contains("confirm purchase") || name.contains("confirm sell")) {
                return true;
            }
            for (String line : ItemUtils.getLoreLines(stack)) {
                String lore = ProtectionUtils.cleanText(line);
                if (lore.contains("click to buyback") || lore.contains("click to salvage")
                        || lore.contains("create sell offer") || lore.contains("click to sell")
                        || lore.contains("click to confirm trade")) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean containsProtectedItem(GuiContainer gui) {
        for (Slot slot : gui.inventorySlots.inventorySlots) {
            if (slot != null && isProtected(slot.getStack())) return true;
        }
        return false;
    }

    private static void notifyBlocked(String reason) {
        if (!Config.feature.protection.showChatNotifications) return;
        long now = System.currentTimeMillis();
        if (now - lastBlockMessage < 500L) return;
        lastBlockMessage = now;
        ChatUtils.notifyChat("§c[NEF] Blocked: " + reason + ".");
    }

    public static void renderIndicator(GuiContainer gui, Slot slot) {
        if (!enabled() || !Config.feature.protection.showProtectedStar || !isProtected(slot.getStack())) return;
        int x = slot.xDisplayPosition + 10;
        int y = slot.yDisplayPosition - 1;
        int alpha = Math.max(0, Math.min(255, Math.round(Config.feature.protection.starOpacity * 255f)));
        if (alpha == 0) return;

        GlStateManager.disableLighting();
        GlStateManager.disableDepth();
        gui.mc.fontRendererObj.drawStringWithShadow("★", x, y, (alpha << 24) | 0xFFFFFF);
        GlStateManager.enableDepth();
        GlStateManager.enableLighting();
    }
}
