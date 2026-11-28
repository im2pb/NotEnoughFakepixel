package com.nef.notenoughfakepixel.features.skyblock.dungeons;

import com.nef.notenoughfakepixel.config.ClientConfig;
import com.nef.notenoughfakepixel.env.registers.RegisterInstance;
import com.nef.notenoughfakepixel.utils.ConfigColor;
import com.nef.notenoughfakepixel.utils.WorldBoxRenderer;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientWorldEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.ButtonBlock;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.network.packet.s2c.play.ChunkDeltaUpdateS2CPacket;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class FirstDeviceSolver implements ClientModInitializer {
    private static final BlockPos START_BUTTON = new BlockPos(118, 121, 99);
    private static final BlockPos DISPLAY = new BlockPos(119, 120, 100);
    private static final int SIDE = 4;

    @RegisterInstance
    public static final FirstDeviceSolver INSTANCE = new FirstDeviceSolver();

    private final WorldBoxRenderer renderer = new WorldBoxRenderer();
    private final ConfigColor correctColor = new ConfigColor();
    private final ConfigColor alternativeColor = new ConfigColor();
    private final List<BlockPos> flashes = new ArrayList<>(SIDE);
    private final Set<BlockPos> lit = new HashSet<>();
    private List<BlockPos> previousRound = List.of();
    private List<BlockPos> solution = List.of();
    private ClientWorld world;
    private boolean showingButtons;
    private int step;

    private FirstDeviceSolver() {}

    @Override
    public void onInitializeClient() {
        ClientWorldEvents.AFTER_CLIENT_WORLD_CHANGE.register((client, newWorld) -> reset(null));
        ClientTickEvents.END_CLIENT_TICK.register(this::tick);
        ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
            if (!overlay && enabled() && Formatting.strip(message.getString()).strip().equals("You clicked wrong button!")) {
                reset(MinecraftClient.getInstance().world);
            }
        });
        WorldRenderEvents.LAST.register(this::render);
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> renderer.close());
    }

    public void observeBlock(MinecraftClient client, BlockPos pos, BlockState state) {
        int x = pos.getX();
        if ((x != DISPLAY.getX() && x != DISPLAY.getX() - 1) || !onPanel(pos) || !bind(client)) return;
        boolean displayBlock = x == DISPLAY.getX();

        if (displayBlock && !showingButtons) {
            if (state.isOf(Blocks.SEA_LANTERN)) {
                BlockPos cell = pos.toImmutable();
                if (lit.add(cell)) flashes.add(cell);
            } else {
                lit.remove(pos);
            }
        } else if (!displayBlock && showingButtons) {
            if (!state.isOf(Blocks.STONE_BUTTON)) {
                updateRound(false);
            } else if (state.get(ButtonBlock.POWERED) && step < solution.size() && solution.get(step).equals(pos.east())) {
                step++;
            }
        }
    }

    public void observeChunkDelta(MinecraftClient client, ChunkDeltaUpdateS2CPacket packet) {
        if (enabled()) packet.visitUpdates((pos, state) -> observeBlock(client, pos, state));
    }

    public boolean blocksClick(MinecraftClient client, BlockPos pos) {
        if (pos.getX() != DISPLAY.getX() - 1 || !onPanel(pos) || !bind(client) || client.player.isSpectator()
                || !world.getBlockState(pos).isOf(Blocks.STONE_BUTTON)) return false;
        if (!showingButtons || solution.isEmpty()) return false;
        if (step >= solution.size() || !solution.get(step).equals(pos.east())) return true;
        step++;
        return false;
    }

    private void tick(MinecraftClient client) {
        if (!bind(client)) {
            if (world != null) reset(null);
            return;
        }

        boolean buttonsPresent = buttonsPresent(world);
        if (buttonsPresent != showingButtons) updateRound(buttonsPresent);
    }

    private void updateRound(boolean buttonsPresent) {
        showingButtons = buttonsPresent;
        step = 0;
        if (buttonsPresent && validRound(previousRound, flashes)) {
            solution = List.copyOf(flashes);
            previousRound = solution;
        } else {
            solution = List.of();
        }
        flashes.clear();
        lit.clear();
    }

    static boolean validRound(List<BlockPos> previous, List<BlockPos> observed) {
        if (observed.size() == 1) return true;
        return observed.size() <= SIDE && observed.size() == previous.size() + 1
                && observed.subList(0, previous.size()).equals(previous)
                && !previous.contains(observed.getLast());
    }

    private static boolean buttonsPresent(ClientWorld world) {
        if (!world.getBlockState(START_BUTTON).isOf(Blocks.STONE_BUTTON)) return false;
        for (int y = 0; y < SIDE; y++) {
            for (int z = 0; z < SIDE; z++) {
                if (!world.getBlockState(DISPLAY.add(-1, y, z)).isOf(Blocks.STONE_BUTTON)) return false;
            }
        }
        return true;
    }

    private static boolean onPanel(BlockPos pos) {
        return pos.getY() >= DISPLAY.getY() && pos.getY() < DISPLAY.getY() + SIDE
                && pos.getZ() >= DISPLAY.getZ() && pos.getZ() < DISPLAY.getZ() + SIDE;
    }

    private void render(WorldRenderContext context) {
        if (step >= solution.size() || world != context.world() || !enabled()) return;
        var settings = ClientConfig.configuration().dungeons.terminals;
        int correct = correctColor.resolve(settings.dungeonsCorrectColor);
        int next = alternativeColor.resolve(settings.dungeonsAlternativeColor);
        var markers = new ArrayList<WorldBoxRenderer.Marker>(3);
        for (int i = step; i < Math.min(step + 3, solution.size()); i++) {
            int color = i == step ? correct : i == step + 1 ? next : (next & 0x00FFFFFF) | ((next >>> 25) << 24);
            if ((color >>> 24) != 0) markers.add(new WorldBoxRenderer.Marker(new Box(solution.get(i)), color));
        }
        renderer.draw(context, markers, false, true);
    }

    private boolean bind(MinecraftClient client) {
        if (client.world == null || client.player == null || !enabled()) return false;
        if (world != client.world) reset(client.world);
        return true;
    }

    private void reset(ClientWorld nextWorld) {
        world = nextWorld;
        flashes.clear();
        lit.clear();
        solution = previousRound = List.of();
        showingButtons = false;
        step = 0;
    }

    private static boolean enabled() {
        return DungeonContext.floorSeven() && ClientConfig.configuration().dungeons.terminals.dungeonsFirstDeviceSolver;
    }
}
