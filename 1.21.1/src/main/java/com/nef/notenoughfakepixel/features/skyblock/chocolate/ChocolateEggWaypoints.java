package com.nef.notenoughfakepixel.features.skyblock.chocolate;

import com.nef.notenoughfakepixel.config.ClientConfig;
import com.nef.notenoughfakepixel.env.registers.RegisterEvents;
import com.nef.notenoughfakepixel.features.skyblock.overlays.waypoints.IslandWaypoints.Waypoint;
import com.nef.notenoughfakepixel.features.skyblock.overlays.waypoints.WaypointRenderer;
import com.nef.notenoughfakepixel.serverdata.SkyblockData;
import com.nef.notenoughfakepixel.utils.ConfigColor;
import com.nef.notenoughfakepixel.utils.ModSounds;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientWorldEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.item.Items;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RegisterEvents
public final class ChocolateEggWaypoints implements ClientModInitializer {
    private static final int SCAN_INTERVAL_TICKS = 5;
    private static final double EGG_HEIGHT_OFFSET = 1.44;

    private final Map<String, ChocolateEgg> textures = new HashMap<>();
    private final EnumSet<ChocolateEgg> collected = EnumSet.noneOf(ChocolateEgg.class);
    private final EnumSet<ChocolateEgg> discovered = EnumSet.noneOf(ChocolateEgg.class);
    private final Map<ChocolateEgg, Waypoint> eggs = new EnumMap<>(ChocolateEgg.class);
    private final WaypointRenderer renderer = new WaypointRenderer();
    private final ConfigColor color = new ConfigColor();
    private List<Waypoint> visibleEggs = List.of();
    private int scanDelay;

    @Override
    public void onInitializeClient() {
        ClientTickEvents.END_CLIENT_TICK.register(this::scan);
        ClientWorldEvents.AFTER_CLIENT_WORLD_CHANGE.register((client, world) -> clear());
        ClientReceiveMessageEvents.GAME.register(this::onGameMessage);
        WorldRenderEvents.LAST.register(this::render);
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> renderer.close());
    }

    private void scan(MinecraftClient client) {
        if (client.world == null || client.player == null || !enabled()) {
            visibleEggs = List.of();
            scanDelay = 0;
            return;
        }
        if (scanDelay-- > 0) return;

        scanDelay = SCAN_INTERVAL_TICKS - 1;
        eggs.clear();
        for (var entity : client.world.getEntities()) {
            if (!(entity instanceof ArmorStandEntity stand) || !stand.isAlive()) continue;

            ChocolateEgg egg = eggType(stand);
            if (egg == null || collected.contains(egg)) continue;

            eggs.put(egg, new Waypoint(egg.label(), stand.getX(), stand.getY() + EGG_HEIGHT_OFFSET, stand.getZ()));
            if (discovered.add(egg)) ModSounds.playAtPlayer(client, SoundEvents.ENTITY_ITEM_PICKUP, 1.0F, 2.0F);
        }
        visibleEggs = List.copyOf(eggs.values());
    }

    private ChocolateEgg eggType(ArmorStandEntity stand) {
        var head = stand.getEquippedStack(EquipmentSlot.HEAD);
        if (!head.isOf(Items.PLAYER_HEAD)) return null;
        var profile = head.get(DataComponentTypes.PROFILE);
        if (profile == null) return null;

        for (var property : profile.properties().get("textures")) {
            String value = property.value();
            if (!textures.containsKey(value)) textures.put(value, ChocolateEgg.fromTexture(value));
            ChocolateEgg egg = textures.get(value);
            if (egg != null) return egg;
        }
        return null;
    }

    private void onGameMessage(Text message, boolean overlay) {
        if (overlay || !SkyblockData.isSkyblock()) return;

        for (String raw : Formatting.strip(message.getString()).split("\\R")) {
            String line = raw.strip();
            ChocolateEgg spawn = ChocolateEgg.spawned(line);
            if (spawn != null) {
                collected.remove(spawn);
                discovered.remove(spawn);
                scanDelay = 0;
                continue;
            }
            ChocolateEgg claimed = ChocolateEgg.collected(line);
            if (claimed != null) {
                collected.add(claimed);
                eggs.remove(claimed);
                visibleEggs = List.copyOf(eggs.values());
            }
        }
    }

    private void render(WorldRenderContext context) {
        if (visibleEggs.isEmpty() || !enabled()) return;
        int argb = color.resolve(ClientConfig.configuration().chocolateFactory.chocolateChocolateEggWaypointsColor);
        renderer.render(context, visibleEggs, true, argb, 2.0, true, true);
    }

    private void clear() {
        textures.clear();
        collected.clear();
        discovered.clear();
        eggs.clear();
        visibleEggs = List.of();
        scanDelay = 0;
    }

    private static boolean enabled() {
        if (!SkyblockData.isSkyblock()) return false;

        var config = ClientConfig.configuration();
        return config.waypoints.generalWaypointToggle && config.chocolateFactory.chocolateChocolateEggWaypoints;
    }
}
