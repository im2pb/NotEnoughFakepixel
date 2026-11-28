package com.nef.notenoughfakepixel.features.skyblock.qol;

import com.nef.notenoughfakepixel.config.ClientConfig;
import com.nef.notenoughfakepixel.env.registers.RegisterInstance;
import com.nef.notenoughfakepixel.serverdata.SkyblockData;
import com.nef.notenoughfakepixel.utils.ConfigColor;
import com.nef.notenoughfakepixel.utils.WorldBoxRenderer;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientWorldEvents;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.network.packet.s2c.play.ParticleS2CPacket;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.util.Util;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Predicate;

public final class EnderNodesHighlighter implements ClientModInitializer {
    private static final Direction[] NEIGHBORS = Direction.values();
    private static final double FACE_STRIP = 0.201;
    private static final long PARTICLE_TIMEOUT_MS = 1_750;
    private static final long MINED_GRACE_MS = 500;

    @RegisterInstance
    public static final EnderNodesHighlighter INSTANCE = new EnderNodesHighlighter();

    private final Map<BlockPos, Observation> nodes = new HashMap<>();
    private final WorldBoxRenderer renderer = new WorldBoxRenderer();
    private final ConfigColor color = new ConfigColor();
    private BlockPos lastMined;
    private long lastMinedAt;

    private EnderNodesHighlighter() {}

    @Override
    public void onInitializeClient() {
        ClientTickEvents.END_CLIENT_TICK.register(this::tick);
        ClientWorldEvents.AFTER_CLIENT_WORLD_CHANGE.register((client, world) -> clear());
        WorldRenderEvents.LAST.register(this::render);
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> renderer.close());
    }

    public void observeParticle(MinecraftClient client, ParticleS2CPacket packet) {
        if (packet.getParameters().getType() != ParticleTypes.PORTAL || !enabled() || client.world == null
                || !nodeParticle(packet)) return;

        var world = client.world;
        BlockPos pos = nodeAt(packet.getX(), packet.getY(), packet.getZ(),
                air -> world.getBlockState(air).isAir(), block -> nodeMaterial(world, block));
        if (pos == null) return;

        long now = Util.getMeasuringTimeMs();
        if (pos.equals(lastMined) && now - lastMinedAt < MINED_GRACE_MS) return;

        Observation previous = nodes.get(pos);
        nodes.put(pos, new Observation(now, previous != null && now - previous.lastSeen() < PARTICLE_TIMEOUT_MS));
    }

    public void mined(BlockPos pos) {
        if (nodes.remove(pos) == null) return;
        lastMined = pos.toImmutable();
        lastMinedAt = Util.getMeasuringTimeMs();
    }

    private static boolean nodeParticle(ParticleS2CPacket packet) {
        if (packet.getOffsetX() != 0 || packet.getOffsetY() != 0 || packet.getOffsetZ() != 0) return false;

        // Fakepixel sends individual particles with no spread. Accept both count/speed forms of that burst.
        return (packet.getCount() == 0 && packet.getSpeed() == 1) || (packet.getCount() == 1 && packet.getSpeed() == 0);
    }

    static BlockPos nodeAt(double x, double y, double z, Predicate<BlockPos> isAir, Predicate<BlockPos> isNode) {
        if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z)) return null;

        BlockPos cell = BlockPos.ofFloored(x, y, z);
        if (!isAir.test(cell)) return null;

        BlockPos match = null;
        for (Direction direction : NEIGHBORS) {
            double coordinate = direction.getAxis().choose(x, y, z);
            double fraction = coordinate - Math.floor(coordinate);
            // The particle lies within 0.2 blocks of the face, in the neighboring air cell.
            double faceDistance = direction.getDirection() == Direction.AxisDirection.NEGATIVE ? fraction : 1 - fraction;
            if (faceDistance > FACE_STRIP) continue;

            BlockPos candidate = cell.offset(direction);
            if (!isNode.test(candidate)) continue;
            if (match != null) return null;
            match = candidate;
        }
        return match;
    }

    private void tick(MinecraftClient client) {
        if (client.world == null || !enabled()) {
            clear();
            return;
        }

        long now = Util.getMeasuringTimeMs();
        nodes.entrySet().removeIf(entry -> now - entry.getValue().lastSeen() >= PARTICLE_TIMEOUT_MS
                || !nodeMaterial(client.world, entry.getKey()));
    }

    private void render(WorldRenderContext context) {
        if (nodes.isEmpty() || !enabled()) return;
        int argb = color.resolve(ClientConfig.configuration().qol.endNodesSettings.endNodeColor);
        if ((argb >>> 24) == 0) return;

        var markers = new ArrayList<WorldBoxRenderer.Marker>(nodes.size());
        nodes.forEach((pos, observation) -> {
            if (observation.confirmed()) markers.add(new WorldBoxRenderer.Marker(new Box(pos).expand(0.01), argb));
        });
        renderer.draw(context, markers, true, false);
        renderer.draw(context, markers, false, false);
    }

    private void clear() {
        nodes.clear();
        lastMined = null;
    }

    private static boolean nodeMaterial(ClientWorld world, BlockPos pos) {
        var state = world.getBlockState(pos);
        return state.isOf(Blocks.END_STONE) || state.isOf(Blocks.OBSIDIAN);
    }

    private static boolean enabled() {
        return SkyblockData.isSkyblock() && SkyblockData.currentLocation().isEnd()
                && ClientConfig.configuration().qol.endNodesSettings.qolEndNodeHighlighter;
    }

    private record Observation(long lastSeen, boolean confirmed) {}
}
