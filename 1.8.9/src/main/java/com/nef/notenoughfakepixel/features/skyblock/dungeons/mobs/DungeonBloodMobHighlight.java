package com.nef.notenoughfakepixel.features.skyblock.dungeons.mobs;

import com.nef.notenoughfakepixel.Configuration;
import com.nef.notenoughfakepixel.config.gui.Config;
import com.nef.notenoughfakepixel.env.registers.RegisterEvents;
import com.nef.notenoughfakepixel.events.RenderEntityModelEvent;
import com.nef.notenoughfakepixel.features.skyblock.dungeons.DungeonRunSignals;
import com.nef.notenoughfakepixel.features.skyblock.qol.PlayerVisibility;
import com.nef.notenoughfakepixel.utils.ColorUtils;
import com.nef.notenoughfakepixel.utils.EntityHighlightUtils;
import com.nef.notenoughfakepixel.utils.OutlineUtils;
import com.nef.notenoughfakepixel.utils.RenderUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityArmorStand;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.StringUtils;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

import java.awt.Color;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@RegisterEvents
public final class DungeonBloodMobHighlight {
    private static final Minecraft MC = Minecraft.getMinecraft();
    private static final Set<String> BLOOD_NAMES = new HashSet<>(Arrays.asList(
            "cannibal", "frost", "mr. dead", "putrid", "reaper", "revoker", "tear", "vader",
            "flamer", "freak", "leech", "mute", "ooze", "parasite", "skull", "walker", "undead",
            "bonzo", "scarf", "spirit bear", "livid",
            "bigfoot", "the diamond giant", "jolly pink giant", "l.a.s.r.", "diamond", "jolly", "laser"
    ));
    private static final Pattern WATCHER_NAME = Pattern.compile("^[^\\p{L}\\p{N}]*the watcher[^\\p{L}\\p{N}]*$");
    private static final Pattern TAG_PREFIX = Pattern.compile("^(?:(?:[✮✯★⭐✪]+|\\[lv\\.?\\s*\\d+\\])\\s*)+");
    private static final Pattern SOUL_MODIFIER = Pattern.compile("^(?:speedy|golden|healthy|stealthy|stormy|boomer)\\s+");
    private static final Pattern HEALTH = Pattern.compile(
            "\\s+([0-9][0-9.,]*)[kmbt]?(?:\\s*/\\s*[0-9][0-9.,]*[kmbt]?)?\\s*[❤♥]$");
    private static final double WATCHER_RADIUS_SQ = 32 * 32;
    private static final double TAG_RADIUS = 0.9;
    private final Set<EntityLivingBase> cachedMobs = new HashSet<>();
    private int tickCounter;

    @SubscribeEvent
    public void onTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        if (!active()) {
            cachedMobs.clear();
            tickCounter = 0;
            return;
        }
        if (++tickCounter < 5) return;
        tickCounter = 0;
        rebuildCache();
    }

    private void rebuildCache() {
        cachedMobs.clear();
        Entity watcher = null;
        if (!DungeonRunSignals.bloodActive()) {
            for (Entity entity : MC.theWorld.loadedEntityList) {
                if (entity instanceof EntityArmorStand && WATCHER_NAME.matcher(plainName(entity.getName())).matches()) {
                    watcher = entity;
                    break;
                }
            }
            if (watcher == null) return;
        }

        for (Entity entity : MC.theWorld.loadedEntityList) {
            if (watcher != null && entity.getDistanceSqToEntity(watcher) > WATCHER_RADIUS_SQ) continue;
            if (entity instanceof EntityArmorStand && !entity.isDead) {
                String name = bloodMobName(entity.getName(), true);
                if (name == null) continue;
                EntityLivingBase mob = associatedMob((EntityArmorStand) entity, name);
                if (mob != null) cachedMobs.add(mob);
            } else if (entity instanceof EntityLivingBase && entity.hasCustomName()
                    && bloodMobName(entity.getName(), false) != null && isCandidate((EntityLivingBase) entity)) {
                cachedMobs.add((EntityLivingBase) entity);
            }
        }
    }

    private static EntityLivingBase associatedMob(EntityArmorStand tag, String name) {
        boolean giant = name.contains("giant") || name.equals("bigfoot") || name.equals("l.a.s.r.")
                || name.equals("diamond") || name.equals("jolly") || name.equals("laser");
        double height = giant ? 14 : 4;
        AxisAlignedBB search = new AxisAlignedBB(tag.posX - TAG_RADIUS, tag.posY - height, tag.posZ - TAG_RADIUS,
                tag.posX + TAG_RADIUS, tag.posY + 0.25, tag.posZ + TAG_RADIUS);
        EntityLivingBase nearest = null;
        double best = Double.POSITIVE_INFINITY;
        for (EntityLivingBase mob : MC.theWorld.getEntitiesWithinAABB(EntityLivingBase.class, search)) {
            if (!isCandidate(mob)) continue;
            double dx = mob.posX - tag.posX;
            double dz = mob.posZ - tag.posZ;
            double horizontal = dx * dx + dz * dz;
            if (horizontal > TAG_RADIUS * TAG_RADIUS || mob.posY > tag.posY + 0.25) continue;
            double vertical = tag.posY - mob.posY - mob.height - 0.25;
            // Fakepixel can send both an invisible carrier and the visible player-shaped mob.
            double score = horizontal * 4 + vertical * vertical * 0.1 + (mob.isInvisible() ? 1 : 0);
            if (score < best) {
                best = score;
                nearest = mob;
            }
        }
        return nearest;
    }

    private static boolean isCandidate(EntityLivingBase entity) {
        return entity != MC.thePlayer && !(entity instanceof EntityArmorStand)
                && entity.isEntityAlive() && !PlayerVisibility.isRealOnlinePlayer(entity);
    }

    private static boolean active() {
        return Config.feature.dungeons.mobs.bloodMobHighlight && DungeonRunSignals.canDetectBloodMobs();
    }

    @SubscribeEvent
    public void onWorldRender(RenderWorldLastEvent event) {
        if (!active() || Config.feature.dungeons.mobs.bloodMobHighlightStyle != 0
                || MC.getRenderViewEntity() == null) return;
        Color color = ColorUtils.getColor(Config.feature.dungeons.mobs.bloodMobHighlightColor);
        float remaining = 1 - event.partialTicks;
        for (EntityLivingBase entity : cachedMobs) {
            if (!entity.isEntityAlive()) continue;
            AxisAlignedBB bounds = entity.getEntityBoundingBox().offset(
                    (entity.lastTickPosX - entity.posX) * remaining,
                    (entity.lastTickPosY - entity.posY) * remaining,
                    (entity.lastTickPosZ - entity.posZ) * remaining);
            RenderUtils.drawOutlinedBoundingBox(bounds, color, 3f, event.partialTicks);
        }
    }

    @SubscribeEvent
    public void onRenderEntityModel(RenderEntityModelEvent event) {
        if (!active() || Config.feature.dungeons.mobs.bloodMobHighlightStyle != 1) return;
        EntityLivingBase entity = event.getEntity();
        if (!cachedMobs.contains(entity) || !entity.isEntityAlive()) return;
        Color color = ColorUtils.getColor(Config.feature.dungeons.mobs.bloodMobHighlightColor);
        if (Configuration.isPojav()) EntityHighlightUtils.renderEntityOutline(event, color);
        else OutlineUtils.outlineEntity(event, 3.0f, color, true);
    }

    @SubscribeEvent
    public void onWorldUnload(WorldEvent.Unload event) {
        if (event.world != null && event.world.isRemote) {
            cachedMobs.clear();
            tickCounter = 0;
        }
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
        return StringUtils.stripControlCodes(name == null ? "" : name)
                .replace('\u00a0', ' ').trim().toLowerCase(Locale.ROOT);
    }
}
