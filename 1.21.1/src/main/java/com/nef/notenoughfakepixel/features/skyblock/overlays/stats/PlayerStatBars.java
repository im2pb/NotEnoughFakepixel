package com.nef.notenoughfakepixel.features.skyblock.overlays.stats;

import com.nef.notenoughfakepixel.config.ClientConfig;
import com.nef.notenoughfakepixel.config.features.Overlays;
import com.nef.notenoughfakepixel.config.position.OverlayLayout;
import com.nef.notenoughfakepixel.config.position.OverlayPositionEditor;
import com.nef.notenoughfakepixel.config.position.Position;
import com.nef.notenoughfakepixel.env.registers.RegisterInstance;
import com.nef.notenoughfakepixel.mixin.DrawContextTextureAccessor;
import com.nef.notenoughfakepixel.serverdata.SkyblockData;
import com.nef.notenoughfakepixel.utils.ConfigColor;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientWorldEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;

import java.util.Arrays;
import java.util.Objects;

public final class PlayerStatBars implements ClientModInitializer {
    private static final int BAR_HEIGHT = 9;
    private static final int BAR_OFFSET = 11;
    private static final int FOREGROUND_Z = 500;
    private static final int WHITE = 0xFFFFFFFF;
    private static final int LABEL_COLOR = 0xFFFFFCF8;
    private static final int LABEL_OUTLINE = 0xFF151A24;
    private static final int HEALTH_OVERFLOW = 0xFFFFD5A8;
    private static final long STALE_MS = 5_000;
    private static final Bar[] BARS = Bar.values();

    @RegisterInstance
    public static final PlayerStatBars INSTANCE = new PlayerStatBars();

    private ClientWorld world;
    private ClientPlayerEntity player;
    private String server;
    private String profile;
    private Sample<StatActionBar.Pool> health;
    private Sample<StatActionBar.Pool> mana;
    private Sample<Integer> defense;

    private PlayerStatBars() {}

    @Override
    public void onInitializeClient() {
        ClientWorldEvents.AFTER_CLIENT_WORLD_CHANGE.register((client, next) -> clear());
        HudRenderCallback.EVENT.register((context, ticks) -> {
            var client = MinecraftClient.getInstance();
            if (!(client.currentScreen instanceof ChatScreen)) render(client, context);
        });
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if (screen instanceof ChatScreen) {
                ScreenEvents.afterRender(screen).register((ignored, context, mouseX, mouseY, delta) ->
                        render(client, context));
            }
        });
    }

    public Text actionBar(MinecraftClient client, Text message) {
        if (!syncContext(client)) return message;

        StatActionBar stats = StatActionBar.parse(message);
        long now = Util.getMeasuringTimeMs();
        if (stats.health() != null) health = new Sample<>(stats.health(), now);
        if (stats.mana() != null) mana = new Sample<>(stats.mana(), now);
        if (stats.defense() != null) defense = new Sample<>(stats.defense(), now);

        var settings = ClientConfig.configuration().overlays.statBars;
        return settings.statOverlay && settings.disableActionBar ? stats.withoutStats(message) : message;
    }

    public boolean hidesVanillaHud(MinecraftClient client) {
        var settings = ClientConfig.configuration().overlays.statBars;
        if (!settings.statOverlay || !settings.disableIcons || !syncContext(client) || client.getCameraEntity() != client.player) {
            return false;
        }
        long now = Util.getMeasuringTimeMs();
        return fresh(health, now) != null && fresh(mana, now) != null;
    }

    private void render(MinecraftClient client, DrawContext context) {
        if (!syncContext(client) || client.getCameraEntity() != client.player || client.player.isSpectator()
                || client.options.hudHidden || client.currentScreen instanceof OverlayPositionEditor) return;

        var overlays = ClientConfig.configuration().overlays;
        if (!overlays.statBars.statOverlay) return;

        long now = Util.getMeasuringTimeMs();
        int width = context.getScaledWindowWidth();
        int height = context.getScaledWindowHeight();
        var matrices = context.getMatrices();
        matrices.push();
        try {
            matrices.translate(0, 0, FOREGROUND_Z);
            for (Bar bar : BARS) {
                Options options = bar.options(overlays);
                if (!options.enabled()) continue;
                Value value = value(bar, now);
                if (value != null) {
                    var bounds = layout(options.length()).bounds(options.position(), width, height);
                    draw(context, client.textRenderer, bar, options, bounds, value);
                }
            }
            context.draw();
        } finally {
            matrices.pop();
        }
    }

    private Value value(Bar bar, long now) {
        return switch (bar) {
            case HEALTH -> healthValue(fresh(health, now));
            case MANA -> manaValue(fresh(mana, now));
            case XP -> new Value(player.experienceProgress, 0, "Lvl " + player.experienceLevel);
            case SPEED -> {
                int speed = SkyblockData.speed();
                if (speed < 0) speed = Math.max(0, Math.round(player.getAbilities().getWalkSpeed() * 1_000f));
                yield new Value(speed / 400f, 0, Integer.toString(speed));
            }
            case DEFENSE -> {
                Integer points = fresh(defense, now);
                yield points == null ? null : new Value(points / 1_000f, 0, Integer.toString(points));
            }
        };
    }

    static Value healthValue(StatActionBar.Pool hp) {
        if (hp == null) return null;
        int total = Math.max(hp.max(), hp.current());
        return new Value(Math.min(hp.current(), hp.max()) / (float) total, hp.overflow() / (float) total,
                hp.current() + "/" + hp.max());
    }

    static Value manaValue(StatActionBar.Pool mana) {
        if (mana == null) return null;
        String overflow = mana.overflow() > 0 ? " +" + mana.overflow() : "";
        return new Value(mana.current() / (float) mana.max(), 0, mana.current() + "/" + mana.max() + overflow);
    }

    private static <T> T fresh(Sample<T> sample, long now) {
        return sample != null && now - sample.receivedAt() <= STALE_MS ? sample.value() : null;
    }

    private boolean syncContext(MinecraftClient client) {
        if (client.world == null || client.player == null || !SkyblockData.isSkyblock()) {
            clear();
            return false;
        }
        String currentServer = SkyblockData.currentServerId();
        String currentProfile = SkyblockData.currentProfile();
        if (world != client.world || player != client.player || !Objects.equals(server, currentServer)
                || !Objects.equals(profile, currentProfile)) {
            clear();
            world = client.world;
            player = client.player;
            server = currentServer;
            profile = currentProfile;
        }
        return true;
    }

    private void clear() {
        world = null;
        player = null;
        server = profile = null;
        health = mana = null;
        defense = null;
    }

    public static void editPositions() {
        var client = MinecraftClient.getInstance();
        var overlays = ClientConfig.configuration().overlays;
        var previews = Arrays.stream(BARS).map(bar -> {
            Options options = bar.options(overlays);
            return new OverlayPositionEditor.Preview(options.position(), layout(options.length()),
                    (context, bounds) -> draw(context, client.textRenderer, bar, options, bounds, bar.preview),
                    position -> bar.move(overlays, position));
        }).toList();
        OverlayPositionEditor.open("Stat Bar", previews);
    }

    private static OverlayLayout layout(Length length) {
        return new OverlayLayout(length.width + BAR_OFFSET, BAR_HEIGHT + 1, 1f, true);
    }

    private static void draw(DrawContext context, TextRenderer font, Bar bar, Options options,
                             OverlayLayout.Bounds bounds, Value value) {
        Length length = options.length();
        int left = bounds.x() + BAR_OFFSET;
        int top = bounds.y() + 1;
        int width = length.width;
        int fill = pixels(width, value.fill());
        int filledWithOverflow = pixels(width, value.fill() + value.overflow());
        context.draw();
        texture(context, bar.icon, bounds.x(), bounds.y(), BAR_HEIGHT, 0, BAR_HEIGHT, WHITE);
        texture(context, length.base, left, top, width, 0, width, WHITE);
        texture(context, length.fill, left, top, width, 0, fill, bar.fillColor.resolve(options.color()));
        texture(context, length.fill, left, top, width, fill, filledWithOverflow, HEALTH_OVERFLOW);

        int labelWidth = font.getWidth(value.label());
        float labelScale = Math.min(1f, (width - 4f) / Math.max(1, labelWidth));
        var matrices = context.getMatrices();
        matrices.push();
        try {
            matrices.translate(left + width / 2f, top + BAR_HEIGHT / 2f, 0);
            matrices.scale(labelScale, labelScale, 1);
            int textX = -(labelWidth / 2);
            int textY = -4;
            String label = value.label();
            context.drawText(font, label, textX - 1, textY, LABEL_OUTLINE, false);
            context.drawText(font, label, textX + 1, textY, LABEL_OUTLINE, false);
            context.drawText(font, label, textX, textY - 1, LABEL_OUTLINE, false);
            context.drawText(font, label, textX, textY + 1, LABEL_OUTLINE, false);
            context.drawText(font, label, textX, textY, LABEL_COLOR, false);
        } finally {
            matrices.pop();
        }
    }

    private static int pixels(int width, float fill) {
        return Float.isFinite(fill) ? Math.round(width * Math.clamp(fill, 0f, 1f)) : 0;
    }

    private static void texture(DrawContext context, Identifier texture, int left, int top, int width, int from, int to,
                                int color) {
        if (from >= to) return;
        ((DrawContextTextureAccessor) (Object) context).nef$drawTintedTexture(texture, left + from, left + to, top,
                top + BAR_HEIGHT, 0, from / (float) width, to / (float) width, 0, 1,
                ((color >>> 16) & 255) / 255f, ((color >>> 8) & 255) / 255f, (color & 255) / 255f,
                (color >>> 24) / 255f);
    }

    private enum Bar {
        HEALTH("heart", new Value(0.8f, 0, "1280/1600")),
        MANA("mana", new Value(0.7f, 0, "280/400")),
        XP("exp", new Value(0.55f, 0, "Lvl 42")),
        SPEED("speed", new Value(0.75f, 0, "300")),
        DEFENSE("defense", new Value(0.65f, 0, "650"));

        private final Identifier icon;
        private final ConfigColor fillColor = new ConfigColor();
        private final Value preview;

        Bar(String icon, Value preview) {
            this.icon = Identifier.of("notenoughfakepixel", "skyblock/stats/" + icon + ".png");
            this.preview = preview;
        }

        Options options(Overlays cfg) {
            return switch (this) {
                case HEALTH -> new Options(cfg.healthBarSettings.healthBar, Length.at(cfg.healthBarSettings.barLengthH),
                        cfg.healthBarSettings.posHealth, cfg.healthBarSettings.barColor);
                case MANA -> new Options(cfg.manaBarSettings.manaBar, Length.at(cfg.manaBarSettings.barLengthM),
                        cfg.manaBarSettings.posMana, cfg.manaBarSettings.barColor);
                case XP -> new Options(cfg.expBarSettings.expBar, Length.at(cfg.expBarSettings.barLengthE),
                        cfg.expBarSettings.posExp, cfg.expBarSettings.barColor);
                case SPEED -> new Options(cfg.speedBarSettings.speedBar, Length.at(cfg.speedBarSettings.barLengthS),
                        cfg.speedBarSettings.posSpeed, cfg.speedBarSettings.barColor);
                case DEFENSE -> new Options(cfg.defenceBarSettings.defenceBar, Length.at(cfg.defenceBarSettings.barLengthD),
                        cfg.defenceBarSettings.posDefense, cfg.defenceBarSettings.barColor);
            };
        }

        void move(Overlays cfg, Position position) {
            switch (this) {
                case HEALTH -> cfg.healthBarSettings.posHealth = position;
                case MANA -> cfg.manaBarSettings.posMana = position;
                case XP -> cfg.expBarSettings.posExp = position;
                case SPEED -> cfg.speedBarSettings.posSpeed = position;
                case DEFENSE -> cfg.defenceBarSettings.posDefense = position;
            }
        }
    }

    private enum Length {
        TINY(0, 34), SMALL(1, 50), MEDIUM(2, 80), LARGE(3, 182);

        private static final Length[] SIZES = values();
        private final int width;
        private final Identifier base;
        private final Identifier fill;

        Length(int index, int width) {
            this.width = width;
            String path = "skyblock/stats/bars/size_" + index;
            base = Identifier.of("notenoughfakepixel", path + "_base.png");
            fill = Identifier.of("notenoughfakepixel", path + "_fill.png");
        }

        static Length at(int index) {
            return index >= 0 && index < SIZES.length ? SIZES[index] : MEDIUM;
        }
    }

    private record Options(boolean enabled, Length length, Position position, String color) {}
    private record Sample<T>(T value, long receivedAt) {}
    record Value(float fill, float overflow, String label) {}
}
