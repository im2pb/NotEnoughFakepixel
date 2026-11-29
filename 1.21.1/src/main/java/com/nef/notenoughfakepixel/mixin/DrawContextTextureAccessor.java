package com.nef.notenoughfakepixel.mixin;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(DrawContext.class)
public interface DrawContextTextureAccessor {
    @Invoker("drawTexturedQuad")
    void nef$drawTintedTexture(Identifier texture, int left, int right, int top, int bottom, int z,
                               float u1, float u2, float v1, float v2, float red, float green, float blue, float alpha);
}
