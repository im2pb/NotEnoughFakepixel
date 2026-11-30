package com.nef.notenoughfakepixel.utils;

import com.nef.notenoughfakepixel.platform.WorldFrame;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexRendering;
import com.nef.notenoughfakepixel.platform.WorldLayers;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

import java.util.Collection;
import java.util.List;
import java.util.function.IntUnaryOperator;

public final class WorldBoxRenderer implements AutoCloseable {
    private BufferAllocator allocator;
    private VertexConsumerProvider.Immediate consumers;

    public void draw(WorldFrame context, Collection<Marker> markers, boolean filled, boolean throughWalls) {
        if (markers.isEmpty() || context.matrixStack() == null) return;
        prepareBuffer();

        RenderLayer layer = filled
                ? (throughWalls ? Layers.THROUGH_WALL_FILL : Layers.FILL)
                : (throughWalls ? Layers.THROUGH_WALL_LINES : Layers.LINES);
        var matrices = context.matrixStack();
        var camera = context.cameraPosition();

        var vertices = consumers.getBuffer(layer);
        for (Marker marker : markers) {
            Box box = marker.box().offset(-camera.x, -camera.y, -camera.z);
            int color = marker.color();
            float red = channel(color, 16);
            float green = channel(color, 8);
            float blue = channel(color, 0);
            float alpha = channel(color, 24);
            if (filled) {
                VertexRendering.drawFilledBox(matrices, vertices, box.minX, box.minY, box.minZ,
                        box.maxX, box.maxY, box.maxZ, red, green, blue, alpha);
            } else {
                VertexRendering.drawBox(matrices.peek(), vertices, box, red, green, blue, alpha);
            }
        }
        consumers.draw();
    }

    public void drawPath(WorldFrame context, List<Vec3d> path, int color, boolean throughWalls) {
        drawPath(context, path, index -> color, throughWalls);
    }

    public void drawPath(WorldFrame context, List<Vec3d> path, IntUnaryOperator colorAt, boolean throughWalls) {
        if (path.size() < 2 || context.matrixStack() == null) return;
        prepareBuffer();

        var matrix = context.matrixStack().peek();
        var camera = context.cameraPosition();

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
    }

    public void drawBillboards(WorldFrame context, Collection<Vec3d> points, float size, int color) {
        if (points.isEmpty() || context.matrixStack() == null) return;
        prepareBuffer();

        var matrices = context.matrixStack();
        var camera = context.camera();
        float half = size / 2;
        for (var point : points) {
            matrices.push();
            try {
                var offset = point.subtract(camera.getCameraPos());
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
            return WorldLayers.overlay(name, filled, throughWalls, 3);
        }
    }
}
