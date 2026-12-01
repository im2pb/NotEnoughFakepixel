package com.nef.notenoughfakepixel.features.skyblock.dungeons;

import com.nef.notenoughfakepixel.features.skyblock.qol.PlayerVisibility;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.Vec4b;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

final class DungeonMapPlayerNames {
    private static final double[] MAP_SCALES = {20.0 / 32.0, 23.0 / 32.0};
    private static final double POSITION_TOLERANCE_SQ = 3.0 * 3.0;

    private DungeonMapPlayerNames() {}

    static Map<String, String> match(Map<String, Vec4b> decorations, Minecraft client) {
        Map<String, String> names = new HashMap<>();
        EntityPlayer player = client.thePlayer;
        Vec4b self = null;
        for (Map.Entry<String, Vec4b> marker : decorations.entrySet()) {
            if (marker.getValue().func_176110_a() == 1) {
                self = marker.getValue();
                names.put(marker.getKey(), player.getName());
                break;
            }
        }
        if (self == null) return names;

        List<EntityPlayer> players = new ArrayList<>();
        for (EntityPlayer other : client.theWorld.playerEntities) {
            if (!other.isSpectator() && PlayerVisibility.isRealOnlinePlayer(other)) players.add(other);
        }

        Map<String, EntityPlayer> candidates = new HashMap<>();
        Map<EntityPlayer, Integer> markerCounts = new HashMap<>();
        for (Map.Entry<String, Vec4b> marker : decorations.entrySet()) {
            Vec4b icon = marker.getValue();
            if (icon.func_176110_a() != 0 && icon.func_176110_a() != 3) continue;
            double dx = (icon.func_176112_b() - self.func_176112_b()) / 2.0;
            double dz = (icon.func_176113_c() - self.func_176113_c()) / 2.0;
            EntityPlayer candidate = null;
            int matchingPlayers = 0;
            for (EntityPlayer other : players) {
                if (!matches(player, other, dx, dz)) continue;
                candidate = other;
                matchingPlayers++;
                markerCounts.merge(other, 1, Integer::sum);
            }
            if (matchingPlayers == 1) candidates.put(marker.getKey(), candidate);
        }
        for (Map.Entry<String, EntityPlayer> marker : candidates.entrySet()) {
            EntityPlayer other = marker.getValue();
            if (markerCounts.get(other) == 1) names.put(marker.getKey(), other.getName());
        }
        return names;
    }

    private static boolean matches(EntityPlayer player, EntityPlayer other, double dx, double dz) {
        for (double scale : MAP_SCALES) {
            double xError = (other.posX - player.posX) * scale - dx;
            double zError = (other.posZ - player.posZ) * scale - dz;
            if (xError * xError + zError * zError <= POSITION_TOLERANCE_SQ) return true;
        }
        return false;
    }
}
