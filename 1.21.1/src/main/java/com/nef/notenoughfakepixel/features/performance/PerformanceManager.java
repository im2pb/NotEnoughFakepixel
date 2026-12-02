package com.nef.notenoughfakepixel.features.performance;

import com.nef.notenoughfakepixel.config.ClientConfig;
import com.nef.notenoughfakepixel.env.registers.RegisterEvents;
import com.nef.notenoughfakepixel.features.skyblock.dungeons.DungeonRunSignals;
import com.nef.notenoughfakepixel.features.skyblock.qol.PlayerVisibility;
import com.nef.notenoughfakepixel.platform.EntityAccess;
import com.nef.notenoughfakepixel.serverdata.SkyblockData;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientWorldEvents;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.SkullBlockEntity;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.entity.Entity;
import net.minecraft.entity.FallingBlockEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.boss.WitherEntity;
import net.minecraft.entity.boss.dragon.EnderDragonEntity;
import net.minecraft.entity.boss.dragon.EnderDragonPart;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.decoration.ItemFrameEntity;
import net.minecraft.entity.decoration.LeashKnotEntity;
import net.minecraft.entity.decoration.painting.PaintingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.List;

@RegisterEvents
public final class PerformanceManager implements ClientModInitializer {
    private static final List<Vec3d> DUNGEON_MARKERS = new ArrayList<>();
    private static boolean cullDungeonMobs;
    private static boolean skipHighlights;
    private static int particlesRemaining = -1;
    private static double decorativeDistanceSq;
    private static double skullDistanceSq;

    @Override
    public void onInitializeClient() {
        ClientTickEvents.END_CLIENT_TICK.register(PerformanceManager::tick);
        ClientWorldEvents.AFTER_CLIENT_WORLD_CHANGE.register((client, world) -> clear(client));
        ClientLifecycleEvents.CLIENT_STOPPING.register(PerformanceManager::clear);
    }

    private static void tick(MinecraftClient client) {
        if (client.world == null || client.player == null) {
            clear(client);
            return;
        }
        var config = ClientConfig.configuration().performance;
        boolean active = config.enabled && (!config.skyblockOnly || SkyblockData.isSkyblock());
        cullDungeonMobs = config.maximumFpsDungeonEntityCulling && SkyblockData.isSkyblock()
                && SkyblockData.currentLocation().isDungeon();
        skipHighlights = active && config.disableCustomEntityHighlights;
        particlesRemaining = active && config.limitParticles ? Math.clamp(config.particlesPerTick, 1, 256) : -1;
        decorativeDistanceSq = active && config.cullDecorativeEntities
                ? square(Math.clamp(config.decorativeEntityDistance, 8, 128)) : 0;
        skullDistanceSq = active && config.reduceBlockEntityDetail
                ? square(Math.clamp(config.blockEntityDistance, 16, 128)) : 0;

        DUNGEON_MARKERS.clear();
        if (cullDungeonMobs && !DungeonRunSignals.bossActive()) {
            for (Entity entity : client.world.getEntities()) {
                if (namedMarker(entity)) DUNGEON_MARKERS.add(EntityAccess.position(entity));
            }
        }
        PerformanceOptions.apply(client.options, active && config.reduceBlockRenderDetail,
                active && config.forceFastGraphics, active && config.disableEntityShadows);
    }

    private static void clear(MinecraftClient client) {
        cullDungeonMobs = false;
        skipHighlights = false;
        particlesRemaining = -1;
        decorativeDistanceSq = 0;
        skullDistanceSq = 0;
        DUNGEON_MARKERS.clear();
        PerformanceOptions.apply(client.options, false, false, false);
    }

    public static boolean skipCustomHighlights() {
        return skipHighlights;
    }

    public static boolean suppressParticle() {
        if (particlesRemaining < 0) return false;
        if (particlesRemaining == 0) return true;
        particlesRemaining--;
        return false;
    }

    public static boolean shouldCullEntity(Entity entity) {
        if (!cullDungeonMobs && decorativeDistanceSq == 0) return false;
        var client = MinecraftClient.getInstance();
        if (client.player == null || client.currentScreen instanceof HandledScreen<?> || entity == client.getCameraEntity()
                || entity == client.player || EntityAccess.world(entity) != client.world) return false;
        if (cullDungeonMobs && DungeonRunSignals.bossActive()) return false;
        if (entity instanceof WitherEntity || entity instanceof EnderDragonEntity || entity instanceof EnderDragonPart) return false;

        boolean decoration = entity instanceof ArmorStandEntity || entity instanceof ItemFrameEntity
                || entity instanceof PaintingEntity || entity instanceof LeashKnotEntity;
        boolean dungeonMob = cullDungeonMobs && entity instanceof LivingEntity
                && (!(entity instanceof PlayerEntity) || !PlayerVisibility.isRealOnlinePlayer(entity));
        boolean distantDecoration = decoration && decorativeDistanceSq > 0
                && entity.squaredDistanceTo(client.player) > decorativeDistanceSq;
        boolean dungeonEffect = cullDungeonMobs && entity instanceof FallingBlockEntity;
        if (!dungeonMob && !distantDecoration && !dungeonEffect) return false;
        if (entity instanceof ItemFrameEntity frame && !frame.getHeldItemStack().isEmpty()) return false;
        if (namedMarker(entity)) return false;
        return !(decoration || dungeonEffect) || !nearDungeonMarker(EntityAccess.position(entity));
    }

    public static boolean shouldCullBlockEntity(BlockEntity entity) {
        if (skullDistanceSq == 0 || !(entity instanceof SkullBlockEntity)) return false;
        var client = MinecraftClient.getInstance();
        if (client.player == null || client.currentScreen instanceof HandledScreen<?> || entity.getWorld() != client.world) return false;
        Vec3d center = Vec3d.ofCenter(entity.getPos());
        return EntityAccess.position(client.player).squaredDistanceTo(center) > skullDistanceSq && !nearDungeonMarker(center);
    }

    private static boolean namedMarker(Entity entity) {
        var name = entity.getCustomName();
        return name != null && DungeonEntityRenderPolicy.mustAlwaysRenderNamedDungeonMarker(name.getString());
    }

    private static boolean nearDungeonMarker(Vec3d pos) {
        for (Vec3d marker : DUNGEON_MARKERS) {
            if (marker.squaredDistanceTo(pos) <= 6.25) return true;
        }
        return false;
    }

    private static double square(int value) {
        return (double) value * value;
    }
}
