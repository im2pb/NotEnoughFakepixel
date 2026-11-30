package com.nef.notenoughfakepixel.features.skyblock.diana;

import com.nef.notenoughfakepixel.platform.GameDataAccess;
import com.nef.notenoughfakepixel.platform.EntityInterpolation;
import com.nef.notenoughfakepixel.platform.EntityAccess;
import com.nef.notenoughfakepixel.config.ClientConfig;
import com.nef.notenoughfakepixel.env.registers.RegisterInstance;
import com.nef.notenoughfakepixel.utils.ConfigColor;
import com.nef.notenoughfakepixel.utils.EntityGlow;
import com.nef.notenoughfakepixel.utils.SkullTextures;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientWorldEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.OtherClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.entity.passive.CatEntity;
import net.minecraft.entity.passive.IronGolemEntity;
import net.minecraft.entity.passive.OcelotEntity;
import net.minecraft.network.packet.s2c.play.ParticleS2CPacket;
import net.minecraft.network.packet.s2c.play.PlaySoundS2CPacket;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Formatting;
import net.minecraft.util.Util;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

public final class DianaMobs implements ClientModInitializer {
    private static final String INQUISITOR_SKIN = "textures.minecraft.net/texture/19aac356dbbef3ea7ee3440d7b3ab9efc2965e259fadcb9b0851b0b244347b7d";
    private static final Pattern HEALTH = Pattern.compile("([0-9.,]+[kmb]?)\\s*/\\s*([0-9.,]+[kmb]?)\\s*[❤♥]", Pattern.CASE_INSENSITIVE);
    private static final long LYNX_SIGNAL_MS = 650;

    @RegisterInstance
    public static final DianaMobs INSTANCE = new DianaMobs();

    private final ConfigColor gaiaReady = new ConfigColor();
    private final ConfigColor gaiaShield = new ConfigColor();
    private final ConfigColor lynxColor = new ConfigColor();
    private final ConfigColor inquisitorColor = new ConfigColor();
    private final Map<LivingEntity, Gaia> gaia = new HashMap<>();
    private final Map<LivingEntity, Long> lynxSignals = new HashMap<>();
    private final Map<LivingEntity, LivingEntity> partners = new HashMap<>();
    private Map<LivingEntity, Reading> mobs = Map.of();
    private ClientWorld world;

    private DianaMobs() {}

    @Override
    public void onInitializeClient() {
        EntityGlow.register(this::color);
        ClientWorldEvents.AFTER_CLIENT_WORLD_CHANGE.register((client, next) -> clear());
        ClientTickEvents.END_CLIENT_TICK.register(this::tick);
    }

    private void tick(MinecraftClient client) {
        var settings = ClientConfig.configuration().diana;
        if (!DianaContext.active() || client.world == null || client.player == null
                || (!settings.mobSettings.dianaGaiaConstruct && !settings.mobSettings.dianaSiamese
                && !settings.dianaMinosInquisitorAlert && !settings.dianaMinosInquisitorOutline)) {
            if (world != null) clear();
            return;
        }
        if (world != client.world) clear();
        world = client.world;
        var found = new HashMap<LivingEntity, Reading>();
        for (Entity entity : world.getEntities()) {
            if (!(entity instanceof LivingEntity living) || !entity.isAlive()
                    || entity.squaredDistanceTo(client.player) > 72 * 72) continue;
            if (living instanceof OtherClientPlayerEntity npc && !npc.isInvisible() && inquisitorSkin(npc)) {
                found.putIfAbsent(npc, new Reading(Kind.INQUISITOR, -1, 0));
            }
            var name = living.getCustomName();
            if (name == null) continue;
            String plain = Formatting.strip(name.getString());
            Kind kind = identify(plain);
            if (kind == null || (kind == Kind.GAIA && !settings.mobSettings.dianaGaiaConstruct)
                    || (kind.lynx() && !settings.mobSettings.dianaSiamese)) continue;
            double health = healthRatio(plain);
            if (health == 0) continue;
            if (living instanceof ArmorStandEntity label) {
                associate(label, kind, health, found);
            } else if (matches(living, kind)) {
                add(found, living, new Reading(kind, health, 0));
            }
        }
        mobs = found;

        long now = Util.getMeasuringTimeMs();
        gaia.keySet().removeIf(entity -> !found.containsKey(entity));
        lynxSignals.entrySet().removeIf(entry -> !found.containsKey(entry.getKey()) || now - entry.getValue() > LYNX_SIGNAL_MS);
        partners.keySet().removeIf(entity -> !found.containsKey(entity));
        for (var entry : found.entrySet()) {
            LivingEntity entity = entry.getKey();
            Reading reading = entry.getValue();
            if (reading.kind() == Kind.GAIA) {
                double ratio = reading.health();
                if (ratio < 0 && entity.getMaxHealth() > 0 && entity.getHealth() <= entity.getMaxHealth()) {
                    ratio = entity.getHealth() / entity.getMaxHealth();
                }
                gaia.computeIfAbsent(entity, unused -> new Gaia()).health(ratio, now);
            } else if (reading.kind().lynx() && !partners.containsKey(entity)) {
                pair(entity, reading.kind());
            }
        }
    }

    private void associate(ArmorStandEntity label, Kind kind, double health, Map<LivingEntity, Reading> found) {
        var bounds = new Box(label.getX() - 1.25, label.getY() - 4, label.getZ() - 1.25,
                label.getX() + 1.25, label.getY() + 0.5, label.getZ() + 1.25);
        LivingEntity closest = null;
        double best = Double.POSITIVE_INFINITY;
        for (var mob : world.getEntitiesByClass(LivingEntity.class, bounds, entity -> matches(entity, kind))) {
            double distance = labelCost(label, mob, false);
            distance = Math.min(distance, labelCost(label, mob, true));
            if (distance < best) {
                best = distance;
                closest = mob;
            }
        }
        if (closest != null) add(found, closest, new Reading(kind, health, best));
    }

    private static double labelCost(ArmorStandEntity label, LivingEntity mob, boolean tracked) {
        var labelPos = tracked ? EntityInterpolation.target(label) : EntityAccess.position(label);
        var mobPos = tracked ? EntityInterpolation.target(mob) : EntityAccess.position(mob);
        double x = labelPos.x - mobPos.x;
        double z = labelPos.z - mobPos.z;
        double y = labelPos.y - mobPos.y - (mob.getHeight() + 0.25);
        return x * x + z * z > 1.25 * 1.25 || Math.abs(y) > 2.0 ? Double.POSITIVE_INFINITY : 4 * (x * x + z * z) + y * y;
    }

    private static void add(Map<LivingEntity, Reading> found, LivingEntity mob, Reading reading) {
        found.merge(mob, reading, (previous, candidate) -> candidate.health() >= 0 && previous.health() < 0
                || (candidate.health() >= 0) == (previous.health() >= 0) && candidate.cost() < previous.cost()
                ? candidate : previous);
    }

    private static boolean matches(LivingEntity mob, Kind kind) {
        if (!mob.isAlive() || mob.isInvisible()) return false;
        return switch (kind) {
            case GAIA -> mob instanceof IronGolemEntity;
            case AZRAEL, BAGHEERA -> mob instanceof CatEntity || mob instanceof OcelotEntity;
            case INQUISITOR -> mob instanceof ZombieEntity || mob instanceof OtherClientPlayerEntity npc && fakeProfile(npc);
        };
    }

    private static boolean fakeProfile(OtherClientPlayerEntity npc) {
        return EntityAccess.profileName(npc.getGameProfile()).equals("\uE000") || inquisitorSkin(npc);
    }

    private static boolean inquisitorSkin(OtherClientPlayerEntity npc) {
        if (EntityAccess.profileName(npc.getGameProfile()).matches("[A-Za-z0-9_]{1,16}")) return false;
        return EntityAccess.textures(npc.getGameProfile()).stream()
                .anyMatch(property -> SkullTextures.matches(SkullTextures.skinUrl(property.value()), INQUISITOR_SKIN));
    }

    private void pair(LivingEntity lynx, Kind kind) {
        LivingEntity best = null;
        double nearest = 10 * 10;
        for (var entry : mobs.entrySet()) {
            LivingEntity other = entry.getKey();
            Kind otherKind = entry.getValue().kind();
            if (!otherKind.lynx() || otherKind == kind || partners.containsKey(other)) continue;
            double distance = lynx.squaredDistanceTo(other);
            if (distance < nearest) {
                nearest = distance;
                best = other;
            }
        }
        if (best != null) {
            partners.put(lynx, best);
            partners.put(best, lynx);
        }
    }

    public void observeParticle(MinecraftClient client, ParticleS2CPacket packet) {
        if (!DianaContext.active() || world == null || world != client.world
                || packet.getParameters().getType() != ParticleTypes.ANGRY_VILLAGER
                || !ClientConfig.configuration().diana.mobSettings.dianaSiamese) return;
        Vec3d point = new Vec3d(packet.getX(), packet.getY(), packet.getZ());
        LivingEntity closest = null;
        double nearest = 1;
        for (var entry : mobs.entrySet()) {
            if (!entry.getValue().kind().lynx() || !entry.getKey().isAlive()) continue;
            var lynx = entry.getKey();
            double distance = point.squaredDistanceTo(lynx.getX(), lynx.getY() + 1, lynx.getZ());
            var target = EntityInterpolation.target(lynx);
            distance = Math.min(distance, point.squaredDistanceTo(target.x, target.y + 1, target.z));
            if (distance < nearest) {
                nearest = distance;
                closest = lynx;
            }
        }
        if (closest != null) {
            lynxSignals.put(closest, Util.getMeasuringTimeMs());
            lynxSignals.remove(partners.get(closest));
        }
    }

    public void observeSound(MinecraftClient client, PlaySoundS2CPacket packet) {
        if (gaia.isEmpty() || world == null || world != client.world || !DianaContext.active()
                || !ClientConfig.configuration().diana.mobSettings.dianaGaiaConstruct) return;
        var sound = GameDataAccess.soundId(packet.getSound().value());
        boolean shield = sound.equals(GameDataAccess.soundId(SoundEvents.ENTITY_ZOMBIE_ATTACK_IRON_DOOR)) && Math.abs(packet.getVolume() - 2) < 0.05F;
        boolean hurt = sound.equals(GameDataAccess.soundId(SoundEvents.ENTITY_IRON_GOLEM_HURT));
        if (!shield && !hurt) return;
        Gaia closest = null;
        double nearest = 2.5 * 2.5;
        for (var entry : gaia.entrySet()) {
            var mob = entry.getKey();
            if (!mob.isAlive()) continue;
            double distance = mob.squaredDistanceTo(packet.getX(), packet.getY(), packet.getZ());
            if (distance < nearest) {
                nearest = distance;
                closest = entry.getValue();
            }
        }
        if (closest == null) return;
        if (shield) closest.blocked();
        else closest.damage(Util.getMeasuringTimeMs());
    }

    private Integer color(Entity entity) {
        Reading reading = mobs.get(entity);
        if (reading == null || EntityAccess.world(entity) != world || !DianaContext.active() || !entity.isAlive() || entity.isInvisible()) return null;
        var settings = ClientConfig.configuration().diana;
        return switch (reading.kind()) {
            case GAIA -> {
                Gaia state = gaia.get(entity);
                if (!settings.mobSettings.dianaGaiaConstruct || state == null) yield null;
                yield state.hittable() ? gaiaReady.resolve(settings.mobSettings.dianaGaiaHittableColor)
                        : gaiaShield.resolve(settings.mobSettings.dianaGaiaUnhittableColor);
            }
            case AZRAEL, BAGHEERA -> {
                LivingEntity partner = partners.get(entity);
                boolean ready = lynxSignals.containsKey(entity) || partner != null && !partner.isAlive();
                yield ready && settings.mobSettings.dianaSiamese ? lynxColor.resolve(settings.mobSettings.dianaSiameseHittableColor) : null;
            }
            case INQUISITOR -> settings.dianaMinosInquisitorOutline ? inquisitorColor.resolve(settings.dianaInqOutlineColor) : null;
        };
    }

    LivingEntity nearbyInquisitor(ClientWorld current, Vec3d point, double range) {
        if (current != world) return null;
        LivingEntity best = null;
        double nearest = range * range;
        for (var entry : mobs.entrySet()) {
            if (entry.getValue().kind() != Kind.INQUISITOR || !entry.getKey().isAlive()) continue;
            double distance = entry.getKey().squaredDistanceTo(point);
            if (distance < nearest) {
                nearest = distance;
                best = entry.getKey();
            }
        }
        return best;
    }

    static Kind identify(String name) {
        for (Kind kind : Kind.values()) if (kind.pattern.matcher(name).find()) return kind;
        return null;
    }

    static double healthRatio(String line) {
        var match = HEALTH.matcher(line);
        if (!match.find()) return -1;
        try {
            double health = parseHealth(match.group(1));
            double maximum = parseHealth(match.group(2));
            return maximum > 0 && health >= 0 && health <= maximum ? health / maximum : -1;
        } catch (NumberFormatException ignored) {
            return -1;
        }
    }

    private static double parseHealth(String value) {
        String number = value.replace(",", "").toLowerCase(Locale.ROOT);
        double multiplier = switch (number.charAt(number.length() - 1)) {
            case 'k' -> 1_000;
            case 'm' -> 1_000_000;
            case 'b' -> 1_000_000_000;
            default -> 1;
        };
        return Double.parseDouble(multiplier == 1 ? number : number.substring(0, number.length() - 1)) * multiplier;
    }

    private void clear() {
        world = null;
        mobs = Map.of();
        gaia.clear();
        lynxSignals.clear();
        partners.clear();
    }

    private record Reading(Kind kind, double health, double cost) {}

    enum Kind {
        GAIA("Gaia Construct"), AZRAEL("Azrael"), BAGHEERA("Bagheera"), INQUISITOR("Minos Inquisitor");
        final Pattern pattern;

        Kind(String name) { pattern = Pattern.compile("\\b" + name + "\\b", Pattern.CASE_INSENSITIVE); }
        boolean lynx() { return this == AZRAEL || this == BAGHEERA; }
    }

    static final class Gaia {
        private double ratio = -1;
        private int remaining = -1;
        private long lastDamage = Long.MIN_VALUE;

        void health(double current, long now) {
            if (current < 0) return;
            if (ratio >= 0 && current < ratio) damage(now);
            if (ratio < 0 && current == 1 && remaining < 0) remaining = 0;
            ratio = current;
        }

        void damage(long now) {
            if (lastDamage != Long.MIN_VALUE && now - lastDamage < 150) return;
            remaining = ratio > 0.66 || ratio < 0 ? 6 : ratio > 0.33 ? 7 : 8;
            lastDamage = now;
        }

        void blocked() {
            if (remaining > 0) remaining--;
            else if (remaining <= 0) remaining = ratio > 0.66 || ratio < 0 ? 5 : ratio > 0.33 ? 6 : 7;
        }

        boolean hittable() { return remaining == 0; }
    }
}
