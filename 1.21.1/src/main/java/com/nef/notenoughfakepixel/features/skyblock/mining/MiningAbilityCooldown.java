package com.nef.notenoughfakepixel.features.skyblock.mining;

import com.nef.notenoughfakepixel.config.ClientConfig;
import com.nef.notenoughfakepixel.env.registers.RegisterInstance;
import com.nef.notenoughfakepixel.features.skyblock.overlays.Timer;
import com.nef.notenoughfakepixel.features.skyblock.qol.VisualCooldowns;
import com.nef.notenoughfakepixel.serverdata.SkyblockData;
import com.nef.notenoughfakepixel.variables.Location;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Util;

import java.util.Set;
import java.util.function.Predicate;
import java.util.regex.Pattern;

public final class MiningAbilityCooldown implements ClientModInitializer {
    private static final int LEGACY_COOLDOWN = 120;
    private static final long USE_WINDOW_MS = 2_000;
    private static final Pattern ACTIVATION = Pattern.compile("You used your (.+) Pickaxe Ability!");
    private static final Pattern ABILITY_HEADER = Pattern.compile(
            "^(?:❂\\s*)?Ability:\\s*(.+?)(?:\\s+(?:(?:LEFT|RIGHT)\\s+)?(?:CLICK|SNEAK))?$");
    private static final Pattern LORE_COOLDOWN = Pattern.compile("Cooldown:\\s*([0-9]{1,3})\\s*s");
    private static final Set<String> PICKAXE_ABILITIES = Set.of(
            "Mining Speed Boost", "Pickobulus", "Maniac Miner", "Anomalous Desire");

    @RegisterInstance
    public static final MiningAbilityCooldown INSTANCE = new MiningAbilityCooldown();

    private long readyAt;
    private String ability;
    private RecentUse recentUse;
    private boolean reminderPending;

    private MiningAbilityCooldown() {}

    @Override
    public void onInitializeClient() {
        ClientReceiveMessageEvents.GAME.register(this::onMessage);
        ClientReceiveMessageEvents.GAME_CANCELED.register(this::onMessage);
        ClientTickEvents.END_CLIENT_TICK.register(this::tick);
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(this::reset));
    }

    public void recordUse(ClientPlayerEntity player) {
        if (player == null || !inMiningIsland()) return;
        ToolAbility tool = readAbility(player.getMainHandStack(), PICKAXE_ABILITIES::contains);
        recentUse = tool == null ? null : new RecentUse(tool, Util.getMeasuringTimeMs());
    }

    private void onMessage(Text message, boolean actionBar) {
        if (actionBar || !inMiningIsland()) return;
        var player = MinecraftClient.getInstance().player;
        if (player == null) return;

        String plain = plain(message);
        var activated = ACTIVATION.matcher(plain);
        boolean isActivation = activated.matches();
        int reported = isActivation ? 0 : VisualCooldowns.reportedSeconds(plain);
        if (!isActivation && (reported <= 0 || reported > 600)) return;

        long now = Util.getMeasuringTimeMs();
        ToolAbility used = recentUse != null && now - recentUse.at() <= USE_WINDOW_MS ? recentUse.tool() : null;
        if (isActivation) {
            String name = activated.group(1);
            var tool = used != null && used.name().equals(name)
                    ? used : readAbility(player.getMainHandStack(), name::equals);
            ability = name;
            readyAt = now + 1_000L * (tool == null ? LEGACY_COOLDOWN : tool.seconds());
            reminderPending = true;
        } else if (used != null) {
            long reportedDeadline = now + 1_000L * reported;
            // The server rounds up to full seconds. Avoid extending an otherwise matching countdown.
            if (used.name().equals(ability) && readyAt > now && reportedDeadline - readyAt < 1_000) {
                reportedDeadline = Math.min(readyAt, reportedDeadline);
            }
            ability = used.name();
            readyAt = reportedDeadline;
            reminderPending = true;
        }
    }

    private void tick(MinecraftClient client) {
        if (!reminderPending || remainingMillis() != 0 || client.player == null || client.world == null || !inMiningIsland()) return;

        reminderPending = false;
        if (ClientConfig.configuration().mining.miningAbilityNotifier) {
            Timer.notifyPlayer(client, "Mining Ability Ready", Formatting.GOLD, false);
        }
    }

    long remainingMillis() {
        return reminderPending ? Math.max(0, readyAt - Util.getMeasuringTimeMs()) : 0;
    }

    private void reset() {
        readyAt = 0;
        ability = null;
        recentUse = null;
        reminderPending = false;
    }

    static boolean inMiningIsland() {
        Location location = SkyblockData.currentLocation();
        return SkyblockData.isSkyblock() && (location == Location.DWARVEN || location == Location.CRYSTAL_HOLLOWS);
    }

    static ToolAbility readAbility(ItemStack stack, Predicate<String> accepts) {
        var lore = stack.get(DataComponentTypes.LORE);
        if (lore == null) return null;
        String name = null;
        for (Text line : lore.lines()) {
            String value = plain(line);
            var header = ABILITY_HEADER.matcher(value);
            if (header.matches()) {
                if (name != null) break;
                String next = header.group(1);
                if (accepts.test(next)) name = next;
            } else if (name != null) {
                var cooldown = LORE_COOLDOWN.matcher(value);
                if (cooldown.matches()) {
                    int seconds = Integer.parseInt(cooldown.group(1));
                    if (seconds > 0) return new ToolAbility(name, seconds);
                }
            }
        }
        return name == null ? null : new ToolAbility(name, LEGACY_COOLDOWN);
    }

    private static String plain(Text text) {
        return Formatting.strip(text.getString()).strip();
    }

    record ToolAbility(String name, int seconds) {}
    private record RecentUse(ToolAbility tool, long at) {}
}
