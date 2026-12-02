package com.nef.notenoughfakepixel.features.skyblock.dungeons;

import com.nef.notenoughfakepixel.config.ClientConfig;
import com.nef.notenoughfakepixel.env.registers.RegisterEvents;
import com.nef.notenoughfakepixel.platform.EntityAccess;
import com.nef.notenoughfakepixel.utils.SkyblockItemData;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientWorldEvents;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.FallingBlockEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.Hand;
import net.minecraft.world.World;

import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;

@RegisterEvents
public final class LeapingSwordCobwebs implements ClientModInitializer {
    private static final Set<FallingBlockEntity> EFFECTS = Collections.newSetFromMap(new WeakHashMap<>());
    private static World castWorld;
    private static long castTime;

    @Override
    public void onInitializeClient() {
        ClientWorldEvents.AFTER_CLIENT_WORLD_CHANGE.register((client, world) -> {
            castWorld = null;
            EFFECTS.clear();
        });
    }

    public static void recordUse(PlayerEntity player, Hand hand) {
        var client = MinecraftClient.getInstance();
        if (player != client.player || hand != Hand.MAIN_HAND || !enabled()) return;
        String id = SkyblockItemData.id(player.getMainHandStack());
        if (!"LEAPING_SWORD".equals(id) && !"SILK_EDGE_SWORD".equals(id)) return;
        if (castWorld != client.world) EFFECTS.clear();
        castWorld = client.world;
        castTime = System.nanoTime();
    }

    public static boolean hidden(FallingBlockEntity falling) {
        var client = MinecraftClient.getInstance();
        if (!falling.getBlockState().isOf(Blocks.COBWEB) || castWorld != EntityAccess.world(falling)
                || castWorld != client.world || client.player == null || !enabled()) return false;
        if (EFFECTS.contains(falling)) return true;
        if (falling.age > 5 || System.nanoTime() - castTime > 3_500_000_000L
                || falling.squaredDistanceTo(client.player) > 16) return false;
        EFFECTS.add(falling);
        return true;
    }

    private static boolean enabled() {
        return DungeonContext.active() && ClientConfig.configuration().dungeons.general.hideLeapingSwordCobwebs;
    }
}
