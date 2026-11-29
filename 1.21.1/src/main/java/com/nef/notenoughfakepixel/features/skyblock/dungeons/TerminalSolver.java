package com.nef.notenoughfakepixel.features.skyblock.dungeons;

import com.nef.notenoughfakepixel.config.ClientConfig;
import com.nef.notenoughfakepixel.env.registers.RegisterInstance;
import com.nef.notenoughfakepixel.utils.ConfigColor;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientWorldEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.GenericContainerScreen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.Formatting;
import net.minecraft.util.Util;
import org.lwjgl.glfw.GLFW;

import java.util.Arrays;
import java.util.BitSet;
import java.util.List;

import static com.nef.notenoughfakepixel.features.skyblock.dungeons.TerminalBoard.COLUMNS;

public final class TerminalSolver implements ClientModInitializer {
    private static final int CELL = 20;
    private static final int TITLE_HEIGHT = 13;
    private static final long CLICK_RESPONSE_MS = 1_000;

    @RegisterInstance
    public static final TerminalSolver INSTANCE = new TerminalSolver();

    private final ConfigColor nextColor = new ConfigColor();
    private final ConfigColor upcomingColor = new ConfigColor();
    private final BitSet received = new BitSet();
    private GenericContainerScreen screen;
    private ClientWorld world;
    private TerminalBoard.Puzzle puzzle;
    private ItemStack[] stacks;
    private long[] pendingClicks;
    private TerminalBoard.Hint[] hints;
    private boolean dirty;

    private TerminalSolver() {}

    @Override
    public void onInitializeClient() {
        ClientWorldEvents.AFTER_CLIENT_WORLD_CHANGE.register((client, newWorld) -> clear());
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (screen != null && !current(client, screen)) clear();
        });
    }

    public void contentsReceived(MinecraftClient client, int syncId, List<ItemStack> contents) {
        if (!accepts(client, syncId) || contents.size() < stacks.length) return;
        for (int slot = 0; slot < stacks.length; slot++) stacks[slot] = contents.get(slot).copy();
        Arrays.fill(pendingClicks, 0);
        received.set(0, stacks.length);
        dirty = true;
    }

    public void slotReceived(MinecraftClient client, int syncId, int slot, ItemStack stack) {
        if (slot < 0 || !accepts(client, syncId) || slot >= stacks.length) return;
        stacks[slot] = stack.copy();
        pendingClicks[slot] = 0;
        received.set(slot);
        dirty = true;
    }

    public boolean blocksClick(MinecraftClient client, int syncId, int slot, SlotActionType action) {
        if (screen == null || screen.getScreenHandler().syncId != syncId || !ready(client, screen) || !boardSlot(slot)
                || !ClientConfig.configuration().dungeons.terminals.dungeonsPreventMissclicks) return false;
        if (TerminalBoard.control(stacks[slot])) return false;
        return hints[slot] != TerminalBoard.Hint.NEXT
                || (action != SlotActionType.PICKUP && action != SlotActionType.QUICK_MOVE);
    }

    public boolean hidesSlot(MinecraftClient client, HandledScreen<?> menu, Slot slot) {
        return menu == screen && boardSlot(slot.id) && ready(client, menu) && hide(slot.id);
    }

    public boolean hidesTooltip(MinecraftClient client, HandledScreen<?> menu, Slot slot) {
        return slot != null && menu == client.currentScreen && menu instanceof GenericContainerScreen chest
                && slot.id >= 0 && slot.id < chest.getScreenHandler().getInventory().size()
                && DungeonContext.floorSeven()
                && ClientConfig.configuration().dungeons.terminals.dungeonsHideTooltips
                && TerminalBoard.puzzle(title(chest)) != null;
    }

    public void renderHints(MinecraftClient client, HandledScreen<?> menu, DrawContext context, int left, int top) {
        if (!ready(client, menu)) return;
        context.draw();
        int next = nextColor.resolve(ClientConfig.configuration().dungeons.terminals.dungeonsCorrectColor);
        int upcoming = upcomingColor.resolve(ClientConfig.configuration().dungeons.terminals.dungeonsAlternativeColor);
        for (int slot = 0; slot < hints.length; slot++) {
            Slot cell = menu.getScreenHandler().getSlot(slot);
            drawHint(context, hints[slot], left + cell.x, top + cell.y, next, upcoming);
        }
        context.draw();
    }

    public boolean renderCustom(MinecraftClient client, GenericContainerScreen menu, DrawContext context, int mouseX, int mouseY) {
        if (!custom(client, menu)) return false;

        var layout = layout(menu);
        var matrices = context.getMatrices();
        var font = client.textRenderer;
        int hovered = layout.slotAt(mouseX, mouseY);
        var config = ClientConfig.configuration().dungeons.terminals;
        boolean solved = ready(client, menu);
        int next = solved ? nextColor.resolve(config.dungeonsCorrectColor) : 0;
        int upcoming = solved ? upcomingColor.resolve(config.dungeonsAlternativeColor) : 0;
        long now = Util.getMeasuringTimeMs();
        context.fill(0, 0, menu.width, menu.height, 0x90000000);
        matrices.push();
        try {
            matrices.translate(layout.left(), layout.top(), 0);
            matrices.scale(layout.scale(), layout.scale(), 1);
            int width = COLUMNS * CELL;
            context.fill(-3, -TITLE_HEIGHT, width + 3, layout.rows() * CELL + 3, 0xEE17191D);
            context.drawCenteredTextWithShadow(font, menu.getTitle(), width / 2, -10, 0xFFFFFFFF);
            for (int slot = 0; slot < stacks.length; slot++) {
                int x = (slot % COLUMNS) * CELL + 2;
                int y = (slot / COLUMNS) * CELL + 2;
                boolean visible = visibleCell(slot, solved);
                int background = visible && slot == hovered ? 0xFF454B57 : 0xFF292D35;
                if (visible && waitingForSlot(slot, now)) background = 0xFF3A465C;
                context.fill(x - 1, y - 1, x + 17, y + 17, background);
                if (!visible) continue;
                context.drawItem(stacks[slot], x, y);
                context.drawItemInSlot(font, stacks[slot], x, y);
            }
            context.draw();
            if (solved) {
                for (int slot = 0; slot < hints.length; slot++) {
                    drawHint(context, hints[slot], (slot % COLUMNS) * CELL + 2, (slot / COLUMNS) * CELL + 2, next, upcoming);
                }
                context.draw();
            }
        } finally {
            matrices.pop();
        }
        if (boardSlot(hovered) && visibleCell(hovered, solved) && !config.dungeonsHideTooltips) {
            context.drawItemTooltip(font, stacks[hovered], mouseX, mouseY);
        }
        return true;
    }

    public boolean customClick(MinecraftClient client, HandledScreen<?> menu, double mouseX, double mouseY, int button) {
        if (!custom(client, menu)) return false;
        int slot = layout(screen).slotAt(mouseX, mouseY);
        long now = Util.getMeasuringTimeMs();
        if (boardSlot(slot) && visibleCell(slot, ready(client, menu)) && !waitingForSlot(slot, now)
                && (button == GLFW.GLFW_MOUSE_BUTTON_LEFT || button == GLFW.GLFW_MOUSE_BUTTON_RIGHT)
                && client.interactionManager != null && screen.getScreenHandler().getCursorStack().isEmpty()) {
            var action = SlotActionType.PICKUP;
            int syncId = screen.getScreenHandler().syncId;
            if (!blocksClick(client, syncId, slot, action)) {
                // Fakepixel's terminal buttons use the legacy middle pickup, which leaves the local cursor alone.
                pendingClicks[slot] = now + CLICK_RESPONSE_MS;
                client.interactionManager.clickSlot(syncId, slot, GLFW.GLFW_MOUSE_BUTTON_MIDDLE, action, client.player);
            }
        }
        return true;
    }

    public boolean custom(MinecraftClient client, HandledScreen<?> menu) {
        var config = ClientConfig.configuration().dungeons.terminals;
        return config.dungeonsCustomTerminalGui && boardReady(client, menu) && puzzle.type().customGui(config);
    }

    private boolean ready(MinecraftClient client, HandledScreen<?> menu) {
        if (!boardReady(client, menu)
                || !puzzle.type().enabled(ClientConfig.configuration().dungeons.terminals)) return false;
        if (dirty) {
            hints = TerminalBoard.solve(puzzle, stacks);
            dirty = false;
        }
        return hints != null;
    }

    private boolean boardReady(MinecraftClient client, HandledScreen<?> menu) {
        return screen != null && menu == screen && current(client, screen) && DungeonContext.floorSeven()
                && received.cardinality() == stacks.length;
    }

    private boolean current(MinecraftClient client, GenericContainerScreen menu) {
        return world == client.world && client.currentScreen == menu && client.player != null
                && client.player.currentScreenHandler == menu.getScreenHandler();
    }

    private boolean accepts(MinecraftClient client, int syncId) {
        if (syncId <= 0 || client.world == null || client.player == null
                || !(client.currentScreen instanceof GenericContainerScreen menu)
                || menu.getScreenHandler() != client.player.currentScreenHandler || menu.getScreenHandler().syncId != syncId) return false;
        if (screen == menu && world == client.world) return true;

        TerminalBoard.Puzzle opened = TerminalBoard.puzzle(title(menu));
        if (opened == null) return false;
        clear();
        screen = menu;
        world = client.world;
        puzzle = opened;
        stacks = new ItemStack[menu.getScreenHandler().getInventory().size()];
        pendingClicks = new long[stacks.length];
        Arrays.fill(stacks, ItemStack.EMPTY);
        return true;
    }

    private void clear() {
        screen = null;
        world = null;
        puzzle = null;
        stacks = null;
        pendingClicks = null;
        hints = null;
        received.clear();
        dirty = false;
    }

    private boolean boardSlot(int slot) {
        return stacks != null && slot >= 0 && slot < stacks.length;
    }

    private boolean hide(int slot) {
        return ClientConfig.configuration().dungeons.terminals.dungeonsTerminalHideIncorrect
                && hints[slot] == TerminalBoard.Hint.NONE && !TerminalBoard.control(stacks[slot]);
    }

    private boolean visibleCell(int slot, boolean solved) {
        return !stacks[slot].isEmpty() && !TerminalBoard.background(stacks[slot]) && (!solved || !hide(slot));
    }

    private boolean waitingForSlot(int slot, long now) {
        return pendingClicks[slot] != 0 && now < pendingClicks[slot];
    }

    private static String title(GenericContainerScreen menu) {
        return Formatting.strip(menu.getTitle().getString()).strip();
    }

    private static void drawHint(DrawContext context, TerminalBoard.Hint hint, int x, int y, int next, int upcoming) {
        int color = switch (hint) {
            case NEXT -> next;
            case UPCOMING -> upcoming;
            case PATH -> 0xA0FFFFFF;
            case NONE -> 0;
        };
        if ((color >>> 24) == 0) return;
        var layer = RenderLayer.getGuiOverlay();
        context.fill(layer, x, y, x + 16, y + 1, color);
        context.fill(layer, x, y + 15, x + 16, y + 16, color);
        context.fill(layer, x, y + 1, x + 1, y + 15, color);
        context.fill(layer, x + 15, y + 1, x + 16, y + 15, color);
    }

    private static Layout layout(GenericContainerScreen menu) {
        int rows = menu.getScreenHandler().getRows();
        float setting = ClientConfig.configuration().dungeons.terminals.dungeonsTerminalsScale;
        float requested = Float.isFinite(setting) ? Math.clamp(setting, 1.0F, 5.0F) : 1.0F;
        float available = Math.min((menu.width - 10) / (float) (COLUMNS * CELL + 6),
                (menu.height - 10) / (float) (rows * CELL + TITLE_HEIGHT + 3));
        float scale = Math.max(0.25F, Math.min(requested, available));
        return new Layout((menu.width - COLUMNS * CELL * scale) / 2,
                (menu.height - (rows * CELL - TITLE_HEIGHT) * scale) / 2, scale, rows);
    }

    private record Layout(float left, float top, float scale, int rows) {
        int slotAt(double mouseX, double mouseY) {
            double x = (mouseX - left) / scale;
            double y = (mouseY - top) / scale;
            if (x < 0 || y < 0 || x >= COLUMNS * CELL || y >= rows * CELL) return -1;
            return ((int) y / CELL) * COLUMNS + (int) x / CELL;
        }
    }
}
