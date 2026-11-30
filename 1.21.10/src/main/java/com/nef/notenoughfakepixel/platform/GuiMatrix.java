package com.nef.notenoughfakepixel.platform;

import com.nef.notenoughfakepixel.mixin.DrawContextTextureAccessor;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Identifier;
import net.minecraft.client.gl.RenderPipelines;

public record GuiMatrix(DrawContext context) {
    public void push() { context.getMatrices().pushMatrix(); }
    public void pop() { context.getMatrices().popMatrix(); }
    public void translate(float x, float y, float depth) {
        if (depth > 0) context.createNewRootLayer();
        context.getMatrices().translate(x, y);
    }
    public void scale(float x, float y, float z) { context.getMatrices().scale(x, y); }
    public void rotateDegrees(float degrees) { rotate((float) Math.toRadians(degrees)); }
    public void rotate(float radians) { context.getMatrices().rotate(radians); }
    public static void flush(DrawContext context) { context.createNewRootLayer(); }

    public static void border(DrawContext context, int x, int y, int width, int height, int color) {
        context.drawStrokedRectangle(x, y, width, height, color);
    }

    public static void stackOverlay(DrawContext context, TextRenderer font, ItemStack stack, int x, int y) {
        context.drawStackOverlay(font, stack, x, y);
    }

    public static void fillOverlay(DrawContext context, int left, int top, int right, int bottom, int color) {
        context.fill(left, top, right, bottom, color);
    }

    public static void texture(DrawContext context, Identifier texture, int x, int y, float u, float v, int width, int height,
                               int textureWidth, int textureHeight) {
        context.drawTexture(RenderPipelines.GUI_TEXTURED, texture, x, y, u, v, width, height, textureWidth, textureHeight);
    }

    public static void texture(DrawContext context, Identifier texture, int x, int y, int width, int height, float u, float v,
                               int regionWidth, int regionHeight, int textureWidth, int textureHeight) {
        context.drawTexture(RenderPipelines.GUI_TEXTURED, texture, x, y, u, v, width, height, regionWidth, regionHeight,
                textureWidth, textureHeight);
    }

    public static void tintedTexture(DrawContext context, Identifier texture, int left, int right, int top, int bottom, int z,
                                     float u1, float u2, float v1, float v2, float red, float green, float blue, float alpha) {
        int argb = Math.round(alpha * 255) << 24 | Math.round(red * 255) << 16
                | Math.round(green * 255) << 8 | Math.round(blue * 255);
        ((DrawContextTextureAccessor) (Object) context).nef$submitTintedTexture(
                RenderPipelines.GUI_TEXTURED, texture, left, right, top, bottom, u1, u2, v1, v2, argb);
    }
}
