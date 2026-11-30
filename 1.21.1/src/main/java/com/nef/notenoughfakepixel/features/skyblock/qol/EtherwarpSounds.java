package com.nef.notenoughfakepixel.features.skyblock.qol;

import com.nef.notenoughfakepixel.platform.GameDataAccess;
import com.nef.notenoughfakepixel.platform.EntityAccess;
import com.nef.notenoughfakepixel.config.ClientConfig;
import com.nef.notenoughfakepixel.serverdata.SkyblockData;
import com.nef.notenoughfakepixel.utils.ModSounds;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.network.packet.s2c.play.PlaySoundS2CPacket;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Util;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayDeque;
import java.util.Iterator;

final class EtherwarpSounds {
    private static final long RESPONSE_MS = 2_500;
    private static final long SOUND_WINDOW_MS = 1_000;
    private static final int MAX_PENDING_CASTS = 8;
    private final ArrayDeque<Cast> casts = new ArrayDeque<>();
    private ClientPlayerEntity caster;
    private int lastCastAge;
    private Landing landing;

    boolean canCast(MinecraftClient client, PlayerEntity player) {
        return player != null && player == client.player && client.world != null && SkyblockData.isSkyblock()
                && !player.isSpectator() && selectedSound() != null && (caster != player || lastCastAge != player.age);
    }

    void expect(ClientPlayerEntity player, BlockPos target) {
        if (caster != player) {
            clear();
            caster = player;
        }
        lastCastAge = player.age;
        long now = Util.getMeasuringTimeMs();
        expireCasts(now);
        if (casts.size() == MAX_PENDING_CASTS) casts.removeFirst();
        casts.addLast(new Cast(Vec3d.ofBottomCenter(target.up()), now + RESPONSE_MS));
    }

    void positionChanged(PlayerEntity player, Vec3d before) {
        if (caster == null || caster != player || player != MinecraftClient.getInstance().player || !SkyblockData.isSkyblock()) return;
        if (before.squaredDistanceTo(EntityAccess.position(player)) < 1.0e-6) return;

        long now = Util.getMeasuringTimeMs();
        expireCasts(now);
        for (Iterator<Cast> iterator = casts.iterator(); iterator.hasNext(); ) {
            if (!matchesLanding(iterator.next().destination(), EntityAccess.position(player))) continue;

            iterator.remove();
            landing = new Landing(EntityAccess.position(player), now + SOUND_WINDOW_MS);
            return;
        }
    }

    boolean replaceSound(MinecraftClient client, PlaySoundS2CPacket packet) {
        if (landing == null || client.player != caster || client.world == null || !SkyblockData.isSkyblock()) return false;
        var sound = selectedSound();
        if (sound == null || Util.getMeasuringTimeMs() > landing.expiresAt()) {
            landing = null;
            return false;
        }
        if (!GameDataAccess.soundId(packet.getSound().value()).equals(GameDataAccess.soundId(SoundEvents.ENTITY_ENDERMAN_TELEPORT))
                || Math.abs(packet.getVolume() - 1f) > 0.01f || Math.abs(packet.getPitch() - 1f) > 0.03f
                || landing.position().squaredDistanceTo(packet.getX(), packet.getY(), packet.getZ()) > 2.25) return false;

        landing = null;
        return ModSounds.play(client, PositionedSoundInstance.master(sound, 1f, 2f));
    }

    static boolean matchesLanding(Vec3d expected, Vec3d actual) {
        // Fakepixel adds a half-block of height to fence landings.
        return Math.abs(expected.x - actual.x) <= 0.6 && Math.abs(expected.z - actual.z) <= 0.6
                && Math.abs(expected.y - actual.y) <= 0.75;
    }

    private static SoundEvent selectedSound() {
        return switch (ClientConfig.configuration().qol.etherwarpSettings.qolEtherwarpSound) {
            case 1 -> SoundEvents.ENTITY_BLAZE_HURT;
            case 2 -> SoundEvents.BLOCK_NOTE_BLOCK_PLING.value();
            case 3 -> SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP;
            case 4 -> SoundEvents.ENTITY_ENDER_DRAGON_HURT;
            case 5 -> SoundEvents.ENTITY_CAT_AMBIENT;
            default -> null;
        };
    }

    private void expireCasts(long now) {
        while (!casts.isEmpty() && casts.peekFirst().expiresAt() < now) casts.removeFirst();
    }

    void clear() {
        casts.clear();
        caster = null;
        landing = null;
    }

    private record Cast(Vec3d destination, long expiresAt) {}

    private record Landing(Vec3d position, long expiresAt) {}
}
