package com.nef.notenoughfakepixel.platform;

import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.Vec3d;

import java.util.function.Consumer;

public record WorldFrame(ClientWorld world, Camera camera, MatrixStack matrixStack, float tickDelta) {
    public static void register(Consumer<WorldFrame> listener) {
        WorldRenderEvents.END_MAIN.register(frame -> {
            var client = MinecraftClient.getInstance();
            listener.accept(new WorldFrame(client.world, frame.gameRenderer().getCamera(), frame.matrices(),
                    client.getRenderTickCounter().getTickProgress(false)));
        });
    }

    public Vec3d cameraPosition() {
        return camera.getCameraPos();
    }
}
