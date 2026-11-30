package com.nef.notenoughfakepixel.mixin;

import com.nef.notenoughfakepixel.features.skyblock.overlays.stats.PlayerStatBars;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.hud.bar.ExperienceBar;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ExperienceBar.class)
abstract class ExperienceBarMixin {
    @Inject(method = {"renderBar", "renderAddons"}, at = @At("HEAD"), cancellable = true)
    private void nef$hideExperienceBar(CallbackInfo callback) {
        if (PlayerStatBars.INSTANCE.hidesVanillaHud(MinecraftClient.getInstance())) callback.cancel();
    }
}
