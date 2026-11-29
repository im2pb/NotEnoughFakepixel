package com.nef.notenoughfakepixel.features.skyblock.mining.crystalhollows.treasure;

import com.nef.notenoughfakepixel.config.ClientConfig;
import com.nef.notenoughfakepixel.env.registers.RegisterInstance;
import com.nef.notenoughfakepixel.features.skyblock.overlays.waypoints.IslandWaypoints.Waypoint;
import com.nef.notenoughfakepixel.features.skyblock.overlays.waypoints.WaypointRenderer;
import com.nef.notenoughfakepixel.serverdata.SkyblockData;
import com.nef.notenoughfakepixel.utils.ConfigColor;
import com.nef.notenoughfakepixel.utils.WorldBoxRenderer;
import com.nef.notenoughfakepixel.variables.Area;
import com.nef.notenoughfakepixel.variables.Location;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientWorldEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.block.BlockState;
import net.minecraft.block.ChestBlock;
import net.minecraft.client.MinecraftClient;
import net.minecraft.network.packet.s2c.play.ChunkDeltaUpdateS2CPacket;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Util;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

public final class MetalDetectorGuesser implements ClientModInitializer {
    private static final Pattern DISTANCE = Pattern.compile("\\bTREASURE:\\s*(\\d{1,3}(?:[.,]\\d{1,4})?)\\s*m\\b");
    private static final Pattern LOOTED = Pattern.compile("You found .+ with your Metal Detector!");
    private static final double MAX_DISTANCE = 192;
    private static final long READING_TTL_MS = 2_500;

    @RegisterInstance
    public static final MetalDetectorGuesser INSTANCE = new MetalDetectorGuesser();

    private final DivanTreasureSolver solver = new DivanTreasureSolver();
    private final ConfigColor color = new ConfigColor();
    private final WaypointRenderer waypoints = new WaypointRenderer();
    private final WorldBoxRenderer tracer = new WorldBoxRenderer();
    private final Map<BlockPos, Long> revealed = new LinkedHashMap<>();
    private List<Waypoint> markers = List.of();
    private BlockPos confirmed;
    private double lastDistance = Double.NaN;
    private long lastReadingAt;
    private double staleDistance = Double.NaN;
    private long ignoreStaleUntil;

    private MetalDetectorGuesser() {}

    @Override
    public void onInitializeClient() {
        ClientReceiveMessageEvents.GAME.register(this::onMessage);
        ClientWorldEvents.AFTER_CLIENT_WORLD_CHANGE.register((client, world) -> clear());
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (!active(client)) clear();
            else {
                long now = Util.getMeasuringTimeMs();
                revealed.values().removeIf(at -> now - at > READING_TTL_MS);
            }
        });
        WorldRenderEvents.LAST.register(this::render);
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> {
            waypoints.close();
            tracer.close();
        });
    }

    private void onMessage(Text text, boolean actionBar) {
        var client = MinecraftClient.getInstance();
        if (!active(client)) return;

        String message = Formatting.strip(text.getString()).strip();
        if (!actionBar && LOOTED.matcher(message).matches()) {
            finishTreasure();
            return;
        }
        if (!actionBar) return;

        double distance = readDistance(message);
        if (!Double.isFinite(distance)) return;
        long now = Util.getMeasuringTimeMs();
        if (now < ignoreStaleUntil && distance == staleDistance) return;

        Vec3d player = client.player.getPos();
        lastDistance = distance;
        lastReadingAt = now;
        if (confirmed != null) {
            if (Math.abs(player.distanceTo(Vec3d.ofCenter(confirmed)) - distance) <= 3) return;
            confirmed = null;
            solver.clear();
        }
        if (confirmReveal(player, now)) return;
        if (solver.add(player, distance)) {
            List<BlockPos> guesses = solver.guess(client.world);
            markers = switch (guesses.size()) {
                case 0 -> List.of();
                case 1 -> List.of(marker("Treasure?", guesses.getFirst().up()));
                default -> List.of(marker("Guess A", guesses.getFirst().up()), marker("Guess B", guesses.get(1).up()));
            };
        }
    }

    static double readDistance(String message) {
        var match = DISTANCE.matcher(message);
        if (!match.find()) return Double.NaN;
        double distance = Double.parseDouble(match.group(1).replace(',', '.'));
        return distance <= MAX_DISTANCE ? distance : Double.NaN;
    }

    public void observeBlock(MinecraftClient client, BlockPos pos, BlockState state) {
        if (active(client) && (state.getBlock() instanceof ChestBlock || pos.equals(confirmed))) {
            updateBlock(client, pos, state);
        }
    }

    public void observeChunkDelta(MinecraftClient client, ChunkDeltaUpdateS2CPacket packet) {
        if (active(client)) {
            packet.visitUpdates((pos, state) -> updateBlock(client, pos, state));
        }
    }

    private void updateBlock(MinecraftClient client, BlockPos pos, BlockState state) {
        if (!(state.getBlock() instanceof ChestBlock)) {
            revealed.remove(pos);
            if (pos.equals(confirmed)) finishTreasure();
            return;
        }
        var player = client.player.getPos();
        if (confirmed == null && player.squaredDistanceTo(Vec3d.ofCenter(pos)) <= 25) {
            long now = Util.getMeasuringTimeMs();
            // The reveal can arrive before the action bar has delivered its first reading.
            revealed.put(pos.toImmutable(), now);
            confirmReveal(player, now);
        }
    }

    private boolean confirmReveal(Vec3d player, long now) {
        if (!Double.isFinite(lastDistance) || now - lastReadingAt > READING_TTL_MS) return false;
        BlockPos closest = null;
        double bestError = 2.5;
        for (var entry : revealed.entrySet()) {
            if (now - entry.getValue() > READING_TTL_MS) continue;
            double distance = player.distanceTo(Vec3d.ofCenter(entry.getKey()));
            double error = Math.abs(distance - lastDistance);
            if (distance <= 5 && error < bestError) {
                bestError = error;
                closest = entry.getKey();
            }
        }
        if (closest == null) return false;
        confirmed = closest;
        markers = List.of(marker("TREASURE!", confirmed));
        revealed.clear();
        return true;
    }

    private void render(WorldRenderContext context) {
        var client = MinecraftClient.getInstance();
        if (markers.isEmpty() || !active(client) || context.world() != client.world
                || !ClientConfig.configuration().waypoints.generalWaypointToggle) return;

        int argb = color.resolve(ClientConfig.configuration().mining.metalDetector.crystalDivanWaypointColor);
        waypoints.render(context, markers, true, argb, 3, true, true);
        if (confirmed != null) {
            var eye = client.player.getCameraPosVec(context.tickCounter().getTickDelta(false));
            var target = Vec3d.ofCenter(confirmed);
            var start = eye.add(target.subtract(eye).normalize().multiply(0.1));
            tracer.drawPath(context, List.of(start, target), 0xFF000000 | argb, true);
        }
    }

    private static Waypoint marker(String label, BlockPos pos) {
        return Waypoint.atBlock(label, pos.getX(), pos.getY(), pos.getZ());
    }

    private static boolean active(MinecraftClient client) {
        return client.world != null && client.player != null && SkyblockData.isSkyblock()
                && SkyblockData.currentLocation() == Location.CRYSTAL_HOLLOWS && SkyblockData.currentArea() == Area.CH_MINES_OF_DIVAN
                && ClientConfig.configuration().mining.crystalHollows.crystalMetalDetector;
    }

    private void finishTreasure() {
        double previous = Double.isFinite(lastDistance) ? lastDistance : staleDistance;
        clear();
        staleDistance = previous;
        ignoreStaleUntil = Util.getMeasuringTimeMs() + 1_500;
    }

    private void clear() {
        solver.clear();
        revealed.clear();
        confirmed = null;
        markers = List.of();
        lastDistance = Double.NaN;
        lastReadingAt = 0;
        staleDistance = Double.NaN;
        ignoreStaleUntil = 0;
    }
}
