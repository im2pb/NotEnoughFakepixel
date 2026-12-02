package com.nef.notenoughfakepixel.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.nef.notenoughfakepixel.config.ClientConfig;
import com.nef.notenoughfakepixel.features.performance.PerformanceManager;
import com.nef.notenoughfakepixel.features.skyblock.dungeons.LividFinder;
import com.nef.notenoughfakepixel.features.skyblock.dungeons.LeapingSwordCobwebs;
import com.nef.notenoughfakepixel.features.skyblock.qol.AbilityEffects;
import com.nef.notenoughfakepixel.features.skyblock.qol.CombatVisuals;
import com.nef.notenoughfakepixel.features.skyblock.qol.HidePlayersNearNpcs;
import com.nef.notenoughfakepixel.features.skyblock.qol.MobVisibility;
import com.nef.notenoughfakepixel.features.skyblock.qol.PlayerVisibility;
import com.nef.notenoughfakepixel.utils.EntityGlow;
import net.minecraft.client.render.entity.EntityRenderManager;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.FallingBlockEntity;
import net.minecraft.entity.LightningEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(EntityRenderManager.class)
abstract class EntityRenderDispatcherMixin {
    @ModifyReturnValue(method = "getAndUpdateRenderState", at = @At("RETURN"))
    private EntityRenderState nef$applyGlowColor(EntityRenderState state, Entity entity) {
        Integer tint = EntityGlow.color(entity);
        if (tint != null) state.outlineColor = tint | 0xFF000000;
        return state;
    }

    @ModifyReturnValue(method = "shouldRender", at = @At("RETURN"))
    private boolean nef$skipHiddenEntity(boolean visible, Entity entity) {
        if (!visible || PerformanceManager.shouldCullEntity(entity) || PlayerVisibility.hidden(entity)
                || MobVisibility.hidden(entity) || LividFinder.INSTANCE.hidesDecoyLabel(entity)
                || HidePlayersNearNpcs.INSTANCE.hidden(entity)) return false;
        if (entity instanceof LightningEntity && CombatVisuals.hideLightning(entity.getEntityWorld())) return false;
        return !(entity instanceof FallingBlockEntity falling)
                || (!ClientConfig.configuration().qol.visualTweaks.qolHideFallingBlocks && !AbilityEffects.hideFallingGold(falling) && !LeapingSwordCobwebs.hidden(falling));
    }
}
