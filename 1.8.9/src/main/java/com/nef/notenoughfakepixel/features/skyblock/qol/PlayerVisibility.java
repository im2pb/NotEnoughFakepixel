package com.nef.notenoughfakepixel.features.skyblock.qol;

import com.nef.notenoughfakepixel.config.gui.Config;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityOtherPlayerMP;
import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityArmorStand;
import net.minecraft.util.IChatComponent;
import net.minecraft.util.StringUtils;
import net.minecraft.util.Vec3;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

public final class PlayerVisibility {

    private static final Minecraft MC = Minecraft.getMinecraft();
    private static final Pattern LEVELLED_MOB_NAME = Pattern.compile("(?i)\\[Lv");
    private static final double LEVEL_TAG_HORIZONTAL_RADIUS_SQ = 1.0D;
    private static final double LEVEL_TAG_MIN_VERTICAL_OFFSET = -0.75D;
    private static final double LEVEL_TAG_MAX_VERTICAL_EXTRA = 2.75D;

    private static World cachedLevelTagWorld;
    private static long cachedLevelTagTick = Long.MIN_VALUE;
    private static final List<Vec3> LEVEL_TAG_MARKERS = new ArrayList<>();

    private PlayerVisibility() {
    }

    public static boolean shouldHidePlayer(Entity entity) {
        return Config.feature != null && Config.feature.qol.qolHidePlayers && isRealOnlinePlayer(entity);
    }

    public static boolean isRealOnlinePlayer(Entity entity) {
        if (!(entity instanceof EntityOtherPlayerMP) || entity == MC.thePlayer) return false;
        NetHandlerPlayClient handler = MC.getNetHandler();
        if (handler == null) return false;

        try {
            return handler.getPlayerInfo(entity.getUniqueID()) != null
                    && !hasLevelledLabel(entity)
                    && !hasNearbyLevelledArmorStand(entity)
                    && !HidePlayersNearNpcs.isNpc(entity);
        } catch (RuntimeException ignored) {
            return false;
        }
    }

    private static boolean hasNearbyLevelledArmorStand(Entity entity) {
        final World world = entity.worldObj;
        if (world == null) return false;

        refreshLevelTagMarkers(world);

        final double maxVerticalOffset = Math.max(3.5D, entity.height + LEVEL_TAG_MAX_VERTICAL_EXTRA);
        for (Vec3 marker : LEVEL_TAG_MARKERS) {
            final double dx = marker.xCoord - entity.posX;
            final double dz = marker.zCoord - entity.posZ;
            if (dx * dx + dz * dz > LEVEL_TAG_HORIZONTAL_RADIUS_SQ) continue;

            final double verticalOffset = marker.yCoord - entity.posY;
            if (verticalOffset < LEVEL_TAG_MIN_VERTICAL_OFFSET || verticalOffset > maxVerticalOffset) continue;

            return true;
        }
        return false;
    }

    private static void refreshLevelTagMarkers(World world) {
        long worldTick = world.getTotalWorldTime();
        if (world == cachedLevelTagWorld && worldTick == cachedLevelTagTick) return;

        LEVEL_TAG_MARKERS.clear();
        for (Entity entity : world.loadedEntityList) {
            if (!(entity instanceof EntityArmorStand) || entity.isDead || entity.worldObj != world
                    || !hasLevelledLabel(entity)) continue;
            LEVEL_TAG_MARKERS.add(new Vec3(entity.posX, entity.posY, entity.posZ));
        }
        cachedLevelTagWorld = world;
        cachedLevelTagTick = worldTick;
    }

    private static boolean hasLevelledLabel(Entity entity) {
        try {
            if (containsLevelTag(entity.getCustomNameTag()) || containsLevelTag(entity.getName())) return true;
            IChatComponent displayName = entity.getDisplayName();
            return displayName != null && (containsLevelTag(displayName.getFormattedText())
                    || containsLevelTag(displayName.getUnformattedText()));
        } catch (RuntimeException ignored) {
            return false;
        }
    }

    private static boolean containsLevelTag(String name) {
        return name != null && LEVELLED_MOB_NAME.matcher(StringUtils.stripControlCodes(name)).find();
    }
}
