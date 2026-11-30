package com.nef.notenoughfakepixel.mixin;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(DrawContext.class)
public interface DrawContextTextureAccessor {
    @Invoker("drawTexturedQuad")
    void nef$submitTintedTexture(RenderPipeline pipeline, Identifier texture, int left, int right, int top, int bottom,
                                 float u1, float u2, float v1, float v2, int color);

}
