package com.nef.notenoughfakepixel.features.skyblock.dungeons;

import com.nef.notenoughfakepixel.platform.EntityAccess;
import com.nef.notenoughfakepixel.platform.GuiMatrix;
import com.nef.notenoughfakepixel.config.ClientConfig;
import com.nef.notenoughfakepixel.config.position.OverlayLayout;
import com.nef.notenoughfakepixel.config.position.OverlayPositionEditor;
import com.nef.notenoughfakepixel.config.position.Position;
import com.nef.notenoughfakepixel.env.registers.RegisterInstance;
import com.nef.notenoughfakepixel.utils.ConfigColor;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientWorldEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import com.nef.notenoughfakepixel.platform.HudRender;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.Box;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.regex.Pattern;

public final class TerminalTracker implements ClientModInitializer {
    private static final Box GOLDOR_BOUNDS = new Box(3, 100, 29, 121, 160, 151);
    private static final int[] TERMINALS_PER_PHASE = {4, 5, 4, 4};
    private static final int LINE_HEIGHT = 12;
    private static final Pattern COMPLETION = Pattern.compile("^(?:\\[[^]]+]\\s+)*(\\w{1,16}) "
            + "(activated a terminal|completed a device|activated a lever)! \\(([1-8])/([78])\\)$");
    private static final String GATE = "The gate will open in 5 seconds!";
    private static final String CORE = "The Core entrance is opening!";
    private static final List<String> PREVIEW = List.of("Phase 1", "Terminals: 2/4", "Devices: 1/1", "Levers: 1/2");

    @RegisterInstance
    private static final TerminalTracker INSTANCE = new TerminalTracker();

    private final ConfigColor textColor = new ConfigColor();
    private final Map<String, int[]> contributions = new LinkedHashMap<>();
    private final int[] counts = new int[3];
    private int phase;
    private int progress;
    private boolean finished;

    @Override
    public void onInitializeClient() {
        ClientWorldEvents.AFTER_CLIENT_WORLD_CHANGE.register((client, world) -> reset());
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (!DungeonContext.floorSeven() && (phase != 0 || progress != 0 || finished)) reset();
        });
        ClientReceiveMessageEvents.GAME.register(this::onMessage);
        HudRender.register((context, ticks) -> render(context));
    }

    private void onMessage(Text message, boolean overlay) {
        if (overlay || !DungeonContext.floorSeven()) return;
        for (String line : Formatting.strip(message.getString()).lines().toList()) {
            if (acceptLine(line.strip()) && ClientConfig.configuration().dungeons.terminals.dungeonsTerminalTracker) {
                var chat = MinecraftClient.getInstance().inGameHud.getChatHud();
                contributions.forEach((name, count) -> chat.addMessage(Text.literal("[NEF] ").formatted(Formatting.AQUA)
                        .append(Text.literal(name).formatted(Formatting.GOLD))
                        .append(Text.literal("  Terminals: " + count[0] + "  Devices: " + count[1] + "  Levers: " + count[2])
                                .formatted(Formatting.GRAY))));
            }
        }
    }

    private boolean acceptLine(String line) {
        if (line.equals("[NPC] Mort: Good luck.")) reset();
        if (finished) return false;
        if (line.equals(CORE)) {
            finished = true;
            return true;
        }
        if (line.equals(GATE)) {
            if (phase < TERMINALS_PER_PHASE.length - 1 && progress == TERMINALS_PER_PHASE[phase] + 3) {
                phase++;
                progress = 0;
                Arrays.fill(counts, 0);
            }
            return false;
        }
        var match = COMPLETION.matcher(line);
        if (!match.matches()) return false;
        int number = Integer.parseInt(match.group(3));
        int required = Integer.parseInt(match.group(4));
        if (required != TERMINALS_PER_PHASE[phase] + 3 || number <= progress || number > required) return false;
        progress = number;
        int type = switch (match.group(2)) {
            case "activated a terminal" -> 0;
            case "completed a device" -> 1;
            default -> 2;
        };
        int limit = switch (type) { case 0 -> TERMINALS_PER_PHASE[phase]; case 1 -> 1; default -> 2; };
        if (counts[type] < limit) {
            counts[type]++;
            contributions.computeIfAbsent(match.group(1), name -> new int[3])[type]++;
        }
        return false;
    }

    private void reset() {
        phase = progress = 0;
        finished = false;
        Arrays.fill(counts, 0);
        contributions.clear();
    }

    private void render(DrawContext context) {
        var client = MinecraftClient.getInstance();
        if (finished || client.player == null || !DungeonContext.floorSeven() || client.options.hudHidden
                || client.currentScreen instanceof OverlayPositionEditor || !GOLDOR_BOUNDS.contains(EntityAccess.position(client.player))) return;
        var settings = ClientConfig.configuration().dungeons.terminals;
        if (!settings.dungeonsTerminalTracker) return;

        List<String> lines = List.of("Phase " + (phase + 1), "Terminals: " + counts[0] + "/" + TERMINALS_PER_PHASE[phase],
                "Devices: " + counts[1] + "/1", "Levers: " + counts[2] + "/2");
        var layout = layout(client.textRenderer, settings.dungeonsTerminalTrackerScale);
        var bounds = layout.bounds(settings.terminalTrackerPos, context.getScaledWindowWidth(), context.getScaledWindowHeight());
        draw(context, client.textRenderer, lines, layout, bounds, textColor.resolve(settings.dungeonsTerminalTrackerColor));
    }

    public static void editPosition(Position position, float scale, String color, Consumer<Position> updatePosition) {
        TextRenderer font = MinecraftClient.getInstance().textRenderer;
        var layout = layout(font, scale);
        OverlayPositionEditor.open("Terminal Tracker", position, layout,
                (context, bounds) -> draw(context, font, PREVIEW, layout, bounds, INSTANCE.textColor.resolve(color)), updatePosition);
    }

    private static OverlayLayout layout(TextRenderer font, float scale) {
        return new OverlayLayout(PREVIEW.stream().mapToInt(font::getWidth).max().orElse(0) + 1,
                PREVIEW.size() * LINE_HEIGHT, scale, false);
    }

    private static void draw(DrawContext context, TextRenderer font, List<String> lines, OverlayLayout layout,
                             OverlayLayout.Bounds bounds, int color) {
        var matrices = new GuiMatrix(context);
        matrices.push();
        try {
            matrices.translate(bounds.x(), bounds.y(), 0);
            matrices.scale(layout.scale(), layout.scale(), 1);
            for (int row = 0; row < lines.size(); row++) {
                context.drawTextWithShadow(font, lines.get(row), 0, row * LINE_HEIGHT, color);
            }
        } finally {
            matrices.pop();
        }
    }
}
