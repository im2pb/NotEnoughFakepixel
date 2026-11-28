package com.nef.notenoughfakepixel.features.skyblock.diana;

import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.List;

/** Fits the distance encoded by Fakepixel's rising Echo pitch along the first straight part of the trail. */
final class EchoTrail {
    private static final long CAST_WINDOW_MS = 3_000;
    private static final int MAX_POINTS = 18;
    private final List<Vec3d> points = new ArrayList<>(MAX_POINTS);
    private final List<PitchSample> pitches = new ArrayList<>(MAX_POINTS);
    private Vec3d origin;
    private Vec3d lava;
    private long lavaTime;
    private long expiresAt;

    void start(Vec3d eye, long now) {
        clear();
        origin = eye;
        expiresAt = now + CAST_WINDOW_MS;
    }

    boolean active(long now) {
        return origin != null && now < expiresAt;
    }

    void lava(Vec3d position, long now) {
        if (!active(now) || points.size() >= MAX_POINTS || position.squaredDistanceTo(origin) > 24 * 24) return;
        lava = position;
        lavaTime = now;
    }

    void spark(Vec3d position, long now) {
        if (!active(now) || points.size() >= MAX_POINTS || lava == null || now - lavaTime > 160
                || lava.squaredDistanceTo(position) > 0.0001) return;
        lava = null;
        if (points.isEmpty()) {
            if (position.squaredDistanceTo(origin) <= 3 * 3) points.add(position);
            return;
        }

        Vec3d step = position.subtract(points.getLast());
        double length = step.length();
        if (length < 0.65 || length > 1.35) return;
        if (points.size() >= 2 && step.normalize().dotProduct(direction()) < 0.985) return;
        points.add(position);
    }

    boolean sound(Vec3d position, float pitch, long now) {
        if (!active(now) || points.isEmpty() || pitch < 0.46F || pitch > 2.01F
                || position.squaredDistanceTo(points.getLast()) > 0.25 * 0.25) return false;
        int index = points.size() - 1;
        if (!pitches.isEmpty() && (pitches.getLast().index() == index || pitch + 0.02 < pitches.getLast().pitch())) return false;
        pitches.add(new PitchSample(index, pitch));
        return true;
    }

    Vec3d estimate() {
        if (points.size() < 3 || pitches.size() < 3) return null;
        double sumX = 0, sumY = 0, sumXX = 0, sumXY = 0;
        for (var sample : pitches) {
            double x = sample.index();
            double y = sample.pitch();
            sumX += x;
            sumY += y;
            sumXX += x * x;
            sumXY += x * y;
        }
        int count = pitches.size();
        double slope = (count * sumXY - sumX * sumY) / (count * sumXX - sumX * sumX);
        double distance = 1.5 / slope;
        if (!Double.isFinite(distance) || distance < points.size() - 1 || distance > 600) return null;

        // The first particle is one step from the casting eye. The server aims two blocks above the burrow.
        return points.getFirst().add(direction().multiply(distance - 1)).add(0, -3, 0);
    }

    private Vec3d direction() {
        return points.getLast().subtract(points.getFirst()).normalize();
    }

    void clear() {
        points.clear();
        pitches.clear();
        origin = null;
        lava = null;
    }

    private record PitchSample(int index, float pitch) {}
}
