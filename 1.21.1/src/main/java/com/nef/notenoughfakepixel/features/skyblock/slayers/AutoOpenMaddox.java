package com.nef.notenoughfakepixel.features.skyblock.slayers;

import com.nef.notenoughfakepixel.config.ClientConfig;
import com.nef.notenoughfakepixel.env.registers.RegisterEvents;
import com.nef.notenoughfakepixel.serverdata.SkyblockData;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientWorldEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.text.ClickEvent;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Util;
import org.lwjgl.glfw.GLFW;

import java.util.Optional;

@RegisterEvents
public final class AutoOpenMaddox implements ClientModInitializer {
    private static final String COMMAND = "openmaddox";
    private static final int AUTO = 0;
    private static final int SEMI_AUTO = 1;
    private static final long CLICK_WINDOW_MS = 10_000;
    private static final long REPEAT_WINDOW_MS = 500;
    private static final Text PROMPT = Text.literal("Click to open Maddox Batphone");

    private long promptUntil;
    private long repeatUntil;

    @Override
    public void onInitializeClient() {
        ClientReceiveMessageEvents.GAME.register(this::onMessage);
        ClientWorldEvents.AFTER_CLIENT_WORLD_CHANGE.register((client, world) -> clear());
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> clear());
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if (!(screen instanceof ChatScreen)) return;
            ScreenMouseEvents.allowMouseClick(screen).register((ignored, x, y, button) -> {
                if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT || !pending(client)) return true;
                promptUntil = 0;
                open(client);
                return false;
            });
            ScreenEvents.afterRender(screen).register((ignored, context, x, y, delta) -> {
                if (!pending(client)) return;
                int centerX = screen.width / 2;
                int centerY = screen.height / 2;
                int halfWidth = (client.textRenderer.getWidth(PROMPT) + 1) / 2 + 8;
                context.fill(centerX - halfWidth, centerY - 8, centerX + halfWidth, centerY + 9, 0xB0101614);
                context.drawCenteredTextWithShadow(client.textRenderer, PROMPT, centerX, centerY - 4, 0xFFFFFFFF);
            });
        });
    }

    private void onMessage(Text message, boolean actionBar) {
        if (actionBar || !SkyblockData.isSkyblock()) return;
        int mode = ClientConfig.configuration().slayer.slayerMaddoxCalling;
        if (mode != AUTO && mode != SEMI_AUTO) return;

        long now = Util.getMeasuringTimeMs();
        if (now < repeatUntil || !isBatphoneAnswer(message)) return;
        var client = MinecraftClient.getInstance();
        if (client.player == null || client.getNetworkHandler() == null) return;
        repeatUntil = now + REPEAT_WINDOW_MS;
        if (mode == AUTO) {
            promptUntil = 0;
            open(client);
        } else {
            promptUntil = now + CLICK_WINDOW_MS;
            client.player.sendMessage(Text.literal("Open chat and click anywhere to open Maddox.")
                    .formatted(Formatting.DARK_GREEN), false);
        }
    }

    static boolean isBatphoneAnswer(Text message) {
        if (!Formatting.strip(message.getString()).strip().startsWith("✆ ")) return false;
        return message.visit((style, content) -> {
            var click = style.getClickEvent();
            if (click != null && click.getAction() == ClickEvent.Action.RUN_COMMAND
                    && click.getValue().equals("/" + COMMAND)
                    && Formatting.strip(content).strip().equals("[OPEN MENU]")) {
                return Optional.of(Boolean.TRUE);
            }
            return Optional.<Boolean>empty();
        }, Style.EMPTY).orElse(false);
    }

    private boolean pending(MinecraftClient client) {
        return Util.getMeasuringTimeMs() < promptUntil && SkyblockData.isSkyblock()
                && client.getNetworkHandler() != null && ClientConfig.configuration().slayer.slayerMaddoxCalling == SEMI_AUTO;
    }

    private static void open(MinecraftClient client) {
        var handler = client.getNetworkHandler();
        if (handler != null) handler.sendChatCommand(COMMAND);
    }

    private void clear() {
        promptUntil = 0;
        repeatUntil = 0;
    }
}
