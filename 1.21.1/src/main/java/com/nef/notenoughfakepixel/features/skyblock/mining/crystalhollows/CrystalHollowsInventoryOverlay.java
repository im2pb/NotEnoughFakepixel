package com.nef.notenoughfakepixel.features.skyblock.mining.crystalhollows;

import com.nef.notenoughfakepixel.platform.GuiMatrix;
import com.nef.notenoughfakepixel.config.ClientConfig;
import com.nef.notenoughfakepixel.config.features.Mining;
import com.nef.notenoughfakepixel.config.position.OverlayLayout;
import com.nef.notenoughfakepixel.config.position.OverlayPositionEditor;
import com.nef.notenoughfakepixel.config.position.Position;
import com.nef.notenoughfakepixel.env.registers.RegisterEvents;
import com.nef.notenoughfakepixel.serverdata.SkyblockData;
import com.nef.notenoughfakepixel.utils.ConfigColor;
import com.nef.notenoughfakepixel.utils.SkyblockItemData;
import com.nef.notenoughfakepixel.variables.Area;
import com.nef.notenoughfakepixel.variables.Location;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientWorldEvents;
import com.nef.notenoughfakepixel.platform.HudRender;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

@RegisterEvents
public final class CrystalHollowsInventoryOverlay implements ClientModInitializer {
    private static final int PADDING = 3;
    private static final int SCAN_INTERVAL = 5;
    private static final Text OWNED = Text.literal("✔").formatted(Formatting.GREEN);
    private static final Text MISSING = Text.literal("✖").formatted(Formatting.RED);

    private final ConfigColor background = new ConfigColor();
    private final Set<String> owned = new HashSet<>();
    private Panel current;
    private int ticksUntilScan;

    @Override
    public void onInitializeClient() {
        ClientTickEvents.END_CLIENT_TICK.register(this::tick);
        ClientWorldEvents.AFTER_CLIENT_WORLD_CHANGE.register((client, world) -> {
            current = null;
            owned.clear();
        });
        HudRender.register((context, tickCounter) -> render(context));
    }

    private void tick(MinecraftClient client) {
        Panel next = client.player == null || client.world == null ? null : activePanel(ClientConfig.configuration().mining);
        if (next == null) {
            current = null;
            owned.clear();
            return;
        }
        if (current != next || --ticksUntilScan <= 0) {
            current = next;
            ticksUntilScan = SCAN_INTERVAL;
            scan(client.player.getInventory(), owned);
        }
    }

    static void scan(PlayerInventory inventory, Set<String> owned) {
        owned.clear();
        for (int slot = 0; slot < inventory.size(); slot++) {
            var stack = inventory.getStack(slot);
            if (stack.isEmpty()) continue;
            String id = SkyblockItemData.id(stack);
            if (!id.isEmpty()) owned.add(id);
        }
    }

    private static Panel activePanel(Mining mining) {
        if (!SkyblockData.isSkyblock() || SkyblockData.currentLocation() != Location.CRYSTAL_HOLLOWS) return null;
        return switch (SkyblockData.currentArea()) {
            case CH_LOST_PRECURSOR -> mining.crystalHollows.crystalAutomatonOverlay ? Panel.PRECURSOR : null;
            case CH_MINES_OF_DIVAN -> mining.crystalHollows.scavengedOverlay ? Panel.DIVAN : null;
            default -> null;
        };
    }

    private void render(DrawContext context) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (current == null || client.player == null || client.world == null || client.options.hudHidden
                || client.options.playerListKey.isPressed() || client.getDebugHud().shouldShowDebugHud()) return;
        Mining mining = ClientConfig.configuration().mining;
        if (current != activePanel(mining) || (mining.miningOverlayHideOnChat && client.currentScreen instanceof ChatScreen)) return;

        var font = client.textRenderer;
        var layout = layout(font, current, current.scale(mining));
        var bounds = layout.bounds(current.position(mining), context.getScaledWindowWidth(), context.getScaledWindowHeight());
        draw(context, font, current, owned, layout, bounds,
                background.resolve(mining.miningOverlaySettings.miningOverlayBackgroundColor));
    }

    public static void editAutomatonPosition(Position position, float scale, Consumer<Position> save) {
        edit(Panel.PRECURSOR, position, scale, save);
    }

    public static void editDivanPosition(Position position, float scale, Consumer<Position> save) {
        edit(Panel.DIVAN, position, scale, save);
    }

    private static void edit(Panel panel, Position position, float scale, Consumer<Position> save) {
        var font = MinecraftClient.getInstance().textRenderer;
        var layout = layout(font, panel, scale);
        var preview = Set.of(panel.items.getFirst().id(), panel.items.getLast().id());
        int color = new ConfigColor().resolve(ClientConfig.configuration().mining.miningOverlaySettings.miningOverlayBackgroundColor);
        OverlayPositionEditor.open(panel.title, position, layout,
                (context, bounds) -> draw(context, font, panel, preview, layout, bounds, color), save);
    }

    private static OverlayLayout layout(TextRenderer font, Panel panel, float scale) {
        int statusWidth = Math.max(font.getWidth(OWNED), font.getWidth(MISSING));
        int width = font.getWidth(panel.title);
        for (var item : panel.items) width = Math.max(width, font.getWidth(item.label()) + statusWidth + 8);
        return new OverlayLayout(width + PADDING * 2, (panel.items.size() + 1) * (font.fontHeight + 2) + PADDING * 2, scale, true);
    }

    private static void draw(DrawContext context, TextRenderer font, Panel panel, Set<String> owned,
                             OverlayLayout layout, OverlayLayout.Bounds bounds, int background) {
        var matrices = new GuiMatrix(context);
        matrices.push();
        try {
            matrices.translate(bounds.x(), bounds.y(), 0);
            matrices.scale(layout.scale(), layout.scale(), 1);
            if ((background >>> 24) != 0) context.fill(0, 0, layout.width(), layout.height(), background);
            int y = PADDING;
            context.drawTextWithShadow(font, panel.title, PADDING, y, 0xFFFFFFFF);
            for (var item : panel.items) {
                y += font.fontHeight + 2;
                var status = owned.contains(item.id()) ? OWNED : MISSING;
                context.drawTextWithShadow(font, item.label(), PADDING, y, 0xFFFFFFFF);
                context.drawTextWithShadow(font, status, layout.width() - PADDING - font.getWidth(status), y, 0xFFFFFFFF);
            }
        } finally {
            matrices.pop();
        }
    }

    private enum Panel {
        PRECURSOR("Lost Precursor City", List.of(
                new Entry("SYNTHETIC_HEART", "Synthetic Heart", Formatting.BLUE),
                new Entry("SUPERLITE_MOTOR", "Superlite Motor", Formatting.AQUA),
                new Entry("ROBOTRON_REFLECTOR", "Robotron Reflector", Formatting.YELLOW),
                new Entry("ELECTRON_TRANSMITTER", "Electron Transmitter", Formatting.GREEN),
                new Entry("FTX_3070", "FTX 3070", Formatting.RED),
                new Entry("CONTROL_SWITCH", "Control Switch", Formatting.LIGHT_PURPLE))),
        DIVAN("Mines of Divan", List.of(
                new Entry("DWARVEN_LAPIS_SWORD", "Scavenged Lapis Sword", Formatting.BLUE),
                new Entry("DWARVEN_GOLD_HAMMER", "Scavenged Gold Hammer", Formatting.GOLD),
                new Entry("DWARVEN_EMERALD_HAMMER", "Scavenged Emerald Hammer", Formatting.GREEN),
                new Entry("DWARVEN_DIAMOND_AXE", "Scavenged Diamond Axe", Formatting.AQUA)));

        private final String title;
        private final List<Entry> items;

        Panel(String title, List<Entry> items) {
            this.title = title;
            this.items = items;
        }

        Position position(Mining mining) {
            return this == PRECURSOR ? mining.automatonOverlaySettings.automatonOverlayPos : mining.scavengedOverlaySettings.scavengedOverlayPos;
        }

        float scale(Mining mining) {
            return this == PRECURSOR ? mining.automatonOverlaySettings.automatonOverlayScale : mining.scavengedOverlaySettings.scavengedOverlayScale;
        }
    }

    private record Entry(String id, Text label) {
        Entry(String id, String label, Formatting color) {
            this(id, Text.literal(label).formatted(color));
        }
    }
}
