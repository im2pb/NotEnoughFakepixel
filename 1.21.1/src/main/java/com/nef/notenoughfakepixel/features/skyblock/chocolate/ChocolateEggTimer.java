package com.nef.notenoughfakepixel.features.skyblock.chocolate;

import com.nef.notenoughfakepixel.Configuration;
import com.nef.notenoughfakepixel.config.ClientConfig;
import com.nef.notenoughfakepixel.config.position.Position;
import com.nef.notenoughfakepixel.env.registers.RegisterEvents;
import com.nef.notenoughfakepixel.features.skyblock.overlays.Timer;
import com.nef.notenoughfakepixel.serverdata.SkyblockData;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;

import java.util.function.Consumer;

@RegisterEvents
public final class ChocolateEggTimer extends Timer {
    private static final Identifier ICON = Identifier.of("notenoughfakepixel", "skyblock/egg_hunt.png");
    private long goal;
    private long lastAnnouncementTime;
    private ChocolateEgg lastAnnouncement;

    public ChocolateEggTimer() {
        super(ICON);
    }

    @Override
    protected void registerEvents() {
        ClientReceiveMessageEvents.GAME.register(this::onGameMessage);
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (SkyblockData.isSkyblock() && SkyblockData.season() != SkyblockData.Season.SPRING) goal = 0;
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(() -> {
            goal = 0;
            lastAnnouncement = null;
        }));
    }

    private void onGameMessage(Text message, boolean overlay) {
        if (overlay || !SkyblockData.isSkyblock()) return;

        for (String line : Formatting.strip(message.getString()).split("\\R")) {
            ChocolateEgg egg = ChocolateEgg.spawned(line.strip());
            if (egg != null) announce(egg);
        }
    }

    private void announce(ChocolateEgg egg) {
        long now = System.currentTimeMillis();
        if (egg == lastAnnouncement && now - lastAnnouncementTime < 2_000) return;

        lastAnnouncement = egg;
        lastAnnouncementTime = now;
        boolean dinner = egg == ChocolateEgg.DINNER;
        goal = now + (dinner ? 500_000 : 350_000);

        var client = MinecraftClient.getInstance();
        if (client.player == null) return;
        var config = ClientConfig.configuration().chocolateFactory;
        String notification = egg.label() + " appeared!";
        if (dinner && config.huntDayNotifier) {
            notifyPlayer(client, "New Egg Hunt Day!", Formatting.GREEN, true);
            if (config.eggSpawnNotifier) client.inGameHud.setSubtitle(Text.literal(notification).formatted(egg.color()));
        } else if (config.eggSpawnNotifier) {
            notifyPlayer(client, notification, egg.color(), true);
        }
    }

    @Override
    protected boolean shouldShow(Configuration configuration) {
        return configuration.chocolateFactory.chocolateEggTimer && SkyblockData.season() == SkyblockData.Season.SPRING;
    }

    @Override
    protected Position position(Configuration configuration) {
        return configuration.chocolateFactory.eggTimerPos;
    }

    @Override
    protected float scale(Configuration configuration) {
        return configuration.chocolateFactory.eggTimerScale;
    }

    @Override
    protected long goalEpochMillis(long now) {
        return goal;
    }

    @Override
    protected int textColor(long remainingMillis) {
        if (remainingMillis < 0) return 0xFFFFFF55;
        return remainingMillis < 60_000 ? 0xFFFF5555 : 0xFFFFAA00;
    }

    public static void editPosition(Position position, float scale, Consumer<Position> updatePosition) {
        editPosition("Chocolate Egg Timer", ICON, position, scale, 0xFFFFAA00, updatePosition);
    }
}
