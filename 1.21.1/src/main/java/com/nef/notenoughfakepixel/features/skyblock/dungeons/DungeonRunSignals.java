package com.nef.notenoughfakepixel.features.skyblock.dungeons;

import com.nef.notenoughfakepixel.env.registers.RegisterCommand;
import com.nef.notenoughfakepixel.env.registers.RegisterEvents;
import com.nef.notenoughfakepixel.serverdata.SkyblockData;
import com.nef.notenoughfakepixel.utils.Logger;
import com.nef.notenoughfakepixel.variables.DungeonFloor;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.command.CommandRegistryAccess;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.io.IOException;
import java.util.Locale;

import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.argument;
import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.literal;

@RegisterEvents
@RegisterCommand
public final class DungeonRunSignals implements ClientModInitializer, ClientCommandRegistrationCallback {
    private enum BloodState { WAITING, ACTIVE, CLEARED }
    private static BloodState blood = BloodState.WAITING;
    private static boolean boss;
    private static ClientWorld world;

    @Override
    public void onInitializeClient() {
        ClientTickEvents.END_CLIENT_TICK.register(DungeonRunSignals::syncWorld);
        ClientReceiveMessageEvents.GAME.register(this::onMessage);
        ClientReceiveMessageEvents.GAME_CANCELED.register(this::onMessage);
    }

    private static boolean syncWorld(MinecraftClient client) {
        ClientWorld next = DungeonContext.active() ? client.world : null;
        if (next != world) {
            world = next;
            blood = BloodState.WAITING;
            boss = false;
        }
        return world != null;
    }

    private void onMessage(Text message, boolean overlay) {
        if (overlay || !syncWorld(MinecraftClient.getInstance())) return;
        for (String line : Formatting.strip(message.getString()).lines().toList()) {
            String text = line.strip();
            switch (DungeonPhaseDetector.detect(text)) {
                case BLOOD_OPEN -> {
                    if (blood != BloodState.CLEARED) blood = BloodState.ACTIVE;
                }
                case BLOOD_CLEAR -> blood = BloodState.CLEARED;
                case BOSS_START -> {
                    blood = BloodState.CLEARED;
                    boss = true;
                }
                case EXTRA_STATS -> {
                    blood = BloodState.CLEARED;
                    boss = false;
                }
                default -> {}
            }
            long time = DungeonChatSignalParser.parseClearTime(text);
            DungeonFloor floor = SkyblockData.currentFloor();
            if (time <= 0 || floor == null || floor == DungeonFloor.NONE) continue;
            try {
                if (DungeonPBTracker.updateIfBetter(floor, time)) {
                    Logger.feedback("New Dungeon PB: " + floor + " " + DungeonPBTracker.format(time, false));
                }
            } catch (IOException error) {
                Logger.feedbackError("Could not save the dungeon personal best.");
            }
        }
    }

    static boolean bloodActive() {
        return world == MinecraftClient.getInstance().world && blood == BloodState.ACTIVE;
    }

    static boolean canDetectBloodMobs() {
        return world != null && world == MinecraftClient.getInstance().world && blood != BloodState.CLEARED;
    }

    public static boolean bossActive() {
        return world == MinecraftClient.getInstance().world && boss;
    }

    @Override
    public void register(CommandDispatcher<FabricClientCommandSource> dispatcher, CommandRegistryAccess access) {
        var pb = dispatcher.register(literal("pb").executes(ctx -> usage())
                .then(argument("floor", StringArgumentType.word())
                        .suggests((ctx, builder) -> {
                            String prefix = builder.getRemainingLowerCase();
                            for (DungeonFloor floor : DungeonFloor.values()) {
                                String key = floor.name().toLowerCase(Locale.ROOT);
                                if (floor != DungeonFloor.NONE && key.startsWith(prefix)) builder.suggest(key);
                            }
                            return builder.buildFuture();
                        })
                        .executes(ctx -> show(StringArgumentType.getString(ctx, "floor"), false))
                        .then(literal("reset").executes(ctx -> show(StringArgumentType.getString(ctx, "floor"), true)))));
        dispatcher.register(literal("nef-pb").executes(ctx -> usage()).redirect(pb));
    }

    private static int usage() {
        Logger.feedback("Usage: /pb <floor> [reset]");
        return 1;
    }

    private static int show(String code, boolean reset) {
        DungeonFloor floor = DungeonFloor.fromCode(code.toUpperCase(Locale.ROOT));
        if (floor == DungeonFloor.NONE) {
            Logger.feedbackError("Unknown dungeon floor.");
            return 0;
        }
        if (reset) {
            try {
                Logger.feedback(DungeonPBTracker.remove(floor) ? "Fastest " + floor + " run cleared."
                        : "No " + floor + " run was saved.");
            } catch (IOException error) {
                Logger.feedbackError("Could not clear the dungeon personal best.");
                return 0;
            }
        } else {
            long time = DungeonPBTracker.get(floor);
            Logger.feedback(time < 0 ? "No " + floor + " run saved yet."
                    : "Fastest " + floor + " run: " + DungeonPBTracker.format(time, true));
        }
        return 1;
    }
}
