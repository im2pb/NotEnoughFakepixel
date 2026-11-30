package com.nef.notenoughfakepixel.mixin;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTexture;
import com.nef.notenoughfakepixel.config.ClientConfig;
import net.minecraft.client.render.LightmapTextureManager;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LightmapTextureManager.class)
abstract class LightmapTextureManagerMixin {
    @Shadow private boolean dirty;
    @Shadow @Final private GpuTexture glTexture;
    @Unique private boolean nef$fullbright;
    @Unique private boolean nef$refresh;

    @Inject(method = "update", at = @At("HEAD"))
    private void nef$refreshLightmap(float tickDelta, CallbackInfo callback) {
        boolean enabled = ClientConfig.configuration().qol.visualTweaks.qolFullbright;
        if (enabled != nef$fullbright) {
            nef$fullbright = enabled;
            dirty = true;
        }
        nef$refresh = enabled && dirty;
    }

    @Inject(method = "update", at = @At("RETURN"))
    private void nef$fullbrightTexture(float tickDelta, CallbackInfo callback) {
        if (nef$refresh) RenderSystem.getDevice().createCommandEncoder().clearColorTexture(glTexture, 0xFFFFFFFF);
    }
}
