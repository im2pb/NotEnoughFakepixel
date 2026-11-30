package com.nef.notenoughfakepixel.mixin;

import com.nef.notenoughfakepixel.config.ClientConfig;
import com.nef.notenoughfakepixel.serverdata.SkyblockData;
import net.minecraft.client.gui.screen.ingame.StatusEffectsDisplay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(StatusEffectsDisplay.class)
abstract class AbstractInventoryScreenMixin {
    @Inject(method = {"drawStatusEffects", "drawStatusEffectTooltip"}, at = @At("HEAD"), cancellable = true)
    private void nef$hidePotionEffects(CallbackInfo callback) {
        if (SkyblockData.isSkyblock() && ClientConfig.configuration().qol.qolDisablePotionEffects) callback.cancel();
    }
}
