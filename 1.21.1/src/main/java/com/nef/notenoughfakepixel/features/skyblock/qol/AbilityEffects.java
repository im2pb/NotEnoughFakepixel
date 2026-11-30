package com.nef.notenoughfakepixel.features.skyblock.qol;

import com.nef.notenoughfakepixel.platform.GameDataAccess;
import com.nef.notenoughfakepixel.platform.EntityAccess;
import com.nef.notenoughfakepixel.config.ClientConfig;
import com.nef.notenoughfakepixel.env.registers.RegisterEvents;
import com.nef.notenoughfakepixel.serverdata.SkyblockData;
import com.nef.notenoughfakepixel.utils.SkyblockItemData;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientEntityEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientWorldEvents;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.FallingBlockEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.network.packet.s2c.play.ParticleS2CPacket;
import net.minecraft.network.packet.s2c.play.PlaySoundS2CPacket;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Hand;
import net.minecraft.util.Util;
import net.minecraft.util.math.Vec3d;

import java.util.HashSet;
import java.util.Set;

@RegisterEvents
public final class AbilityEffects implements ClientModInitializer {
    private static final long MIDAS_WINDOW_MS = 1_850;
    private static final long MIDAS_MIN_CAST_INTERVAL_MS = 900;
    private static final long JERRY_WINDOW_MS = 2_500;
    private static final long AOTE_WINDOW_MS = 1_000;
    private static final Set<FallingBlockEntity> HIDDEN_GOLD = new HashSet<>();
    private static MidasWave midas;
    private static RecentUse jerry;
    private static RecentUse aspect;

    @Override
    public void onInitializeClient() {
        ClientEntityEvents.ENTITY_LOAD.register((entity, world) -> {
            if (entity instanceof FallingBlockEntity falling && falling.getBlockState().isOf(Blocks.GOLD_BLOCK)
                    && matchesMidas(EntityAccess.position(falling), Util.getMeasuringTimeMs()) && midasEnabled()) {
                HIDDEN_GOLD.add(falling);
            }
        });
        ClientEntityEvents.ENTITY_UNLOAD.register((entity, world) -> {
            if (entity instanceof FallingBlockEntity falling) HIDDEN_GOLD.remove(falling);
        });
        ClientWorldEvents.AFTER_CLIENT_WORLD_CHANGE.register((client, world) -> {
            HIDDEN_GOLD.clear();
            midas = null;
            jerry = null;
            aspect = null;
        });
    }

    public static void recordUse(PlayerEntity player, Hand hand) {
        if (!(player instanceof ClientPlayerEntity) || !SkyblockData.isSkyblock()) return;

        var settings = ClientConfig.configuration().qol.soundTweaks;
        if (!settings.qolDisableMidaStaffAnimation && !settings.qolDisableJerryChineGunSounds && !settings.qolDisableAoteSounds) return;

        String id = SkyblockItemData.id(player.getStackInHand(hand));
        long now = Util.getMeasuringTimeMs();
        switch (id) {
            case "MIDAS_STAFF", "STARRED_MIDAS_STAFF" -> {
                if (settings.qolDisableMidaStaffAnimation
                        && (midas == null || now - midas.startedAt >= MIDAS_MIN_CAST_INTERVAL_MS)) {
                    midas = new MidasWave(player.getEyePos(), Vec3d.fromPolar(0, player.getYaw()), now);
                }
            }
            case "JERRY_STAFF" -> {
                if (settings.qolDisableJerryChineGunSounds) jerry = new RecentUse(EntityAccess.position(player), now + JERRY_WINDOW_MS);
            }
            case "ASPECT_OF_THE_END" -> {
                if (settings.qolDisableAoteSounds) aspect = new RecentUse(EntityAccess.position(player), now + AOTE_WINDOW_MS);
            }
        }
    }

    public static boolean hideFallingGold(FallingBlockEntity entity) {
        return HIDDEN_GOLD.contains(entity) && midasEnabled();
    }

    public static boolean hideMidasParticle(ParticleS2CPacket packet) {
        return packet.getParameters().getType() == ParticleTypes.LAVA
                && matchesMidas(new Vec3d(packet.getX(), packet.getY(), packet.getZ()), Util.getMeasuringTimeMs())
                && midasEnabled();
    }

    public static boolean muteSound(MinecraftClient client, PlaySoundS2CPacket packet) {
        if ((midas == null && jerry == null && aspect == null) || client.player == null || !SkyblockData.isSkyblock()) return false;

        var sound = GameDataAccess.soundId(packet.getSound().value());
        var settings = ClientConfig.configuration().qol.soundTweaks;
        long now = Util.getMeasuringTimeMs();
        if (settings.qolDisableMidaStaffAnimation && sound.equals(GameDataAccess.soundId(SoundEvents.BLOCK_GRASS_BREAK))
                && volume(packet, 2F) && pitch(packet, 0.6F)) {
            Vec3d position = new Vec3d(packet.getX(), packet.getY(), packet.getZ());
            if (!matchesMidas(position, now)) return false;

            if (midas.playedSound || midas.origin.squaredDistanceTo(position) > 4.5 * 4.5) return true;
            midas.playedSound = true;
            return false;
        }

        if (settings.qolDisableJerryChineGunSounds && jerry != null && now <= jerry.expiresAt() && volume(packet, 1F)) {
            if (sound.equals(GameDataAccess.soundId(SoundEvents.ENTITY_VILLAGER_TRADE)) && pitch(packet, 2F)) {
                return distanceSquared(jerry.origin(), packet) <= 3 * 3;
            }
            if (sound.equals(GameDataAccess.soundId(SoundEvents.ENTITY_VILLAGER_YES)) && pitch(packet, 1F)) {
                return distanceSquared(EntityAccess.position(client.player), packet) <= 5 * 5
                        || distanceSquared(jerry.origin(), packet) <= 5 * 5;
            }
        }

        return settings.qolDisableAoteSounds && sound.equals(GameDataAccess.soundId(SoundEvents.ENTITY_ENDERMAN_TELEPORT))
                && aspect != null && now <= aspect.expiresAt()
                && volume(packet, 1F) && pitch(packet, 1F)
                && (distanceSquared(aspect.origin(), packet) <= 3 * 3
                    || distanceSquared(EntityAccess.position(client.player), packet) <= 3 * 3);
    }

    private static boolean matchesMidas(Vec3d position, long now) {
        return midas != null && now - midas.startedAt <= MIDAS_WINDOW_MS && midas.contains(position);
    }

    private static boolean midasEnabled() {
        return SkyblockData.isSkyblock() && ClientConfig.configuration().qol.soundTweaks.qolDisableMidaStaffAnimation;
    }

    private static double distanceSquared(Vec3d origin, PlaySoundS2CPacket packet) {
        return origin.squaredDistanceTo(packet.getX(), packet.getY(), packet.getZ());
    }

    private static boolean volume(PlaySoundS2CPacket packet, float expected) {
        return Math.abs(packet.getVolume() - expected) < 0.01F;
    }

    private static boolean pitch(PlaySoundS2CPacket packet, float expected) {
        // ViaVersion converts the quantized 1.8 pitch back to a float.
        return Math.abs(packet.getPitch() - expected) < 0.03F;
    }

    private record RecentUse(Vec3d origin, long expiresAt) {}

    private static final class MidasWave {
        private final Vec3d origin;
        private final Vec3d direction;
        private final long startedAt;
        private boolean playedSound;

        private MidasWave(Vec3d origin, Vec3d direction, long startedAt) {
            this.origin = origin;
            this.direction = direction;
            this.startedAt = startedAt;
        }

        private boolean contains(Vec3d point) {
            Vec3d offset = point.subtract(origin);
            double along = offset.dotProduct(direction);
            double across = offset.x * direction.z - offset.z * direction.x;
            return along >= 0.75 && along <= 14.5 && Math.abs(across) <= 2.25 && Math.abs(offset.y) <= 2.5;
        }
    }
}
