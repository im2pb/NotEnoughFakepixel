package com.nef.notenoughfakepixel.serverdata;

import com.nef.notenoughfakepixel.env.registers.RegisterEvents;
import com.nef.notenoughfakepixel.features.skyblock.slayers.SlayerAlerts;
import com.nef.notenoughfakepixel.serverdata.SkyblockSidebar.SlayerPhase;
import com.nef.notenoughfakepixel.utils.SkyblockItemData;
import com.nef.notenoughfakepixel.variables.Gamemode;
import com.nef.notenoughfakepixel.variables.Mayor;
import com.nef.notenoughfakepixel.variables.Slayer;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientWorldEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ingame.GenericContainerScreen;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.NbtComponent;
import net.minecraft.item.Items;
import net.minecraft.text.Text;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

@RegisterEvents
public final class SkyblockDataTracker implements ClientModInitializer {
    private static final int TAB_INTERVAL = 20;
    private static final String PROFILE_PREFIX = "You are playing on profile:";
    private static final Pattern MAYOR_ELECTED = Pattern.compile("^([A-Za-z]{1,24}) is elected Mayor for the year, gg!$", Pattern.CASE_INSENSITIVE);
    private static final Pattern SLAYER_LEVEL = Pattern.compile("\\bSlayer LVL\\s+(\\d+)(?=[\\s!-]|$)");
    private static final Pattern SLAYER_XP = Pattern.compile("\\bNext LVL in\\s+([0-9,]+)(?=\\s|$)");
    private static final Pattern RNG_METER = Pattern.compile("^RNGesus Meter:.*?(\\d+(?:\\.\\d+)?)\\s*%$");

    private ClientWorld world;
    private int ticksUntilTab;
    private boolean tabIndicatesSkyblock;
    private boolean profileAnnounced;
    private String lastTabProfile;
    private SkyblockSidebar lastSidebar;
    private NbtComponent lastHeldItemData;
    private SlayerPhase slayerPhase = SlayerPhase.NONE;
    private Long bossStartedAt;
    private double bossElapsedSeconds;
    private boolean questResolved;

    @Override
    public void onInitializeClient() {
        ClientTickEvents.END_CLIENT_TICK.register(this::onClientTick);
        ClientWorldEvents.AFTER_CLIENT_WORLD_CHANGE.register((client, newWorld) -> updateWorld(newWorld));
        ClientReceiveMessageEvents.GAME.register(this::onGameMessage);
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> client.execute(this::resetConnection));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(this::resetConnection));
    }

    private void onClientTick(MinecraftClient client) {
        updateWorld(client.world);
        ClientPlayNetworkHandler handler = client.getNetworkHandler();
        if (handler == null || client.isInSingleplayer() || client.world == null || client.player == null) return;

        SkyblockSidebar sidebar = SkyblockSidebar.read(client);
        Gamemode mode = sidebar.gamemode();
        if (!mode.isSkyblock() && (mode != Gamemode.LOBBY || sidebar.hasLobbyTitle())) {
            leaveSkyblock(mode);
            return;
        }

        SkyblockTabList tabList = null;
        if (ticksUntilTab-- <= 0 || (mode.isSkyblock() && !SkyblockData.isSkyblock())) {
            tabList = SkyblockTabList.read(client, handler);
            tabIndicatesSkyblock = tabList.indicatesSkyblock();
            ticksUntilTab = TAB_INTERVAL - 1;
        }
        if (tabIndicatesSkyblock) mode = Gamemode.SKYBLOCK;
        if (!mode.isSkyblock()) {
            leaveSkyblock(mode);
            return;
        }

        NbtComponent heldItemData = client.player.getMainHandStack().get(DataComponentTypes.CUSTOM_DATA);
        String itemId = heldItemData == lastHeldItemData ? SkyblockData.lastHandItemId() : SkyblockItemData.id(heldItemData);
        lastHeldItemData = heldItemData;
        SkyblockData.updateContext(mode, itemId);
        if (tabList != null) {
            SkyblockData.applyTabList(tabList);
            observeTabProfile(tabList.profile());
        }
        if (SkyblockData.currentLocation().isHub() && client.currentScreen instanceof GenericContainerScreen menu
                && client.player.currentScreenHandler == menu.getScreenHandler()) {
            SkyblockData.observeMayor(mayorFromMenu(menu));
        }
        if (!sidebar.equals(lastSidebar)) {
            lastSidebar = sidebar;
            sidebar.updateWorldData();
            if (sidebar == SkyblockSidebar.EMPTY) {
                SkyblockData.updateSlayerActivity(false, false);
            } else {
                updateSlayer(sidebar.slayer(), sidebar.slayerPhase());
            }
        }
    }

    private void onGameMessage(Text message, boolean overlay) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (overlay || client.isInSingleplayer() || client.getNetworkHandler() == null) return;
        updateWorld(client.world);

        for (String rawLine : message.getString().lines().toList()) {
            String line = SkyblockText.normalize(rawLine);
            if (line.startsWith(PROFILE_PREFIX)) {
                String profile = line.substring(PROFILE_PREFIX.length()).strip();
                if (!profile.isEmpty()) {
                    profileAnnounced = true;
                    observeProfile(profile);
                }
            } else if (SkyblockData.isSkyblock()) {
                SkyblockData.observeMayor(mayorFromAnnouncement(line));
                handleSlayerMessage(line);
            }
        }
    }

    private void observeProfile(String profile) {
        if (SkyblockData.changeProfile(profile)) {
            lastSidebar = null;
            resetQuest();
        }
    }

    private void observeTabProfile(String profile) {
        if (profile == null || profile.equals(lastTabProfile)) return;
        boolean changed = lastTabProfile != null;
        lastTabProfile = profile;
        // The welcome message may reach the client before the first current tab row.
        if (!profileAnnounced || changed) observeProfile(profile);
    }

    private static Mayor mayorFromAnnouncement(String line) {
        Matcher match = MAYOR_ELECTED.matcher(line);
        return match.matches() ? Mayor.fromName(match.group(1)) : null;
    }

    private static Mayor mayorFromMenu(GenericContainerScreen menu) {
        var handler = menu.getScreenHandler();
        if (handler.getRows() != 4) return null;
        String title = SkyblockText.normalize(menu.getTitle().getString());
        String prefix = "Mayor ";
        if (!title.startsWith(prefix)) return null;

        var mayor = handler.getSlot(11).getStack();
        var results = handler.getSlot(15).getStack();
        if (!mayor.isOf(Items.PLAYER_HEAD) || !SkyblockText.normalize(mayor.getName().getString()).equals(title)
                || !results.isOf(Items.JUKEBOX)
                || !SkyblockText.normalize(results.getName().getString()).equals("Mayor Election Results")) return null;
        return Mayor.fromName(title.substring(prefix.length()));
    }

    private void updateSlayer(Slayer slayer, SlayerPhase phase) {
        if (SkyblockData.observeSlayer(slayer)) resetQuest();

        if (phase != slayerPhase) {
            if (phase == SlayerPhase.SPAWNING) {
                startQuest();
            } else if (phase == SlayerPhase.BOSS) {
                if (questResolved) startQuest();
                if (bossStartedAt == null) bossStartedAt = System.nanoTime();
            } else if (phase == SlayerPhase.SLAIN) {
                stopBossTimer();
            } else if (phase == SlayerPhase.FAILED) {
                finishQuest(false);
            }
            slayerPhase = phase;
        }

        boolean active = !questResolved && phase != SlayerPhase.SLAIN
                && (slayer != Slayer.NONE || phase == SlayerPhase.BOSS || phase == SlayerPhase.SPAWNING);
        SkyblockData.updateSlayerActivity(active, active && phase == SlayerPhase.BOSS);
    }

    private void handleSlayerMessage(String message) {
        if (message.contains("SLAYER QUEST STARTED!")) {
            startQuest();
            SkyblockData.updateSlayerActivity(true, false);
        } else if (message.contains("SLAYER QUEST COMPLETE!")) {
            finishQuest(true);
        } else if (message.contains("SLAYER QUEST FAILED!")) {
            finishQuest(false);
        } else if (message.equals("NICE! SLAYER BOSS SLAIN!")) {
            stopBossTimer();
        }

        if (SkyblockData.currentSlayer() == Slayer.NONE) return;
        Matcher meter = RNG_METER.matcher(message);
        if (meter.matches()) SkyblockData.recordRngesusMeter(Float.parseFloat(meter.group(1)));
        Matcher levelMatch = SLAYER_LEVEL.matcher(message);
        if (!levelMatch.find()) return;

        int level = SkyblockText.parseNonnegativeInt(levelMatch.group(1));
        Matcher xpMatch = SLAYER_XP.matcher(message);
        int xpRemaining = xpMatch.find() ? SkyblockText.parseNonnegativeInt(xpMatch.group(1)) : -1;
        if (message.startsWith("LVL UP!")) {
            SkyblockData.recordSlayerLevelUp(level);
        } else {
            SkyblockData.updateSlayerProgress(level, xpRemaining);
        }
    }

    private void startQuest() {
        bossStartedAt = null;
        bossElapsedSeconds = 0;
        questResolved = false;
    }

    private void stopBossTimer() {
        if (bossStartedAt == null) return;
        bossElapsedSeconds = (System.nanoTime() - bossStartedAt) / 1_000_000_000.0;
        bossStartedAt = null;
    }

    private void finishQuest(boolean success) {
        if (questResolved) return;
        if (success) {
            stopBossTimer();
            SkyblockData.recordSlayerCompletion(bossElapsedSeconds);
            if (bossElapsedSeconds > 0) SlayerAlerts.completed(bossElapsedSeconds);
        }
        bossStartedAt = null;
        bossElapsedSeconds = 0;
        questResolved = true;
        SkyblockData.updateSlayerActivity(false, false);
    }

    private void resetQuest() {
        startQuest();
        slayerPhase = SlayerPhase.NONE;
    }

    private void updateWorld(ClientWorld current) {
        if (world == current) return;
        world = current;
        resetWorld();
    }

    private void leaveSkyblock(Gamemode mode) {
        if (SkyblockData.isSkyblock()) resetWorld();
        SkyblockData.updateContext(mode, "");
    }

    private void resetWorld() {
        SkyblockData.clearWorldData();
        ticksUntilTab = 0;
        tabIndicatesSkyblock = false;
        profileAnnounced = false;
        lastTabProfile = null;
        lastSidebar = null;
        lastHeldItemData = null;
        bossStartedAt = null;
        slayerPhase = SlayerPhase.NONE;
    }

    private void resetConnection() {
        world = null;
        SkyblockData.clearConnectionData();
        resetQuest();
        resetWorld();
    }
}
