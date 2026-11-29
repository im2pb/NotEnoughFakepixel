package com.nef.notenoughfakepixel.features.skyblock.overlays.waypoints;

import com.nef.notenoughfakepixel.config.ClientConfig;
import com.nef.notenoughfakepixel.env.registers.RegisterInstance;
import com.nef.notenoughfakepixel.features.skyblock.overlays.waypoints.IslandWaypoints.Waypoint;
import com.nef.notenoughfakepixel.serverdata.SkyblockData;
import com.nef.notenoughfakepixel.utils.Logger;
import com.nef.notenoughfakepixel.variables.Location;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ConfirmScreen;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

public final class RelicWaypoints implements ClientModInitializer {
    private static final org.slf4j.Logger LOGGER = LoggerFactory.getLogger("notenoughfakepixel.relic_waypoints");
    private static final Pattern FOUND = Pattern.compile("\\+10,000 Coins! \\((?:[1-9]|1[0-9]|2[0-8])/28 Relics\\)",
            Pattern.CASE_INSENSITIVE);
    private static final String ALREADY_FOUND = "You've already found this relic!";
    private static final int WHITE = 0xFFFFFFFF;

    private static final List<BlockPos> COORDINATES = List.of(
            new BlockPos(-217, 58, -304),
            new BlockPos(-206, 63, -301),
            new BlockPos(-384, 89, -225),
            new BlockPos(-178, 136, -297),
            new BlockPos(-188, 80, -345),
            new BlockPos(-147, 83, -334),
            new BlockPos(-303, 71, -317),
            new BlockPos(-300, 51, -254),
            new BlockPos(-275, 64, -272),
            new BlockPos(-272, 48, -291),
            new BlockPos(-348, 65, -202),
            new BlockPos(-284, 49, -234),
            new BlockPos(-328, 50, -238),
            new BlockPos(-274, 100, -178),
            new BlockPos(-311, 69, -251),
            new BlockPos(-354, 73, -284),
            new BlockPos(-236, 51, -239),
            new BlockPos(-296, 37, -269),
            new BlockPos(-317, 69, -272),
            new BlockPos(-183, 51, -252),
            new BlockPos(-254, 57, -279),
            new BlockPos(-342, 122, -253),
            new BlockPos(-300, 50, -218),
            new BlockPos(-313, 58, -250),
            new BlockPos(-372, 89, -242),
            new BlockPos(-225, 70, -316),
            new BlockPos(-342, 89, -221),
            new BlockPos(-355, 86, -213)
    );

    @RegisterInstance
    private static final RelicWaypoints INSTANCE = new RelicWaypoints(
            FabricLoader.getInstance().getConfigDir().resolve("Notenoughfakepixel").resolve("gainedrelics.json"));

    private final RelicProgress progress;
    private final WaypointRenderer renderer = new WaypointRenderer();
    private Set<BlockPos> lastFound;
    private List<Waypoint> markers = List.of();

    private RelicWaypoints(Path saveFile) {
        progress = new RelicProgress(saveFile);
    }

    @Override
    public void onInitializeClient() {
        ClientLifecycleEvents.CLIENT_STARTED.register(client -> {
            try {
                progress.load();
            } catch (IOException exception) {
                LOGGER.warn("Could not read Spider's Den relic progress.", exception);
            }
        });
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> renderer.close());
        ClientReceiveMessageEvents.GAME.register(this::onMessage);
        WorldRenderEvents.LAST.register(this::render);
    }

    private void onMessage(Text message, boolean overlay) {
        if (overlay || !inSpidersDen() || !isFindMessage(message)) return;

        MinecraftClient client = MinecraftClient.getInstance();
        String profile = profileKey(client);
        if (profile == null || client.world == null) return;

        BlockPos position = nearestRelic(COORDINATES, client.player.getPos());
        if (position == null) return;

        try {
            progress.record(profile, position);
        } catch (IOException exception) {
            LOGGER.warn("Could not save the relic at {}.", position, exception);
            Logger.feedbackError("Could not save relic progress. See the client log.");
        }
    }

    static boolean isFindMessage(Text message) {
        return message.getString().lines().map(line -> Formatting.strip(line).strip().replace('’', '\''))
                .anyMatch(line -> ALREADY_FOUND.equalsIgnoreCase(line) || FOUND.matcher(line).matches());
    }

    static BlockPos nearestRelic(List<BlockPos> coordinates, Vec3d player) {
        double closestDistance = 25;
        BlockPos nearest = null;
        boolean tied = false;
        for (BlockPos pos : coordinates) {
            double distance = Vec3d.ofCenter(pos).squaredDistanceTo(player);
            if (distance > closestDistance) continue;
            if (nearest == null || distance < closestDistance) {
                nearest = pos;
                closestDistance = distance;
                tied = false;
            } else if (!nearest.equals(pos)) {
                tied = true;
            }
        }
        return tied ? null : nearest;
    }

    private void render(WorldRenderContext context) {
        if (WaypointRenderer.visibleSettings(context) == null || !inSpidersDen()
                || !ClientConfig.configuration().qol.qolRelicWaypoints) return;

        var client = MinecraftClient.getInstance();
        String profile = profileKey(client);
        if (profile != null && context.world() == client.world) {
            renderer.renderBlockMarkers(context, markers(profile), WHITE, true);
        }
    }

    private List<Waypoint> markers(String profile) {
        Set<BlockPos> found = progress.found(profile);
        if (lastFound != found) {
            lastFound = found;
            markers = COORDINATES.stream().filter(pos -> !found.contains(pos))
                    .map(pos -> Waypoint.atBlock("Relic", pos.getX(), pos.getY(), pos.getZ())).toList();
        }
        return markers;
    }

    private static boolean inSpidersDen() {
        return SkyblockData.isSkyblock() && SkyblockData.currentLocation() == Location.SPIDERS_DEN;
    }

    private static String profileKey(MinecraftClient client) {
        String profile = SkyblockData.currentProfile();
        if (client.player == null || !SkyblockData.isSkyblock() || profile == null || profile.isBlank()) return null;
        return client.player.getUuid() + ":" + profile.toLowerCase(Locale.ROOT);
    }

    public static void confirmReset() {
        MinecraftClient client = MinecraftClient.getInstance();
        String profile = profileKey(client);
        if (profile == null) {
            Logger.feedbackError("Join SkyBlock with a known profile to reset relic progress.");
            return;
        }

        var parent = client.currentScreen;
        client.setScreen(new ConfirmScreen(confirmed -> {
            if (confirmed) {
                if (profile.equals(profileKey(client))) INSTANCE.reset(profile);
                else Logger.feedbackError("The active profile changed. Relic progress was kept.");
            }
            client.setScreen(parent);
        }, Text.literal("Reset Relic Progress?"),
                Text.literal("Clear locally recorded Spider’s Den relics for " + SkyblockData.currentProfile() + "?"),
                Text.literal("Reset"), Text.translatable("gui.cancel")));
    }

    private void reset(String profile) {
        try {
            progress.reset(profile);
            Logger.feedback("Relic progress reset for the active profile.");
        } catch (IOException exception) {
            LOGGER.warn("Could not reset Spider's Den relic progress.", exception);
            Logger.feedbackError("Could not reset relic progress. See the client log.");
        }
    }
}
