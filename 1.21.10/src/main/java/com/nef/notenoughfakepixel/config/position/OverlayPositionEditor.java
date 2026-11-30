package com.nef.notenoughfakepixel.config.position;

import net.minecraft.client.gui.Click;
import net.minecraft.client.input.KeyInput;
import com.nef.notenoughfakepixel.platform.GuiMatrix;
import com.nef.notenoughfakepixel.config.ClientConfig;
import com.nef.notenoughfakepixel.config.position.OverlayLayout.Bounds;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

public final class OverlayPositionEditor extends Screen {
    private final Screen parent;
    private final List<Entry> entries;
    private Entry selected;
    private boolean dragging;
    private double grabX;
    private double grabY;

    public static void open(String title, Position position, OverlayLayout layout,
                            BiConsumer<DrawContext, Bounds> drawPreview, Consumer<Position> updatePosition) {
        open(title, List.of(new Preview(position, layout, drawPreview, updatePosition)));
    }

    public static void open(String title, List<Preview> previews) {
        MinecraftClient client = MinecraftClient.getInstance();
        client.setScreen(new OverlayPositionEditor(client.currentScreen, title, previews));
    }

    private OverlayPositionEditor(Screen parent, String title, List<Preview> previews) {
        super(Text.literal(title + (previews.size() == 1 ? " Position" : " Positions")));
        this.parent = parent;
        entries = previews.stream().map(Entry::new).toList();
        selected = entries.getFirst();
    }

    @Override
    protected void init() {
        dragging = false;
        addDrawableChild(ButtonWidget.builder(Text.translatable("gui.done"), button -> close())
                .dimensions(width / 2 - 40, height - 28, 80, 20).build());
    }

    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
        // Leave the HUD and world visible for positioning the overlay.
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        for (var entry : entries) {
            Bounds bounds = bounds(entry);
            int color = entry == selected || entries.size() == 1 ? 0xFFAAAAAA : 0x80666666;
            GuiMatrix.border(context, bounds.x() - 1, bounds.y() - 1, bounds.width() + 2, bounds.height() + 2, color);
            entry.preview.draw().accept(context, bounds);
        }
        context.drawCenteredTextWithShadow(textRenderer, getTitle(), width / 2, 8, 0xFFFFFFFF);
        context.drawCenteredTextWithShadow(textRenderer, "Drag or use arrows. Shift moves faster.", width / 2, 21, 0xFFAAAAAA);
        context.drawCenteredTextWithShadow(textRenderer, "Press R to reset.", width / 2, 32, 0xFFAAAAAA);
        super.render(context, mouseX, mouseY, delta);
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubleClick) {
        double mouseX = click.x();
        double mouseY = click.y();
        int button = click.button();
        if (super.mouseClicked(click, doubleClick)) return true;
        if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT) return false;

        for (var entry : entries.reversed()) {
            Bounds bounds = bounds(entry);
            if (mouseX < bounds.x() || mouseX >= bounds.x() + bounds.width()
                    || mouseY < bounds.y() || mouseY >= bounds.y() + bounds.height()) continue;
            selected = entry;
            dragging = true;
            grabX = mouseX - bounds.x();
            grabY = mouseY - bounds.y();
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseDragged(Click click, double deltaX, double deltaY) {
        double mouseX = click.x();
        double mouseY = click.y();
        int button = click.button();
        if (!dragging || button != GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            return super.mouseDragged(click, deltaX, deltaY);
        }
        moveTo(bounds(selected), (int) Math.round(mouseX - grabX), (int) Math.round(mouseY - grabY));
        return true;
    }

    @Override
    public boolean mouseReleased(Click click) {

        if (!dragging || click.button() != GLFW.GLFW_MOUSE_BUTTON_LEFT) return super.mouseReleased(click);
        dragging = false;
        return true;
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        int key = input.key();
        int modifiers = input.modifiers();
        if (key == GLFW.GLFW_KEY_R) {
            selected.position = selected.preview.position();
            dragging = false;
            return true;
        }
        int step = (modifiers & GLFW.GLFW_MOD_SHIFT) != 0 ? 10 : 1;
        Bounds bounds = bounds(selected);
        switch (key) {
            case GLFW.GLFW_KEY_LEFT -> moveTo(bounds, bounds.x() - step, bounds.y());
            case GLFW.GLFW_KEY_RIGHT -> moveTo(bounds, bounds.x() + step, bounds.y());
            case GLFW.GLFW_KEY_UP -> moveTo(bounds, bounds.x(), bounds.y() - step);
            case GLFW.GLFW_KEY_DOWN -> moveTo(bounds, bounds.x(), bounds.y() + step);
            default -> {
                return super.keyPressed(input);
            }
        }
        return true;
    }

    @Override
    public void close() {
        for (var entry : entries) entry.preview.update().accept(entry.position);
        ClientConfig.saveConfiguration();
        client.setScreen(parent);
    }

    private Bounds bounds(Entry entry) {
        return entry.preview.layout().bounds(entry.position, width, height);
    }

    private void moveTo(Bounds bounds, int x, int y) {
        selected.position = selected.preview.layout().move(selected.position, bounds, x, y, width, height);
    }

    public record Preview(Position position, OverlayLayout layout, BiConsumer<DrawContext, Bounds> draw,
                          Consumer<Position> update) {}

    private static final class Entry {
        private final Preview preview;
        private Position position;

        private Entry(Preview preview) {
            this.preview = preview;
            position = preview.position();
        }
    }
}
