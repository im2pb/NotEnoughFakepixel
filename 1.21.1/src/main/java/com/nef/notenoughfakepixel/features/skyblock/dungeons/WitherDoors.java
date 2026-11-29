package com.nef.notenoughfakepixel.features.skyblock.dungeons;

import com.nef.notenoughfakepixel.config.ClientConfig;
import com.nef.notenoughfakepixel.env.registers.RegisterEvents;
import com.nef.notenoughfakepixel.utils.ConfigColor;
import com.nef.notenoughfakepixel.utils.WorldBoxRenderer;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientWorldEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.world.BlockView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@RegisterEvents
public final class WitherDoors implements ClientModInitializer {
    private static final int BASE_Y = 69;
    private static final int SCAN_RADIUS = 56;
    private final WorldBoxRenderer renderer = new WorldBoxRenderer();
    private final ConfigColor activeColor = new ConfigColor();
    private final ConfigColor inactiveColor = new ConfigColor();
    private List<Door> doors = List.of();
    private int witherKeys;
    private boolean bloodKey;
    private int ticksUntilScan;

    @Override
    public void onInitializeClient() {
        ClientTickEvents.END_CLIENT_TICK.register(this::tick);
        ClientWorldEvents.AFTER_CLIENT_WORLD_CHANGE.register((client, world) -> reset());
        ClientReceiveMessageEvents.GAME.register(this::onMessage);
        WorldRenderEvents.LAST.register(this::render);
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> renderer.close());
    }

    private void tick(MinecraftClient client) {
        if (!DungeonContext.active() || client.player == null || client.world == null) {
            reset();
            return;
        }
        if (!ClientConfig.configuration().dungeons.dungeonsWitherDoors) {
            doors = List.of();
            ticksUntilScan = 0;
        } else if (--ticksUntilScan <= 0) {
            doors = scan(client.world, client.player.getBlockPos());
            ticksUntilScan = 10;
        }
    }

    static List<Door> scan(BlockView world, BlockPos position) {
        var found = new ArrayList<Door>();
        // Fakepixel builds the doors where 32-block dungeon rooms meet.
        int minX = position.getX() - SCAN_RADIUS;
        int minZ = position.getZ() - SCAN_RADIUS;
        int maxX = position.getX() + SCAN_RADIUS;
        int maxZ = position.getZ() + SCAN_RADIUS;
        int gridX = Math.floorDiv(minX, 32) * 32;
        int gridZ = Math.floorDiv(minZ, 32) * 32;
        for (int x = gridX; x <= maxX; x += 32) {
            for (int z = gridZ; z <= maxZ; z += 32) {
                addDoor(world, found, x + 15, z + 1);
                addDoor(world, found, x + 15, z + 31);
                addDoor(world, found, x + 1, z + 15);
                addDoor(world, found, x + 31, z + 15);
            }
        }
        return found;
    }

    private static void addDoor(BlockView world, List<Door> found, int x, int z) {
        var center = new BlockPos(x, BASE_Y, z);
        var block = world.getBlockState(center).getBlock();
        if (block != Blocks.COAL_BLOCK && block != Blocks.RED_TERRACOTTA) return;
        for (var pos : BlockPos.iterate(center.add(-1, 0, -1), center.add(1, 3, 1))) {
            if (!world.getBlockState(pos).isOf(block)) return;
        }
        found.add(new Door(new Box(x - 1, BASE_Y, z - 1, x + 2, BASE_Y + 4, z + 2), block == Blocks.RED_TERRACOTTA));
    }

    private void onMessage(Text message, boolean overlay) {
        if (overlay || !DungeonContext.active()) return;
        String line = Formatting.strip(message.getString()).strip().toLowerCase(Locale.ROOT);
        if (line.equals("[npc] mort: good luck.")) {
            reset();
        } else if (line.indexOf(':') < 0) {
            if (line.endsWith(" has obtained wither key!") || line.equals("a wither key was picked up!")) witherKeys++;
            else if (line.startsWith("right click on the wither door to open it")) witherKeys = Math.max(1, witherKeys);
            else if (line.endsWith(" opened a wither door!")) {
                witherKeys = Math.max(0, witherKeys - 1);
                ticksUntilScan = 0;
            } else if (line.endsWith(" has obtained blood key!") || line.equals("a blood key was picked up!")
                    || line.startsWith("right click on the blood door to open it")) bloodKey = true;
            else if (line.endsWith("the blood door has been opened!")) {
                bloodKey = false;
                ticksUntilScan = 0;
            }
        }
    }

    private void render(WorldRenderContext context) {
        if (doors.isEmpty() || !DungeonContext.active()) return;
        var settings = ClientConfig.configuration().dungeons;
        if (!settings.dungeonsWitherDoors) return;
        int active = activeColor.resolve(settings.dungeonsWitherDoorsActive);
        int inactive = inactiveColor.resolve(settings.dungeonsWitherDoorsInactive);
        var boxes = doors.stream().map(door -> new WorldBoxRenderer.Marker(door.box(),
                (door.blood() ? bloodKey : witherKeys > 0) ? active : inactive)).toList();
        renderer.draw(context, boxes, false, true);
    }

    private void reset() {
        doors = List.of();
        witherKeys = 0;
        bloodKey = false;
        ticksUntilScan = 0;
    }

    record Door(Box box, boolean blood) {}
}
