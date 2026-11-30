package com.nef.notenoughfakepixel.mixin;

import com.nef.notenoughfakepixel.features.skyblock.dungeons.DungeonSecrets;
import com.nef.notenoughfakepixel.platform.RenderStateOverrides;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.ItemEntityRenderer;
import net.minecraft.client.render.entity.state.ItemEntityRenderState;
import net.minecraft.client.render.state.CameraRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.ItemEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemEntityRenderer.class)
abstract class ItemEntityRendererMixin {
    @Inject(method = "updateRenderState(Lnet/minecraft/entity/ItemEntity;Lnet/minecraft/client/render/entity/state/ItemEntityRenderState;F)V",
            at = @At("RETURN"))
    private void nef$extractSecretScale(ItemEntity entity, ItemEntityRenderState state, float tickDelta, CallbackInfo callback) {
        ((RenderStateOverrides) state).nef$itemScale(DungeonSecrets.itemScale(entity));
    }

    @Inject(method = "render(Lnet/minecraft/client/render/entity/state/ItemEntityRenderState;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;Lnet/minecraft/client/render/state/CameraRenderState;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/util/math/MatrixStack;push()V", shift = At.Shift.AFTER))
    private void nef$scaleDungeonSecret(ItemEntityRenderState state, MatrixStack matrices, OrderedRenderCommandQueue queue,
                                        CameraRenderState camera, CallbackInfo callback) {
        float scale = ((RenderStateOverrides) state).nef$itemScale();
        if (scale != 1) matrices.scale(scale, scale, scale);
    }
}
