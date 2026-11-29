package com.nef.notenoughfakepixel.features.skyblock.dungeons;

import com.nef.notenoughfakepixel.config.ClientConfig;
import com.nef.notenoughfakepixel.env.registers.RegisterInstance;
import com.nef.notenoughfakepixel.utils.WorldBoxRenderer;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientWorldEvents;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.BlockView;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class TeleportMazeSolver implements ClientModInitializer {
    private static final int PAD_Y = 69;
    private static final int SCAN_RADIUS = 21;
    private static final int UNTRIED = 0x9A1CE763;
    private static final int VISITED = 0x9AFF3D3D;
    // The cages have a pad in each corner. Fakepixel randomizes the links between pads.
    private static final int[][] CAGES = {{6, 4}, {14, 4}, {22, 4}, {22, 12}, {22, 20}, {6, 20}, {14, 20}};

    @RegisterInstance
    public static final TeleportMazeSolver INSTANCE = new TeleportMazeSolver();

    private final WorldBoxRenderer renderer = new WorldBoxRenderer();
    private final Set<BlockPos> used = new HashSet<>();
    private Room room;
    private int ticksUntilScan;

    private TeleportMazeSolver() {}

    @Override
    public void onInitializeClient() {
        ClientTickEvents.END_CLIENT_TICK.register(this::tick);
        ClientWorldEvents.AFTER_CLIENT_WORLD_CHANGE.register((client, world) -> reset());
        WorldRenderEvents.LAST.register(this::render);
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> renderer.close());
    }

    private void tick(MinecraftClient client) {
        if (!enabled() || client.player == null || client.world == null) {
            reset();
        } else if (room == null && atPadLevel(client.player.getY()) && --ticksUntilScan <= 0) {
            ticksUntilScan = 15;
            room = findRoom(client.world, client.player.getBlockPos());
        }
    }

    public void observeTeleport(PlayerEntity player, Vec3d before) {
        Vec3d after = player.getPos();
        if (!enabled() || !atPadLevel(before.y) || !atPadLevel(after.y) || before.squaredDistanceTo(after) < 4) return;
        if (room == null) room = findRoom(player.getWorld(), BlockPos.ofFloored(before));
        if (room == null) return;

        var from = nearestPad(room, before, 1.9);
        var to = nearestPad(room, after, 2.4);
        if (from != null && to != null && !from.equals(to)) {
            used.add(from);
            used.add(to);
        }
    }

    private void render(WorldRenderContext context) {
        var client = MinecraftClient.getInstance();
        var player = client.player;
        if (room == null || player == null || context.world() != client.world
                || !enabled() || !atPadLevel(player.getY())) return;

        for (Cell cell : room.cells()) {
            if (!cell.contains(player.getBlockPos())) continue;
            var markers = new ArrayList<WorldBoxRenderer.Marker>();
            for (BlockPos pos : cell.pads()) {
                if (!context.world().getBlockState(pos).isOf(Blocks.END_PORTAL_FRAME)) continue;
                var box = new Box(pos.getX() + 0.04, PAD_Y + 0.7, pos.getZ() + 0.04,
                        pos.getX() + 0.96, PAD_Y + 0.9, pos.getZ() + 0.96);
                markers.add(new WorldBoxRenderer.Marker(box, used.contains(pos) ? VISITED : UNTRIED));
            }
            renderer.draw(context, markers, true, false);
            return;
        }
    }

    static Room findRoom(BlockView world, BlockPos player) {
        var center = player.withY(PAD_Y);
        for (var pos : BlockPos.iterate(center.add(-SCAN_RADIUS, 0, -SCAN_RADIUS), center.add(SCAN_RADIUS, 0, SCAN_RADIUS))) {
            if (!world.getBlockState(pos).isOf(Blocks.END_PORTAL_FRAME)) continue;
            for (var xAxis : Direction.Type.HORIZONTAL) {
                if (!world.getBlockState(pos.offset(xAxis, 2)).isOf(Blocks.END_PORTAL_FRAME)) continue;
                var zAxis = xAxis.rotateYClockwise();
                var origin = pos.offset(xAxis, -12).offset(zAxis, -15);
                var cells = new ArrayList<Cell>();
                for (int[] corner : CAGES) {
                    var low = origin.offset(xAxis, corner[0]).offset(zAxis, corner[1]);
                    var high = low.offset(xAxis, 6).offset(zAxis, 6);
                    var pads = List.of(low, low.offset(xAxis, 6), high, low.offset(zAxis, 6));
                    if (pads.stream().anyMatch(pad -> !world.getBlockState(pad).isOf(Blocks.END_PORTAL_FRAME))) break;
                    var bounds = new Box(Math.min(low.getX(), high.getX()), PAD_Y, Math.min(low.getZ(), high.getZ()),
                            Math.max(low.getX(), high.getX()) + 1, PAD_Y + 1, Math.max(low.getZ(), high.getZ()) + 1);
                    cells.add(new Cell(bounds, pads));
                }
                if (cells.size() != CAGES.length) continue;

                var start = pos.toImmutable();
                var end = start.offset(xAxis, 2);
                cells.add(new Cell(new Box(start), List.of(start)));
                return new Room(List.copyOf(cells), end);
            }
        }
        return null;
    }

    static BlockPos nearestPad(Room room, Vec3d point, double range) {
        double distance = range * range;
        BlockPos nearest = null;
        for (Cell cell : room.cells()) {
            for (BlockPos pos : cell.pads()) {
                double candidate = horizontalDistance(pos, point);
                if (candidate <= distance) {
                    nearest = pos;
                    distance = candidate;
                }
            }
        }
        return horizontalDistance(room.exit(), point) < distance ? room.exit() : nearest;
    }

    private static double horizontalDistance(BlockPos pos, Vec3d point) {
        double dx = pos.getX() + 0.5 - point.x;
        double dz = pos.getZ() + 0.5 - point.z;
        return dx * dx + dz * dz;
    }

    private static boolean atPadLevel(double y) {
        return y >= PAD_Y && y <= PAD_Y + 3;
    }

    private static boolean enabled() {
        return DungeonContext.active() && ClientConfig.configuration().dungeons.puzzles.dungeonsTeleportMaze;
    }

    private void reset() {
        room = null;
        used.clear();
        ticksUntilScan = 0;
    }

    record Room(List<Cell> cells, BlockPos exit) {}

    private record Cell(Box bounds, List<BlockPos> pads) {
        boolean contains(BlockPos pos) {
            return bounds.contains(pos.getX() + 0.5, PAD_Y + 0.5, pos.getZ() + 0.5);
        }
    }
}
