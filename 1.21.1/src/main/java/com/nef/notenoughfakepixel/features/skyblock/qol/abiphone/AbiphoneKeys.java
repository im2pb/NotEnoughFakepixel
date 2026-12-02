package com.nef.notenoughfakepixel.features.skyblock.qol.abiphone;

import com.nef.notenoughfakepixel.config.ClientConfig;
import com.nef.notenoughfakepixel.env.registers.RegisterEvents;
import com.nef.notenoughfakepixel.platform.ScreenInput;
import com.nef.notenoughfakepixel.serverdata.SkyblockData;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import org.lwjgl.glfw.GLFW;

@RegisterEvents
public final class AbiphoneKeys implements ClientModInitializer {
    private boolean wasDown;

    @Override
    public void onInitializeClient() {
        ClientTickEvents.END_CLIENT_TICK.register(this::tick);
    }

    private void tick(MinecraftClient client) {
        var qol = ClientConfig.configuration().qol;
        int key = qol.qolAbiphoneKey;
        boolean down = key >= GLFW.GLFW_KEY_SPACE && key <= GLFW.GLFW_KEY_LAST
                && ScreenInput.keyDown(client.getWindow(), key);
        boolean pressed = down && !wasDown;
        wasDown = down;
        if (pressed && qol.qolAbiphone && client.player != null && client.currentScreen == null && SkyblockData.isSkyblock()) {
            client.setScreen(new AbiphonePanel(qol.qolAbiphoneContacts));
        }
    }
}
