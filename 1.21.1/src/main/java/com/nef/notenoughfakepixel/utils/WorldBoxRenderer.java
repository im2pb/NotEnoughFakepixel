package com.nef.notenoughfakepixel.utils;

import com.mojang.blaze3d.systems.RenderSystem;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderPhase;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.opengl.GL11;

import java.util.Collection;
import java.util.List;
import java.util.OptionalDouble;
import java.util.function.IntUnaryOperator;

public final class WorldBoxRenderer implements AutoCloseable {
    private BufferAllocator allocator;
    private VertexConsumerProvider.Immediate consumers;

    public void draw(WorldRenderContext context, Collection<Marker> markers, boolean filled, boolean throughWalls) {
        if (markers.isEmpty() || context.matrixStack() == null) return;
        prepareBuffer();

        RenderLayer layer = filled
                ? (throughWalls ? Layers.THROUGH_WALL_FILL : Layers.FILL)
                : (throughWalls ? Layers.THROUGH_WALL_LINES : Layers.LINES);
        var matrices = context.matrixStack();
        var camera = context.camera().getPos();
        boolean depthWasEnabled = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
        try {
            if (throughWalls) RenderSystem.disableDepthTest();
            else RenderSystem.enableDepthTest();

            var vertices = consumers.getBuffer(layer);
            for (Marker marker : markers) {
                Box box = marker.box().offset(-camera.x, -camera.y, -camera.z);
                int color = marker.color();
                float red = channel(color, 16);
                float green = channel(color, 8);
                float blue = channel(color, 0);
                float alpha = channel(color, 24);
                if (filled) {
                    WorldRenderer.renderFilledBox(matrices, vertices, box.minX, box.minY, box.minZ,
                            box.maxX, box.maxY, box.maxZ, red, green, blue, alpha);
                } else {
                    WorldRenderer.drawBox(matrices, vertices, box, red, green, blue, alpha);
                }
            }
            consumers.draw();
        } finally {
            if (depthWasEnabled) RenderSystem.enableDepthTest();
            else RenderSystem.disableDepthTest();
        }
    }

    public void drawPath(WorldRenderContext context, List<Vec3d> path, int color, boolean throughWalls) {
        drawPath(context, path, index -> color, throughWalls);
    }

    public void drawPath(WorldRenderContext context, List<Vec3d> path, IntUnaryOperator colorAt, boolean throughWalls) {
        if (path.size() < 2 || context.matrixStack() == null) return;
        prepareBuffer();

        var matrix = context.matrixStack().peek();
        var camera = context.camera().getPos();
        boolean depthWasEnabled = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
        try {
            if (throughWalls) RenderSystem.disableDepthTest();
            else RenderSystem.enableDepthTest();

            var vertices = consumers.getBuffer(throughWalls ? Layers.THROUGH_WALL_LINES : Layers.LINES);
            for (int i = 1; i < path.size(); i++) {
                Vec3d from = path.get(i - 1).subtract(camera);
                Vec3d to = path.get(i).subtract(camera);
                Vec3d direction = to.subtract(from).normalize();
                vertices.vertex(matrix, (float) from.x, (float) from.y, (float) from.z).color(colorAt.applyAsInt(i - 1))
                        .normal(matrix, (float) direction.x, (float) direction.y, (float) direction.z);
                vertices.vertex(matrix, (float) to.x, (float) to.y, (float) to.z).color(colorAt.applyAsInt(i))
                        .normal(matrix, (float) direction.x, (float) direction.y, (float) direction.z);
            }
            consumers.draw();
        } finally {
            if (depthWasEnabled) RenderSystem.enableDepthTest();
            else RenderSystem.disableDepthTest();
        }
    }

    public void drawBillboards(WorldRenderContext context, Collection<Vec3d> points, float size, int color) {
        if (points.isEmpty() || context.matrixStack() == null) return;
        prepareBuffer();

        var matrices = context.matrixStack();
        var camera = context.camera();
        float half = size / 2;
        boolean depthWasEnabled = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
        try {
            RenderSystem.disableDepthTest();
            for (var point : points) {
                matrices.push();
                try {
                    var offset = point.subtract(camera.getPos());
                    matrices.translate(offset.x, offset.y, offset.z);
                    matrices.multiply(camera.getRotation());
                    var matrix = matrices.peek();
                    var vertices = consumers.getBuffer(Layers.THROUGH_WALL_FILL);
                    vertices.vertex(matrix, -half, -half, 0).color(color);
                    vertices.vertex(matrix, -half, half, 0).color(color);
                    vertices.vertex(matrix, half, -half, 0).color(color);
                    vertices.vertex(matrix, half, half, 0).color(color);
                    consumers.draw();
                } finally {
                    matrices.pop();
                }
            }
        } finally {
            if (depthWasEnabled) RenderSystem.enableDepthTest();
            else RenderSystem.disableDepthTest();
        }
    }

    private void prepareBuffer() {
        if (allocator == null) {
            allocator = new BufferAllocator(4096);
            consumers = VertexConsumerProvider.immediate(allocator);
        }
    }

    private static float channel(int color, int shift) {
        return ((color >>> shift) & 0xFF) / 255.0F;
    }

    @Override
    public void close() {
        if (allocator != null) {
            allocator.close();
            allocator = null;
            consumers = null;
        }
    }

    public record Marker(Box box, int color) {
    }

    private static final class Layers {
        private static final RenderLayer FILL = create("nef_box_fill", true, false);
        private static final RenderLayer THROUGH_WALL_FILL = create("nef_box_fill_through_walls", true, true);
        private static final RenderLayer LINES = create("nef_box_lines", false, false);
        private static final RenderLayer THROUGH_WALL_LINES = create("nef_box_lines_through_walls", false, true);

        private static RenderLayer create(String name, boolean filled, boolean throughWalls) {
            var phases = RenderLayer.MultiPhaseParameters.builder()
                    .program(filled ? RenderPhase.COLOR_PROGRAM : RenderPhase.LINES_PROGRAM)
                    .transparency(RenderPhase.TRANSLUCENT_TRANSPARENCY)
                    .cull(RenderPhase.DISABLE_CULLING)
                    .depthTest(throughWalls ? RenderPhase.ALWAYS_DEPTH_TEST : RenderPhase.LEQUAL_DEPTH_TEST)
                    .writeMaskState(RenderPhase.COLOR_MASK);
            if (!filled) phases.lineWidth(new RenderPhase.LineWidth(OptionalDouble.of(3)));
            return RenderLayer.of(name, filled ? VertexFormats.POSITION_COLOR : VertexFormats.LINES,
                    filled ? VertexFormat.DrawMode.TRIANGLE_STRIP : VertexFormat.DrawMode.LINES,
                    4096, false, false, phases.build(false));
        }
    }
}
