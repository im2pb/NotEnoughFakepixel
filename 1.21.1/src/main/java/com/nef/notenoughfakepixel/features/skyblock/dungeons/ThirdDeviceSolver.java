package com.nef.notenoughfakepixel.features.skyblock.dungeons;

import com.nef.notenoughfakepixel.config.ClientConfig;
import com.nef.notenoughfakepixel.env.registers.RegisterInstance;
import com.nef.notenoughfakepixel.utils.ConfigColor;
import com.nef.notenoughfakepixel.utils.WorldBoxRenderer;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientWorldEvents;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.decoration.ItemFrameEntity;
import net.minecraft.item.Items;
import net.minecraft.util.Hand;
import net.minecraft.util.Util;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class ThirdDeviceSolver implements ClientModInitializer {
    private static final Box PANEL = new Box(5, 119, 82, 8, 127, 89);
    private static final long ACK_TIMEOUT_MS = 1_250;
    // From the bottom red frame upward, and toward decreasing Z along each row.
    private static final int[][] ROTATIONS = {
            {-1, -1, 1, 1, 7},
            {3, -1, 3, -1, 7},
            {3, -1, -1, -1, 7},
            {3, -1, -1, -1, 7},
            {3, 5, 5, 5, 5}
    };

    @RegisterInstance
    public static final ThirdDeviceSolver INSTANCE = new ThirdDeviceSolver();

    private final WorldBoxRenderer renderer = new WorldBoxRenderer();
    private final ConfigColor correctColor = new ConfigColor();
    private final ConfigColor alternativeColor = new ConfigColor();
    private final Map<ItemFrameEntity, PendingRotation> pending = new HashMap<>();
    private Map<ItemFrameEntity, Integer> targets = Map.of();
    private ClientWorld world;
    private BufferAllocator textBuffer;
    private VertexConsumerProvider.Immediate textConsumers;

    private ThirdDeviceSolver() {}

    @Override
    public void onInitializeClient() {
        ClientWorldEvents.AFTER_CLIENT_WORLD_CHANGE.register((client, newWorld) -> clear());
        ClientTickEvents.END_CLIENT_TICK.register(this::tick);
        WorldRenderEvents.LAST.register(this::render);
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> {
            renderer.close();
            if (textBuffer != null) textBuffer.close();
        });
    }

    public boolean blocksClick(MinecraftClient client, Entity entity, Hand hand) {
        if (!(entity instanceof ItemFrameEntity frame) || world == null || client.world != world || client.player == null
                || client.player.isSpectator() || !enabled() || !frame.getHeldItemStack().isOf(Items.ARROW)) return false;
        Integer target = targets.get(frame);
        if (target == null) return false;
        int rotation = frame.getRotation();
        if (hand != Hand.MAIN_HAND || remainingClicks(target, rotation) == 0) return true;
        long now = Util.getMeasuringTimeMs();
        PendingRotation previous = pending.get(frame);
        if (previous != null && previous.awaiting(rotation, now)) return true;
        pending.put(frame, new PendingRotation(rotation, now + ACK_TIMEOUT_MS));
        return false;
    }

    private void tick(MinecraftClient client) {
        if (client.world != world) clear();
        if (client.world == null || client.player == null || !enabled() || !PANEL.expand(18).contains(client.player.getPos())) {
            clear();
            return;
        }
        world = client.world;
        List<ItemFrameEntity> frames = world.getEntitiesByClass(ItemFrameEntity.class, PANEL,
                frame -> !frame.isRemoved() && frame.getAttachedBlockPos().getX() == 6
                        && frame.getHorizontalFacing() == Direction.EAST);
        BlockPos origin = panelOrigin(frames);
        var found = new HashMap<ItemFrameEntity, Integer>();
        if (origin != null) {
            for (var frame : frames) {
                if (!frame.getHeldItemStack().isOf(Items.ARROW)) continue;
                int target = targetRotation(origin, frame.getAttachedBlockPos());
                if (target >= 0) found.put(frame, target);
            }
        }
        targets = found;
        long now = Util.getMeasuringTimeMs();
        pending.entrySet().removeIf(entry -> !targets.containsKey(entry.getKey())
                || !entry.getValue().awaiting(entry.getKey().getRotation(), now));
    }

    private static BlockPos panelOrigin(List<ItemFrameEntity> frames) {
        BlockPos red = null;
        BlockPos lime = null;
        for (var frame : frames) {
            BlockPos pos = frame.getAttachedBlockPos();
            var item = frame.getHeldItemStack();
            if (pos.getZ() == 87 && item.isOf(Items.RED_WOOL)) red = pos;
            if (pos.getZ() == 85 && item.isOf(Items.LIME_WOOL)) lime = pos.add(0, -2, 2);
        }
        if (red != null && lime != null && !red.equals(lime)) return null;
        return red != null ? red : lime;
    }

    static int targetRotation(BlockPos origin, BlockPos position) {
        int column = origin.getZ() - position.getZ();
        int row = position.getY() - origin.getY();
        if (position.getX() != origin.getX() || column < 0 || column >= 5 || row < 0 || row >= 5) return -1;
        return ROTATIONS[row][column];
    }

    static int remainingClicks(int target, int rotation) {
        return Math.floorMod(target - rotation, 8);
    }

    private void render(WorldRenderContext context) {
        if (targets.isEmpty() || context.world() != world || context.matrixStack() == null || !enabled()) return;
        var settings = ClientConfig.configuration().dungeons.terminals;
        int correct = correctColor.resolve(settings.dungeonsCorrectColor);
        int alternative = alternativeColor.resolve(settings.dungeonsAlternativeColor);
        var markers = new ArrayList<WorldBoxRenderer.Marker>(targets.size());
        var camera = context.camera();
        var matrices = context.matrixStack();
        var font = MinecraftClient.getInstance().textRenderer;
        if (textBuffer == null) {
            textBuffer = new BufferAllocator(4096);
            textConsumers = VertexConsumerProvider.immediate(textBuffer);
        }
        for (var entry : targets.entrySet()) {
            var frame = entry.getKey();
            if (frame.isRemoved()) continue;
            int remaining = remainingClicks(entry.getValue(), frame.getRotation());
            int color = remaining == 0 ? correct : alternative;
            if ((color >>> 24) == 0) continue;
            markers.add(new WorldBoxRenderer.Marker(new Box(frame.getAttachedBlockPos().west()), color));

            String label = Integer.toString(remaining);
            var position = frame.getPos().add(0.24, 0.30, 0).subtract(camera.getPos());
            matrices.push();
            try {
                matrices.translate(position.x, position.y, position.z);
                matrices.multiply(camera.getRotation());
                matrices.scale(0.027F, -0.027F, 0.027F);
                font.draw(label, -font.getWidth(label) / 2.0F, 0, color, true, matrices.peek().getPositionMatrix(),
                        textConsumers, TextRenderer.TextLayerType.NORMAL, 0, LightmapTextureManager.MAX_LIGHT_COORDINATE);
            } finally {
                matrices.pop();
            }
        }
        renderer.draw(context, markers, false, false);
        textConsumers.draw();
    }

    private void clear() {
        world = null;
        pending.clear();
        targets = Map.of();
    }

    private static boolean enabled() {
        return DungeonContext.floorSeven() && ClientConfig.configuration().dungeons.terminals.dungeonsThirdDeviceSolver;
    }

    private record PendingRotation(int rotation, long expiresAt) {
        boolean awaiting(int currentRotation, long now) {
            return rotation == currentRotation && now < expiresAt;
        }
    }
}
