package com.nef.notenoughfakepixel.mixin;

import com.nef.notenoughfakepixel.features.performance.PerformanceManager;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.client.render.block.entity.BlockEntityRenderManager;
import net.minecraft.client.render.block.entity.state.BlockEntityRenderState;
import net.minecraft.client.render.command.ModelCommandRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BlockEntityRenderManager.class)
abstract class BlockEntityPerformanceMixin {
    @Inject(method = "getRenderState", at = @At("HEAD"), cancellable = true)
    private void nef$cullBlockEntity(BlockEntity entity, float delta, ModelCommandRenderer.CrumblingOverlayCommand crumbling,
                                     CallbackInfoReturnable<BlockEntityRenderState> callback) {
        if (PerformanceManager.shouldCullBlockEntity(entity)) callback.setReturnValue(null);
    }
}
