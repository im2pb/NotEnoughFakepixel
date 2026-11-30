package com.nef.notenoughfakepixel.features.skyblock.crimson;

import com.nef.notenoughfakepixel.config.ClientConfig;
import com.nef.notenoughfakepixel.config.features.Crimson.BossNotifiers;
import com.nef.notenoughfakepixel.env.registers.RegisterEvents;
import com.nef.notenoughfakepixel.serverdata.SkyblockData;
import com.nef.notenoughfakepixel.utils.ModSounds;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientWorldEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Util;

import java.util.ArrayDeque;
import java.util.EnumMap;
import java.util.Locale;

@RegisterEvents
public final class CrimsonBossNotifier implements ClientModInitializer {
    private static final long RESPAWN_MS = 125_000;
    private static final long DUPLICATE_MS = 5_000;
    private static final long TITLE_SPACING_MS = 1_500;
    private static final Boss[] BOSSES = Boss.values();
    private static final Notice[] COUNTDOWN = {Notice.TWO_MINUTES, Notice.ONE_MINUTE, Notice.THIRTY_SECONDS,
            Notice.TEN_SECONDS, Notice.FIVE_SECONDS};

    private final EnumMap<Boss, Respawn> respawns = new EnumMap<>(Boss.class);
    private final ArrayDeque<Title> titles = new ArrayDeque<>();
    private ClientWorld world;
    private String serverId = "";
    private long nextTitleAt;

    @Override
    public void onInitializeClient() {
        ClientReceiveMessageEvents.GAME.register(this::onMessage);
        ClientTickEvents.END_CLIENT_TICK.register(this::tick);
        ClientWorldEvents.AFTER_CLIENT_WORLD_CHANGE.register((client, nextWorld) -> clear());
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> clear());
    }

    private void onMessage(Text message, boolean overlay) {
        var client = MinecraftClient.getInstance();
        if (overlay || !syncContext(client)) return;

        long now = Util.getMeasuringTimeMs();
        for (String line : message.getString().lines().toList()) {
            Boss boss = Boss.fromAnnouncement(line);
            if (boss == null) continue;
            Respawn previous = respawns.get(boss);
            if (previous != null && previous.isDuplicate(now)) continue;

            respawns.put(boss, new Respawn(now));
            if (boss == Boss.ASHFANG) AshfangHelper.INSTANCE.markDefeated(client);
        }
    }

    private void tick(MinecraftClient client) {
        if (!syncContext(client)) return;

        long now = Util.getMeasuringTimeMs();
        var settings = ClientConfig.configuration().crimson.bossNotifiers;
        respawns.forEach((boss, timer) -> {
            boolean returned = boss == Boss.ASHFANG && AshfangHelper.INSTANCE.hasLiveBoss(client);
            Notice notice = timer.advance(now, returned);
            if (notice == null || !boss.enabled(settings)) return;

            if (notice == Notice.READY || notice == Notice.DUE) titles.addLast(new Title(boss, notice));
            else announceCountdown(client, boss, notice);
        });

        while (!titles.isEmpty() && now >= nextTitleAt) {
            Title title = titles.removeFirst();
            if (title.boss().enabled(settings)) {
                announceTitle(client, title);
                nextTitleAt = now + TITLE_SPACING_MS;
            }
        }
    }

    private static void announceCountdown(MinecraftClient client, Boss boss, Notice notice) {
        client.inGameHud.getChatHud().addMessage(Text.literal("[NEF] " + boss.displayName + " may respawn in "
                + notice.text + ".").formatted(Formatting.YELLOW));
        ModSounds.play(client, PositionedSoundInstance.master(SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP, 1f));
    }

    private static void announceTitle(MinecraftClient client, Title title) {
        client.inGameHud.setTitleTicks(2, 25, 2);
        client.inGameHud.setSubtitle(Text.empty());
        client.inGameHud.setTitle(Text.literal(title.boss().displayName + " " + title.notice().text).formatted(Formatting.GOLD));
        ModSounds.play(client, PositionedSoundInstance.master(SoundEvents.ENTITY_WITHER_SPAWN, 1f));
    }

    private boolean syncContext(MinecraftClient client) {
        if (client.player == null || client.world == null || !onCrimson()) {
            clear();
            return false;
        }

        String currentServer = SkyblockData.currentServerId();
        if (world != client.world || !serverId.equals(currentServer)) {
            clear();
            world = client.world;
            serverId = currentServer;
        }
        return true;
    }

    static boolean onCrimson() {
        return SkyblockData.isSkyblock() && SkyblockData.currentLocation().isCrimson();
    }

    private void clear() {
        world = null;
        serverId = "";
        respawns.clear();
        titles.clear();
        nextTitleAt = 0;
    }

    enum Boss {
        BLADESOUL("Bladesoul"), MAGE_OUTLAW("Mage Outlaw"), ASHFANG("Ashfang"), BARBARIAN_DUKE_X("Barbarian Duke X");

        private final String displayName;
        private final String announcement;

        Boss(String displayName) {
            this.displayName = displayName;
            announcement = displayName.toUpperCase(Locale.ROOT) + " DOWN!";
        }

        static Boss fromAnnouncement(String line) {
            String plain = Formatting.strip(line).strip();
            for (Boss boss : BOSSES) {
                if (boss.announcement.equalsIgnoreCase(plain)) return boss;
            }
            return null;
        }

        boolean enabled(BossNotifiers settings) {
            return switch (this) {
                case BLADESOUL -> settings.crimsonBladesoulNotifier;
                case MAGE_OUTLAW -> settings.crimsonMageOutlawNotifier;
                case ASHFANG -> settings.crimsonAshfangNotifier;
                case BARBARIAN_DUKE_X -> settings.crimsonBarbarianDukeXNotifier;
            };
        }
    }

    static final class Respawn {
        private final long startedAt;
        private int nextNotice;
        private boolean complete;

        Respawn(long startedAt) {
            this.startedAt = startedAt;
        }

        boolean isDuplicate(long now) {
            return now - startedAt < DUPLICATE_MS;
        }

        Notice advance(long now, boolean seenAlive) {
            if (complete) return null;

            long remaining = RESPAWN_MS - (now - startedAt);
            if (seenAlive && now - startedAt >= 2_000) {
                complete = true;
                return Notice.READY;
            }
            if (remaining <= 0) {
                complete = true;
                return Notice.DUE;
            }

            Notice notice = null;
            while (nextNotice < COUNTDOWN.length && remaining <= COUNTDOWN[nextNotice].seconds * 1_000L) {
                notice = COUNTDOWN[nextNotice++];
            }
            return notice;
        }
    }

    enum Notice {
        TWO_MINUTES(120, "2 minutes"), ONE_MINUTE(60, "1 minute"), THIRTY_SECONDS(30, "30 seconds"),
        TEN_SECONDS(10, "10 seconds"), FIVE_SECONDS(5, "5 seconds"), READY(0, "Ready"), DUE(0, "Respawn Due");

        private final int seconds;
        private final String text;

        Notice(int seconds, String text) {
            this.seconds = seconds;
            this.text = text;
        }
    }

    private record Title(Boss boss, Notice notice) {}
}
