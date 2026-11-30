package com.nef.notenoughfakepixel.features.skyblock.dungeons;

import com.nef.notenoughfakepixel.config.ClientConfig;
import com.nef.notenoughfakepixel.env.registers.RegisterEvents;
import com.nef.notenoughfakepixel.utils.WorldBoxRenderer;
import com.nef.notenoughfakepixel.utils.ModSounds;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientWorldEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@RegisterEvents
public final class DungeonTracers implements ClientModInitializer {
    private final WorldBoxRenderer renderer = new WorldBoxRenderer();
    private List<Marker> targets = List.of();

    @Override
    public void onInitializeClient() {
        ClientTickEvents.END_CLIENT_TICK.register(this::tick);
        ClientWorldEvents.AFTER_CLIENT_WORLD_CHANGE.register((client, world) -> targets = List.of());
        ClientReceiveMessageEvents.GAME.register(this::onMessage);
        WorldRenderEvents.LAST.register(this::render);
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> renderer.close());
    }

    private void tick(MinecraftClient client) {
        if (!DungeonContext.active() || client.world == null || client.player == null) {
            targets = List.of();
            return;
        }
        var settings = ClientConfig.configuration().dungeons.general;
        if (!settings.dungeonsSpiritBow && !settings.dungeonsKeyTracers) {
            targets = List.of();
            return;
        }
        var found = new ArrayList<Marker>();
        for (var entity : client.world.getEntities()) {
            if (!(entity instanceof ArmorStandEntity stand) || !stand.isAlive()) continue;
            Kind kind = kind(stand.getCustomName());
            if (kind != null && (kind == Kind.SPIRIT_BOW ? settings.dungeonsSpiritBow : settings.dungeonsKeyTracers)) {
                found.add(new Marker(stand, kind));
            }
        }
        targets = found;
    }

    private void onMessage(Text message, boolean overlay) {
        if (overlay || !DungeonContext.active() || !ClientConfig.configuration().dungeons.general.dungeonsSpiritBow
                || !Formatting.strip(message.getString()).strip().equals("A Spirit Bear has appeared!")) return;
        ModSounds.playAtPlayer(MinecraftClient.getInstance(), SoundEvents.ENTITY_ENDER_DRAGON_GROWL, 2.0F, 1.0F);
    }

    private void render(WorldRenderContext context) {
        var client = MinecraftClient.getInstance();
        if (targets.isEmpty() || !DungeonContext.active() || client.player == null || context.world() != client.world) return;
        float delta = context.tickCounter().getTickDelta(false);
        var eye = client.player.getCameraPosVec(delta);
        var settings = ClientConfig.configuration().dungeons.general;
        for (var marker : targets) {
            if (!marker.stand().isAlive() || (marker.kind() == Kind.SPIRIT_BOW
                    ? !settings.dungeonsSpiritBow : !settings.dungeonsKeyTracers)) continue;
            var end = marker.stand().getLerpedPos(delta).add(0, marker.kind().height, 0);
            var start = eye.add(end.subtract(eye).normalize().multiply(0.1));
            renderer.drawPath(context, List.of(start, end), marker.kind().color, true);
        }
    }

    static Kind kind(Text name) {
        if (name == null) return null;
        return switch (Formatting.strip(name.getString()).strip().toLowerCase(Locale.ROOT)) {
            case "spirit bow" -> Kind.SPIRIT_BOW;
            case "wither key" -> Kind.WITHER_KEY;
            case "blood key" -> Kind.BLOOD_KEY;
            default -> null;
        };
    }

    enum Kind {
        SPIRIT_BOW(0xFFFF0000, 0.5),
        WITHER_KEY(0xFF000000, 1.75),
        BLOOD_KEY(0xFFFF0000, 1.75);

        private final int color;
        private final double height;

        Kind(int color, double height) {
            this.color = color;
            this.height = height;
        }
    }

    private record Marker(ArmorStandEntity stand, Kind kind) {}
}
