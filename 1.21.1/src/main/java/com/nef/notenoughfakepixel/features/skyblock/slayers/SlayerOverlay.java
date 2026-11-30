package com.nef.notenoughfakepixel.features.skyblock.slayers;

import com.nef.notenoughfakepixel.platform.GuiMatrix;
import com.nef.notenoughfakepixel.config.ClientConfig;
import com.nef.notenoughfakepixel.config.features.Slayer.SlayerOverlaySettings;
import com.nef.notenoughfakepixel.config.position.OverlayLayout;
import com.nef.notenoughfakepixel.config.position.OverlayPositionEditor;
import com.nef.notenoughfakepixel.env.registers.RegisterEvents;
import com.nef.notenoughfakepixel.serverdata.SkyblockData;
import com.nef.notenoughfakepixel.utils.ConfigColor;
import com.nef.notenoughfakepixel.variables.Location;
import com.nef.notenoughfakepixel.variables.Slayer;
import net.fabricmc.api.ClientModInitializer;
import com.nef.notenoughfakepixel.platform.HudRender;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ChatScreen;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@RegisterEvents
public final class SlayerOverlay implements ClientModInitializer {
    private static final int PADDING = 4;
    private static final List<String> PREVIEW = lines(Slayer.VOIDGLOOM, 7, 125_000, 400_000, 42.5f, 6, 18);
    private static final ConfigColor BACKGROUND = new ConfigColor();

    @Override
    public void onInitializeClient() {
        HudRender.register((context, ticks) -> render(MinecraftClient.getInstance(), context));
    }

    private static void render(MinecraftClient client, DrawContext context) {
        var settings = ClientConfig.configuration().slayer.slayerOverlaySettings;
        if (!settings.slayerOverlay || !SkyblockData.isSkyblock() || !SkyblockData.slayerActive()
                || SkyblockData.currentLocation() == Location.PRIVATE_ISLAND || client.options.hudHidden
                || client.currentScreen instanceof OverlayPositionEditor
                || (settings.slayerOverlayHideOnChat && client.currentScreen instanceof ChatScreen)
                || (settings.slayerOverlayHideOnTab && client.options.playerListKey.isPressed())) return;

        int timedBosses = SkyblockData.timedBosses();
        var lines = lines(SkyblockData.currentSlayer(), SkyblockData.slayerLevel(), SkyblockData.slayerXp(),
                SkyblockData.nextLevelXp(), SkyblockData.rngesusMeter(), SkyblockData.sessionBosses(),
                timedBosses == 0 ? -1 : (long) (SkyblockData.totalSeconds() / timedBosses));
        if (lines.isEmpty()) return;

        var layout = layout(client.textRenderer, lines, settings);
        var bounds = layout.bounds(settings.slayerOverlayPos, context.getScaledWindowWidth(), context.getScaledWindowHeight());
        draw(context, client.textRenderer, lines, layout, bounds, settings);
    }

    static List<String> lines(Slayer family, int level, int xp, int threshold, float meter, int bosses, long average) {
        if (family == Slayer.NONE) return List.of();

        var lines = new ArrayList<String>(6);
        lines.add("§4" + family.displayName() + "§r Slayer");
        if (level > 0 || threshold > 0) {
            lines.add("§7Level: " + (level == family.maxLevel() ? "§aMAX" : "§4" + level));
        }
        if (threshold > 0) lines.add(String.format(Locale.ROOT, "§7XP: §c%,d §7/ §a%,d", xp, threshold));
        if (meter > 0) lines.add(String.format(Locale.ROOT, "§dRNGesus Meter§7: §d%.2f%%", meter));
        if (bosses > 0) lines.add("§7Bosses This Session: §e" + bosses);
        if (average >= 0) lines.add("§7Average Kill Time: §e" + average / 60 + "m " + average % 60 + "s");
        return lines.size() > 1 ? lines : List.of();
    }

    public static void editPosition() {
        var settings = ClientConfig.configuration().slayer.slayerOverlaySettings;
        var font = MinecraftClient.getInstance().textRenderer;
        var layout = layout(font, PREVIEW, settings);
        OverlayPositionEditor.open("Slayer Overlay", settings.slayerOverlayPos, layout,
                (context, bounds) -> draw(context, font, PREVIEW, layout, bounds, settings),
                position -> settings.slayerOverlayPos = position);
    }

    private static OverlayLayout layout(TextRenderer font, List<String> lines, SlayerOverlaySettings settings) {
        int width = lines.stream().mapToInt(font::getWidth).max().orElse(0) + PADDING * 2;
        int height = lines.size() * (font.fontHeight + 1) - 1 + PADDING * 2;
        return new OverlayLayout(width, height, settings.slayerOverlayScale, false);
    }

    private static void draw(DrawContext context, TextRenderer font, List<String> lines, OverlayLayout layout,
                             OverlayLayout.Bounds bounds, SlayerOverlaySettings settings) {
        var matrices = new GuiMatrix(context);
        matrices.push();
        try {
            matrices.translate(bounds.x(), bounds.y(), 0);
            matrices.scale(layout.scale(), layout.scale(), 1);
            int background = BACKGROUND.resolve(settings.slayerOverlayBackgroundColor);
            if ((background >>> 24) != 0) context.fill(0, 0, layout.width(), layout.height(), background);
            int y = PADDING;
            for (String line : lines) {
                context.drawTextWithShadow(font, line, PADDING, y, 0xFFFFFFFF);
                y += font.fontHeight + 1;
            }
        } finally {
            matrices.pop();
        }
    }
}
