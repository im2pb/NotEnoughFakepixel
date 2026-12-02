package com.nef.notenoughfakepixel.features.protection;

import com.mojang.brigadier.CommandDispatcher;
import com.nef.notenoughfakepixel.config.ClientConfig;
import com.nef.notenoughfakepixel.env.registers.RegisterCommand;
import com.nef.notenoughfakepixel.env.registers.RegisterEvents;
import com.nef.notenoughfakepixel.mixin.HandledScreenAccessor;
import com.nef.notenoughfakepixel.platform.GuiMatrix;
import com.nef.notenoughfakepixel.platform.ScreenInput;
import com.nef.notenoughfakepixel.utils.Logger;
import com.nef.notenoughfakepixel.utils.SkyblockItemData;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.GenericContainerScreen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.command.CommandRegistryAccess;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.Formatting;

import java.io.IOException;
import java.util.Locale;
import java.util.UUID;

import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.literal;

@RegisterEvents
@RegisterCommand
public final class ItemProtection implements ClientModInitializer, ClientCommandRegistrationCallback {
    private static final ProtectedItemStore STORE = new ProtectedItemStore();
    private static final String DROP = "drop protected item";
    private static long lastBlocked;

    @Override
    public void onInitializeClient() {
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if (!(screen instanceof HandledScreen<?>)) return;
            ScreenInput.allowKeyPress(screen, (ignored, key, scan, mods) -> {
                var settings = ClientConfig.configuration().protection;
                if (!settings.enabled || key != settings.protectKey) return true;
                var window = client.getWindow();
                Slot slot = ((HandledScreenAccessor) screen).nef$slotAt(
                        client.mouse.getX() * window.getScaledWidth() / window.getWidth(),
                        client.mouse.getY() * window.getScaledHeight() / window.getHeight());
                if (slot != null && slot.hasStack()) toggle(slot.getStack());
                return false;
            });
        });
    }

    @Override
    public void register(CommandDispatcher<FabricClientCommandSource> dispatcher, CommandRegistryAccess access) {
        var command = dispatcher.register(literal("nefprotect")
                .executes(ctx -> toggle(ctx.getSource().getPlayer().getMainHandStack()))
                .then(literal("list").executes(ctx -> {
                    var ids = STORE.snapshot();
                    Logger.feedback("Protected items: " + ids.size());
                    ids.stream().sorted().forEach(Logger::feedback);
                    return 1;
                }))
                .then(literal("clear").executes(ctx -> {
                    try {
                        STORE.clear();
                        Logger.feedback("Protected item list cleared.");
                        return 1;
                    } catch (IOException error) {
                        Logger.feedbackError("Could not save item protection.");
                        return 0;
                    }
                })));
        dispatcher.register(literal("protectitem")
                .executes(ctx -> toggle(ctx.getSource().getPlayer().getMainHandStack())).redirect(command));
    }

    private static int toggle(ItemStack stack) {
        UUID id = uuid(stack);
        if (id == null) {
            Logger.feedbackError("This item has no SkyBlock UUID and cannot be protected.");
            return 0;
        }
        try {
            boolean protectedNow = STORE.toggle(id);
            if (ClientConfig.configuration().protection.showChatNotifications) {
                Logger.feedback(protectedNow ? "Item protected." : "Item unprotected.");
            }
            return 1;
        } catch (IOException error) {
            Logger.feedbackError("Could not save item protection.");
            return 0;
        }
    }

    public static boolean blocksDrop(ItemStack stack) {
        return ClientConfig.configuration().protection.enabled && protectedItem(stack) && block(DROP);
    }

    public static boolean blocksClick(MinecraftClient client, int syncId, int slotId, int button, SlotActionType action) {
        if (!ClientConfig.configuration().protection.enabled || client.player == null) return false;
        var handler = client.player.currentScreenHandler;
        if (handler.syncId != syncId) return false;

        Slot slot = slotId >= 0 && slotId < handler.slots.size() ? handler.getSlot(slotId) : null;
        ItemStack clicked = slot == null ? ItemStack.EMPTY : slot.getStack();
        boolean outside = slotId == -999;
        boolean cursor = protectedItem(handler.getCursorStack());
        boolean selected = protectedItem(clicked);
        if ((outside && cursor && (action == SlotActionType.PICKUP || action == SlotActionType.THROW))
                || (action == SlotActionType.THROW && (selected || (slot != null && cursor)))) return block(DROP);

        if (!(client.currentScreen instanceof GenericContainerScreen screen)) return false;
        boolean hotbar = action == SlotActionType.SWAP && ((button >= 0 && button < 9
                && protectedItem(client.player.getInventory().getStack(button)))
                || (button == 40 && protectedItem(client.player.getOffHandStack())));
        boolean serverAction = slot != null && slot.inventory != client.player.getInventory() && actionButton(clicked);
        if (!selected && !cursor && !hotbar && !serverAction && action != SlotActionType.PICKUP_ALL) return false;
        if (!dangerous(screen)) return false;

        if (action == SlotActionType.PICKUP_ALL && handler.slots.stream().anyMatch(s -> protectedItem(s.getStack()))) {
            return block("unsafe inventory collect");
        }
        if (serverAction && handler.slots.stream().anyMatch(s -> s.inventory != client.player.getInventory()
                && protectedItem(s.getStack()))) return block("unsafe inventory action");
        if (selected || cursor || hotbar) {
            return block(switch (action) {
                case SWAP -> "unsafe hotbar swap";
                case QUICK_CRAFT -> "drag protected item";
                default -> "unsafe inventory action";
            });
        }
        return false;
    }

    private static boolean dangerous(GenericContainerScreen screen) {
        String title = clean(screen.getTitle().getString());
        if (title.contains("trading") || title.equals("trade") || title.contains("trade with")
                || title.contains("salvage") || title.contains("sell item") || title.contains("sell offer")
                || title.contains("create auction") || title.contains("create bin") || title.contains("buyback")) {
            return true;
        }

        var handler = screen.getScreenHandler();
        for (int i = 0; i < handler.getRows() * 9; i++) {
            if (actionButton(handler.getSlot(i).getStack())) return true;
        }
        return false;
    }

    private static boolean actionButton(ItemStack stack) {
        if (stack.isEmpty()) return false;
        String name = clean(stack.getName().getString());
        if (name.equals("sell item") || name.contains("sell offer") || name.contains("buyback")
                || name.equals("salvage") || name.contains("confirm trade") || name.contains("confirm purchase")
                || name.contains("confirm sell") || name.contains("salvage items")) return true;
        var lore = stack.get(DataComponentTypes.LORE);
        if (lore == null) return false;
        return lore.lines().stream().map(line -> clean(line.getString())).anyMatch(line ->
                line.contains("click to buyback") || line.contains("click to salvage")
                || line.contains("create sell offer") || line.contains("click to sell")
                || line.contains("click to confirm trade"));
    }

    private static String clean(String input) {
        return Formatting.strip(input).strip().toLowerCase(Locale.ROOT);
    }

    private static boolean protectedItem(ItemStack stack) {
        return STORE.contains(uuid(stack));
    }

    private static UUID uuid(ItemStack stack) {
        if (stack.isEmpty()) return null;
        String id = SkyblockItemData.attribute(stack, "uuid");
        if (id.isEmpty()) id = SkyblockItemData.attribute(stack, "UUID");
        if (id.isEmpty()) return null;
        try {
            return UUID.fromString(id);
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    private static boolean block(String reason) {
        long now = System.nanoTime();
        if (ClientConfig.configuration().protection.showChatNotifications && (lastBlocked == 0
                || now - lastBlocked >= 500_000_000L)) {
            Logger.feedbackError("Blocked: " + reason + ".");
            lastBlocked = now;
        }
        return true;
    }


    public static void renderIndicators(DrawContext context, HandledScreen<?> screen) {
        var settings = ClientConfig.configuration().protection;
        if (!settings.enabled || !settings.showProtectedStar || STORE.isEmpty()) return;
        int alpha = Math.clamp(Math.round(settings.starOpacity * 255f), 0, 255);
        if (alpha < 4) return;

        var accessor = (HandledScreenAccessor) screen;
        var matrices = new GuiMatrix(context);
        boolean layerStarted = false;
        var font = MinecraftClient.getInstance().textRenderer;
        try {
            for (Slot slot : screen.getScreenHandler().slots) {
                if (!slot.isEnabled() || !protectedItem(slot.getStack())) continue;
                if (!layerStarted) {
                    matrices.push();
                    layerStarted = true;
                    matrices.translate(accessor.nef$left(), accessor.nef$top(), 250);
                }
                context.drawTextWithShadow(font, "★", slot.x + 10, slot.y - 1, alpha << 24 | 0xFFFFFF);
            }
        } finally {
            if (layerStarted) matrices.pop();
        }
    }
}
