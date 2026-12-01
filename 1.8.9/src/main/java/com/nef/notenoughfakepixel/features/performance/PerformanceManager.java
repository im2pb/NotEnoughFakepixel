package com.nef.notenoughfakepixel.features.performance;

import com.nef.notenoughfakepixel.config.features.PerformanceConfig;
import com.nef.notenoughfakepixel.config.gui.Config;
import com.nef.notenoughfakepixel.env.registers.RegisterEvents;
import com.nef.notenoughfakepixel.features.skyblock.dungeons.DungeonManager;
import com.nef.notenoughfakepixel.features.skyblock.dungeons.DungeonRunSignals;
import com.nef.notenoughfakepixel.features.skyblock.qol.PlayerVisibility;
import com.nef.notenoughfakepixel.serverdata.SkyblockData;
import com.nef.notenoughfakepixel.variables.Gamemode;
import com.nef.notenoughfakepixel.variables.Location;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLeashKnot;
import net.minecraft.entity.boss.EntityDragon;
import net.minecraft.entity.boss.EntityWither;
import net.minecraft.entity.item.EntityArmorStand;
import net.minecraft.entity.item.EntityFallingBlock;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.item.EntityItemFrame;
import net.minecraft.entity.item.EntityPainting;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.IInventory;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntitySkull;
import net.minecraft.util.BlockPos;
import net.minecraft.util.IChatComponent;
import net.minecraft.util.Vec3;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

import java.util.ArrayList;
import java.util.List;

@RegisterEvents
public final class PerformanceManager {
    private static final Minecraft MC = Minecraft.getMinecraft();
    private static final List<Vec3> dungeonMarkers = new ArrayList<>();

    private static boolean lowEndActive;
    private static boolean cullDungeonMobs;
    private static boolean skipHighlights;
    private static boolean skipShadows;
    // A negative particle budget and zero culling distances mean the corresponding options are off.
    private static int particlesRemaining = -1;
    private static double decorativeDistanceSq;
    private static double skullDistanceSq;

    // Non-null while NEF is overriding the corresponding vanilla option.
    private static Boolean preferredFancyGraphics;
    private static Integer preferredAmbientOcclusion;
    private static Integer preferredParticles;

    private PerformanceManager() {}

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;

        WorldClient world = MC.theWorld;
        PerformanceConfig config = world != null && MC.thePlayer != null && Config.feature != null
                ? Config.feature.performance : null;
        Gamemode mode = SkyblockData.getCurrentGamemode();
        Location location = SkyblockData.getCurrentLocation();

        lowEndActive = config != null && config.enabled && (!config.skyblockOnly || (mode != null && mode.isSkyblock()));
        cullDungeonMobs = config != null && config.maximumFpsDungeonEntityCulling && location != null && location.isDungeon();
        skipHighlights = lowEndActive && config.disableCustomEntityHighlights;
        skipShadows = lowEndActive && config.disableEntityShadows;
        particlesRemaining = lowEndActive && config.limitParticles ? Math.max(1, config.particlesPerTick) : -1;
        decorativeDistanceSq = lowEndActive && config.cullDecorativeEntities
                ? squaredDistance(config.decorativeEntityDistance, 8) : 0;
        skullDistanceSq = lowEndActive && config.reduceBlockEntityDetail
                ? squaredDistance(config.blockEntityDistance, 16) : 0;

        updateDungeonMarkers(world);
        updateGraphicsOptions(lowEndActive && config.reduceBlockRenderDetail, lowEndActive && config.forceFastGraphics);
    }

    private static double squaredDistance(int configured, int minimum) {
        double distance = Math.max(configured, minimum);
        return distance * distance;
    }

    public static boolean isActive() {
        return lowEndActive;
    }

    public static boolean shouldSuppressParticle() {
        if (particlesRemaining < 0) return false;
        if (particlesRemaining == 0) return true;
        particlesRemaining--;
        return false;
    }

    public static boolean shouldCullEntity(Entity entity) {
        if (entity == null || (!cullDungeonMobs && decorativeDistanceSq == 0)
                || MC.currentScreen instanceof GuiContainer) return false;

        if (!cullDungeonMobs && !(isDecorativeEntity(entity) && MC.thePlayer != null
                && entity.getDistanceSqToEntity(MC.thePlayer) > decorativeDistanceSq)) return false;

        if (entity instanceof EntityDragon || entity instanceof EntityWither
                || (cullDungeonMobs && DungeonRunSignals.bossActive())) return false;
        if (entity instanceof EntityPlayer && (entity == MC.thePlayer
                || (cullDungeonMobs && DungeonManager.isBossStage()) || PlayerVisibility.isRealOnlinePlayer(entity))) {
            return false;
        }

        if (entity instanceof EntityItem || entity instanceof IInventory
                || (entity instanceof EntityItemFrame && ((EntityItemFrame) entity).getDisplayedItem() != null)
                || isNamedDungeonMarker(entity)) return false;

        boolean markerCompanion = entity instanceof EntityArmorStand || entity instanceof EntityFallingBlock
                || entity instanceof EntityItemFrame;
        return !markerCompanion || !isNearDungeonMarker(entity.posX, entity.posY, entity.posZ);
    }

    public static boolean shouldCullTileEntity(TileEntity tileEntity) {
        // Only skulls are eligible, so signs and other interactive block entities are excluded.
        if (skullDistanceSq == 0 || !(tileEntity instanceof TileEntitySkull) || tileEntity instanceof IInventory
                || MC.thePlayer == null || MC.currentScreen instanceof GuiContainer) return false;

        BlockPos pos = tileEntity.getPos();
        double x = pos.getX() + 0.5D;
        double y = pos.getY() + 0.5D;
        double z = pos.getZ() + 0.5D;
        return MC.thePlayer.getDistanceSq(x, y, z) > skullDistanceSq && !isNearDungeonMarker(x, y, z);
    }

    public static boolean shouldSkipCustomEntityHighlights() {
        return skipHighlights;
    }

    public static boolean shouldSkipEntityShadows() {
        return skipShadows;
    }

    private static boolean isNamedDungeonMarker(Entity entity) {
        if (!entity.hasCustomName()) return false;
        String name = entity.getCustomNameTag();
        if (name == null || name.trim().isEmpty()) {
            try {
                IChatComponent displayName = entity.getDisplayName();
                if (displayName != null) name = displayName.getFormattedText();
            } catch (Throwable ignored) { }
        }
        if (name == null || name.trim().isEmpty()) {
            try {
                name = entity.getName();
            } catch (Throwable ignored) {
                return false;
            }
        }
        return DungeonEntityRenderPolicy.mustAlwaysRenderNamedDungeonMarker(name);
    }

    private static void updateDungeonMarkers(WorldClient world) {
        dungeonMarkers.clear();
        if (!cullDungeonMobs) return;

        for (Entity entity : world.loadedEntityList) {
            if (entity != null && isNamedDungeonMarker(entity)) {
                dungeonMarkers.add(new Vec3(entity.posX, entity.posY, entity.posZ));
            }
        }
    }

    private static boolean isNearDungeonMarker(double x, double y, double z) {
        for (Vec3 marker : dungeonMarkers) {
            if (DungeonEntityRenderPolicy.isWithinNamedMarkerRadius(x, y, z, marker.xCoord, marker.yCoord, marker.zCoord)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isDecorativeEntity(Entity entity) {
        return entity instanceof EntityArmorStand || entity instanceof EntityItemFrame
                || entity instanceof EntityPainting || entity instanceof EntityLeashKnot;
    }

    public static boolean savedFancyGraphics(boolean current) {
        return preferredFancyGraphics != null ? preferredFancyGraphics : current;
    }

    public static int savedAmbientOcclusion(int current) {
        return preferredAmbientOcclusion != null ? preferredAmbientOcclusion : current;
    }

    public static int savedParticleSetting(int current) {
        return preferredParticles != null ? preferredParticles : current;
    }

    private static void updateGraphicsOptions(boolean reduceBlocks, boolean forceFast) {
        GameSettings settings = MC.gameSettings;
        if (settings == null) return;

        boolean fancy = settings.fancyGraphics;
        int ambientOcclusion = settings.ambientOcclusion;
        int particles = settings.particleSetting;

        if (reduceBlocks || forceFast) {
            if (preferredFancyGraphics == null || fancy) preferredFancyGraphics = fancy;
            settings.fancyGraphics = false;
        } else if (preferredFancyGraphics != null) {
            settings.fancyGraphics = preferredFancyGraphics;
            preferredFancyGraphics = null;
        }

        if (reduceBlocks) {
            if (preferredAmbientOcclusion == null || ambientOcclusion != 0) preferredAmbientOcclusion = ambientOcclusion;
            settings.ambientOcclusion = 0;
        } else if (preferredAmbientOcclusion != null) {
            settings.ambientOcclusion = preferredAmbientOcclusion;
            preferredAmbientOcclusion = null;
        }

        if (forceFast) {
            if (preferredParticles == null || particles != 2) preferredParticles = particles;
            settings.particleSetting = 2;
        } else if (preferredParticles != null) {
            settings.particleSetting = preferredParticles;
            preferredParticles = null;
        }

        if (MC.renderGlobal != null && (settings.fancyGraphics != fancy || settings.ambientOcclusion != ambientOcclusion)) {
            try {
                MC.renderGlobal.loadRenderers();
            } catch (Throwable ignored) { }
        }
    }
}
