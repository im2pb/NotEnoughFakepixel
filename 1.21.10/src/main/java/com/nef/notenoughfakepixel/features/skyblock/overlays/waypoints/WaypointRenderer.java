package com.nef.notenoughfakepixel.features.skyblock.overlays.waypoints;

import com.nef.notenoughfakepixel.config.ClientConfig;
import com.nef.notenoughfakepixel.config.features.Waypoints;
import com.nef.notenoughfakepixel.features.skyblock.overlays.waypoints.IslandWaypoints.Waypoint;
import com.nef.notenoughfakepixel.serverdata.SkyblockData;
import com.nef.notenoughfakepixel.platform.WorldFrame;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexRendering;
import com.nef.notenoughfakepixel.platform.WorldLayers;
import net.minecraft.client.render.block.entity.BeaconBlockEntityRenderer;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.Vec3d;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.SequencedMap;

public final class WaypointRenderer implements AutoCloseable {
    private static final double THROUGH_WALL_DISTANCE_SQUARED = 10 * 10;
    private static final double LABEL_RENDER_DISTANCE = 12;
    private static final int BEAM_HEIGHT = 300;
    private static final int WHITE = 0xFFFFFFFF;
    private static final int YELLOW = 0xFFFFFF55;

    private final SequencedMap<RenderLayer, BufferAllocator> beamBuffers = new LinkedHashMap<>();
    private BufferAllocator textBuffer;
    private VertexConsumerProvider.Immediate consumers;

    static Waypoints visibleSettings(WorldFrame context) {
        if (!SkyblockData.isSkyblock() || context.matrixStack() == null || context.world() == null) return null;

        Waypoints settings = ClientConfig.configuration().waypoints;
        return settings.generalWaypointToggle ? settings : null;
    }

    void render(WorldFrame context, List<Waypoint> waypoints, boolean beacons, int islandColor,
                double labelHeight, boolean showDistance) {
        render(context, waypoints, beacons, islandColor, labelHeight, showDistance, false);
    }

    public void render(WorldFrame context, List<Waypoint> waypoints, boolean beacons, int islandColor,
                       double labelHeight, boolean showDistance, boolean beamsAlwaysThroughWalls) {
        render(context, waypoints, beacons, islandColor, labelHeight, showDistance, beamsAlwaysThroughWalls, true);
    }

    public void render(WorldFrame context, List<Waypoint> waypoints, boolean beacons, int islandColor,
                       double labelHeight, boolean showDistance, boolean beamsAlwaysThroughWalls, boolean names) {
        if (waypoints.isEmpty() || context.matrixStack() == null) return;

        prepareBuffers();
        Camera camera = context.camera();
        MatrixStack matrices = context.matrixStack();
        Vec3d cameraPos = camera.getCameraPos();
        if (beacons && !beamsAlwaysThroughWalls) renderBeams(context, matrices, cameraPos, waypoints, islandColor, BeamVisibility.NEAR);

        if (beacons) renderBeams(context, matrices, cameraPos, waypoints, islandColor,
                beamsAlwaysThroughWalls ? BeamVisibility.THROUGH_WALLS : BeamVisibility.FAR);

        if (names) {
            TextRenderer font = MinecraftClient.getInstance().textRenderer;
            // See-through layers sort quads by distance. Flush shadows before submitting the lettering.
            renderLabels(matrices, camera, cameraPos, font, waypoints, labelHeight, showDistance, true);
            renderLabels(matrices, camera, cameraPos, font, waypoints, labelHeight, showDistance, false);
        }
    }

    void renderBlockMarkers(WorldFrame context, Collection<Waypoint> waypoints, int color,
                            boolean beamsAlwaysThroughWalls) {
        if (waypoints.isEmpty()) return;

        prepareBuffers();
        var matrices = context.matrixStack();
        Vec3d cameraPos = context.cameraPosition();
        if (!beamsAlwaysThroughWalls) renderBeams(context, matrices, cameraPos, waypoints, color, BeamVisibility.NEAR);
        if ((color >>> 24) != 0) renderBlockHighlights(matrices, cameraPos, waypoints, color);
        renderBeams(context, matrices, cameraPos, waypoints, color,
                beamsAlwaysThroughWalls ? BeamVisibility.THROUGH_WALLS : BeamVisibility.FAR);
    }

    private void renderBlockHighlights(MatrixStack matrices, Vec3d cameraPos, Collection<Waypoint> waypoints, int color) {
        var vertices = consumers.getBuffer(BlockHighlight.LAYER);
        float red = ((color >>> 16) & 0xFF) / 255.0F;
        float green = ((color >>> 8) & 0xFF) / 255.0F;
        float blue = (color & 0xFF) / 255.0F;
        float alpha = (color >>> 24) / 255.0F;
        for (Waypoint waypoint : waypoints) {
            double x = waypoint.x() - cameraPos.x - 0.5;
            double y = waypoint.y() - cameraPos.y;
            double z = waypoint.z() - cameraPos.z - 0.5;
            VertexRendering.drawFilledBox(matrices, vertices, x, y, z, x + 1, y + 1, z + 1, red, green, blue, alpha);
        }
        consumers.draw();
    }

    private void renderBeams(WorldFrame context, MatrixStack matrices, Vec3d cameraPos,
                             Collection<Waypoint> waypoints, int islandColor, BeamVisibility visibility) {
        boolean throughWalls = visibility != BeamVisibility.NEAR;
        var core = throughWalls ? BeamLayers.THROUGH_WALL_CORE : BeamLayers.CORE;
        var glow = throughWalls ? BeamLayers.THROUGH_WALL_GLOW : BeamLayers.GLOW;
        float tickDelta = context.tickDelta();
        long worldTime = context.world().getTime();
        for (Waypoint waypoint : waypoints) {
            if (visibility != BeamVisibility.THROUGH_WALLS) {
                double distanceSquared = cameraPos.squaredDistanceTo(waypoint.x(), waypoint.y(), waypoint.z());
                if ((distanceSquared > THROUGH_WALL_DISTANCE_SQUARED) != (visibility == BeamVisibility.FAR)) continue;
            }

            int rgb = waypoint.beamColorOverride() == null ? islandColor : waypoint.beamColorOverride();
            matrices.push();
            try {
                matrices.translate(waypoint.x() - cameraPos.x, waypoint.y() - cameraPos.y, waypoint.z() - cameraPos.z);
                float phase = (worldTime % 40) + tickDelta;
                float scroll = (phase * -0.2F) - (float) Math.floor(phase * -0.2F);
                matrices.push();
                try {
                    matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(phase * 2.25F - 45.0F));
                    drawBeam(matrices.peek(), consumers.getBuffer(core), rgb | 0xFF000000, 0.2F, scroll);
                } finally {
                    matrices.pop();
                }
                drawBeam(matrices.peek(), consumers.getBuffer(glow), (rgb & 0xFFFFFF) | 0x40000000, 0.3F, scroll);
            } finally {
                matrices.pop();
            }
        }
        consumers.draw();
    }

    private static void drawBeam(MatrixStack.Entry matrix, VertexConsumer vertices, int color, float radius, float scroll) {
        float end = BEAM_HEIGHT * (0.5F / radius) + scroll;
        beamSide(matrix, vertices, color, -radius, -radius, -radius, radius, scroll, end);
        beamSide(matrix, vertices, color, -radius, radius, radius, radius, scroll, end);
        beamSide(matrix, vertices, color, radius, radius, radius, -radius, scroll, end);
        beamSide(matrix, vertices, color, radius, -radius, -radius, -radius, scroll, end);
    }

    private static void beamSide(MatrixStack.Entry matrix, VertexConsumer vertices, int color,
                                 float x1, float z1, float x2, float z2, float bottom, float top) {
        beamVertex(matrix, vertices, color, x1, BEAM_HEIGHT, z1, 1, top);
        beamVertex(matrix, vertices, color, x1, 0, z1, 1, bottom);
        beamVertex(matrix, vertices, color, x2, 0, z2, 0, bottom);
        beamVertex(matrix, vertices, color, x2, BEAM_HEIGHT, z2, 0, top);
    }

    private static void beamVertex(MatrixStack.Entry matrix, VertexConsumer vertices, int color,
                                   float x, float y, float z, float u, float v) {
        vertices.vertex(matrix, x, y, z).color(color).texture(u, v).overlay(OverlayTexture.DEFAULT_UV)
                .light(LightmapTextureManager.MAX_LIGHT_COORDINATE).normal(matrix, 0, 1, 0);
    }

    private void renderLabels(MatrixStack matrices, Camera camera, Vec3d cameraPos, TextRenderer font,
                              List<Waypoint> waypoints, double labelHeight, boolean showDistance, boolean shadow) {
        for (Waypoint waypoint : waypoints) {
            if (!waypoint.name().isEmpty()) renderLabel(matrices, camera, cameraPos, font, waypoint, labelHeight, showDistance, shadow);
        }
        consumers.draw();
    }

    private void renderLabel(MatrixStack matrices, Camera camera, Vec3d cameraPos, TextRenderer font,
                             Waypoint waypoint, double labelHeight, boolean showDistance, boolean shadow) {
        double x = waypoint.x() - cameraPos.x;
        double y = waypoint.y() - cameraPos.y;
        double z = waypoint.z() - cameraPos.z;
        double labelY = y + labelHeight;
        double labelDistance = Math.sqrt(x * x + labelY * labelY + z * z);
        double clamped = labelDistance > LABEL_RENDER_DISTANCE ? LABEL_RENDER_DISTANCE / labelDistance : 1.0;

        matrices.push();
        try {
            matrices.translate(x * clamped, labelY * clamped, z * clamped);
            matrices.multiply(camera.getRotation());
            matrices.scale(0.05F, -0.05F, 0.05F);
            int nameColor = waypoint.labelColorOverride() == null ? WHITE : waypoint.labelColorOverride() | 0xFF000000;
            drawText(matrices, font, waypoint.name(), 0, nameColor, shadow);
            if (showDistance) {
                String distance = Math.round(Math.sqrt(x * x + y * y + z * z)) + "m";
                drawText(matrices, font, distance, font.fontHeight + 1, YELLOW, shadow);
            }
        } finally {
            matrices.pop();
        }
    }

    private void drawText(MatrixStack matrices, TextRenderer font, String text, float y, int color, boolean shadow) {
        float offset = shadow ? 1.0F : 0.0F;
        int tint = shadow ? (color & 0xFF000000) | ((color & 0x00FCFCFC) >>> 2) : color;
        font.draw(text, -font.getWidth(text) / 2.0F + offset, y + offset, tint, false, matrices.peek().getPositionMatrix(),
                consumers, TextRenderer.TextLayerType.SEE_THROUGH, 0, LightmapTextureManager.MAX_LIGHT_COORDINATE);
    }

    private void prepareBuffers() {
        if (consumers != null) return;

        for (RenderLayer layer : List.of(BeamLayers.CORE, BeamLayers.GLOW,
                BeamLayers.THROUGH_WALL_CORE, BeamLayers.THROUGH_WALL_GLOW)) {
            beamBuffers.put(layer, new BufferAllocator(layer.getExpectedBufferSize()));
        }
        textBuffer = new BufferAllocator(4096);
        consumers = VertexConsumerProvider.immediate(beamBuffers, textBuffer);
    }

    @Override
    public void close() {
        if (consumers == null) return;

        beamBuffers.values().forEach(BufferAllocator::close);
        beamBuffers.clear();
        textBuffer.close();
        textBuffer = null;
        consumers = null;
    }

    private static final class BeamLayers {
        private static final RenderLayer CORE = RenderLayer.getBeaconBeam(BeaconBlockEntityRenderer.BEAM_TEXTURE, false);
        private static final RenderLayer GLOW = RenderLayer.getBeaconBeam(BeaconBlockEntityRenderer.BEAM_TEXTURE, true);
        private static final RenderLayer THROUGH_WALL_CORE = throughWall("nef_waypoint_beam_core", false);
        private static final RenderLayer THROUGH_WALL_GLOW = throughWall("nef_waypoint_beam_glow", true);

        private static RenderLayer throughWall(String name, boolean glow) {
            return WorldLayers.beacon(name, BeaconBlockEntityRenderer.BEAM_TEXTURE, glow);
        }
    }

    private enum BeamVisibility {
        NEAR, FAR, THROUGH_WALLS
    }

    private static final class BlockHighlight {
        private static final RenderLayer LAYER = WorldLayers.overlay("waypoint_highlight", true, true, 1);
    }
}
