package com.nef.notenoughfakepixel.features.skyblock.dungeons;

import com.nef.notenoughfakepixel.config.ClientConfig;
import com.nef.notenoughfakepixel.config.position.OverlayPositionEditor;
import com.nef.notenoughfakepixel.features.skyblock.qol.PlayerVisibility;
import com.nef.notenoughfakepixel.platform.EntityAccess;
import com.nef.notenoughfakepixel.platform.GuiMatrix;
import com.nef.notenoughfakepixel.platform.ScreenInput;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.map.MapDecoration;
import net.minecraft.util.Formatting;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;

final class DungeonMapLabels {
    private static final double[] SCALES = {20.0 / 32.0, 23.0 / 32.0};
    private List<MapDecoration> cachedDecorations;
    private Map<MapDecoration, String> labels = Map.of();

    void draw(DrawContext context, List<MapDecoration> decorations, MapDecoration local, float degrees, boolean rotating) {
        var client = MinecraftClient.getInstance();
        if (client.player == null || client.world == null || client.currentScreen instanceof OverlayPositionEditor) return;
        var settings = ClientConfig.configuration().dungeons.map;
        if (!settings.alwaysShowPlayerNames
                && (settings.playerNamesKey < 0 || !ScreenInput.keyDown(client.getWindow(), settings.playerNamesKey))) return;
        if (decorations != cachedDecorations) {
            cachedDecorations = decorations;
            labels = match(client, decorations, local);
        }
        if (labels.isEmpty()) return;
        double angle = Math.toRadians(degrees);
        double cos = Math.cos(angle);
        double sin = Math.sin(angle);
        float originX = local == null ? 0 : DungeonMap.mapCoordinate(local.x());
        float originY = local == null ? 0 : DungeonMap.mapCoordinate(local.z());
        for (var entry : labels.entrySet()) {
            var marker = entry.getKey();
            String name = entry.getValue();
            float x = DungeonMap.mapCoordinate(marker.x());
            float y = DungeonMap.mapCoordinate(marker.z());
            if (rotating) {
                float dx = x - originX;
                float dy = y - originY;
                x = (float) (64 + dx * cos - dy * sin);
                y = (float) (64 + dx * sin + dy * cos);
            }
            var matrix = new GuiMatrix(context);
            matrix.push();
            try {
                matrix.translate(0, 0, 3);
                context.drawTextWithShadow(client.textRenderer, name, Math.round(x) - client.textRenderer.getWidth(name) / 2,
                        Math.round(y) - 13, 0xFFFFFFFF);
            } finally {
                matrix.pop();
            }
        }
    }

    private static Map<MapDecoration, String> match(MinecraftClient client, List<MapDecoration> decorations, MapDecoration local) {
        Map<MapDecoration, String> names = new IdentityHashMap<>();
        var self = client.player;
        if (local != null) names.put(local, EntityAccess.profileName(self.getGameProfile()));

        var players = new ArrayList<PlayerEntity>();
        for (var player : client.world.getPlayers()) {
            if (player != self && !player.isSpectator() && PlayerVisibility.isRealOnlinePlayer(player)) players.add(player);
        }

        var handler = client.getNetworkHandler();
        var known = new HashSet<UUID>();
        if (handler != null) {
            for (var marker : decorations) {
                if (marker == local || !DungeonMap.partyMarker(marker)) continue;
                String name = marker.name().map(text -> Formatting.strip(text.getString()).strip()).orElse("");
                var listed = name.isEmpty() ? null : handler.getPlayerListEntry(name);
                if (listed != null && known.add(EntityAccess.profileId(listed.getProfile()))) {
                    names.put(marker, EntityAccess.profileName(listed.getProfile()));
                }
            }
        }
        if (local == null) return names;
        players.removeIf(player -> known.contains(player.getUuid()));

        var candidates = new IdentityHashMap<MapDecoration, PlayerEntity>();
        var counts = new HashMap<PlayerEntity, Integer>();
        for (var marker : decorations) {
            if (names.containsKey(marker) || !DungeonMap.partyMarker(marker)) continue;
            double dx = (marker.x() - local.x()) / 2.0;
            double dz = (marker.z() - local.z()) / 2.0;
            PlayerEntity closest = null;
            int matches = 0;
            for (var player : players) {
                if (!near(player.getX() - self.getX(), player.getZ() - self.getZ(), dx, dz)) continue;
                closest = player;
                matches++;
                counts.merge(player, 1, Integer::sum);
            }
            if (matches == 1) candidates.put(marker, closest);
        }
        for (var entry : candidates.entrySet()) {
            var player = entry.getValue();
            if (counts.get(player) == 1) names.put(entry.getKey(), EntityAccess.profileName(player.getGameProfile()));
        }
        return names;
    }

    private static boolean near(double playerX, double playerZ, double dx, double dz) {
        for (double scale : SCALES) {
            double xError = playerX * scale - dx;
            double zError = playerZ * scale - dz;
            if (xError * xError + zError * zError <= 9) return true;
        }
        return false;
    }
}
