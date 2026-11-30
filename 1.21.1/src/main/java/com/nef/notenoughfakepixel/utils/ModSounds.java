package com.nef.notenoughfakepixel.utils;

import com.nef.notenoughfakepixel.config.ClientConfig;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.sound.SoundEvent;

public final class ModSounds {
    private ModSounds() {}

    public static boolean play(MinecraftClient client, PositionedSoundInstance sound) {
        if (!ClientConfig.configuration().misc.enableSounds) return false;
        client.getSoundManager().play(sound);
        return true;
    }

    public static void playAtPlayer(MinecraftClient client, SoundEvent sound, float volume, float pitch) {
        if (client.player != null && ClientConfig.configuration().misc.enableSounds) {
            client.player.playSound(sound, volume, pitch);
        }
    }
}
