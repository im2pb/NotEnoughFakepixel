package com.nef.notenoughfakepixel.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.nef.notenoughfakepixel.config.ClientConfig;
import com.nef.notenoughfakepixel.features.skyblock.slayers.BlazeSlayerDisplay;
import com.nef.notenoughfakepixel.platform.RenderStateOverrides;
import com.nef.notenoughfakepixel.serverdata.SkyblockData;
import com.nef.notenoughfakepixel.variables.Location;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.render.entity.feature.ArmorFeatureRenderer;
import net.minecraft.client.render.entity.feature.ElytraFeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.HeadFeatureRenderer;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.client.render.entity.state.LivingEntityRenderState;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.CreeperEntity;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntityRenderer.class)
abstract class LivingEntityRendererMixin {
    @Inject(method = "updateRenderState(Lnet/minecraft/entity/LivingEntity;Lnet/minecraft/client/render/entity/state/LivingEntityRenderState;F)V",
            at = @At("RETURN"))
    private void nef$extractVisuals(LivingEntity entity, LivingEntityRenderState state, float tickDelta, CallbackInfo callback) {
        var config = ClientConfig.configuration();
        if (entity instanceof PlayerEntity && config.qol.playerSizeSettings.smolPeople) state.baseScale *= 0.5F;
        if (entity instanceof CreeperEntity && SkyblockData.isSkyblock() && SkyblockData.currentLocation() == Location.DWARVEN
                && config.mining.dwarvenMines.miningShowGhosts) {
            state.invisible = false;
            state.invisibleToPlayer = false;
        }
        ((RenderStateOverrides) state).nef$tint(BlazeSlayerDisplay.INSTANCE.tint(entity, -1));
    }

    @ModifyReturnValue(method = "getMixColor", at = @At("RETURN"))
    private int nef$tintBlazeAttunement(int original, LivingEntityRenderState state) {
        int tint = ((RenderStateOverrides) state).nef$tint();
        return tint == -1 ? original : (original & 0xFF000000) | (tint & 0xFFFFFF);
    }

    @WrapWithCondition(method = "render(Lnet/minecraft/client/render/entity/state/LivingEntityRenderState;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;Lnet/minecraft/client/render/state/CameraRenderState;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/entity/feature/FeatureRenderer;render(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;ILnet/minecraft/client/render/entity/state/EntityRenderState;FF)V"))
    private boolean nef$showArmor(FeatureRenderer<?, ?> feature, MatrixStack matrices, OrderedRenderCommandQueue queue,
                                  int light, EntityRenderState state, float angle, float pitch) {
        return !(state instanceof PlayerEntityRenderState && SkyblockData.isSkyblock()
                && ClientConfig.configuration().qol.visualTweaks.qolHidePlayerArmor
                && (feature instanceof ArmorFeatureRenderer<?, ?, ?> || feature instanceof HeadFeatureRenderer<?, ?>
                || feature instanceof ElytraFeatureRenderer<?, ?>));
    }
}
