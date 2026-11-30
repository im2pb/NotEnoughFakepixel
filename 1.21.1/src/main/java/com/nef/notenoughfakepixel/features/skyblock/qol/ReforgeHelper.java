package com.nef.notenoughfakepixel.features.skyblock.qol;

import com.nef.notenoughfakepixel.config.ClientConfig;
import com.nef.notenoughfakepixel.env.registers.RegisterEvents;
import com.nef.notenoughfakepixel.mixin.HandledScreenAccessor;
import com.nef.notenoughfakepixel.serverdata.SkyblockData;
import com.nef.notenoughfakepixel.utils.SkyblockItemData;
import com.nef.notenoughfakepixel.utils.ModSounds;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ingame.GenericContainerScreen;
import net.minecraft.client.gui.tooltip.Tooltip;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import org.lwjgl.glfw.GLFW;

import java.util.Arrays;
import java.util.Locale;
import java.util.stream.Collectors;

@RegisterEvents
public final class ReforgeHelper implements ClientModInitializer {
    private static final String TITLE = "Reforge Item";
    private static final int ITEM_SLOT = 13;
    private static final int REROLL_SLOT = 22;
    private static String target = "";

    @Override
    public void onInitializeClient() {
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if (screen instanceof GenericContainerScreen menu && isActive(menu)) addTargetField(client, menu, width);
        });
    }

    private static void addTargetField(MinecraftClient client, GenericContainerScreen menu, int width) {
        var bounds = (HandledScreenAccessor) menu;
        int left = bounds.nef$left();
        int top = bounds.nef$top();
        int right = left + bounds.nef$backgroundWidth();
        int fieldWidth = 100;
        boolean inHeader = left < fieldWidth + 8 && width - right < fieldWidth + 8;
        int x = inHeader ? right - fieldWidth - 5 : (left >= fieldWidth + 8 ? left - fieldWidth - 6 : right + 6);
        int y = top + (inHeader ? 3 : 67);
        int statusX = inHeader ? left + 8 : x;
        int statusY = top + (inHeader ? 42 : 54);
        int statusWidth = inHeader ? 68 : fieldWidth;

        var field = new TextFieldWidget(client.textRenderer, x, y, fieldWidth, inHeader ? 13 : 18, Text.literal("Target reforge"));
        field.setMaxLength(50);
        field.setText(target);
        field.setChangedListener(value -> target = value);
        field.setPlaceholder(Text.literal("Target reforge"));
        field.setTooltip(Tooltip.of(Text.literal("Type the reforge to keep. Clear the field to allow rerolls again.")));
        Screens.getButtons(menu).add(field);

        ScreenKeyboardEvents.allowKeyPress(menu).register((screen, key, scanCode, modifiers) -> {
            if (!field.isFocused() || key == GLFW.GLFW_KEY_ESCAPE || key == GLFW.GLFW_KEY_TAB) return true;
            if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) screen.setFocused(null);
            else field.keyPressed(key, scanCode, modifiers);
            return false;
        });
        ScreenMouseEvents.beforeMouseClick(menu).register((screen, mouseX, mouseY, button) -> {
            if (field.isFocused() && !field.isMouseOver(mouseX, mouseY)) screen.setFocused(null);
        });
        ScreenEvents.afterRender(menu).register((screen, context, mouseX, mouseY, tickDelta) -> {
            var stack = menu.getScreenHandler().getSlot(ITEM_SLOT).getStack();
            if (stack.isEmpty()) return;
            Modifier modifier = modifier(stack);
            boolean locked = modifier != null && modifier.matches(target);
            String label = modifier == null ? "No reforge" : (locked ? "Locked " : "") + modifier.name();
            context.drawTextWithShadow(client.textRenderer, client.textRenderer.trimToWidth(label, statusWidth),
                    statusX, statusY, locked ? 0xFFFF6868 : 0xFFFFFF55);
        });
    }

    public static boolean blocksClick(MinecraftClient client, int syncId, int slotId) {
        if (slotId != REROLL_SLOT || target.isBlank() || client.player == null
                || !(client.currentScreen instanceof GenericContainerScreen menu) || !isActive(menu)) return false;

        var handler = menu.getScreenHandler();
        if (handler.syncId != syncId || handler != client.player.currentScreenHandler) return false;
        ItemStack button = handler.getSlot(REROLL_SLOT).getStack();
        if (!button.isOf(Items.ANVIL) || !TITLE.equals(plain(button.getName()))) return false;

        Modifier modifier = modifier(handler.getSlot(ITEM_SLOT).getStack());
        if (modifier == null || !modifier.matches(target)) return false;
        ModSounds.play(client, PositionedSoundInstance.master(SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP, 0.1F));
        return true;
    }

    private static boolean isActive(GenericContainerScreen menu) {
        return SkyblockData.isSkyblock() && ClientConfig.configuration().qol.qolReforgeHelper
                && menu.getScreenHandler().getInventory().size() > REROLL_SLOT && TITLE.equals(plain(menu.getTitle()));
    }

    static Modifier modifier(ItemStack stack) {
        String id = normalize(SkyblockItemData.modifier(stack));
        if (id.isEmpty() || id.equals("none")) return null;
        String title = plain(stack.getName());
        if (id.equals("wise") && title.startsWith("Very Wise Dragon ")) return new Modifier(id, "Very");
        if (id.equals("perfect") && title.startsWith("Absolutely Perfect ")) return new Modifier(id, "Absolutely");
        String label = Arrays.stream(id.split(" ")).map(word -> Character.toUpperCase(word.charAt(0)) + word.substring(1))
                .collect(Collectors.joining(" "));
        return new Modifier(id, label);
    }

    private static String plain(Text text) {
        return Formatting.strip(text.getString()).strip();
    }

    private static String normalize(String value) {
        return value.toLowerCase(Locale.ROOT).replace('_', ' ').replace('-', ' ').strip().replaceAll("\\s+", " ");
    }

    record Modifier(String id, String name) {
        boolean matches(String target) {
            String query = normalize(target);
            return !query.isEmpty() && (id.contains(query) || normalize(name).contains(query));
        }
    }
}
