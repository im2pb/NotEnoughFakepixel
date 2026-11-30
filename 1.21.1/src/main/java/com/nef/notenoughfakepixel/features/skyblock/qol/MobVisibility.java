package com.nef.notenoughfakepixel.features.skyblock.qol;

import com.nef.notenoughfakepixel.platform.EntityInterpolation;
import com.nef.notenoughfakepixel.platform.EntityAccess;
import com.nef.notenoughfakepixel.config.ClientConfig;
import com.nef.notenoughfakepixel.serverdata.SkyblockData;
import com.nef.notenoughfakepixel.utils.SkullTextures;
import com.nef.notenoughfakepixel.utils.SkyblockItemData;
import net.minecraft.client.MinecraftClient;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.ProfileComponent;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Items;
import net.minecraft.network.packet.s2c.play.ParticleS2CPacket;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.regex.Pattern;

public final class MobVisibility {
    private static final String FIST_SKIN =
            "textures.minecraft.net/texture/7717933c40fbf936aa9288513efe19bda4601efc0e4ecad2e023b0c1d28444b";
    private static final Set<UUID> FIST_SKIN_IDS = Set.of(
            UUID.nameUUIDFromBytes(("https://" + FIST_SKIN).getBytes(StandardCharsets.UTF_8)),
            UUID.nameUUIDFromBytes(("http://" + FIST_SKIN).getBytes(StandardCharsets.UTF_8)));
    private static final double FIST_TRAIL_HEIGHT = 1.5;
    private static final double FIST_TRAIL_TOLERANCE_SQUARED = 0.4 * 0.4;
    private static final Pattern ZERO_HEALTH = Pattern.compile(
            "^.+\\s0(?:\\.0+)?(?:\\s*/\\s*[0-9][0-9,.]*[kmbKMB]?)?\\s*[❤♥]\\uFE0F?$");
    private static final Map<ProfileComponent, Boolean> FIST_PROFILES = new WeakHashMap<>();

    private MobVisibility() {}

    public static boolean hidden(Entity entity) {
        if (!(entity instanceof LivingEntity living) || entity instanceof PlayerEntity || !SkyblockData.isSkyblock()) return false;
        var settings = ClientConfig.configuration().qol;
        if (settings.qolHideDyingMobs && (living.isDead() || living.deathTime > 0)) return true;
        if (!(entity instanceof ArmorStandEntity stand)) return false;

        var name = stand.getCustomName();
        return (settings.qolHideDyingMobs && name != null && zeroHealthLabel(name.getString()))
                || (settings.qolHideFlamingFists && flamingFist(stand));
    }

    static boolean zeroHealthLabel(String label) {
        return ZERO_HEALTH.matcher(Formatting.strip(label).strip()).matches();
    }

    public static boolean hideFistTrail(MinecraftClient client, ParticleS2CPacket packet) {
        if (!isFistTrailPacket(packet) || client.world == null || !SkyblockData.isSkyblock()
                || !ClientConfig.configuration().qol.qolHideFlamingFists) return false;

        var base = new Vec3d(packet.getX(), packet.getY() - FIST_TRAIL_HEIGHT, packet.getZ());
        var nearby = new Box(base, base).expand(2);
        return !client.world.getEntitiesByClass(ArmorStandEntity.class, nearby,
                stand -> stand.isInvisible() && !stand.hasCustomName() && nearFistTrail(stand, base) && flamingFist(stand)).isEmpty();
    }

    static boolean isFistTrailPacket(ParticleS2CPacket packet) {
        return packet.getParameters().getType() == ParticleTypes.FLAME && packet.getCount() == 0 && packet.getSpeed() == 1f
                && packet.getOffsetX() == 0 && packet.getOffsetY() == 0 && packet.getOffsetZ() == 0;
    }

    private static boolean nearFistTrail(ArmorStandEntity stand, Vec3d base) {
        // The server emits at the start of the movement tick, before sending the next stand position.
        return base.squaredDistanceTo(stand.getSyncedPos()) <= FIST_TRAIL_TOLERANCE_SQUARED
                || base.squaredDistanceTo(EntityInterpolation.target(stand)) <= FIST_TRAIL_TOLERANCE_SQUARED;
    }

    private static boolean flamingFist(ArmorStandEntity stand) {
        var stack = stand.getEquippedStack(EquipmentSlot.HEAD);
        if (!stack.isOf(Items.PLAYER_HEAD)) return false;
        var profile = stack.get(DataComponentTypes.PROFILE);
        return profile != null && FIST_PROFILES.computeIfAbsent(profile, MobVisibility::fistProfile)
                && !"VERY_CRUDE_GABAGOOL".equals(SkyblockItemData.id(stack));
    }

    static boolean fistProfile(ProfileComponent profile) {
        var id = EntityAccess.profileId(profile);
        return (id != null && FIST_SKIN_IDS.contains(id))
                || EntityAccess.textures(profile).stream()
                        .anyMatch(property -> SkullTextures.matches(SkullTextures.skinUrl(property.value()), FIST_SKIN));
    }
}
