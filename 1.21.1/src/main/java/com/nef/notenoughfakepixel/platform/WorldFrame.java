package com.nef.notenoughfakepixel.platform;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.render.Camera;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.Vec3d;

import java.util.function.Consumer;

public record WorldFrame(ClientWorld world, Camera camera, MatrixStack matrixStack, float tickDelta) {
    public static void register(Consumer<WorldFrame> listener) {
        WorldRenderEvents.LAST.register(frame -> listener.accept(new WorldFrame(frame.world(), frame.camera(),
                frame.matrixStack(), frame.tickCounter().getTickDelta(false))));
    }

    public Vec3d cameraPosition() {
        return camera.getPos();
    }
}
