package com.nef.notenoughfakepixel.features.skyblock.mining.crystalhollows.waypoints;

import com.nef.notenoughfakepixel.config.ClientConfig;
import com.nef.notenoughfakepixel.env.registers.RegisterInstance;
import com.nef.notenoughfakepixel.features.skyblock.overlays.waypoints.IslandWaypoints.Waypoint;
import com.nef.notenoughfakepixel.features.skyblock.overlays.waypoints.WaypointRenderer;
import com.nef.notenoughfakepixel.serverdata.SkyblockData;
import com.nef.notenoughfakepixel.utils.ConfigColor;
import com.nef.notenoughfakepixel.variables.Location;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.List;

public final class CrystalHollowsWaypoints implements ClientModInitializer {
    @RegisterInstance
    private static final CrystalHollowsWaypoints INSTANCE = new CrystalHollowsWaypoints();
    private static final String OUTSIDE = "Crystal Hollows waypoints are only available in the Crystal Hollows.";

    private final CrystalWaypointStore store = new CrystalWaypointStore(
            FabricLoader.getInstance().getConfigDir().resolve("chwaypoints.json"));
    private final WaypointRenderer renderer = new WaypointRenderer();
    private final ConfigColor color = new ConfigColor();
    private List<CrystalWaypoint> renderedEntries;
    private List<Waypoint> markers = List.of();
    private boolean managerRequested;

    private CrystalHollowsWaypoints() {}

    @Override
    public void onInitializeClient() {
        store.load();
        WorldRenderEvents.LAST.register(this::render);
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> renderer.close());
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (!managerRequested) return;
            managerRequested = false;
            if (locationError(client) == null) openManager(client);
        });
    }

    static CrystalWaypointStore store() {
        return INSTANCE.store;
    }

    static int defaultColor() {
        return INSTANCE.color.resolve(ClientConfig.configuration().mining.waypointSettings.crystalWaypointColor);
    }

    static boolean inHollows() {
        return SkyblockData.isSkyblock() && SkyblockData.currentLocation() == Location.CRYSTAL_HOLLOWS;
    }

    static String locationError(MinecraftClient client) {
        return inHollows() && client.world != null && client.player != null ? null : OUTSIDE;
    }

    public static boolean handleKey(MinecraftClient client, int key, int action) {
        if (action != GLFW.GLFW_PRESS || key == GLFW.GLFW_KEY_UNKNOWN || !client.isWindowFocused()
                || client.currentScreen != null || client.getOverlay() != null || locationError(client) != null) return false;

        var keys = ClientConfig.configuration().mining.crystalHollowsMap;
        if (key == keys.chWaypointsGUI) openManager(client);
        else if (key == keys.chNewWaypointGUI) client.setScreen(new CrystalWaypointScreen.Editor(null, null, client.player.getPos()));
        else return false;
        return true;
    }

    static void openManager(MinecraftClient client) {
        client.setScreen(new CrystalWaypointScreen());
    }

    static void requestManager() {
        INSTANCE.managerRequested = true;
    }

    public static Text decorateChat(Text original, Text displayed) {
        return inHollows() ? CrystalWaypointChat.addImportButton(original, displayed) : displayed;
    }

    static String share(MinecraftClient client, CrystalWaypoint waypoint) {
        String error = locationError(client);
        if (error != null) return error;
        var handler = client.getNetworkHandler();
        if (handler == null) return "You are no longer connected.";
        String message = CrystalWaypointChat.shareMessage(waypoint);
        if (!CrystalWaypointChat.fitsChat(message)) return "This waypoint name is too long to share.";
        if (CrystalWaypointChat.parseShare(message) == null) return "These coordinates cannot be shared.";
        handler.sendChatMessage(message);
        return null;
    }

    static void copy(MinecraftClient client, double x, double y, double z) {
        client.keyboard.setClipboard(CrystalWaypointChat.clipboardCoordinates(x, y, z));
    }

    private void render(WorldRenderContext context) {
        if (!inHollows() || context.world() == null) return;
        var config = ClientConfig.configuration();
        if (!config.waypoints.generalWaypointToggle || !config.mining.crystalHollows.crystalWaypoints) return;

        var settings = config.mining.waypointSettings;
        if (!settings.crystalWaypointsNames && !settings.crystalWaypointsBeacons) return;
        var entries = store.entries();
        if (renderedEntries != entries) {
            renderedEntries = entries;
            markers = entries.stream().filter(CrystalWaypoint::toggled)
                    .map(entry -> new Waypoint(entry.name(), entry.x(), entry.y(), entry.z(),
                            entry.colorRgb(), entry.colorRgb())).toList();
        }
        renderer.render(context, markers, settings.crystalWaypointsBeacons, defaultColor(),
                3, true, false, settings.crystalWaypointsNames);
    }
}
