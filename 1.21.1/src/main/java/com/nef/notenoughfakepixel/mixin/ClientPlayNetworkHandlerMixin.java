package com.nef.notenoughfakepixel.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.nef.notenoughfakepixel.features.skyblock.crimson.AshfangHelper;
import com.nef.notenoughfakepixel.features.skyblock.diana.DianaBurrows;
import com.nef.notenoughfakepixel.features.skyblock.diana.DianaContext;
import com.nef.notenoughfakepixel.features.skyblock.diana.DianaMobs;
import com.nef.notenoughfakepixel.features.skyblock.dungeons.FirstDeviceSolver;
import com.nef.notenoughfakepixel.features.skyblock.dungeons.SpiritLeapAnnouncements;
import com.nef.notenoughfakepixel.features.skyblock.dungeons.TerminalSolver;
import com.nef.notenoughfakepixel.features.skyblock.dungeons.TeleportMazeSolver;
import com.nef.notenoughfakepixel.features.skyblock.enchanting.ExperimentationSolver;
import com.nef.notenoughfakepixel.features.skyblock.fishing.FishingAlert;
import com.nef.notenoughfakepixel.features.skyblock.inventory.PagedMenuTracker;
import com.nef.notenoughfakepixel.features.skyblock.mining.DrillFix;
import com.nef.notenoughfakepixel.features.skyblock.mining.crystalhollows.CrystalHollowsChests;
import com.nef.notenoughfakepixel.features.skyblock.mining.crystalhollows.treasure.MetalDetectorGuesser;
import com.nef.notenoughfakepixel.features.skyblock.overlays.inventory.equipment.EquipmentOverlay;
import com.nef.notenoughfakepixel.features.skyblock.slayers.SlayerAlerts;
import com.nef.notenoughfakepixel.features.skyblock.slayers.VoidgloomBeacons;
import com.nef.notenoughfakepixel.features.skyblock.qol.AbilityEffects;
import com.nef.notenoughfakepixel.features.skyblock.qol.CombatVisuals;
import com.nef.notenoughfakepixel.features.skyblock.qol.EnderNodesHighlighter;
import com.nef.notenoughfakepixel.features.skyblock.qol.MobVisibility;
import com.nef.notenoughfakepixel.features.skyblock.qol.TeleportCamera;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.network.packet.s2c.play.InventoryS2CPacket;
import net.minecraft.network.packet.s2c.play.BlockUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.ChunkDeltaUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.ParticleS2CPacket;
import net.minecraft.network.packet.s2c.play.PlaySoundS2CPacket;
import net.minecraft.network.packet.s2c.play.ScreenHandlerSlotUpdateS2CPacket;
import net.minecraft.screen.PlayerScreenHandler;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.util.math.MathHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

@Mixin(ClientPlayNetworkHandler.class)
abstract class ClientPlayNetworkHandlerMixin {
    @Inject(method = "onPlaySound", at = @At(value = "INVOKE", shift = At.Shift.AFTER,
            target = "Lnet/minecraft/network/NetworkThreadUtils;forceMainThread(Lnet/minecraft/network/packet/Packet;Lnet/minecraft/network/listener/PacketListener;Lnet/minecraft/util/thread/ThreadExecutor;)V"),
            cancellable = true)
    private void nef$muteFeatureSound(PlaySoundS2CPacket packet, CallbackInfo callback) {
        var client = MinecraftClient.getInstance();
        if (TeleportCamera.INSTANCE.replaceEtherwarpSound(client, packet) || AshfangHelper.muteSound(client, packet)
                || (DianaContext.active() && DianaBurrows.muteExplosion(client, packet))
                || AbilityEffects.muteSound(client, packet)) callback.cancel();
    }

    @Inject(method = "onPlaySound", at = @At("RETURN"))
    private void nef$observeSound(PlaySoundS2CPacket packet, CallbackInfo callback) {
        var client = MinecraftClient.getInstance();
        SlayerAlerts.INSTANCE.observeSound(client, packet);
        if (DianaContext.active()) {
            DianaBurrows.INSTANCE.observeSound(client, packet);
            DianaMobs.INSTANCE.observeSound(client, packet);
        }
    }

    @Inject(method = "onBlockUpdate", at = @At("RETURN"))
    private void nef$observeBlockUpdate(BlockUpdateS2CPacket packet, CallbackInfo callback) {
        var client = MinecraftClient.getInstance();
        VoidgloomBeacons.INSTANCE.observeBlock(client, packet.getPos(), packet.getState());
        FirstDeviceSolver.INSTANCE.observeBlock(client, packet.getPos(), packet.getState());
        CrystalHollowsChests.INSTANCE.observeBlock(client, packet.getPos(), packet.getState());
        MetalDetectorGuesser.INSTANCE.observeBlock(client, packet.getPos(), packet.getState());
    }

    @Inject(method = "onChunkDeltaUpdate", at = @At("RETURN"))
    private void nef$observeChunkDelta(ChunkDeltaUpdateS2CPacket packet, CallbackInfo callback) {
        var client = MinecraftClient.getInstance();
        VoidgloomBeacons.INSTANCE.observeChunkDelta(client, packet);
        FirstDeviceSolver.INSTANCE.observeChunkDelta(client, packet);
        CrystalHollowsChests.INSTANCE.observeChunkDelta(client, packet);
        MetalDetectorGuesser.INSTANCE.observeChunkDelta(client, packet);
    }

    @WrapOperation(method = "onPlayerPositionLook", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/entity/player/PlayerEntity;setPosition(DDD)V"))
    private void nef$animateAspectTeleport(PlayerEntity player, double x, double y, double z, Operation<Void> original) {
        var before = player.getPos();
        original.call(player, x, y, z);
        SpiritLeapAnnouncements.INSTANCE.observeTeleport(MinecraftClient.getInstance(), player, before);
        TeleportMazeSolver.INSTANCE.observeTeleport(player, before);
        TeleportCamera.INSTANCE.positionChanged(player, before);
    }

    @Inject(method = "onParticle", at = @At(value = "INVOKE", shift = At.Shift.AFTER,
            target = "Lnet/minecraft/network/NetworkThreadUtils;forceMainThread(Lnet/minecraft/network/packet/Packet;Lnet/minecraft/network/listener/PacketListener;Lnet/minecraft/util/thread/ThreadExecutor;)V"),
            cancellable = true)
    private void nef$replaceFeatureParticles(ParticleS2CPacket packet, CallbackInfo callback) {
        var client = MinecraftClient.getInstance();
        if (CombatVisuals.hideExplosionParticle(packet) || AbilityEffects.hideMidasParticle(packet)
                || MobVisibility.hideFistTrail(client, packet)
                || CrystalHollowsChests.INSTANCE.replaceParticle(client, packet)) callback.cancel();
    }

    @Inject(method = "onParticle", at = @At("RETURN"))
    private void nef$observeParticle(ParticleS2CPacket packet, CallbackInfo callback) {
        var client = MinecraftClient.getInstance();
        EnderNodesHighlighter.INSTANCE.observeParticle(client, packet);
        FishingAlert.INSTANCE.observeParticle(client, packet);
        if (DianaContext.active()) {
            DianaBurrows.INSTANCE.observeParticle(client, packet);
            DianaMobs.INSTANCE.observeParticle(client, packet);
        }
    }

    @WrapOperation(method = "onEntityPosition", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/entity/Entity;updateTrackedPositionAndAngles(DDDFFI)V"))
    private void nef$snapEndermanTeleport(Entity entity, double x, double y, double z, float yaw, float pitch,
                                         int interpolationSteps, Operation<Void> original) {
        if (CombatVisuals.hideEndermanTeleport(entity) && MathHelper.squaredMagnitude(
                x - entity.getLerpTargetX(), y - entity.getLerpTargetY(), z - entity.getLerpTargetZ()) >= 4) {
            // Keep the server destination and skip rendering the trip between the two positions.
            original.call(entity, x, y, z, yaw, pitch, 0);
            entity.refreshPositionAndAngles(x, y, z, yaw, pitch);
        } else {
            original.call(entity, x, y, z, yaw, pitch, interpolationSteps);
        }
    }

    @Inject(method = "onInventory", at = @At("RETURN"))
    private void nef$readMenuContents(InventoryS2CPacket packet, CallbackInfo callback) {
        var client = MinecraftClient.getInstance();
        PagedMenuTracker.contentsReceived(client, packet.getSyncId(), packet.getContents());
        ExperimentationSolver.INSTANCE.contentsReceived(client, packet.getSyncId(), packet.getContents());
        TerminalSolver.INSTANCE.contentsReceived(client, packet.getSyncId(), packet.getContents());
        EquipmentOverlay.INSTANCE.contentsReceived(client, packet.getSyncId(), packet.getContents());
    }

    @Inject(method = "onScreenHandlerSlotUpdate", at = @At("RETURN"))
    private void nef$readMenuSlot(ScreenHandlerSlotUpdateS2CPacket packet, CallbackInfo callback) {
        var client = MinecraftClient.getInstance();
        PagedMenuTracker.slotReceived(client, packet.getSyncId(), packet.getSlot(), packet.getStack());
        ExperimentationSolver.INSTANCE.slotReceived(client, packet.getSyncId(), packet.getSlot(), packet.getStack());
        TerminalSolver.INSTANCE.slotReceived(client, packet.getSyncId(), packet.getSlot(), packet.getStack());
        EquipmentOverlay.INSTANCE.slotReceived(client, packet.getSyncId(), packet.getSlot(), packet.getStack());
    }

    // The vanilla handlers switch to the client thread before reaching these calls.
    @WrapOperation(method = "onScreenHandlerSlotUpdate", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/entity/player/PlayerInventory;setStack(ILnet/minecraft/item/ItemStack;)V"))
    private void nef$deferDirectFuelUpdate(PlayerInventory inventory, int slot, ItemStack stack, Operation<Void> original) {
        original.call(inventory, slot, DrillFix.INSTANCE.inventoryStack(MinecraftClient.getInstance(), inventory, slot, stack));
    }

    @WrapOperation(method = "onScreenHandlerSlotUpdate", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/screen/PlayerScreenHandler;setStackInSlot(IILnet/minecraft/item/ItemStack;)V"))
    private void nef$deferHotbarFuelUpdate(PlayerScreenHandler handler, int slot, int revision, ItemStack stack,
                                           Operation<Void> original) {
        original.call(handler, slot, revision, DrillFix.INSTANCE.screenStack(MinecraftClient.getInstance(), handler, slot, stack));
    }

    @WrapOperation(method = "onScreenHandlerSlotUpdate", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/screen/ScreenHandler;setStackInSlot(IILnet/minecraft/item/ItemStack;)V"))
    private void nef$deferMenuSlotFuelUpdate(ScreenHandler handler, int slot, int revision, ItemStack stack,
                                             Operation<Void> original) {
        original.call(handler, slot, revision, DrillFix.INSTANCE.screenStack(MinecraftClient.getInstance(), handler, slot, stack));
    }

    @WrapOperation(method = "onInventory", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/screen/PlayerScreenHandler;updateSlotStacks(ILjava/util/List;Lnet/minecraft/item/ItemStack;)V"))
    private void nef$deferInventoryFuelUpdate(PlayerScreenHandler handler, int revision, List<ItemStack> stacks,
                                              ItemStack cursor, Operation<Void> original) {
        original.call(handler, revision, DrillFix.INSTANCE.screenContents(MinecraftClient.getInstance(), handler, stacks), cursor);
    }

    @WrapOperation(method = "onInventory", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/screen/ScreenHandler;updateSlotStacks(ILjava/util/List;Lnet/minecraft/item/ItemStack;)V"))
    private void nef$deferMenuInventoryFuelUpdate(ScreenHandler handler, int revision, List<ItemStack> stacks,
                                                  ItemStack cursor, Operation<Void> original) {
        original.call(handler, revision, DrillFix.INSTANCE.screenContents(MinecraftClient.getInstance(), handler, stacks), cursor);
    }
}
