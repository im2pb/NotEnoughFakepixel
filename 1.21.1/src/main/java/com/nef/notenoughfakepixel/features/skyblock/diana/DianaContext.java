package com.nef.notenoughfakepixel.features.skyblock.diana;

import com.nef.notenoughfakepixel.serverdata.SkyblockData;
import com.nef.notenoughfakepixel.utils.WorldBoxRenderer;
import com.nef.notenoughfakepixel.variables.Mayor;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.render.Camera;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

import java.util.List;

public final class DianaContext {
    private DianaContext() {}

    public static boolean active() {
        return SkyblockData.isSkyblock() && SkyblockData.currentLocation().isHub() && SkyblockData.isMayor(Mayor.DIANA);
    }

    static Vec3d tracerStart(Camera camera) {
        // Start in front of the view center so the tracer does not collapse to a point in first person.
        return camera.getPos().add(Vec3d.fromPolar(camera.getPitch(), camera.getYaw()).multiply(0.25));
    }

    static void drawTracer(WorldBoxRenderer renderer, WorldRenderContext context, Vec3d start, BlockPos target, int color) {
        Vec3d end = Vec3d.ofBottomCenter(target);
        if ((color >>> 24) > 0 && start.squaredDistanceTo(end) > 0.01) {
            renderer.drawPath(context, List.of(start, end), color, true);
        }
    }
}
