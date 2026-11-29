package com.nef.notenoughfakepixel.mixin;

import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalIntRef;
import com.nef.notenoughfakepixel.features.skyblock.garden.VacuumPestsBag;
import com.nef.notenoughfakepixel.features.skyblock.qol.ScrollableTooltips;
import com.nef.notenoughfakepixel.features.skyblock.qol.itemdisplay.SkyblockRarity;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.tooltip.TooltipPositioner;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Identifier;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(DrawContext.class)
abstract class DrawContextMixin {
    private static final String DRAW_ITEM_IN_SLOT =
            "drawItemInSlot(Lnet/minecraft/client/font/TextRenderer;Lnet/minecraft/item/ItemStack;IILjava/lang/String;)V";

    @Shadow
    abstract void drawTexturedQuad(Identifier texture, int x1, int x2, int y1, int y2, int z, float u1, float u2,
                                   float v1, float v2, float red, float green, float blue, float alpha);

    @Inject(method = "drawItem(Lnet/minecraft/entity/LivingEntity;Lnet/minecraft/world/World;Lnet/minecraft/item/ItemStack;IIII)V",
            at = @At("HEAD"))
    private void nef$rarityBackground(LivingEntity entity, World world, ItemStack stack, int x, int y, int seed, int z,
                                      CallbackInfo callback) {
        int color = SkyblockRarity.backgroundColor(stack);
        if (color == 0) return;
        ((DrawContext) (Object) this).draw();
        drawTexturedQuad(SkyblockRarity.BACKGROUND, x, x + 16, y, y + 16, 0, 0f, 1f, 0f, 1f,
                ((color >>> 16) & 255) / 255f, ((color >>> 8) & 255) / 255f, (color & 255) / 255f,
                (color >>> 24) / 255f);
    }

    @ModifyVariable(method = DRAW_ITEM_IN_SLOT, at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private String nef$suppressVacuumQuantity(String override, TextRenderer font, ItemStack stack, int x, int y,
                                               String countOverride, @Share("nefVacuumCount") LocalIntRef count) {
        int pests = VacuumPestsBag.count(stack);
        count.set(pests);
        return pests >= 0 ? "" : override;
    }

    @Inject(method = DRAW_ITEM_IN_SLOT, at = @At("TAIL"))
    private void nef$drawVacuumCount(TextRenderer font, ItemStack stack, int x, int y, String countOverride,
                                     CallbackInfo ci, @Share("nefVacuumCount") LocalIntRef count) {
        if (count.get() >= 0) VacuumPestsBag.drawCount((DrawContext) (Object) this, font, x, y, count.get());
    }

    @ModifyArg(method = "drawTooltip(Lnet/minecraft/client/font/TextRenderer;Ljava/util/List;Ljava/util/Optional;II)V",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/DrawContext;drawTooltip(Lnet/minecraft/client/font/TextRenderer;Ljava/util/List;IILnet/minecraft/client/gui/tooltip/TooltipPositioner;)V"),
            index = 4)
    private TooltipPositioner nef$scrollItemTooltip(TooltipPositioner vanilla) {
        return ScrollableTooltips.positioner(vanilla);
    }
}
