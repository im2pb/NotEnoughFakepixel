package com.nef.notenoughfakepixel.mixin;

import com.nef.notenoughfakepixel.config.ClientConfig;
import net.minecraft.client.render.WeatherRendering;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(WeatherRendering.class)
abstract class WeatherRenderingMixin {
    @Inject(method = "addParticlesAndSound", at = @At("HEAD"), cancellable = true)
    private void nef$skipRainFeedback(CallbackInfo callback) {
        if (ClientConfig.configuration().qol.visualTweaks.qolDisableRain) callback.cancel();
    }
}
