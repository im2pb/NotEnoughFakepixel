package com.nef.notenoughfakepixel.platform;

import com.nef.notenoughfakepixel.mixin.DrawContextTextureAccessor;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Identifier;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.util.math.RotationAxis;

public record GuiMatrix(DrawContext context) {
    public void push() { context.getMatrices().push(); }
    public void pop() { context.getMatrices().pop(); }
    public void translate(float x, float y, float depth) { context.getMatrices().translate(x, y, depth); }
    public void scale(float x, float y, float z) { context.getMatrices().scale(x, y, z); }
    public void rotateDegrees(float degrees) { context.getMatrices().multiply(RotationAxis.POSITIVE_Z.rotationDegrees(degrees)); }
    public void rotate(float radians) { context.getMatrices().multiply(RotationAxis.POSITIVE_Z.rotation(radians)); }
    public static void flush(DrawContext context) { context.draw(); }

    public static void border(DrawContext context, int x, int y, int width, int height, int color) {
        context.drawBorder(x, y, width, height, color);
    }

    public static void stackOverlay(DrawContext context, TextRenderer font, ItemStack stack, int x, int y) {
        context.drawItemInSlot(font, stack, x, y);
    }

    public static void fillOverlay(DrawContext context, int left, int top, int right, int bottom, int color) {
        context.fill(RenderLayer.getGuiOverlay(), left, top, right, bottom, color);
    }

    public static void texture(DrawContext context, Identifier texture, int x, int y, float u, float v, int width, int height,
                               int textureWidth, int textureHeight) {
        context.drawTexture(texture, x, y, u, v, width, height, textureWidth, textureHeight);
    }

    public static void texture(DrawContext context, Identifier texture, int x, int y, int width, int height, float u, float v,
                               int regionWidth, int regionHeight, int textureWidth, int textureHeight) {
        context.drawTexture(texture, x, y, width, height, u, v, regionWidth, regionHeight,
                textureWidth, textureHeight);
    }

    public static void tintedTexture(DrawContext context, Identifier texture, int left, int right, int top, int bottom, int z,
                                     float u1, float u2, float v1, float v2, float red, float green, float blue, float alpha) {
        ((DrawContextTextureAccessor) (Object) context).nef$drawTintedTexture(
                texture, left, right, top, bottom, z, u1, u2, v1, v2, red, green, blue, alpha);
    }
}
