package com.nef.notenoughfakepixel.features.skyblock.mining;

import com.nef.notenoughfakepixel.platform.GuiMatrix;
import com.nef.notenoughfakepixel.config.ClientConfig;
import com.nef.notenoughfakepixel.config.features.Mining;
import com.nef.notenoughfakepixel.config.position.OverlayLayout;
import com.nef.notenoughfakepixel.config.position.Position;
import com.nef.notenoughfakepixel.env.registers.RegisterEvents;
import com.nef.notenoughfakepixel.serverdata.SkyblockData;
import com.nef.notenoughfakepixel.utils.ConfigColor;
import com.nef.notenoughfakepixel.variables.Location;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import com.nef.notenoughfakepixel.platform.HudRender;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.util.Formatting;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

@RegisterEvents
public final class MiningOverlay implements ClientModInitializer {
    private static final int PADDING = 2;
    private static final Pattern COMMISSION_PERCENT = Pattern.compile("(.+?):\\s*(\\d+(?:\\.\\d+)?)\\s*%");

    private final ConfigColor background = new ConfigColor();
    private DrillFuel drillFuel;

    @Override
    public void onInitializeClient() {
        HudRender.register(this::render);
        ClientTickEvents.END_CLIENT_TICK.register(this::tick);
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(() -> drillFuel = null));
    }

    private void tick(MinecraftClient client) {
        if (client.player == null || client.world == null || !MiningAbilityCooldown.inMiningIsland()) {
            drillFuel = null;
            return;
        }

        Mining mining = ClientConfig.configuration().mining;
        drillFuel = mining.miningOverlay && mining.miningOverlaySettings.miningDrillFuel
                ? DrillFuel.read(DrillFix.INSTANCE.latestHeldStack(client)) : null;
    }

    private void render(DrawContext context, RenderTickCounter tickCounter) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || client.world == null || !MiningAbilityCooldown.inMiningIsland() || client.options.hudHidden
                || client.options.playerListKey.isPressed() || client.getDebugHud().shouldShowDebugHud()) return;

        Mining mining = ClientConfig.configuration().mining;
        if (!mining.miningOverlay || (mining.miningOverlayHideOnChat && client.currentScreen instanceof ChatScreen)) return;

        var settings = mining.miningOverlaySettings;
        List<String> lines = lines(settings);
        if (lines.isEmpty()) return;

        var font = client.textRenderer;
        int lineHeight = font.fontHeight + 2;
        int width = 20;
        for (String line : lines) width = Math.max(width, font.getWidth(line) + PADDING * 2);
        OverlayLayout layout = new OverlayLayout(width, lines.size() * lineHeight + PADDING, settings.miningOverlayScale, false);
        Position position = new Position(Math.round(settings.miningOverlayOffsetX), Math.round(settings.miningOverlayOffsetY));
        var bounds = layout.bounds(position, context.getScaledWindowWidth(), context.getScaledWindowHeight());
        int color = background.resolve(settings.miningOverlayBackgroundColor);

        var matrices = new GuiMatrix(context);
        matrices.push();
        try {
            matrices.translate(bounds.x(), bounds.y(), 0);
            matrices.scale(layout.scale(), layout.scale(), 1);
            if ((color >>> 24) != 0) context.fill(0, 0, layout.width(), layout.height(), color);
            int y = PADDING;
            for (String line : lines) {
                context.drawTextWithShadow(font, line, PADDING, y, 0xFFFFFFFF);
                y += lineHeight;
            }
        } finally {
            matrices.pop();
        }
    }

    private List<String> lines(Mining.MiningOverlaySettings settings) {
        List<String> lines = new ArrayList<>();
        Location location = SkyblockData.currentLocation();
        if (settings.miningAbilityCooldown) lines.add(cooldownLine(MiningAbilityCooldown.INSTANCE.remainingMillis()));
        if (settings.miningMithrilPowder && location == Location.DWARVEN) {
            lines.add(Formatting.GRAY + "Mithril Powder: " + Formatting.DARK_GREEN + SkyblockData.mithrilPowder());
        }
        if (settings.miningGemstonePowder && location == Location.CRYSTAL_HOLLOWS) {
            lines.add(Formatting.GRAY + "Gemstone Powder: " + Formatting.LIGHT_PURPLE + SkyblockData.gemstonePowder());
        }
        if (settings.miningDrillFuel && drillFuel != null) lines.add(drillFuel.line());
        if (settings.miningCommissions) {
            for (String commission : SkyblockData.commissions()) lines.add(commissionLine(commission));
        }
        return lines;
    }

    static String cooldownLine(long remainingMillis) {
        String value = remainingMillis > 0
                ? Formatting.RED.toString() + Math.ceilDiv(remainingMillis, 1000) + "s" : Formatting.GREEN + "Ready";
        return Formatting.GRAY + "Ability Cooldown: " + value;
    }

    static String commissionLine(String commission) {
        var match = COMMISSION_PERCENT.matcher(commission);
        if (!match.matches()) return commission;

        String percentText = match.group(2);
        double percent = Double.parseDouble(percentText);
        Formatting color = percent <= 33 ? Formatting.RED : percent <= 79 ? Formatting.YELLOW : Formatting.GREEN;
        return Formatting.GRAY + match.group(1).strip() + ": " + color + percentText + "%";
    }
}
