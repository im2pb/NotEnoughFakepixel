package com.nef.notenoughfakepixel.platform;

import net.minecraft.entity.Entity;
import net.minecraft.util.math.Vec3d;

public final class EntityInterpolation {
    private EntityInterpolation() {}

    public static Vec3d target(Entity entity) {
        return new Vec3d(entity.getLerpTargetX(), entity.getLerpTargetY(), entity.getLerpTargetZ());
    }
}
