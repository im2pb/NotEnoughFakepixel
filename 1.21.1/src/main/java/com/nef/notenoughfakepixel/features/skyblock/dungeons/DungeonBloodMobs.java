package com.nef.notenoughfakepixel.features.skyblock.dungeons;

import com.nef.notenoughfakepixel.features.skyblock.qol.PlayerVisibility;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.Box;

import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class DungeonBloodMobs {
    private static final Set<String> BLOOD_NAMES = Set.of(
            "cannibal", "frost", "mr. dead", "putrid", "reaper", "revoker", "tear", "vader",
            "flamer", "freak", "leech", "mute", "ooze", "parasite", "skull", "walker", "undead",
            "bonzo", "scarf", "spirit bear", "livid",
            "bigfoot", "the diamond giant", "jolly pink giant", "l.a.s.r.", "diamond", "jolly", "laser"
    );
    private static final Pattern WATCHER_NAME = Pattern.compile("^[^\\p{L}\\p{N}]*the watcher[^\\p{L}\\p{N}]*$");
    private static final Pattern TAG_PREFIX = Pattern.compile("^(?:(?:[✮✯★⭐✪]+|\\[lv\\.?\\s*\\d+\\])\\s*)+");
    private static final Pattern SOUL_MODIFIER = Pattern.compile("^(?:speedy|golden|healthy|stealthy|stormy|boomer)\\s+");
    private static final Pattern HEALTH = Pattern.compile(
            "\\s+([0-9][0-9.,]*)[kmbt]?(?:\\s*/\\s*[0-9][0-9.,]*[kmbt]?)?\\s*[❤♥]$");
    private static final double WATCHER_RADIUS_SQ = 32 * 32;
    private static final double TAG_RADIUS = 0.9;

    private DungeonBloodMobs() {}

    static Set<LivingEntity> find(MinecraftClient client) {
        var world = client.world;
        Entity watcher = null;
        if (!DungeonRunSignals.bloodActive()) {
            for (Entity entity : world.getEntities()) {
                if (entity instanceof ArmorStandEntity stand && stand.isAlive()
                        && WATCHER_NAME.matcher(plainName(stand.getName().getString())).matches()) {
                    watcher = stand;
                    break;
                }
            }
            if (watcher == null) return Set.of();
        }

        Set<LivingEntity> found = new HashSet<>();
        for (Entity entity : world.getEntities()) {
            if (!(entity instanceof LivingEntity mob) || !mob.isAlive()
                    || (watcher != null && mob.squaredDistanceTo(watcher) > WATCHER_RADIUS_SQ)) continue;
            if (mob instanceof ArmorStandEntity stand) {
                String name = bloodMobName(stand.getName().getString(), true);
                if (name == null) continue;
                LivingEntity match = associatedMob(client, stand, name);
                if (match != null) found.add(match);
            } else if (mob.hasCustomName() && bloodMobName(mob.getName().getString(), false) != null
                    && isCandidate(mob, client)) {
                found.add(mob);
            }
        }
        return found;
    }

    private static LivingEntity associatedMob(MinecraftClient client, ArmorStandEntity tag, String name) {
        boolean giant = name.contains("giant") || name.equals("bigfoot") || name.equals("l.a.s.r.")
                || name.equals("diamond") || name.equals("jolly") || name.equals("laser");
        double height = giant ? 14 : 4;
        Box search = new Box(tag.getX() - TAG_RADIUS, tag.getY() - height, tag.getZ() - TAG_RADIUS,
                tag.getX() + TAG_RADIUS, tag.getY() + 0.25, tag.getZ() + TAG_RADIUS);
        LivingEntity nearest = null;
        double best = Double.POSITIVE_INFINITY;
        for (LivingEntity mob : client.world.getEntitiesByClass(LivingEntity.class, search,
                mob -> isCandidate(mob, client))) {
            double dx = mob.getX() - tag.getX();
            double dz = mob.getZ() - tag.getZ();
            double horizontal = dx * dx + dz * dz;
            if (horizontal > TAG_RADIUS * TAG_RADIUS || mob.getY() > tag.getY() + 0.25) continue;
            double vertical = tag.getY() - mob.getY() - mob.getHeight() - 0.25;
            double score = horizontal * 4 + vertical * vertical * 0.1 + (mob.isInvisible() ? 1 : 0);
            if (score < best) {
                best = score;
                nearest = mob;
            }
        }
        return nearest;
    }

    private static boolean isCandidate(LivingEntity mob, MinecraftClient client) {
        return mob != client.player && !(mob instanceof ArmorStandEntity) && mob.isAlive()
                && !PlayerVisibility.isRealOnlinePlayer(mob);
    }

    static String bloodMobName(String name, boolean requireHealth) {
        String clean = TAG_PREFIX.matcher(plainName(name)).replaceFirst("");
        clean = SOUL_MODIFIER.matcher(clean).replaceFirst("");
        Matcher health = HEALTH.matcher(clean);
        if (health.find()) {
            if (health.group(1).chars().noneMatch(digit -> digit >= '1' && digit <= '9')) return null;
            clean = clean.substring(0, health.start());
        } else if (requireHealth) {
            return null;
        }
        return BLOOD_NAMES.contains(clean) ? clean : null;
    }

    private static String plainName(String name) {
        return Formatting.strip(name == null ? "" : name)
                .replace('\u00a0', ' ').trim().toLowerCase(Locale.ROOT);
    }
}
