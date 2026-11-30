package com.nef.notenoughfakepixel.mixin;

import com.nef.notenoughfakepixel.platform.RenderStateOverrides;
import net.minecraft.client.render.entity.state.ItemEntityRenderState;
import net.minecraft.client.render.entity.state.LivingEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin({LivingEntityRenderState.class, ItemEntityRenderState.class})
abstract class RenderStateOverridesMixin implements RenderStateOverrides {
    @Unique private int nef$tint = -1;
    @Unique private float nef$itemScale = 1;

    @Override public int nef$tint() { return nef$tint; }
    @Override public void nef$tint(int tint) { nef$tint = tint; }
    @Override public float nef$itemScale() { return nef$itemScale; }
    @Override public void nef$itemScale(float scale) { nef$itemScale = scale; }
}
