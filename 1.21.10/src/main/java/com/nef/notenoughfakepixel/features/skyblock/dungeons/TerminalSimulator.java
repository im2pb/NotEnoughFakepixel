package com.nef.notenoughfakepixel.features.skyblock.dungeons;

import net.minecraft.client.gui.Click;
import com.nef.notenoughfakepixel.platform.GuiMatrix;
import com.nef.notenoughfakepixel.config.ClientConfig;
import com.nef.notenoughfakepixel.features.skyblock.dungeons.TerminalPracticeBoard.Mode;
import com.nef.notenoughfakepixel.utils.ConfigColor;
import com.nef.notenoughfakepixel.utils.ModSounds;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.client.sound.SoundManager;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Util;
import org.lwjgl.glfw.GLFW;

import java.util.Locale;
import java.util.Random;

import static com.nef.notenoughfakepixel.features.skyblock.dungeons.TerminalLayout.CELL;

public final class TerminalSimulator extends Screen {
    private static final int TITLE_HEIGHT = 15;
    private static final int BOTTOM_INSET = 4;
    private static final int FOOTER_HEIGHT = 29;
    private static final int BUTTON_GAP = 6;
    private static final int BUTTON_HEIGHT = 20;

    private final Screen parent;
    private final Random random = new Random();
    private final ConfigColor nextColor = new ConfigColor();
    private final ConfigColor upcomingColor = new ConfigColor();
    private TerminalPracticeBoard board;
    private Mode mode;
    private long startedAt;
    private String result;

    TerminalSimulator(Screen parent) {
        super(Text.literal("Terminal Simulator"));
        this.parent = parent;
    }

    public static void openFromConfig() {
        var client = MinecraftClient.getInstance();
        client.setScreen(new TerminalSimulator(client.currentScreen));
    }

    @Override
    protected void init() {
        if (board == null) {
            int buttonWidth = Math.min(104, (width - BUTTON_GAP - 12) / 2);
            int left = width / 2 - buttonWidth - BUTTON_GAP / 2;
            int top = height / 2 - 23;
            int index = 0;
            for (Mode option : Mode.values()) {
                int x = left + (index % 2) * (buttonWidth + BUTTON_GAP);
                int y = top + (index / 2) * (BUTTON_HEIGHT + BUTTON_GAP);
                addDrawableChild(new PracticeButton(Text.literal(option.label), x, y, buttonWidth, () -> start(option)));
                index++;
            }
            addDrawableChild(new PracticeButton(Text.translatable("gui.done"), width / 2 - 40, height - 25, 80, this::close));
        } else {
            addDrawableChild(new PracticeButton(Text.literal("Back"), width / 2 - 40, height - 25, 80, this::close));
        }
    }

    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
        context.fill(0, 0, width, height, 0xA0101217);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
        if (board == null) {
            context.drawCenteredTextWithShadow(textRenderer, getTitle(), width / 2, height / 2 - 42, 0xFFFFFFFF);
            if (result != null) {
                context.drawCenteredTextWithShadow(textRenderer, result, width / 2, height / 2 + 31, 0xFFB9F2C9);
            }
        } else {
            drawBoard(context, mouseX, mouseY);
        }
    }

    private void drawBoard(DrawContext context, int mouseX, int mouseY) {
        int panelInset = panelInset();
        var layout = layout(panelInset);
        var settings = ClientConfig.configuration().dungeons.terminals;
        int next = nextColor.resolve(settings.dungeonsCorrectColor);
        int upcoming = upcomingColor.resolve(settings.dungeonsAlternativeColor);
        int hovered = layout.cellAt(mouseX, mouseY);
        int boardWidth = board.columns() * CELL;
        var matrices = new GuiMatrix(context);
        matrices.push();
        try {
            matrices.translate(layout.left(), layout.top(), 0);
            matrices.scale(layout.scale(), layout.scale(), 1);
            context.fill(-panelInset, -TITLE_HEIGHT, boardWidth + panelInset, board.rows() * CELL + BOTTOM_INSET, 0xF017191D);
            context.drawCenteredTextWithShadow(textRenderer, board.instruction(), boardWidth / 2, -11, 0xFFFFFFFF);
            for (int cell = 0; cell < board.columns() * board.rows(); cell++) {
                int x = cell % board.columns() * CELL + 2;
                int y = cell / board.columns() * CELL + 2;
                context.fill(x - 1, y - 1, x + 17, y + 17, cell == hovered ? 0xFF454B57 : 0xFF292D35);
                context.drawItem(board.stack(cell), x, y);
                GuiMatrix.stackOverlay(context, textRenderer, board.stack(cell), x, y);
            }
            GuiMatrix.flush(context);
            for (int cell = 0; cell < board.columns() * board.rows(); cell++) {
                TerminalSolver.drawHint(context, board.hint(cell), cell % board.columns() * CELL + 2,
                        cell / board.columns() * CELL + 2, next, upcoming);
            }
            GuiMatrix.flush(context);
        } finally {
            matrices.pop();
        }
        if (hovered >= 0 && !settings.dungeonsHideTooltips) {
            context.drawItemTooltip(textRenderer, board.stack(hovered), mouseX, mouseY);
        }
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubleClick) {
        double mouseX = click.x();
        double mouseY = click.y();
        int button = click.button();
        if (super.mouseClicked(click, doubleClick)) return true;
        if (board == null || (button != GLFW.GLFW_MOUSE_BUTTON_LEFT && button != GLFW.GLFW_MOUSE_BUTTON_RIGHT
                && button != GLFW.GLFW_MOUSE_BUTTON_MIDDLE)) return false;

        int cell = layout(panelInset()).cellAt(mouseX, mouseY);
        if (cell < 0) return false;
        if (board.click(cell)) {
            playClick();
            if (board.complete()) {
                result = String.format(Locale.ROOT, "%s solved in %.2f seconds!", mode.label,
                        (Util.getMeasuringTimeMs() - startedAt) / 1000.0);
                client.inGameHud.getChatHud().addMessage(Text.literal("[NEF] ").formatted(Formatting.AQUA)
                        .append(Text.literal(result).formatted(Formatting.GRAY)));
                close();
            }
        }
        return true;
    }

    @Override
    public void close() {
        if (board != null) {
            board = null;
            clearAndInit();
        } else {
            client.setScreen(parent);
        }
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    private void start(Mode option) {
        mode = option;
        board = new TerminalPracticeBoard(option, random);
        startedAt = Util.getMeasuringTimeMs();
        clearAndInit();
    }

    private int panelInset() {
        int boardWidth = board.columns() * CELL;
        return Math.max(3, (textRenderer.getWidth(board.instruction()) - boardWidth + 1) / 2 + 4);
    }

    private TerminalLayout layout(int panelInset) {
        float scale = ClientConfig.configuration().dungeons.terminals.dungeonsTerminalsScale;
        return TerminalLayout.fit(width, height - FOOTER_HEIGHT, board.columns(), board.rows(), panelInset, TITLE_HEIGHT,
                BOTTOM_INSET, scale, client.getWindow().getScaleFactor());
    }

    private void playClick() {
        ModSounds.play(client, PositionedSoundInstance.master(SoundEvents.UI_BUTTON_CLICK, 1f));
    }

    private final class PracticeButton extends ButtonWidget {
        private PracticeButton(Text message, int x, int y, int width, Runnable action) {
            super(x, y, width, BUTTON_HEIGHT, message, button -> action.run(), DEFAULT_NARRATION_SUPPLIER);
        }

        @Override
        public void playDownSound(SoundManager soundManager) {
            playClick();
        }
    }
}
