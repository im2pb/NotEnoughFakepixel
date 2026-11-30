package com.nef.notenoughfakepixel.mixin;

import com.nef.notenoughfakepixel.features.skyblock.slotlocking.SlotLocking;
import net.minecraft.entity.player.PlayerInventory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerInventory.class)
abstract class PlayerInventoryMixin {
    @Inject(method = "setSelectedSlot", at = @At("HEAD"))
    private void nef$trackHotbarSelection(int next, CallbackInfo callback) {
        SlotLocking.INSTANCE.selectingHotbarSlot((PlayerInventory) (Object) this, next);
    }
}
