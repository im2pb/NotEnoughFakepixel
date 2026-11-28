package com.nef.notenoughfakepixel.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.nef.notenoughfakepixel.config.ClientConfig;
import com.nef.notenoughfakepixel.serverdata.SkyblockData;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.AbstractInventoryScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractInventoryScreen.class)
abstract class AbstractInventoryScreenMixin {
    @Inject(method = "drawStatusEffects", at = @At("HEAD"), cancellable = true)
    private void nef$hidePotionEffects(DrawContext context, int mouseX, int mouseY, CallbackInfo callback) {
        if (hideInventoryEffects()) callback.cancel();
    }

    @ModifyReturnValue(method = "hideStatusEffectHud", at = @At("RETURN"))
    private boolean nef$allowSeparatePotionHud(boolean vanilla) {
        return vanilla && !hideInventoryEffects();
    }

    private static boolean hideInventoryEffects() {
        return SkyblockData.isSkyblock() && ClientConfig.configuration().qol.qolDisablePotionEffects;
    }
}
