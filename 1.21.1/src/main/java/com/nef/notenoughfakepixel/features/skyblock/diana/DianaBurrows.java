package com.nef.notenoughfakepixel.features.skyblock.diana;

import com.nef.notenoughfakepixel.platform.GameDataAccess;
import com.nef.notenoughfakepixel.platform.EntityAccess;
import com.nef.notenoughfakepixel.platform.GuiMatrix;
import com.nef.notenoughfakepixel.config.ClientConfig;
import com.nef.notenoughfakepixel.config.features.DianaF.BurrowSettings;
import com.nef.notenoughfakepixel.config.position.OverlayLayout;
import com.nef.notenoughfakepixel.config.position.OverlayPositionEditor;
import com.nef.notenoughfakepixel.config.position.Position;
import com.nef.notenoughfakepixel.env.registers.RegisterInstance;
import com.nef.notenoughfakepixel.features.skyblock.overlays.waypoints.IslandWaypoints.Waypoint;
import com.nef.notenoughfakepixel.features.skyblock.overlays.waypoints.WaypointRenderer;
import com.nef.notenoughfakepixel.utils.ConfigColor;
import com.nef.notenoughfakepixel.utils.SkyblockItemData;
import com.nef.notenoughfakepixel.utils.WorldBoxRenderer;
import com.nef.notenoughfakepixel.utils.ModSounds;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientWorldEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import com.nef.notenoughfakepixel.platform.HudRender;
import com.nef.notenoughfakepixel.platform.WorldFrame;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.util.InputUtil;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.item.ItemStack;
import net.minecraft.network.packet.s2c.play.ParticleS2CPacket;
import net.minecraft.network.packet.s2c.play.PlaySoundS2CPacket;
import net.minecraft.particle.ParticleType;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.Util;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.regex.Pattern;

public final class DianaBurrows implements ClientModInitializer {
    private static final Pattern DUG = Pattern.compile("^You dug out a Griffin (?:Burrow|Borrow)!?(?: \\([1-4]/4\\))?$");
    private static final Pattern COOLDOWN = Pattern.compile("^This ability is on cooldown for \\d+ more seconds?\\.$");
    private static final int GUESS_COLOR = 0xFF55FF55;
    private static final long MARKER_TIMEOUT_MS = 60_000;
    private static final long DIG_WINDOW_MS = 2_500;
    private static final float EXPLOSION_PITCH = 75F / 63F;
    private static final List<Warp> WARPS = List.of(
            new Warp("Crypts", "warp crypts", new Vec3d(-187, 74, -86), settings -> settings.dianaWarpCrypts),
            new Warp("Hub", "warp hub", new Vec3d(-2, 70, -68), settings -> true),
            new Warp("Castle", "warp castle", new Vec3d(-248, 130, 44), settings -> settings.dianaWarpCastle),
            new Warp("Dark Auction", "warp da", new Vec3d(91, 74, 173), settings -> settings.dianaWarpDa),
            new Warp("Museum", "warp museum", new Vec3d(-69, 76, 80), settings -> settings.dianaWarpMuseum));

    @RegisterInstance
    public static final DianaBurrows INSTANCE = new DianaBurrows();

    private final WorldBoxRenderer boxes = new WorldBoxRenderer();
    private final WaypointRenderer labels = new WaypointRenderer();
    private final EchoTrail echo = new EchoTrail();
    private final ConfigColor emptyColor = new ConfigColor();
    private final ConfigColor mobColor = new ConfigColor();
    private final ConfigColor treasureColor = new ConfigColor();
    private final ConfigColor tracerColor = new ConfigColor();
    private final Map<BlockPos, Burrow> burrows = new HashMap<>();
    private final Map<BlockPos, Evidence> evidence = new HashMap<>();
    private final Map<BlockPos, Long> dug = new HashMap<>();
    private ClientWorld world;
    private BlockPos guess;
    private long guessExpiresAt;
    private BlockPos lastDig;
    private long lastDigAt;
    private long lastCastAt = Long.MIN_VALUE;
    private long lastSpadeUseAt = Long.MIN_VALUE;
    private long nextWarpAt;

    private DianaBurrows() {}

    @Override
    public void onInitializeClient() {
        ClientWorldEvents.AFTER_CLIENT_WORLD_CHANGE.register((client, current) -> reset(null));
        ClientTickEvents.END_CLIENT_TICK.register(this::tick);
        ClientReceiveMessageEvents.GAME.register(this::onMessage);
        ClientReceiveMessageEvents.ALLOW_GAME.register(this::allowMessage);
        WorldFrame.register(this::render);
        HudRender.register((context, delta) -> renderWarp(context));
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> {
            boxes.close();
            labels.close();
        });
    }

    public void useSpade(MinecraftClient client, ItemStack stack, Hand hand, BlockPos clickedBlock) {
        if (!DianaContext.active() || client.player == null || client.world == null) return;
        if (!spade(stack)) {
            if (hand == Hand.MAIN_HAND) lastSpadeUseAt = Long.MIN_VALUE;
            return;
        }
        bind(client.world);
        long now = Util.getMeasuringTimeMs();
        lastSpadeUseAt = now;
        if (clickedBlock != null && ground(client.world, clickedBlock)) {
            lastDig = clickedBlock.toImmutable();
            lastDigAt = now;
        }
        // The 1.8 server can receive the same right click as a use-item and a use-block action.
        if (lastCastAt == Long.MIN_VALUE || now - lastCastAt >= 125) {
            echo.start(client.player.getEyePos(), now);
            lastCastAt = now;
        }
    }

    BlockPos recentDig(ClientWorld current, long now) {
        return current == world && lastDig != null && now - lastDigAt <= DIG_WINDOW_MS ? lastDig : null;
    }

    public void observeParticle(MinecraftClient client, ParticleS2CPacket packet) {
        if (!DianaContext.active() || client.world == null || client.player == null) return;

        ParticleType<?> particle = packet.getParameters().getType();
        Kind kind = kind(particle);
        if (particle != ParticleTypes.FIREWORK && particle != ParticleTypes.ENCHANT && kind == null) return;
        bind(client.world);
        long now = Util.getMeasuringTimeMs();
        Vec3d point = new Vec3d(packet.getX(), packet.getY(), packet.getZ());
        if (particle == ParticleTypes.FIREWORK || particle == ParticleTypes.DRIPPING_LAVA) {
            if (echo.active(now) && packet.getOffsetX() == 0 && packet.getOffsetY() == 0 && packet.getOffsetZ() == 0) {
                if (particle == ParticleTypes.FIREWORK) echo.spark(point, now);
                else echo.lava(point, now);
            }
            if (particle == ParticleTypes.FIREWORK) return;
        }

        var config = ClientConfig.configuration();
        var settings = config.diana.burrowSettings;
        boolean visible = config.waypoints.generalWaypointToggle && (settings.dianaShowWaypointsBurrows
                || settings.dianaShowTracersWaypoints || settings.dianaShowLabelsWaypoints);
        if ((!visible && !config.diana.dianaWaypointSounds) || point.squaredDistanceTo(EntityAccess.position(client.player)) > 24 * 24) return;
        BlockPos pos = centeredBurrow(point);
        if (pos == null || dug.containsKey(pos) || !ground(client.world, pos)) return;
        if (particle == ParticleTypes.ENCHANT && Math.abs(packet.getOffsetY() + 0.1F) > 0.005F) return;
        if (particle != ParticleTypes.ENCHANT && point.y - Math.floor(point.y) > 0.401) return;

        Evidence sample = evidence.computeIfAbsent(pos, key -> new Evidence());
        Kind confirmed = sample.observe(kind, now);
        if (confirmed == null) return;
        Burrow previous = burrows.put(pos, new Burrow(confirmed, now));
        if (previous == null && config.diana.dianaWaypointSounds) {
            ModSounds.playAtPlayer(client, SoundEvents.ENTITY_ITEM_PICKUP, 0.6F, confirmed == Kind.TREASURE ? 0.5F : 2F);
        }
    }

    public void observeSound(MinecraftClient client, PlaySoundS2CPacket packet) {
        if (client.world != world || world == null || !DianaContext.active()
                || !GameDataAccess.soundId(packet.getSound().value()).equals(GameDataAccess.soundId(SoundEvents.BLOCK_NOTE_BLOCK_HARP.value()))
                || Math.abs(packet.getVolume() - 1) > 0.05F) return;
        long now = Util.getMeasuringTimeMs();
        if (!echo.sound(new Vec3d(packet.getX(), packet.getY(), packet.getZ()), packet.getPitch(), now)) return;
        Vec3d target = echo.estimate();
        if (target == null) return;

        guess = snapToBurrow(target);
        guessExpiresAt = now + MARKER_TIMEOUT_MS;
    }

    public static boolean muteExplosion(MinecraftClient client, PlaySoundS2CPacket packet) {
        return DianaContext.active() && client.player != null
                && GameDataAccess.soundId(packet.getSound().value()).equals(GameDataAccess.soundId(SoundEvents.ENTITY_GENERIC_EXPLODE.value()))
                && Math.abs(packet.getVolume() - 1F) < 0.01F
                && Math.abs(packet.getPitch() - EXPLOSION_PITCH) < 0.005F
                && ClientConfig.configuration().diana.dianaDisableDianaExplosionSounds;
    }

    public boolean warpKey(MinecraftClient client, int key, int action) {
        if (action != GLFW.GLFW_PRESS || key == GLFW.GLFW_KEY_UNKNOWN || !client.isWindowFocused()
                || client.currentScreen != null || client.getOverlay() != null || client.player == null
                || !ClientConfig.configuration().waypoints.generalWaypointToggle || !DianaContext.active()) return false;
        var settings = ClientConfig.configuration().diana.burrowSettings;
        long now = Util.getMeasuringTimeMs();
        if (key != settings.warpKeybind || now < nextWarpAt) return false;
        Warp best = selectedWarp(client, settings, now);
        if (best == null) return false;

        client.player.networkHandler.sendChatCommand(best.command());
        nextWarpAt = now + 5_000;
        echo.clear();
        return true;
    }

    private Warp selectedWarp(MinecraftClient client, BurrowSettings settings, long now) {
        if (guess == null || now >= guessExpiresAt || world != client.world || !settings.dianaWarpHelper) return null;
        return bestWarp(EntityAccess.position(client.player), Vec3d.ofCenter(guess), settings);
    }

    static Warp bestWarp(Vec3d player, Vec3d destination, BurrowSettings settings) {
        double nearestDistance = player.squaredDistanceTo(destination);
        Warp best = null;
        for (Warp warp : WARPS) {
            double distance = warp.position().squaredDistanceTo(destination);
            if (distance < nearestDistance && warp.enabled().test(settings)) {
                nearestDistance = distance;
                best = warp;
            }
        }
        return best;
    }

    private void onMessage(Text message, boolean overlay) {
        if (overlay || !DianaContext.active()) return;
        var client = MinecraftClient.getInstance();
        for (String line : Formatting.strip(message.getString()).lines().toList()) {
            if (!DUG.matcher(line.strip()).matches()) continue;
            long now = Util.getMeasuringTimeMs();
            BlockPos pos = recentDig(client.world, now);
            if (pos != null) {
                dug.put(pos, now);
                burrows.remove(pos);
                evidence.remove(pos);
                lastDig = null;
            }
            guess = null;
            echo.clear();
        }
    }

    private boolean allowMessage(Text message, boolean overlay) {
        var client = MinecraftClient.getInstance();
        return overlay || !DianaContext.active() || client.player == null
                || world == null || world != client.world || lastSpadeUseAt == Long.MIN_VALUE
                || Util.getMeasuringTimeMs() - lastSpadeUseAt > DIG_WINDOW_MS
                || !ClientConfig.configuration().diana.dianaCancelCooldownSpadeMessage
                || !COOLDOWN.matcher(Formatting.strip(message.getString()).strip()).matches();
    }

    private void tick(MinecraftClient client) {
        if (!DianaContext.active() || client.world == null || client.player == null) {
            if (world != null) reset(null);
            return;
        }
        bind(client.world);
        long now = Util.getMeasuringTimeMs();
        evidence.values().removeIf(sample -> now - sample.lastSeen > 3_000);
        dug.values().removeIf(time -> now - time > 30_000);
        burrows.entrySet().removeIf(entry -> now - entry.getValue().lastSeen() > MARKER_TIMEOUT_MS
                || client.player.squaredDistanceTo(Vec3d.ofCenter(entry.getKey())) > 64 * 64);
        if (guess != null && now >= guessExpiresAt) guess = null;
    }

    private void render(WorldFrame context) {
        var config = ClientConfig.configuration();
        var client = MinecraftClient.getInstance();
        if (!DianaContext.active() || !config.waypoints.generalWaypointToggle || world != context.world()
                || client.player == null || context.matrixStack() == null) return;
        var settings = config.diana.burrowSettings;
        var eye = client.player.getCameraPosVec(context.tickDelta());
        Vec3d tracerStart = DianaContext.tracerStart(context.camera());
        var highlights = new ArrayList<WorldBoxRenderer.Marker>();
        var beams = new ArrayList<Waypoint>();
        var nearbyLabels = new ArrayList<Waypoint>();
        for (var entry : burrows.entrySet()) {
            BlockPos pos = entry.getKey();
            Kind kind = entry.getValue().kind();
            int color = switch (kind) {
                case EMPTY -> emptyColor.resolve(settings.dianaEmptyBurrowColor);
                case MOB -> mobColor.resolve(settings.dianaMobBurrowColor);
                case TREASURE -> treasureColor.resolve(settings.dianaTreasureBurrowColor);
            };
            boolean beam = settings.dianaShowWaypointsBurrows && (color >>> 24) > 0
                    && eye.squaredDistanceTo(Vec3d.ofCenter(pos)) > 36;
            if (settings.dianaShowWaypointsBurrows && (color >>> 24) > 0) {
                int fill = (color & 0xFFFFFF) | ((color >>> 25) << 24);
                highlights.add(new WorldBoxRenderer.Marker(new Box(pos), fill));
            }
            if (settings.dianaShowLabelsWaypoints || beam) {
                String name = settings.dianaShowLabelsWaypoints ? kind.label : "";
                var marker = Waypoint.atBlock(name, pos.getX(), pos.getY() + 1, pos.getZ(), color);
                if (beam) beams.add(marker);
                else nearbyLabels.add(marker);
            }
            if (settings.dianaShowTracersWaypoints) DianaContext.drawTracer(boxes, context, tracerStart, pos.up(), color);
        }
        boxes.draw(context, highlights, true, true);
        labels.render(context, beams, true, 0xFFFFFFFF, 0.8, false, true);
        labels.render(context, nearbyLabels, false, 0xFFFFFFFF, 0.8, false, true);
        if (guess == null) return;
        if (settings.dianaBurrowGuess) {
            boxes.draw(context, List.of(new WorldBoxRenderer.Marker(new Box(guess), GUESS_COLOR)), false, true);
            labels.render(context, List.of(Waypoint.atBlock("Burrow Guess", guess.getX(), guess.getY() + 1, guess.getZ())),
                    false, GUESS_COLOR, 0.8, true, true);
        }
        if (settings.dianaTracerBurrowGuess) {
            DianaContext.drawTracer(boxes, context, tracerStart, guess.up(), tracerColor.resolve(settings.dianaGuessBurrowTracerColor));
        }
    }

    private void renderWarp(DrawContext context) {
        var client = MinecraftClient.getInstance();
        var config = ClientConfig.configuration();
        if (client.player == null || !DianaContext.active() || client.options.hudHidden
                || client.currentScreen instanceof OverlayPositionEditor || !config.waypoints.generalWaypointToggle) return;
        var settings = config.diana.burrowSettings;
        Warp warp = selectedWarp(client, settings, Util.getMeasuringTimeMs());
        if (warp == null) return;
        String key = settings.warpKeybind == GLFW.GLFW_KEY_UNKNOWN ? "Unbound"
                : InputUtil.Type.KEYSYM.createFromCode(settings.warpKeybind).getLocalizedText().getString();
        String text = "Warp to " + warp.name() + " (" + key + ")";
        var layout = new OverlayLayout(client.textRenderer.getWidth(text) + 1, client.textRenderer.fontHeight, settings.warpHelperScale, false);
        drawWarp(context, text, layout, layout.bounds(settings.warpHelperPos, context.getScaledWindowWidth(), context.getScaledWindowHeight()));
    }

    public static void editWarpPosition(Position position, float scale, Consumer<Position> update) {
        String preview = "Warp to Castle (H)";
        var font = MinecraftClient.getInstance().textRenderer;
        var layout = new OverlayLayout(font.getWidth(preview) + 1, font.fontHeight, scale, false);
        OverlayPositionEditor.open("Diana Warp Helper", position, layout,
                (context, bounds) -> drawWarp(context, preview, layout, bounds), update);
    }

    private static void drawWarp(DrawContext context, String text, OverlayLayout layout, OverlayLayout.Bounds bounds) {
        var matrices = new GuiMatrix(context);
        matrices.push();
        try {
            matrices.translate(bounds.x(), bounds.y(), 0);
            matrices.scale(layout.scale(), layout.scale(), 1);
            context.drawTextWithShadow(MinecraftClient.getInstance().textRenderer, text, 0, 0, 0xFFFFFFFF);
        } finally {
            matrices.pop();
        }
    }

    private BlockPos snapToBurrow(Vec3d target) {
        BlockPos raw = BlockPos.ofFloored(target.add(0, 0.5, 0));
        BlockPos nearest = raw;
        double distance = 25;
        for (BlockPos known : burrows.keySet()) {
            double current = Vec3d.ofBottomCenter(known).squaredDistanceTo(target);
            if (current < distance) {
                nearest = known;
                distance = current;
            }
        }
        if (nearest != raw) return nearest;
        for (BlockPos pos : BlockPos.iterate(raw.add(-2, -5, -2), raw.add(2, 5, 2))) {
            double current = Vec3d.ofBottomCenter(pos).squaredDistanceTo(target);
            if (current < distance && world.isChunkLoaded(pos.getX() >> 4, pos.getZ() >> 4) && ground(world, pos)) {
                nearest = pos.toImmutable();
                distance = current;
            }
        }
        return nearest;
    }

    static BlockPos centeredBurrow(Vec3d point) {
        if (!Double.isFinite(point.x) || !Double.isFinite(point.y) || !Double.isFinite(point.z)) return null;
        BlockPos pos = BlockPos.ofFloored(point);
        double height = point.y - pos.getY();
        // Particles spread by at most 0.75 blocks, so this inner square excludes spillover from adjacent cells.
        if (height < 0.295 || height > 0.505 || Math.abs(point.x - pos.getX() - 0.5) >= 0.249
                || Math.abs(point.z - pos.getZ() - 0.5) >= 0.249) return null;
        return pos.down();
    }

    private static boolean ground(ClientWorld world, BlockPos pos) {
        var state = world.getBlockState(pos);
        return (state.isOf(Blocks.DIRT) || state.isOf(Blocks.GRASS_BLOCK) || state.isOf(Blocks.COARSE_DIRT))
                && world.getBlockState(pos.up()).isAir();
    }

    private static boolean spade(ItemStack stack) {
        return "ANCESTRAL_SPADE".equals(SkyblockItemData.id(stack));
    }

    private static Kind kind(ParticleType<?> type) {
        if (type == ParticleTypes.ENCHANTED_HIT) return Kind.EMPTY;
        if (type == ParticleTypes.CRIT) return Kind.MOB;
        return type == ParticleTypes.DRIPPING_LAVA ? Kind.TREASURE : null;
    }

    private void bind(ClientWorld current) {
        if (current != world) reset(current);
    }

    private void reset(ClientWorld current) {
        world = current;
        burrows.clear();
        evidence.clear();
        dug.clear();
        echo.clear();
        lastDig = guess = null;
        lastCastAt = Long.MIN_VALUE;
        lastSpadeUseAt = Long.MIN_VALUE;
    }

    enum Kind {
        EMPTY("Empty Burrow"), MOB("Mob Burrow"), TREASURE("Treasure Burrow");
        final String label;

        Kind(String label) { this.label = label; }
    }

    static final class Evidence {
        private long lastSeen;
        private long enchantAt = Long.MIN_VALUE;
        private long typeAt = Long.MIN_VALUE;
        private Kind kind;
        private int matches;

        Kind observe(Kind type, long now) {
            lastSeen = now;
            if (type == null) enchantAt = now;
            else {
                matches = type == kind && now - typeAt < 2_000 ? Math.min(matches + 1, 2) : 1;
                kind = type;
                typeAt = now;
            }
            return matches >= 2 && enchantAt != Long.MIN_VALUE && now - enchantAt < 2_000
                    && now - typeAt < 2_000 ? kind : null;
        }
    }

    private record Burrow(Kind kind, long lastSeen) {}
    record Warp(String name, String command, Vec3d position, Predicate<BurrowSettings> enabled) {}
}
