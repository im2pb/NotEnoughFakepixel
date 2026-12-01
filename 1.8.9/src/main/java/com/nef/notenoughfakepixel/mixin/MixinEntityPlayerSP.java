package com.nef.notenoughfakepixel.mixin;

import com.nef.notenoughfakepixel.features.protection.ItemProtection;
import com.nef.notenoughfakepixel.features.skyblock.slotlocking.SlotLocking;
import com.nef.notenoughfakepixel.utils.ChatUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.util.EnumChatFormatting;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EntityPlayerSP.class)
public class MixinEntityPlayerSP {
    @Inject(method = "dropOneItem", at = @At("HEAD"), cancellable = true)
    public void dropOneItem(CallbackInfoReturnable<EntityItem> ci) {
        EntityPlayerSP player = (EntityPlayerSP) (Object) this;
        if (ItemProtection.blocksDrop(player.getHeldItem())) {
            ci.setReturnValue(null);
            return;
        }
        int slot = Minecraft.getMinecraft().thePlayer.inventory.currentItem;
        if (SlotLocking.getInstance().isSlotIndexLocked(slot) || SlotLocking.getInstance().isSwapedSlotLocked()) {
            ci.cancel();
            ChatUtils.notifyChat(EnumChatFormatting.RED + "NotEnoughFakepixel prevented you from dropping an item in a locked slot.");
        }
    }
}
