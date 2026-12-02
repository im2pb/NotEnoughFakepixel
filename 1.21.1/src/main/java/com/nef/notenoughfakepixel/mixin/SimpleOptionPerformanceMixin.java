package com.nef.notenoughfakepixel.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.nef.notenoughfakepixel.features.performance.PerformanceOptions;
import net.minecraft.client.option.SimpleOption;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(SimpleOption.class)
abstract class SimpleOptionPerformanceMixin {
    @ModifyReturnValue(method = "getValue", at = @At("RETURN"))
    private Object nef$writePreferredValue(Object current) {
        return PerformanceOptions.savedValue((SimpleOption<?>) (Object) this, current);
    }
}
