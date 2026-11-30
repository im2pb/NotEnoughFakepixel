package com.nef.notenoughfakepixel.features.skyblock.diana;

import com.nef.notenoughfakepixel.config.ClientConfig;
import com.nef.notenoughfakepixel.env.registers.RegisterInstance;
import com.nef.notenoughfakepixel.features.skyblock.overlays.waypoints.IslandWaypoints.Waypoint;
import com.nef.notenoughfakepixel.features.skyblock.overlays.waypoints.WaypointRenderer;
import com.nef.notenoughfakepixel.serverdata.SkyblockData;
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
import net.minecraft.client.world.ClientWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Util;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.SequencedMap;
import java.util.regex.Pattern;

public final class DianaInquisitors implements ClientModInitializer {
    private static final long REPORT_LIFETIME_MS = 60_000;
    private static final int GOLD = 0xFFF3E16B;
    private static final Pattern OWN_DIG = Pattern.compile("^Uh oh! You dug out (?:an? )?Minos Inquisitor[!.]?$", Pattern.CASE_INSENSITIVE);
    private static final Pattern PARTY_REPORT = Pattern.compile("^Party\\s*>\\s*[^:]{1,72}:\\s*Minos Inquisitor found at "
            + "(?:[^,:]{1,72},\\s*)?x:\\s*(-?\\d{1,6}),\\s*y:\\s*(-?\\d{1,4}),\\s*z:\\s*(-?\\d{1,6})\\s+in "
            + "(HUB(?:-(?:SANDBOX|TEST|PRIVATE|ADMIN|ADMIN-SANDBOX|ADMIN-TEST))?-\\d{1,6})[!.]?$", Pattern.CASE_INSENSITIVE);

    @RegisterInstance
    public static final DianaInquisitors INSTANCE = new DianaInquisitors();

    private final SequencedMap<Report, Long> reports = new LinkedHashMap<>();
    private final WaypointRenderer waypoints = new WaypointRenderer();
    private final WorldBoxRenderer boxes = new WorldBoxRenderer();
    private ClientWorld world;
    private Dig pending;
    private long lastOwnDig = Long.MIN_VALUE;

    private DianaInquisitors() {}

    @Override
    public void onInitializeClient() {
        ClientReceiveMessageEvents.GAME.register(this::onMessage);
        ClientWorldEvents.AFTER_CLIENT_WORLD_CHANGE.register((client, next) -> reset(next));
        ClientTickEvents.END_CLIENT_TICK.register(this::tick);
        WorldRenderEvents.LAST.register(this::render);
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> {
            waypoints.close();
            boxes.close();
        });
    }

    private void onMessage(Text text, boolean overlay) {
        if (overlay || !active()) return;
        var client = MinecraftClient.getInstance();
        if (client.player == null || client.world == null) return;
        if (world != client.world) reset(client.world);
        long now = Util.getMeasuringTimeMs();

        for (String raw : Formatting.strip(text.getString()).lines().toList()) {
            String line = raw.strip();
            if (OWN_DIG.matcher(line).matches() && (lastOwnDig == Long.MIN_VALUE || now - lastOwnDig > 2_000)) {
                lastOwnDig = now;
                BlockPos clicked = DianaBurrows.INSTANCE.recentDig(world, now);
                pending = new Dig(clicked == null ? null : clicked.up(), client.player.getPos(),
                        SkyblockData.currentArea().displayName(), now + 3_000);
                client.inGameHud.setTitleTicks(10, 40, 20);
                client.inGameHud.setSubtitle(Text.empty());
                client.inGameHud.setTitle(Text.literal("Inquisitor Detected!").formatted(Formatting.GOLD));
                ModSounds.playAtPlayer(client, SoundEvents.ENTITY_ENDER_DRAGON_GROWL, 1.0F, 0.8F);
            } else {
                Report report = parseReport(line);
                if (report != null && remember(report, now)) {
                    ModSounds.playAtPlayer(client, SoundEvents.ENTITY_ENDER_DRAGON_GROWL, 1.0F, 0.8F);
                }
            }
        }
    }

    private void tick(MinecraftClient client) {
        if (world != client.world) reset(client.world);
        if (!active() || client.player == null || world == null) {
            reports.clear();
            pending = null;
            return;
        }
        long now = Util.getMeasuringTimeMs();
        reports.values().removeIf(created -> now - created >= REPORT_LIFETIME_MS);
        if (pending == null) return;
        if (now >= pending.expiresAt()) {
            pending = null;
            return;
        }
        String hub = hubLabel(SkyblockData.currentServerId());
        if (hub == null) return;

        BlockPos position = pending.position();
        if (position == null) {
            var mob = DianaMobs.INSTANCE.nearbyInquisitor(world, pending.playerPosition(), 8);
            if (mob == null) return;
            position = mob.getBlockPos();
        }
        var report = new Report(hub, position);
        remember(report, now);
        client.player.networkHandler.sendChatCommand(partyCommand(report, pending.area()));
        pending = null;
    }

    private boolean remember(Report report, long now) {
        if (reports.containsKey(report)) return false;
        if (reports.size() >= 32) reports.pollFirstEntry();
        reports.put(report, now);
        return true;
    }

    private void render(WorldRenderContext context) {
        var config = ClientConfig.configuration();
        if (reports.isEmpty() || context.world() != world || !active()
                || !config.waypoints.generalWaypointToggle || context.matrixStack() == null) return;
        String hub = hubLabel(SkyblockData.currentServerId());
        var markers = reports.keySet().stream().filter(report -> report.hub().equals(hub)).map(Report::position).toList();
        if (markers.isEmpty()) return;
        boxes.draw(context, markers.stream().map(pos -> new WorldBoxRenderer.Marker(new Box(pos.down()), 0x80F3E16B)).toList(), true, true);
        var settings = config.diana.burrowSettings;
        String name = settings.dianaShowLabelsWaypoints ? "Minos Inquisitor" : "";
        List<Waypoint> labels = markers.stream().map(pos -> Waypoint.atBlock(name, pos.getX(), pos.getY(), pos.getZ())).toList();
        waypoints.render(context, labels, true, GOLD, 1.5, true, true);
        if (settings.dianaShowTracersWaypoints) {
            Vec3d start = DianaContext.tracerStart(context.camera());
            for (BlockPos pos : markers) DianaContext.drawTracer(boxes, context, start, pos, GOLD);
        }
    }

    static Report parseReport(String line) {
        var match = PARTY_REPORT.matcher(line.strip());
        if (!match.matches()) return null;
        int x = Integer.parseInt(match.group(1));
        int y = Integer.parseInt(match.group(2));
        int z = Integer.parseInt(match.group(3));
        if (Math.abs(x) > 2_048 || y < -64 || y > 320 || Math.abs(z) > 2_048) return null;
        return new Report(match.group(4).toUpperCase(Locale.ROOT), new BlockPos(x, y, z));
    }

    static String hubLabel(String serverId) {
        String normalized = serverId.toLowerCase(Locale.ROOT).strip();
        int separator = normalized.lastIndexOf('-');
        if (separator < 0) return null;
        String instance = normalized.substring(separator + 1);
        if (!instance.matches("\\d{1,6}")) return null;
        String prefix = switch (normalized.substring(0, separator)) {
            case "skyblock" -> "HUB";
            case "skyblock_sandbox" -> "HUB-SANDBOX";
            case "skyblocktest" -> "HUB-TEST";
            case "skyblock_private" -> "HUB-PRIVATE";
            case "skyblock_admin" -> "HUB-ADMIN";
            case "skyblock_admin_sandbox" -> "HUB-ADMIN-SANDBOX";
            case "skyblock_admin_test" -> "HUB-ADMIN-TEST";
            default -> null;
        };
        return prefix == null ? null : prefix + "-" + instance;
    }

    static String partyCommand(Report report, String area) {
        BlockPos pos = report.position();
        String location = area.isBlank() ? "" : area + ", ";
        return "pc Minos Inquisitor found at " + location + "x:" + pos.getX() + ", y:" + pos.getY()
                + ", z:" + pos.getZ() + " in " + report.hub();
    }

    private void reset(ClientWorld next) {
        world = next;
        reports.clear();
        pending = null;
        lastOwnDig = Long.MIN_VALUE;
    }

    private static boolean active() {
        return DianaContext.active() && ClientConfig.configuration().diana.dianaMinosInquisitorAlert;
    }

    record Report(String hub, BlockPos position) {}
    private record Dig(BlockPos position, Vec3d playerPosition, String area, long expiresAt) {}
}
