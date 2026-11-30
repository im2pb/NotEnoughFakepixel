package com.nef.notenoughfakepixel.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.nef.notenoughfakepixel.config.ClientConfig;
import com.nef.notenoughfakepixel.features.skyblock.overlays.stats.PlayerStatBars;
import com.nef.notenoughfakepixel.features.skyblock.qol.SwordOffhandShield;
import com.nef.notenoughfakepixel.serverdata.SkyblockData;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.font.TextRenderer;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(InGameHud.class)
abstract class InGameHudMixin {
    @ModifyVariable(method = "setOverlayMessage", at = @At("HEAD"), argsOnly = true)
    private Text nef$observeActionBarStats(Text message) {
        return PlayerStatBars.INSTANCE.actionBar(MinecraftClient.getInstance(), message);
    }

    @Inject(method = {"renderStatusBars", "renderMountHealth"},
            at = @At("HEAD"), cancellable = true)
    private void nef$hideVanillaStatBars(CallbackInfo callback) {
        if (PlayerStatBars.INSTANCE.hidesVanillaHud(MinecraftClient.getInstance())) callback.cancel();
    }

    @WrapWithCondition(method = "renderMainHud", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/hud/bar/Bar;drawExperienceLevel(Lnet/minecraft/client/gui/DrawContext;Lnet/minecraft/client/font/TextRenderer;I)V"))
    private boolean nef$showExperienceLevel(DrawContext context, TextRenderer font, int level) {
        return !PlayerStatBars.INSTANCE.hidesVanillaHud(MinecraftClient.getInstance());
    }

    @Inject(method = "renderStatusEffectOverlay", at = @At("HEAD"), cancellable = true)
    private void nef$hidePotionEffectHud(DrawContext context, RenderTickCounter ticks, CallbackInfo callback) {
        if (SkyblockData.isSkyblock() && ClientConfig.configuration().qol.qolDisablePotionEffectsHud) callback.cancel();
    }

    @WrapOperation(method = "renderHotbar", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/entity/player/PlayerEntity;getOffHandStack()Lnet/minecraft/item/ItemStack;"))
    private ItemStack nef$hideSwordShieldSlot(PlayerEntity player, Operation<ItemStack> original) {
        ItemStack stack = original.call(player);
        return SwordOffhandShield.hidden(player, stack) ? ItemStack.EMPTY : stack;
    }
}
