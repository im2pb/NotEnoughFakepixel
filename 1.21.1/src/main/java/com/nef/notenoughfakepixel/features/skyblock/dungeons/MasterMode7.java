package com.nef.notenoughfakepixel.features.skyblock.dungeons;

import com.nef.notenoughfakepixel.config.ClientConfig;
import com.nef.notenoughfakepixel.env.registers.RegisterEvents;
import com.nef.notenoughfakepixel.features.skyblock.overlays.waypoints.IslandWaypoints.Waypoint;
import com.nef.notenoughfakepixel.features.skyblock.overlays.waypoints.WaypointRenderer;
import com.nef.notenoughfakepixel.serverdata.SkyblockData;
import com.nef.notenoughfakepixel.utils.EntityGlow;
import com.nef.notenoughfakepixel.utils.SkullTextures;
import com.nef.notenoughfakepixel.utils.SkyblockItemData;
import com.nef.notenoughfakepixel.utils.WorldBoxRenderer;
import com.nef.notenoughfakepixel.utils.WorldBoxRenderer.Marker;
import com.nef.notenoughfakepixel.variables.DungeonFloor;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientWorldEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.boss.dragon.EnderDragonEntity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

@RegisterEvents
public final class MasterMode7 implements ClientModInitializer {
    private static final String RELIC_PHASE_MESSAGE = "[BOSS] Necron: The Catacombs... are no more.";
    private static final String WITHER_KING_PREFIX = "[BOSS] WITHER KING: ";
    private static final String WITHER_KING_DEFEATED = WITHER_KING_PREFIX + "Incredible. You did what I couldn't do myself.";
    private static final Pattern RELIC_PICKUP = Pattern.compile(
            ".+ picked the Corrupted (Red|Green|Blue|Orange|Purple) Relic!");
    private static final Variant[] VARIANTS = Variant.values();
    private static final List<Marker> STATUE_BOXES = Arrays.stream(VARIANTS).map(variant -> variant.statueBox).toList();

    private final WorldBoxRenderer boxes = new WorldBoxRenderer();
    private final WaypointRenderer waypoints = new WaypointRenderer();
    private final EnumSet<Variant> pickedRelics = EnumSet.noneOf(Variant.class);
    private final EnumMap<Variant, Integer> sourceStandIds = new EnumMap<>(Variant.class);
    private final List<Waypoint> pickupBeams = new ArrayList<>();
    private final List<Marker> pickupBoxes = new ArrayList<>();
    private final List<Marker> depositBoxes = new ArrayList<>();
    private Phase phase = Phase.INACTIVE;
    private Variant lastCarried;

    @Override
    public void onInitializeClient() {
        EntityGlow.register(this::dragonGlow);
        ClientReceiveMessageEvents.GAME.register(this::onMessage);
        ClientReceiveMessageEvents.GAME_CANCELED.register(this::onMessage);
        ClientWorldEvents.AFTER_CLIENT_WORLD_CHANGE.register((client, world) -> reset());
        ClientTickEvents.END_CLIENT_TICK.register(this::tick);
        WorldRenderEvents.LAST.register(this::render);
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> {
            boxes.close();
            waypoints.close();
        });
    }

    private static boolean inMasterSeven() {
        return DungeonContext.active() && SkyblockData.currentFloor() == DungeonFloor.M7;
    }

    private Integer dragonGlow(Entity entity) {
        if (!(entity instanceof EnderDragonEntity dragon) || !inMasterSeven() || phase == Phase.FINISHED
                || !ClientConfig.configuration().dungeons.masterMode7.dragOutline
                || !dragon.isAlive() || dragon.ticksSinceDeath > 0 || dragon.isInvisible()) return null;

        Variant variant = dragonVariant(dragon.getCustomName());
        return variant == null ? null : variant.dragonColor;
    }

    private static Variant dragonVariant(Text name) {
        if (name == null) return null;
        String plain = Formatting.strip(name.getString()).strip();
        for (Variant variant : VARIANTS) {
            if (plain.equals(variant.dragonName)) return variant;
        }
        return null;
    }

    private void onMessage(Text message, boolean overlay) {
        if (overlay || !inMasterSeven()) return;

        for (String raw : Formatting.strip(message.getString()).split("\\R")) {
            String line = raw.strip();
            if (line.equals("> EXTRA STATS <") || line.equalsIgnoreCase(WITHER_KING_DEFEATED)) {
                phase = Phase.FINISHED;
            } else if (phase != Phase.FINISHED) {
                if (line.equals(RELIC_PHASE_MESSAGE) && phase == Phase.INACTIVE) {
                    phase = Phase.RELICS;
                } else if (line.regionMatches(true, 0, WITHER_KING_PREFIX, 0, WITHER_KING_PREFIX.length())) {
                    phase = Phase.DRAGONS;
                } else if (phase == Phase.RELICS) {
                    var pickup = RELIC_PICKUP.matcher(line);
                    if (pickup.matches()) pickedRelics.add(Variant.valueOf(pickup.group(1).toUpperCase(Locale.ROOT)));
                }
            }
        }
    }

    private void tick(MinecraftClient client) {
        if (client.world == null || client.player == null || !SkyblockData.isSkyblock()) {
            reset();
            return;
        }
        if (!inMasterSeven() || phase == Phase.FINISHED) return;

        if (phase == Phase.RELICS) {
            // A relic dropped on death spawns as a new armor stand at its original position.
            for (Entity entity : client.world.getEntities()) {
                if (entity instanceof EnderDragonEntity dragon && dragonVariant(dragon.getCustomName()) != null) {
                    phase = Phase.DRAGONS;
                    return;
                }
                if (entity instanceof ArmorStandEntity stand && !stand.isRemoved()) observeRelicStand(stand);
            }
            updateRelicMarkers(client.player.getInventory().main);
        }
    }

    private void observeRelicStand(ArmorStandEntity stand) {
        for (Variant variant : VARIANTS) {
            if (stand.squaredDistanceTo(variant.source.x, variant.source.y, variant.source.z) > 1.0
                    || sourceStandIds.getOrDefault(variant, -1) == stand.getId()
                    || !variant.matchesTexture(stand.getEquippedStack(EquipmentSlot.HEAD))) continue;

            sourceStandIds.put(variant, stand.getId());
            pickedRelics.remove(variant);
            return;
        }
    }

    private void updateRelicMarkers(List<ItemStack> inventory) {
        Variant carried = carriedRelic(inventory);
        if (carried != null && carried != lastCarried) pickedRelics.add(carried);
        lastCarried = carried;

        pickupBeams.clear();
        pickupBoxes.clear();
        depositBoxes.clear();
        for (Variant variant : VARIANTS) {
            if (variant == carried) depositBoxes.add(variant.depositBox);
            else if (!pickedRelics.contains(variant)) {
                pickupBeams.add(variant.pickupBeam);
                pickupBoxes.add(variant.pickupBox);
            }
        }
    }

    private static Variant carriedRelic(List<ItemStack> inventory) {
        for (ItemStack stack : inventory) {
            if (!stack.isOf(Items.PLAYER_HEAD)) continue;
            String id = SkyblockItemData.id(stack);
            if (!id.isEmpty() && !id.equals("CORRUPTED_RELIC")) continue;

            String name = Formatting.strip(stack.getName().getString()).strip();
            for (Variant variant : VARIANTS) {
                if (name.equals(variant.relicName)) return variant;
            }

            var profile = stack.get(DataComponentTypes.PROFILE);
            if (profile == null) continue;
            for (var property : profile.properties().get("textures")) {
                String url = SkullTextures.skinUrl(property.value());
                for (Variant variant : VARIANTS) {
                    if (SkullTextures.matches(url, variant.textureAddress)) return variant;
                }
            }
        }
        return null;
    }

    private void render(WorldRenderContext context) {
        if (context.matrixStack() == null || !inMasterSeven() || phase == Phase.INACTIVE || phase == Phase.FINISHED) return;

        var settings = ClientConfig.configuration();
        if (settings.dungeons.masterMode7.distBox) boxes.draw(context, STATUE_BOXES, false, false);
        if (phase != Phase.RELICS || !settings.dungeons.masterMode7.m7Relics
                || !settings.waypoints.generalWaypointToggle) return;

        boxes.draw(context, pickupBoxes, true, true);
        waypoints.render(context, pickupBeams, true, 0xFFFFFF, 0, false, false);
        boxes.draw(context, depositBoxes, false, true);
    }

    private void reset() {
        phase = Phase.INACTIVE;
        lastCarried = null;
        pickedRelics.clear();
        sourceStandIds.clear();
        pickupBeams.clear();
        pickupBoxes.clear();
        depositBoxes.clear();
    }

    private enum Phase {
        INACTIVE, RELICS, DRAGONS, FINISHED
    }

    private enum Variant {
        RED("Power Dragon", 0xFF0000, "Red", 0xFF0000,
                "c20ef06dd60499766ac8ce15d2bea41d2813fe55718864b52dc41cbaae1ea913",
                new BlockPos(28, 6, 67), new BlockPos(59, 7, 50), new Box(32, 15, 53, 64, 37, 77)),
        GREEN("Apex Dragon", 0x00FF00, "Green", 0x008000,
                "34063ba5b16b7030a20ce6f0ea96dcd24b064836f570456cdbfc9e861a7585a5",
                new BlockPos(28, 6, 102), new BlockPos(57, 7, 52), new Box(32, 15, 91, 64, 37, 115)),
        BLUE("Ice Dragon", 0x00FFFF, "Blue", 0x0000FF,
                "e4e71671db5f69d2c46a0d72766b249c1236d726782c00a0e22668df5772d4b9",
                new BlockPos(99, 6, 102), new BlockPos(67, 7, 52), new Box(64, 15, 91, 96, 37, 115)),
        ORANGE("Flame Dragon", 0xFFC800, "Orange", 0xFFA500,
                "aace6bb3aa4ccac031168202f6d4532597bcac6351059abd9d10b28610493aeb",
                new BlockPos(100, 6, 64), new BlockPos(65, 7, 50), new Box(64, 15, 53, 96, 37, 77)),
        PURPLE("Soul Dragon", 0xFFAFAF, "Purple", 0x800080,
                "56b10d09330e0f700815e4d06e66b5d7677658b9cad08555ba7d87c13b288d0d",
                new BlockPos(64, 8, 140), new BlockPos(62, 7, 49), new Box(53, 15, 104, 77, 37, 136));

        private final String dragonName;
        private final int dragonColor;
        private final String relicName;
        private final String textureAddress;
        private final Vec3d source;
        private final Waypoint pickupBeam;
        private final Marker pickupBox;
        private final Marker depositBox;
        private final Marker statueBox;

        Variant(String dragonName, int dragonColor, String colorName, int relicColor, String texture,
                BlockPos pickup, BlockPos deposit, Box statueRange) {
            this.dragonName = dragonName;
            this.dragonColor = dragonColor;
            relicName = "Corrupted " + colorName + " Relic";
            textureAddress = "textures.minecraft.net/texture/" + texture;
            source = Vec3d.ofBottomCenter(pickup);
            pickupBeam = new Waypoint("", source.x, source.y, source.z, relicColor);
            pickupBox = new Marker(new Box(pickup), 0x66000000 | relicColor);
            depositBox = new Marker(new Box(deposit), 0xFF000000 | relicColor);
            statueBox = new Marker(statueRange, 0xFF000000 | dragonColor);
        }

        private boolean matchesTexture(ItemStack stack) {
            var profile = stack.get(DataComponentTypes.PROFILE);
            if (profile == null) return false;
            for (var property : profile.properties().get("textures")) {
                if (SkullTextures.matches(SkullTextures.skinUrl(property.value()), textureAddress)) return true;
            }
            return false;
        }
    }
}
