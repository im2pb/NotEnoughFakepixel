package com.nef.notenoughfakepixel.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.nef.notenoughfakepixel.features.protection.ItemProtection;
import com.nef.notenoughfakepixel.features.skyblock.diana.DianaBurrows;
import com.nef.notenoughfakepixel.features.skyblock.diana.DianaContext;
import com.nef.notenoughfakepixel.features.skyblock.dungeons.FirstDeviceSolver;
import com.nef.notenoughfakepixel.features.skyblock.dungeons.LeapingSwordCobwebs;
import com.nef.notenoughfakepixel.features.skyblock.dungeons.SalvageProtection;
import com.nef.notenoughfakepixel.features.skyblock.dungeons.SpiritLeapAnnouncements;
import com.nef.notenoughfakepixel.features.skyblock.dungeons.TerminalSolver;
import com.nef.notenoughfakepixel.features.skyblock.dungeons.ThirdDeviceSolver;
import com.nef.notenoughfakepixel.features.skyblock.enchanting.ExperimentationSolver;
import com.nef.notenoughfakepixel.features.skyblock.inventory.PagedMenuTracker;
import com.nef.notenoughfakepixel.features.skyblock.overlays.waypoints.GiftWaypoints;
import com.nef.notenoughfakepixel.features.skyblock.qol.AbilityEffects;
import com.nef.notenoughfakepixel.features.skyblock.qol.BlockPlacingItems;
import com.nef.notenoughfakepixel.features.skyblock.qol.CombatVisuals;
import com.nef.notenoughfakepixel.features.skyblock.qol.EnderNodesHighlighter;
import com.nef.notenoughfakepixel.features.skyblock.qol.PinglessCactus;
import com.nef.notenoughfakepixel.features.skyblock.qol.ReforgeHelper;
import com.nef.notenoughfakepixel.features.skyblock.qol.TeleportCamera;
import com.nef.notenoughfakepixel.features.skyblock.slotlocking.SlotLocking;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.network.ClientPlayerInteractionManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemUsageContext;
import net.minecraft.recipe.NetworkRecipeId;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.BlockView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ClientPlayerInteractionManager.class)
abstract class ClientPlayerInteractionManagerMixin {
    @WrapMethod(method = "clickSlot")
    private void nef$protectLockedSlots(int syncId, int slotId, int button, SlotActionType action,
                                         PlayerEntity player, Operation<Void> original) {
        var client = MinecraftClient.getInstance();
        if (ExperimentationSolver.INSTANCE.blocksClick(client, syncId, slotId, action)
                || TerminalSolver.INSTANCE.blocksClick(client, syncId, slotId, action)) return;

        var click = SlotLocking.INSTANCE.checkClick(syncId, slotId, button, action, player);
        if (click == null) return;
        if (player == client.player && (ItemProtection.blocksClick(client, syncId, click.slotId(), click.button(), click.action())
                || SalvageProtection.blocksClick(client, syncId, click.slotId())
                || ReforgeHelper.blocksClick(client, syncId, click.slotId()))) return;

        SpiritLeapAnnouncements.INSTANCE.recordClick(client, player, syncId, click.slotId(), click.action());
        original.call(syncId, click.slotId(), click.button(), click.action(), player);
        PagedMenuTracker.slotClicked(client, syncId, click.slotId());
    }

    @Inject(method = {"pickItemFromBlock", "pickItemFromEntity"}, at = @At("HEAD"), cancellable = true)
    private void nef$protectInventoryPick(CallbackInfo callback) {
        var player = MinecraftClient.getInstance().player;
        if (player != null && (SlotLocking.INSTANCE.protectsInventoryIndex(player.getInventory().getSelectedSlot())
                || SlotLocking.INSTANCE.protectsInventoryIndex(player.getInventory().getSwappableHotbarSlot()))) {
            callback.cancel();
        }
    }

    @Inject(method = "clickRecipe", at = @At("HEAD"), cancellable = true)
    private void nef$protectRecipeFill(int syncId, NetworkRecipeId recipe, boolean craftAll, CallbackInfo callback) {
        var player = MinecraftClient.getInstance().player;
        if (player == null) return;
        var ingredients = player.getRecipeBook().getOrderedResults().stream()
                .flatMap(collection -> collection.getAllRecipes().stream())
                .filter(entry -> entry.id().equals(recipe)).findFirst()
                .flatMap(net.minecraft.recipe.RecipeDisplayEntry::craftingRequirements).orElseGet(java.util.List::of);
        if (!ingredients.isEmpty() && SlotLocking.INSTANCE.blocksRecipeFill(player.getInventory(), ingredients)) {
            callback.cancel();
        }
    }

    @Inject(method = "interactEntityAtLocation", at = @At("HEAD"), cancellable = true)
    private void nef$checkEntityUse(PlayerEntity player, Entity entity, EntityHitResult hit, Hand hand,
                                   CallbackInfoReturnable<ActionResult> callback) {
        if (ThirdDeviceSolver.INSTANCE.blocksClick(MinecraftClient.getInstance(), entity, hand)) {
            callback.setReturnValue(ActionResult.CONSUME);
            return;
        }
        GiftWaypoints.recordInteraction(entity);
    }

    @Inject(method = "attackEntity", at = @At("HEAD"))
    private void nef$recordGiftAttack(PlayerEntity player, Entity entity, CallbackInfo callback) {
        GiftWaypoints.recordInteraction(entity);
    }

    @Inject(method = "interactItem", at = @At("HEAD"))
    private void nef$recordItemUse(PlayerEntity player, Hand hand, CallbackInfoReturnable<ActionResult> callback) {
        CombatVisuals.recordItemUse(player, hand);
        AbilityEffects.recordUse(player, hand);
        LeapingSwordCobwebs.recordUse(player, hand);
        TeleportCamera.INSTANCE.recordUse(player, hand);
        if (DianaContext.active()) {
            DianaBurrows.INSTANCE.useSpade(MinecraftClient.getInstance(), player.getStackInHand(hand), hand, null);
        }
    }

    @Inject(method = "interactBlock", at = @At("HEAD"), cancellable = true)
    private void nef$checkBlockUse(ClientPlayerEntity player, Hand hand, BlockHitResult hit,
                                   CallbackInfoReturnable<ActionResult> callback) {
        if (FirstDeviceSolver.INSTANCE.blocksClick(MinecraftClient.getInstance(), hit.getBlockPos())) {
            callback.setReturnValue(ActionResult.CONSUME);
            return;
        }
        CombatVisuals.recordItemUse(player, hand);
        AbilityEffects.recordUse(player, hand);
        LeapingSwordCobwebs.recordUse(player, hand);
        TeleportCamera.INSTANCE.recordUse(player, hand);
        if (DianaContext.active()) {
            DianaBurrows.INSTANCE.useSpade(MinecraftClient.getInstance(), player.getStackInHand(hand), hand, hit.getBlockPos());
        }
    }

    @Inject(method = "attackBlock", at = @At("HEAD"), cancellable = true)
    private void nef$checkDeviceButtonAttack(BlockPos pos, Direction direction, CallbackInfoReturnable<Boolean> callback) {
        if (FirstDeviceSolver.INSTANCE.blocksClick(MinecraftClient.getInstance(), pos)) callback.setReturnValue(false);
    }

    @WrapOperation(method = "method_41930", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/block/BlockState;calcBlockBreakingDelta(Lnet/minecraft/entity/player/PlayerEntity;Lnet/minecraft/world/BlockView;Lnet/minecraft/util/math/BlockPos;)F"))
    private float nef$predictCactusBreak(BlockState state, PlayerEntity player, BlockView world, BlockPos pos,
                                          Operation<Float> original) {
        // This is the instant-break check inside vanilla's sequenced START_DESTROY_BLOCK prediction.
        return PinglessCactus.predictsBreak(state, player.getMainHandStack()) ? 1f : original.call(state, player, world, pos);
    }

    @WrapOperation(method = "interactBlockInternal", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/item/ItemStack;useOnBlock(Lnet/minecraft/item/ItemUsageContext;)Lnet/minecraft/util/ActionResult;"))
    private ActionResult nef$skipAbilityItemPlacement(ItemStack stack, ItemUsageContext context, Operation<ActionResult> original) {
        // Keep the normal block interaction packet for server abilities and skip vanilla block prediction.
        return BlockPlacingItems.preventsPlacement(stack) ? ActionResult.CONSUME : original.call(stack, context);
    }

    @Inject(method = "breakBlock", at = @At("RETURN"))
    private void nef$clearMinedEnderNode(BlockPos pos, CallbackInfoReturnable<Boolean> callback) {
        if (callback.getReturnValueZ()) EnderNodesHighlighter.INSTANCE.mined(pos);
    }
}
