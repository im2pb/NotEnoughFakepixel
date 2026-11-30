package com.nef.notenoughfakepixel.platform;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderPhase;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;

import java.util.OptionalDouble;

public final class WorldLayers {
    private WorldLayers() {}

    public static RenderLayer overlay(String name, boolean filled, boolean throughWalls, double width) {
        var pipeline = RenderPipeline.builder(filled ? RenderPipelines.POSITION_COLOR_SNIPPET
                        : RenderPipelines.RENDERTYPE_LINES_SNIPPET)
                .withLocation(Identifier.of("notenoughfakepixel", name))
                .withVertexFormat(filled ? VertexFormats.POSITION_COLOR : VertexFormats.POSITION_COLOR_NORMAL,
                        filled ? VertexFormat.DrawMode.TRIANGLE_STRIP : VertexFormat.DrawMode.LINES)
                .withDepthTestFunction(throughWalls ? DepthTestFunction.NO_DEPTH_TEST : DepthTestFunction.LEQUAL_DEPTH_TEST)
                .withDepthWrite(false)
                .withCull(false)
                .withBlend(BlendFunction.TRANSLUCENT)
                .build();
        var params = RenderLayer.MultiPhaseParameters.builder();
        if (!filled) params.lineWidth(new RenderPhase.LineWidth(OptionalDouble.of(width)));
        return RenderLayer.of(name, 4096, pipeline, params.build(false));
    }

    public static RenderLayer beacon(String name, Identifier texture, boolean translucent) {
        var pipeline = RenderPipeline.builder(RenderPipelines.RENDERTYPE_BEACON_BEAM_SNIPPET)
                .withLocation(Identifier.of("notenoughfakepixel", name))
                .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                .withDepthWrite(false);
        if (translucent) pipeline.withBlend(BlendFunction.TRANSLUCENT);
        else pipeline.withoutBlend();
        return RenderLayer.of(name, 1536, false, true, pipeline.build(), RenderLayer.MultiPhaseParameters.builder()
                .texture(new RenderPhase.Texture(texture, false)).build(false));
    }
}
