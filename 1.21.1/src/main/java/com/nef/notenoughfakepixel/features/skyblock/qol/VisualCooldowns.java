package com.nef.notenoughfakepixel.features.skyblock.qol;

import com.nef.notenoughfakepixel.config.ClientConfig;
import com.nef.notenoughfakepixel.env.registers.RegisterInstance;
import com.nef.notenoughfakepixel.serverdata.SkyblockData;
import com.nef.notenoughfakepixel.utils.SkyblockItemData;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientWorldEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Util;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Pattern;

public final class VisualCooldowns implements ClientModInitializer {
    private static final Pattern COOLDOWN = Pattern.compile("This ability is on cooldown for ([0-9]{1,10}) more seconds?\\.");
    private static final long USE_WINDOW_MS = 2_000;

    @RegisterInstance
    public static final VisualCooldowns INSTANCE = new VisualCooldowns();

    private final Map<String, Cooldown> cooldowns = new LinkedHashMap<>();
    private ItemUse lastUse;

    private VisualCooldowns() {}

    @Override
    public void onInitializeClient() {
        ClientReceiveMessageEvents.GAME.register(this::onMessage);
        ClientReceiveMessageEvents.GAME_CANCELED.register(this::onMessage);
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.world == null || !enabled()) {
                clear();
                return;
            }
            long now = Util.getMeasuringTimeMs();
            cooldowns.values().removeIf(cooldown -> cooldown.expiresAt() <= now);
        });
        ClientWorldEvents.AFTER_CLIENT_WORLD_CHANGE.register((client, world) -> clear());
        HudRenderCallback.EVENT.register((context, ticks) -> render(context));
    }

    public void recordUse(ClientPlayerEntity player) {
        if (player == null || !enabled()) return;

        ItemStack stack = player.getMainHandStack();
        lastUse = stack.isEmpty() ? null : new ItemUse(stack.copy(), Util.getMeasuringTimeMs());
    }

    private void onMessage(Text message, boolean overlay) {
        if (overlay || !enabled()) return;

        int seconds = reportedSeconds(Formatting.strip(message.getString()).strip());
        if (seconds == 0) return;

        var player = MinecraftClient.getInstance().player;
        if (player == null) return;

        long now = Util.getMeasuringTimeMs();
        ItemStack stack = lastUse != null && now - lastUse.time() <= USE_WINDOW_MS
                ? lastUse.stack() : player.getMainHandStack();
        if (!stack.isEmpty()) sync(stack, seconds, now);
    }

    private void sync(ItemStack stack, int seconds, long now) {
        String name = Formatting.strip(stack.getName().getString());
        String id = SkyblockItemData.id(stack);
        String key = id.isEmpty() ? Registries.ITEM.getId(stack.getItem()) + ":" + name : id;

        long expiresAt = now + seconds * 1_000L;
        Cooldown previous = cooldowns.get(key);
        if (previous != null && previous.expiresAt() > now && seconds <= roundedSeconds(previous.expiresAt() - now)) {
            // The server rounds up. An identical response should not push the same deadline forward.
            expiresAt = Math.min(expiresAt, previous.expiresAt());
        }
        cooldowns.put(key, new Cooldown(stack.copy(), name, expiresAt));
    }

    public static int reportedSeconds(String line) {
        var match = COOLDOWN.matcher(line);
        if (!match.matches()) return 0;
        try {
            return Integer.parseInt(match.group(1));
        } catch (NumberFormatException ignored) {
            return 0;
        }
    }

    private void render(DrawContext context) {
        if (cooldowns.isEmpty() || !enabled()) return;
        var client = MinecraftClient.getInstance();
        if (client.player == null || client.options.hudHidden || client.currentScreen != null) return;

        int y = !ClientConfig.configuration().qol.qolDisablePotionEffectsHud && client.player.getStatusEffects().stream()
                .anyMatch(StatusEffectInstance::shouldShowIcon) ? 58 : 16;
        int iconX = context.getScaledWindowWidth() - 20;
        int maxWidth = Math.min(180, iconX - 10);
        if (maxWidth <= 0) return;

        var font = client.textRenderer;
        long now = Util.getMeasuringTimeMs();
        for (Cooldown cooldown : cooldowns.values()) {
            long remaining = cooldown.expiresAt() - now;
            if (remaining <= 0) continue;
            if (y + 16 > context.getScaledWindowHeight() - 24) break;

            String label = roundedSeconds(remaining) + "s  " + cooldown.name();
            if (font.getWidth(label) > maxWidth) label = font.trimToWidth(label, maxWidth - font.getWidth("…")) + "…";

            int left = iconX - 5 - font.getWidth(label);
            context.fill(left - 3, y - 1, iconX + 17, y + 17, 0x80000000);
            context.drawTextWithShadow(font, label, left, y + 4, 0xFFFFFFFF);
            context.drawItem(cooldown.stack(), iconX, y);
            y += 20;
        }
    }

    private static long roundedSeconds(long remainingMillis) {
        return (remainingMillis + 999) / 1_000;
    }

    private void clear() {
        cooldowns.clear();
        lastUse = null;
    }

    private static boolean enabled() {
        return SkyblockData.isSkyblock() && ClientConfig.configuration().qol.qolVisualCooldowns;
    }

    private record ItemUse(ItemStack stack, long time) {}
    private record Cooldown(ItemStack stack, String name, long expiresAt) {}
}
