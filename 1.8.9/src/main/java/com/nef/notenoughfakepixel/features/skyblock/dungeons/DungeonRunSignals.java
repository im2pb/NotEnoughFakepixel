package com.nef.notenoughfakepixel.features.skyblock.dungeons;

import com.nef.notenoughfakepixel.env.registers.RegisterEvents;
import com.nef.notenoughfakepixel.serverdata.SkyblockData;
import com.nef.notenoughfakepixel.utils.ChatUtils;
import com.nef.notenoughfakepixel.variables.DungeonFloor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.util.StringUtils;
import net.minecraftforge.client.event.ClientChatReceivedEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

import java.io.IOException;

@RegisterEvents
public class DungeonRunSignals {
    private enum BloodState { WAITING, ACTIVE, CLEARED }

    private static final Minecraft MC = Minecraft.getMinecraft();
    private static WorldClient world;
    private static BloodState bloodState = BloodState.WAITING;
    private static boolean bossActive;

    @SubscribeEvent
    public void onTick(TickEvent.ClientTickEvent event) {
        if (event.phase == TickEvent.Phase.END) syncWorld();
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST, receiveCanceled = true)
    public void onChat(ClientChatReceivedEvent event) {
        if (event.type == 2 || event.message == null || !syncWorld()) return;
        String text = StringUtils.stripControlCodes(event.message.getUnformattedText());
        for (String line : text.split("\\r?\\n")) {
            String message = line.trim();
            switch (DungeonPhaseDetector.detect(message)) {
                case BLOOD_OPEN:
                    if (bloodState != BloodState.CLEARED) bloodState = BloodState.ACTIVE;
                    break;
                case BLOOD_CLEAR:
                    bloodState = BloodState.CLEARED;
                    break;
                case BOSS_START:
                    bloodState = BloodState.CLEARED;
                    bossActive = true;
                    break;
                case EXTRA_STATS:
                    bloodState = BloodState.CLEARED;
                    bossActive = false;
                    break;
                default:
                    break;
            }
            long clearMs = DungeonChatSignalParser.parseClearTime(message);
            if (clearMs <= 0) continue;
            DungeonFloor floor = SkyblockData.getCurrentFloor();
            if (floor == null || floor == DungeonFloor.NONE) continue;
            try {
                if (DungeonPBTracker.updateIfBetter(floor, clearMs)) {
                    ChatUtils.notifyChat("§a[NEF] New Dungeon PB: §f" + floor + " §a" + DungeonPBTracker.format(clearMs, false));
                }
            } catch (IOException ignored) {
                ChatUtils.notifyChat("§c[NEF] Could not save the dungeon personal best.");
            }
        }
    }

    public static boolean bloodActive() {
        return world == MC.theWorld && bloodState == BloodState.ACTIVE;
    }

    public static boolean canDetectBloodMobs() {
        return world != null && world == MC.theWorld && bloodState != BloodState.CLEARED;
    }

    public static boolean bossActive() {
        return world == MC.theWorld && bossActive;
    }

    private static boolean syncWorld() {
        WorldClient next = DungeonManager.checkEssentials() ? MC.theWorld : null;
        if (next != world) {
            world = next;
            bloodState = BloodState.WAITING;
            bossActive = false;
        }
        return world != null;
    }
}
