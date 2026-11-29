package com.nef.notenoughfakepixel.features.skyblock.mining.crystalhollows;

import com.nef.notenoughfakepixel.config.ClientConfig;
import com.nef.notenoughfakepixel.env.registers.RegisterInstance;
import com.nef.notenoughfakepixel.serverdata.SkyblockData;
import com.nef.notenoughfakepixel.utils.WorldBoxRenderer;
import com.nef.notenoughfakepixel.variables.Location;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientWorldEvents;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.block.BlockState;
import net.minecraft.block.ChestBlock;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.InputUtil;
import net.minecraft.network.packet.s2c.play.ChunkDeltaUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.ParticleS2CPacket;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.util.Util;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.BlockView;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.SequencedMap;

public final class CrystalHollowsChests implements ClientModInitializer {
    private static final int TRACK_RANGE_SQUARED = 10 * 10;
    private static final int AIM_RANGE_SQUARED = 6 * 6;
    private static final long AIM_LIFETIME_MS = 300;
    private static final long COLOR_FADE_MS = 30_000;
    private static final int AIM_COLOR = 0xD900FF00;

    @RegisterInstance
    public static final CrystalHollowsChests INSTANCE = new CrystalHollowsChests();

    private final SequencedMap<BlockPos, Long> tracked = new LinkedHashMap<>();
    private final Map<BlockPos, AimPoint> aimPoints = new LinkedHashMap<>();
    private final WorldBoxRenderer renderer = new WorldBoxRenderer();

    private CrystalHollowsChests() {}

    @Override
    public void onInitializeClient() {
        ClientTickEvents.END_CLIENT_TICK.register(this::tick);
        ClientWorldEvents.AFTER_CLIENT_WORLD_CHANGE.register((client, world) -> clear());
        WorldRenderEvents.LAST.register(this::render);
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> renderer.close());
    }

    public void observeBlock(MinecraftClient client, BlockPos pos, BlockState state) {
        if (active(client)) updateBlock(client, pos, state, ClientConfig.configuration().mining.crystalHollows.chestTracker);
    }

    public void observeChunkDelta(MinecraftClient client, ChunkDeltaUpdateS2CPacket packet) {
        if (!active(client)) return;
        boolean trackerEnabled = ClientConfig.configuration().mining.crystalHollows.chestTracker;
        if (!trackerEnabled && aimPoints.isEmpty()) return;
        packet.visitUpdates((pos, state) -> updateBlock(client, pos, state, trackerEnabled));
    }

    private void updateBlock(MinecraftClient client, BlockPos pos, BlockState state, boolean trackerEnabled) {
        if (!chest(state)) {
            if (!tracked.isEmpty()) tracked.remove(pos);
            if (!aimPoints.isEmpty()) aimPoints.remove(pos);
        } else if (trackerEnabled && pos.getSquaredDistanceFromCenter(client.player.getX(), client.player.getY(), client.player.getZ())
                <= TRACK_RANGE_SQUARED) {
            tracked.putIfAbsent(pos.toImmutable(), Util.getMeasuringTimeMs());
        }
    }

    public boolean replaceParticle(MinecraftClient client, ParticleS2CPacket packet) {
        if (!isLockParticle(packet) || !active(client)
                || !ClientConfig.configuration().mining.crystalHollows.lockedTreasureChest) return false;

        var point = new Vec3d(packet.getX(), packet.getY(), packet.getZ());
        if (!(client.player.squaredDistanceTo(point) <= AIM_RANGE_SQUARED)) return false;
        BlockPos chest = nearbyChest(client.world, point);
        if (chest == null) return false;

        aimPoints.put(chest, new AimPoint(point, Util.getMeasuringTimeMs() + AIM_LIFETIME_MS));
        return true;
    }

    static boolean isLockParticle(ParticleS2CPacket packet) {
        // Fakepixel sends a single CRIT at the lock point with no scatter.
        return packet.getParameters().getType() == ParticleTypes.CRIT && packet.getCount() >= 0 && packet.getCount() <= 1
                && packet.getOffsetX() == 0 && packet.getOffsetY() == 0 && packet.getOffsetZ() == 0;
    }

    static BlockPos nearbyChest(BlockView world, Vec3d point) {
        BlockPos origin = BlockPos.ofFloored(point);
        BlockPos nearest = null;
        double distance = Double.POSITIVE_INFINITY;
        for (var pos : BlockPos.iterate(origin.add(-1, -1, -1), origin.add(1, 1, 1))) {
            double candidate = pos.getSquaredDistanceFromCenter(point.x, point.y, point.z);
            if (candidate < distance && chest(world.getBlockState(pos))
                    && new Box(pos).expand(0.5).contains(point)) {
                nearest = pos.toImmutable();
                distance = candidate;
            }
        }
        return nearest;
    }

    private static boolean chest(BlockState state) {
        return state.getBlock() instanceof ChestBlock;
    }

    private void tick(MinecraftClient client) {
        if (!active(client)) {
            clear();
            return;
        }
        var settings = ClientConfig.configuration().mining.crystalHollows;
        int clearKey = settings.chestTrackerClearKey;
        if (!settings.chestTracker || (clearKey >= 0 && client.currentScreen == null && client.isWindowFocused()
                && InputUtil.isKeyPressed(client.getWindow().getHandle(), clearKey))) {
            tracked.clear();
        } else {
            tracked.keySet().removeIf(pos -> client.world.isChunkLoaded(pos.getX() >> 4, pos.getZ() >> 4)
                    && !chest(client.world.getBlockState(pos)));
        }

        long now = Util.getMeasuringTimeMs();
        if (!settings.lockedTreasureChest) aimPoints.clear();
        else aimPoints.entrySet().removeIf(entry -> entry.getValue().expiresAt() <= now
                || !chest(client.world.getBlockState(entry.getKey())));
    }

    private void render(WorldRenderContext context) {
        var client = MinecraftClient.getInstance();
        if ((!tracked.isEmpty() || !aimPoints.isEmpty()) && active(client) && context.world() == client.world) {
            var settings = ClientConfig.configuration().mining.crystalHollows;
            long now = Util.getMeasuringTimeMs();
            if (settings.chestTracker && !tracked.isEmpty()) drawTrail(context, client, now);
            if (settings.lockedTreasureChest && !aimPoints.isEmpty()) {
                var points = aimPoints.values().stream().filter(point -> point.expiresAt() > now).map(AimPoint::position).toList();
                renderer.drawBillboards(context, points, 0.18F, AIM_COLOR);
            }
        }
    }

    private void drawTrail(WorldRenderContext context, MinecraftClient client, long now) {
        var boxes = new ArrayList<WorldBoxRenderer.Marker>(tracked.size());
        var path = new ArrayList<Vec3d>(tracked.size() + 1);
        var colors = new ArrayList<Integer>(tracked.size() + 1);
        var eye = client.player.getCameraPosVec(context.tickCounter().getTickDelta(false));
        var first = tracked.firstEntry();
        var direction = Vec3d.ofCenter(first.getKey()).subtract(eye);
        path.add(eye.add(direction.normalize().multiply(0.1)));
        colors.add(ageColor(now - first.getValue()));
        tracked.forEach((pos, spawnedAt) -> {
            int color = ageColor(now - spawnedAt);
            boxes.add(new WorldBoxRenderer.Marker(new Box(pos), color));
            path.add(Vec3d.ofCenter(pos));
            colors.add(color);
        });
        renderer.draw(context, boxes, false, true);
        renderer.drawPath(context, path, colors::get, true);
    }

    static int ageColor(long elapsed) {
        int red = (int) (255 * Math.clamp(elapsed, 0, COLOR_FADE_MS) / COLOR_FADE_MS);
        return 0xFF000000 | red << 16 | (255 - red) << 8;
    }

    private static boolean active(MinecraftClient client) {
        return client.world != null && client.player != null && SkyblockData.isSkyblock()
                && SkyblockData.currentLocation() == Location.CRYSTAL_HOLLOWS;
    }

    private void clear() {
        tracked.clear();
        aimPoints.clear();
    }

    private record AimPoint(Vec3d position, long expiresAt) {}
}
