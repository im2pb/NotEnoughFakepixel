package com.nef.notenoughfakepixel.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.nef.notenoughfakepixel.features.performance.PerformanceOptions;
import net.minecraft.client.option.GameOptions;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(GameOptions.class)
abstract class GameOptionsPerformanceMixin {
    @WrapMethod(method = "write")
    private void nef$savePreferredGraphicsOptions(Operation<Void> original) {
        PerformanceOptions.write(original::call);
    }
}
