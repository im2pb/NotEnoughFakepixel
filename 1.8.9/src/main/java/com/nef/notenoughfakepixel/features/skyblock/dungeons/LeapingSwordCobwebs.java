package com.nef.notenoughfakepixel.features.skyblock.dungeons;

import com.nef.notenoughfakepixel.config.gui.Config;
import com.nef.notenoughfakepixel.env.registers.RegisterEvents;
import com.nef.notenoughfakepixel.utils.ItemUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityFallingBlock;
import net.minecraft.init.Blocks;
import net.minecraft.world.World;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.TimeUnit;

@RegisterEvents
public class LeapingSwordCobwebs {
    private static final Minecraft MC = Minecraft.getMinecraft();
    private static final Set<EntityFallingBlock> WEB_EFFECTS = Collections.newSetFromMap(new WeakHashMap<>());
    private static World castWorld;
    private static long castTime;

    @SubscribeEvent
    public void onInteract(PlayerInteractEvent event) {
        if (!event.world.isRemote || event.entityPlayer != MC.thePlayer || !enabled()) return;
        if (event.action != PlayerInteractEvent.Action.RIGHT_CLICK_AIR
                && event.action != PlayerInteractEvent.Action.RIGHT_CLICK_BLOCK) return;
        String id = ItemUtils.getInternalName(event.entityPlayer.getHeldItem());
        if ("LEAPING_SWORD".equals(id) || "SILK_EDGE_SWORD".equals(id)) {
            castWorld = event.world;
            castTime = System.nanoTime();
        }
    }

    public static boolean shouldSuppressEntity(Entity entity) {
        if (!(entity instanceof EntityFallingBlock) || MC.thePlayer == null || !enabled()
                || entity.worldObj != castWorld || castWorld != MC.theWorld) return false;
        EntityFallingBlock block = (EntityFallingBlock) entity;
        if (WEB_EFFECTS.contains(block)) return true;
        if (System.nanoTime() - castTime > TimeUnit.MILLISECONDS.toNanos(3_500) || block.ticksExisted > 5
                || block.getDistanceSqToEntity(MC.thePlayer) > 16
                || block.getBlock() == null || block.getBlock().getBlock() != Blocks.web) return false;
        WEB_EFFECTS.add(block);
        return true;
    }

    private static boolean enabled() {
        return Config.feature != null && Config.feature.dungeons.general.hideLeapingSwordCobwebs
                && DungeonManager.checkEssentials();
    }

    @SubscribeEvent
    public void onWorldUnload(net.minecraftforge.event.world.WorldEvent.Unload event) {
        if (event.world != castWorld) return;
        castWorld = null;
        WEB_EFFECTS.clear();
    }
}
