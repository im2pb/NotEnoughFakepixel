package com.nef.notenoughfakepixel.features.skyblock.mining.crystalhollows.treasure;

import net.minecraft.block.Blocks;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.world.chunk.ChunkStatus;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

final class DivanTreasureSolver {
    private static final int MAX_READINGS = 12;
    private static final double MIN_MOVEMENT = 1.25;
    private static final double CHANGE_SLACK = 2.5;
    private static final double MAX_ERROR = 1.5;
    private static final double AMBIGUITY = 0.35;

    private final List<Reading> readings = new ArrayList<>(MAX_READINGS);

    boolean add(Vec3d position, double distance) {
        if (!readings.isEmpty()) {
            Reading last = readings.getLast();
            double movement = position.distanceTo(last.position());
            double difference = Math.abs(distance - last.distance());
            if (difference < 0.01) return false; // Fakepixel repeats the same action-bar reading between beeps.
            if (difference > movement + CHANGE_SLACK) readings.clear();
            else if (movement < MIN_MOVEMENT) return false;
        }
        if (readings.size() == MAX_READINGS) readings.removeFirst();
        readings.add(new Reading(position, distance));
        return true;
    }

    List<BlockPos> guess(ClientWorld world) {
        if (readings.size() < 2) return List.of();
        Reading seed = readings.stream().min(Comparator.comparingDouble(Reading::distance)).orElseThrow();
        Vec3d center = seed.position();
        double radius = seed.distance() + CHANGE_SLACK;
        int minY = Math.max(world.getBottomY(), MathHelper.floor(center.y - radius));
        int maxY = Math.min((world.getBottomY() + world.getHeight() - 1), MathHelper.floor(center.y + radius));
        int minChunkX = MathHelper.floor(center.x - radius) >> 4;
        int maxChunkX = MathHelper.floor(center.x + radius) >> 4;
        int minChunkZ = MathHelper.floor(center.z - radius) >> 4;
        int maxChunkZ = MathHelper.floor(center.z + radius) >> 4;
        var candidates = new ArrayList<Candidate>();
        var pos = new BlockPos.Mutable();
        for (int chunkX = minChunkX; chunkX <= maxChunkX; chunkX++) {
            for (int chunkZ = minChunkZ; chunkZ <= maxChunkZ; chunkZ++) {
                var chunk = world.getChunkManager().getChunk(chunkX, chunkZ, ChunkStatus.FULL, false);
                if (chunk == null) continue;
                for (int sectionY = minY >> 4; sectionY <= maxY >> 4; sectionY++) {
                    var section = chunk.getSectionArray()[sectionY - world.getBottomSectionCoord()];
                    if (section != null && section.hasAny(state -> state.isOf(Blocks.GOLD_BLOCK))) {
                        scanSection(world, section, chunkX << 4, sectionY << 4, chunkZ << 4, seed, pos, candidates);
                    }
                }
            }
        }
        return best(candidates);
    }

    private void scanSection(ClientWorld world, ChunkSection section, int baseX, int baseY, int baseZ,
                             Reading seed, BlockPos.Mutable pos, List<Candidate> candidates) {
        for (int y = 0; y < 16; y++) {
            for (int z = 0; z < 16; z++) {
                for (int x = 0; x < 16; x++) {
                    if (!section.getBlockState(x, y, z).isOf(Blocks.GOLD_BLOCK)) continue;
                    int blockX = baseX + x;
                    int blockY = baseY + y;
                    int blockZ = baseZ + z;
                    if (Math.abs(seed.residual(blockX, blockY, blockZ)) > CHANGE_SLACK) continue;
                    double error = error(blockX, blockY, blockZ);
                    pos.set(blockX, blockY, blockZ);
                    if (error <= MAX_ERROR * MAX_ERROR && world.getBlockState(pos.up()).isAir()) {
                        candidates.add(new Candidate(pos.toImmutable(), error));
                    }
                }
            }
        }
    }

    double error(int x, int y, int z) {
        double sum = 0;
        for (Reading reading : readings) {
            double residual = reading.residual(x, y, z);
            sum += residual * residual;
        }
        return sum / readings.size();
    }

    static List<BlockPos> best(List<Candidate> candidates) {
        if (candidates.isEmpty()) return List.of();
        candidates.sort(Comparator.comparingDouble(Candidate::error));
        Candidate best = candidates.getFirst();
        for (int i = 1; i < candidates.size(); i++) {
            Candidate next = candidates.get(i);
            if (next.error() - best.error() > AMBIGUITY) break;
            if (next.pos().getSquaredDistance(best.pos()) >= 4) return List.of(best.pos(), next.pos());
        }
        return List.of(best.pos());
    }

    void clear() {
        readings.clear();
    }

    record Candidate(BlockPos pos, double error) {}

    private record Reading(Vec3d position, double distance) {
        double residual(int x, int y, int z) {
            return Math.sqrt(position.squaredDistanceTo(x + 0.5, y + 0.5, z + 0.5)) - distance;
        }
    }
}
