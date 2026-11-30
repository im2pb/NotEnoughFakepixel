package com.nef.notenoughfakepixel.features.skyblock.mining.crystalhollows;

import com.nef.notenoughfakepixel.platform.EntityAccess;
import com.nef.notenoughfakepixel.config.ClientConfig;
import com.nef.notenoughfakepixel.env.registers.RegisterEvents;
import com.nef.notenoughfakepixel.serverdata.SkyblockData;
import com.nef.notenoughfakepixel.utils.ConfigColor;
import com.nef.notenoughfakepixel.utils.EntityGlow;
import com.nef.notenoughfakepixel.variables.Area;
import com.nef.notenoughfakepixel.variables.Location;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientWorldEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.passive.IronGolemEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.Comparator;
import java.util.HashSet;
import java.util.Set;
import java.util.regex.Pattern;

@RegisterEvents
public final class AutomatonDisplay implements ClientModInitializer {
    private static final int RANGE = 100;
    private static final Pattern NAME = Pattern.compile("\\bAutomaton(?=E?(?:\\s|$))");
    private static final Pattern ZERO_HEALTH = Pattern.compile("(?:^|\\s)0(?:\\s*/\\s*[^\\s❤♥]+)?\\s*[❤♥]$");

    private final ConfigColor color = new ConfigColor();
    private final Set<IronGolemEntity> targets = new HashSet<>();
    private ClientWorld world;
    private int ticksUntilScan;

    @Override
    public void onInitializeClient() {
        EntityGlow.register(this::glowColor);
        ClientTickEvents.END_CLIENT_TICK.register(this::tick);
        ClientWorldEvents.AFTER_CLIENT_WORLD_CHANGE.register((client, world) -> clear());
    }

    private void tick(MinecraftClient client) {
        if (!active() || client.player == null || client.world == null) {
            clear();
            return;
        }
        if (world == client.world && --ticksUntilScan > 0) return;

        world = client.world;
        ticksUntilScan = 5;
        targets.clear();
        var nearby = client.player.getBoundingBox().expand(RANGE);
        for (var golem : world.getEntitiesByClass(IronGolemEntity.class, nearby,
                mob -> eligible(mob) && mob.squaredDistanceTo(client.player) <= RANGE * RANGE)) {
            if (automatonName(golem.getCustomName())) targets.add(golem);
        }
        for (var stand : world.getEntitiesByClass(ArmorStandEntity.class, nearby,
                label -> label.isAlive() && automatonName(label.getCustomName()))) {
            var labelArea = stand.getBoundingBox().expand(0.8, 4, 0.8);
            world.getEntitiesByClass(IronGolemEntity.class, labelArea,
                            mob -> eligible(mob) && mob.squaredDistanceTo(client.player) <= RANGE * RANGE)
                    .stream().min(Comparator.comparingDouble(mob -> stand.squaredDistanceTo(
                            mob.getX(), mob.getY() + mob.getHeight() + 0.25, mob.getZ())))
                    .ifPresent(targets::add);
        }
    }

    static boolean automatonName(Text name) {
        if (name == null) return false;
        String plain = Formatting.strip(name.getString()).strip();
        return NAME.matcher(plain).find() && !ZERO_HEALTH.matcher(plain).find();
    }

    private static boolean eligible(IronGolemEntity golem) {
        return golem.isAlive() && !golem.isInvisible();
    }

    private Integer glowColor(Entity entity) {
        if (!(entity instanceof IronGolemEntity golem) || EntityAccess.world(entity) != world || !targets.contains(golem)
                || !eligible(golem) || !active()) return null;
        return color.resolve(ClientConfig.configuration().mining.automatonOverlaySettings.automatonColor);
    }

    private static boolean active() {
        Area area = SkyblockData.currentArea();
        return SkyblockData.isSkyblock() && SkyblockData.currentLocation() == Location.CRYSTAL_HOLLOWS
                && (area == Area.CH_LOST_PRECURSOR || area == Area.CH_PRECURSOR)
                && ClientConfig.configuration().mining.crystalHollows.crystalShowAutomaton;
    }

    private void clear() {
        world = null;
        targets.clear();
    }
}
