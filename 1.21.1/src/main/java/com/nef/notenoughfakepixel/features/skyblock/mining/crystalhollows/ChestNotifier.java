package com.nef.notenoughfakepixel.features.skyblock.mining.crystalhollows;

import com.nef.notenoughfakepixel.config.ClientConfig;
import com.nef.notenoughfakepixel.env.registers.RegisterEvents;
import com.nef.notenoughfakepixel.features.skyblock.overlays.Timer;
import com.nef.notenoughfakepixel.serverdata.SkyblockData;
import com.nef.notenoughfakepixel.variables.Location;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

@RegisterEvents
public final class ChestNotifier implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ClientReceiveMessageEvents.GAME.register(this::onMessage);
    }

    private void onMessage(Text message, boolean overlay) {
        if (overlay || !SkyblockData.isSkyblock() || SkyblockData.currentLocation() != Location.CRYSTAL_HOLLOWS
                || !discovery(message) || !ClientConfig.configuration().mining.crystalHollows.crystalPowderNotifier) return;
        Timer.notifyPlayer(MinecraftClient.getInstance(), "Treasure found!", Formatting.GREEN, true);
    }

    static boolean discovery(Text message) {
        return Formatting.strip(message.getString()).strip().equals("You uncovered a treasure chest!");
    }
}
