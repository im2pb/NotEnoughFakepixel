package com.nef.notenoughfakepixel.features.skyblock.dungeons;

import com.nef.notenoughfakepixel.platform.EntityAccess;
import com.nef.notenoughfakepixel.config.ClientConfig;
import com.nef.notenoughfakepixel.env.registers.RegisterInstance;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientWorldEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ingame.GenericContainerScreen;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.Util;
import net.minecraft.util.math.Vec3d;

public final class SpiritLeapAnnouncements implements ClientModInitializer {
    private static final long REQUEST_LIFETIME_MS = 3_000;

    @RegisterInstance
    public static final SpiritLeapAnnouncements INSTANCE = new SpiritLeapAnnouncements();

    private Pending pending;

    private SpiritLeapAnnouncements() {}

    @Override
    public void onInitializeClient() {
        ClientWorldEvents.AFTER_CLIENT_WORLD_CHANGE.register((client, world) -> pending = null);
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (pending != null && !current(client, Util.getMeasuringTimeMs())) pending = null;
        });
    }

    public void recordClick(MinecraftClient client, PlayerEntity player, int syncId, int slotId, SlotActionType action) {
        if (player != client.player || client.world == null || client.player == null
                || (action != SlotActionType.PICKUP && action != SlotActionType.QUICK_MOVE)
                || !(client.currentScreen instanceof GenericContainerScreen menu) || !SpiritLeapScreen.isLeapMenu(menu)
                || !enabled()) return;
        var handler = menu.getScreenHandler();
        if (handler != player.currentScreenHandler || syncId != handler.syncId
                || slotId < 0 || slotId >= handler.getInventory().size()) return;

        String name = SpiritLeapScreen.playerName(handler.getSlot(slotId).getStack());
        if (name == null || name.equalsIgnoreCase(EntityAccess.profileName(player.getGameProfile()))) return;

        long now = Util.getMeasuringTimeMs();
        if (current(client, now) && pending.syncId() == syncId) return;
        pending = new Pending(client.world, syncId, name, now + REQUEST_LIFETIME_MS);
    }

    public void observeTeleport(MinecraftClient client, PlayerEntity player, Vec3d before) {
        if (pending == null || player != client.player) return;
        if (!current(client, Util.getMeasuringTimeMs())) {
            pending = null;
            return;
        }

        var teammate = client.world.getPlayers().stream()
                .filter(target -> pending.name().equalsIgnoreCase(EntityAccess.profileName(target.getGameProfile())))
                .findFirst().orElse(null);
        var arrival = EntityAccess.position(player);
        if (!matchesArrival(before, arrival, teammate == null ? null : EntityAccess.position(teammate))) return;

        String name = pending.name();
        pending = null;
        var handler = client.getNetworkHandler();
        if (handler != null) handler.sendChatCommand("pc Leaped to " + name + "!");
    }

    static boolean matchesArrival(Vec3d before, Vec3d arrival, Vec3d teammate) {
        // A distant teammate may be outside the loaded entity list until after the leap.
        return teammate != null ? arrival.squaredDistanceTo(teammate) <= 16 : arrival.squaredDistanceTo(before) >= 4;
    }

    private boolean current(MinecraftClient client, long now) {
        return pending != null && pending.world() == client.world && now <= pending.expiresAt() && enabled();
    }

    private static boolean enabled() {
        return DungeonContext.active() && ClientConfig.configuration().dungeons.general.dungeonsLeapAnnounce;
    }

    private record Pending(ClientWorld world, int syncId, String name, long expiresAt) {}
}
