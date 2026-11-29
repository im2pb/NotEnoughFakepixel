package com.nef.notenoughfakepixel.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.nef.notenoughfakepixel.features.skyblock.qol.itemdisplay.ItemTooltipDetails;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;

@Mixin(ItemStack.class)
abstract class ItemStackMixin {
    @ModifyReturnValue(method = "getTooltip", at = @At("RETURN"))
    private List<Text> nef$decorateSkyblockTooltip(List<Text> tooltip) {
        return ItemTooltipDetails.decorate((ItemStack) (Object) this, tooltip);
    }
}
