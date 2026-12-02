package com.nef.notenoughfakepixel.mixin;

import net.minecraft.client.input.KeyInput;
import net.minecraft.client.gui.Click;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.nef.notenoughfakepixel.features.inventory.search.SearchBar;
import com.nef.notenoughfakepixel.features.protection.ItemProtection;
import com.nef.notenoughfakepixel.features.skyblock.dungeons.SalvageProtection;
import com.nef.notenoughfakepixel.features.skyblock.dungeons.TerminalSolver;
import com.nef.notenoughfakepixel.features.skyblock.enchanting.ExperimentationSolver;
import com.nef.notenoughfakepixel.features.skyblock.inventory.MiddleClickMenus;
import com.nef.notenoughfakepixel.features.skyblock.slotlocking.SlotLocking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.network.ClientPlayerInteractionManager;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

@Mixin(HandledScreen.class)
abstract class HandledScreenMixin {
    @Shadow protected Slot focusedSlot;

    @Inject(method = "drawSlot", at = @At("HEAD"), cancellable = true)
    private void nef$hideIncorrectTerminalItem(DrawContext context, Slot slot, CallbackInfo callback) {
        if (TerminalSolver.INSTANCE.hidesSlot(MinecraftClient.getInstance(), (HandledScreen<?>) (Object) this, slot)) {
            callback.cancel();
        }
    }

    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void nef$handleCustomTerminalClick(Click click, boolean doubleClick, CallbackInfoReturnable<Boolean> callback) {
        if (TerminalSolver.INSTANCE.customClick(MinecraftClient.getInstance(), (HandledScreen<?>) (Object) this,
                click.x(), click.y(), click.button())) callback.setReturnValue(true);
    }

    @Inject(method = "mouseReleased", at = @At("HEAD"), cancellable = true)
    private void nef$handleCustomTerminalRelease(Click click, CallbackInfoReturnable<Boolean> callback) {
        if (TerminalSolver.INSTANCE.custom(MinecraftClient.getInstance(), (HandledScreen<?>) (Object) this)) {
            callback.setReturnValue(true);
        }
    }

    @Inject(method = "mouseDragged", at = @At("HEAD"), cancellable = true)
    private void nef$suppressCustomTerminalDragging(Click click, double deltaX, double deltaY,
                                                    CallbackInfoReturnable<Boolean> callback) {
        if (TerminalSolver.INSTANCE.custom(MinecraftClient.getInstance(), (HandledScreen<?>) (Object) this)) {
            callback.setReturnValue(true);
        }
    }

    @Inject(method = "keyPressed", at = @At("HEAD"), cancellable = true)
    private void nef$suppressCustomTerminalSlotKeys(KeyInput input, CallbackInfoReturnable<Boolean> callback) {
        var client = MinecraftClient.getInstance();
        if (TerminalSolver.INSTANCE.custom(client, (HandledScreen<?>) (Object) this) && input.key() != GLFW.GLFW_KEY_ESCAPE
                && !client.options.inventoryKey.matchesKey(input)) {
            callback.setReturnValue(true);
        }
    }

    @WrapOperation(method = "onMouseClick(Lnet/minecraft/screen/slot/Slot;IILnet/minecraft/screen/slot/SlotActionType;)V",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/network/ClientPlayerInteractionManager;clickSlot(IIILnet/minecraft/screen/slot/SlotActionType;Lnet/minecraft/entity/player/PlayerEntity;)V"))
    private void nef$translateMenuClick(ClientPlayerInteractionManager interaction, int syncId, int slot, int button,
                                         SlotActionType action, PlayerEntity player, Operation<Void> original) {
        int translated = MiddleClickMenus.mouseButton(MinecraftClient.getInstance(), (HandledScreen<?>) (Object) this,
                syncId, slot, button, action);
        original.call(interaction, syncId, slot, translated, action, player);
    }

    @WrapOperation(method = {"drawSlot", "drawMouseoverTooltip"}, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/screen/slot/Slot;getStack()Lnet/minecraft/item/ItemStack;"))
    private ItemStack nef$showRememberedSuperpairsCard(Slot slot, Operation<ItemStack> original) {
        return ExperimentationSolver.INSTANCE.displayStack(MinecraftClient.getInstance(),
                (HandledScreen<?>) (Object) this, slot, original.call(slot));
    }

    @ModifyReturnValue(method = "getTooltipFromItem", at = @At("RETURN"))
    private List<Text> nef$markSalvageProtection(List<Text> tooltip, ItemStack stack) {
        return SalvageProtection.tooltip(MinecraftClient.getInstance(), (HandledScreen<?>) (Object) this,
                focusedSlot, stack, tooltip);
    }

    @Inject(method = "render", at = @At("TAIL"))
    private void nef$drawSlotLocks(DrawContext context, int mouseX, int mouseY, float delta, CallbackInfo callback) {
        var screen = (HandledScreen<?>) (Object) this;
        SearchBar.drawSlotDimming(context, screen);
        ItemProtection.renderIndicators(context, screen);
        SlotLocking.INSTANCE.draw(context, screen, mouseX, mouseY);
    }

    @Inject(method = "drawMouseoverTooltip", at = @At("HEAD"), cancellable = true)
    private void nef$hidePuzzleTooltip(DrawContext context, int mouseX, int mouseY, CallbackInfo callback) {
        var client = MinecraftClient.getInstance();
        var screen = (HandledScreen<?>) (Object) this;
        if (ExperimentationSolver.INSTANCE.hidesTooltip(client, screen, focusedSlot)
                || TerminalSolver.INSTANCE.hidesTooltip(client, screen, focusedSlot)
                || (focusedSlot != null && TerminalSolver.INSTANCE.hidesSlot(client, screen, focusedSlot))) callback.cancel();
    }
}
