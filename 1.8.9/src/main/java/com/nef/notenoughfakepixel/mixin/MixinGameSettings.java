package com.nef.notenoughfakepixel.mixin;

import com.nef.notenoughfakepixel.features.performance.PerformanceManager;
import net.minecraft.client.settings.GameSettings;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(GameSettings.class)
public class MixinGameSettings {
    @Redirect(method = "saveOptions", at = @At(value = "FIELD", opcode = Opcodes.GETFIELD,
            target = "Lnet/minecraft/client/settings/GameSettings;fancyGraphics:Z"))
    private boolean nef$saveFancyGraphics(GameSettings settings) {
        return PerformanceManager.savedFancyGraphics(settings.fancyGraphics);
    }

    @Redirect(method = "saveOptions", at = @At(value = "FIELD", opcode = Opcodes.GETFIELD,
            target = "Lnet/minecraft/client/settings/GameSettings;ambientOcclusion:I"))
    private int nef$saveAmbientOcclusion(GameSettings settings) {
        return PerformanceManager.savedAmbientOcclusion(settings.ambientOcclusion);
    }

    @Redirect(method = "saveOptions", at = @At(value = "FIELD", opcode = Opcodes.GETFIELD,
            target = "Lnet/minecraft/client/settings/GameSettings;particleSetting:I"))
    private int nef$saveParticleSetting(GameSettings settings) {
        return PerformanceManager.savedParticleSetting(settings.particleSetting);
    }
}
