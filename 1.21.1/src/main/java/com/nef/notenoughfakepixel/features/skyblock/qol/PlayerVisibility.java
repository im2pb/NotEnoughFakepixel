package com.nef.notenoughfakepixel.features.skyblock.qol;

import com.nef.notenoughfakepixel.config.ClientConfig;
import com.nef.notenoughfakepixel.platform.EntityAccess;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.OtherClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

import java.util.regex.Pattern;

public final class PlayerVisibility {
    private static final Pattern LEVEL_TAG = Pattern.compile("(?i)\\[Lv");
    private PlayerVisibility() {}

    public static boolean hidden(Entity entity) {
        return entity instanceof OtherClientPlayerEntity && ClientConfig.configuration().qol.qolHidePlayers
                && isRealOnlinePlayer(entity);
    }

    public static boolean isRealOnlinePlayer(Entity entity) {
        if (!(entity instanceof OtherClientPlayerEntity player) || HidePlayersNearNpcs.isNpc(player)) return false;
        var handler = MinecraftClient.getInstance().getNetworkHandler();
        if (handler == null || handler.getPlayerListEntry(player.getUuid()) == null || hasLevelTag(player)) return false;

        if (!(EntityAccess.world(player) instanceof ClientWorld world)) return false;
        Vec3d pos = EntityAccess.position(player);
        double top = pos.y + Math.max(3.5, player.getHeight() + 2.75);
        Box search = new Box(pos.x - 1, pos.y - 0.75, pos.z - 1, pos.x + 1, top, pos.z + 1);
        return world.getEntitiesByClass(ArmorStandEntity.class, search, stand -> {
            Vec3d marker = EntityAccess.position(stand);
            double dx = marker.x - pos.x;
            double dz = marker.z - pos.z;
            return !stand.isRemoved() && marker.y >= search.minY && marker.y <= top
                    && dx * dx + dz * dz <= 1 && hasLevelTag(stand);
        }).isEmpty();
    }

    private static boolean hasLevelTag(Entity entity) {
        var name = entity.getCustomName();
        if (name != null && hasLevelTag(name.getString())) return true;
        if (hasLevelTag(entity.getName().getString())) return true;
        var display = entity.getDisplayName();
        return display != null && hasLevelTag(display.getString());
    }

    private static boolean hasLevelTag(String name) {
        return LEVEL_TAG.matcher(Formatting.strip(name)).find();
    }
}
