package com.nef.notenoughfakepixel.platform;

import net.minecraft.entity.Entity;
import net.minecraft.util.math.Vec3d;

public final class EntityInterpolation {
    private EntityInterpolation() {}

    public static Vec3d target(Entity entity) {
        var interpolator = entity.getInterpolator();
        return interpolator != null && interpolator.isInterpolating() ? interpolator.getLerpedPos() : entity.getEntityPos();
    }
}
