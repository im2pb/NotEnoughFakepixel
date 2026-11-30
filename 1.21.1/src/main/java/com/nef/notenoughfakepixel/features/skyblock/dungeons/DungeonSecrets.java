package com.nef.notenoughfakepixel.features.skyblock.dungeons;

import com.nef.notenoughfakepixel.platform.EntityAccess;
import com.nef.notenoughfakepixel.config.ClientConfig;
import com.nef.notenoughfakepixel.env.registers.RegisterInstance;
import com.nef.notenoughfakepixel.utils.ConfigColor;
import com.nef.notenoughfakepixel.utils.EntityGlow;
import com.nef.notenoughfakepixel.utils.SkyblockItemData;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientWorldEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.item.SpawnEggItem;
import net.minecraft.util.Formatting;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

public final class DungeonSecrets implements ClientModInitializer {
    private static final Set<String> SECRET_ITEMS = Set.of(
            "TRAINING_WEIGHTS", "TREASURE_TALISMAN", "DEFUSE_KIT", "DUNGEON_DECOY", "INFLATABLE_JERRY");
    private static final Set<UUID> SECRET_HEADS = Set.of(
            UUID.fromString("32d530e8-2686-3a8c-bc41-ce3650e12bdf"),
            UUID.fromString("9c287464-1a06-3eed-8974-6dcc511d63b2"));
    private static final UUID WITHER_ESSENCE_HEAD = UUID.fromString("96f80a4b-daac-35e7-9c04-1a1544aadeb3");

    @RegisterInstance
    private static final DungeonSecrets INSTANCE = new DungeonSecrets();

    private final ConfigColor color = new ConfigColor();
    private final Set<Entity> targets = new HashSet<>();
    private int ticksUntilScan;

    private DungeonSecrets() {}

    @Override
    public void onInitializeClient() {
        ClientTickEvents.END_CLIENT_TICK.register(this::tick);
        ClientWorldEvents.AFTER_CLIENT_WORLD_CHANGE.register((client, world) -> clear());
        EntityGlow.register(this::glow);
    }

    private void tick(MinecraftClient client) {
        if (!DungeonContext.active() || client.world == null) {
            clear();
            return;
        }
        var settings = ClientConfig.configuration().dungeons.scoreSecrets;
        if (!settings.dungeonsItemSecretsDisplay && !settings.dungeonsItemSecretsBig) {
            clear();
            return;
        }
        if (--ticksUntilScan > 0) return;
        ticksUntilScan = 4;
        targets.clear();
        for (var entity : client.world.getEntities()) {
            if (entity instanceof ItemEntity item && secretItem(item.getStack())) {
                targets.add(entity);
            } else if (settings.dungeonsItemSecretsDisplay && entity instanceof ArmorStandEntity stand
                    && witherEssence(stand.getEquippedStack(EquipmentSlot.HEAD))) {
                targets.add(stand);
            }
        }
    }

    static boolean secretItem(ItemStack stack) {
        if (stack.isEmpty()) return false;
        if (SECRET_ITEMS.contains(SkyblockItemData.id(stack))) return true;
        String name = displayName(stack);
        if (stack.isOf(Items.PLAYER_HEAD)) {
            UUID owner = profileId(stack);
            return (owner != null && SECRET_HEADS.contains(owner))
                    || name.equalsIgnoreCase("Training Weights") || name.equalsIgnoreCase("Treasure Talisman");
        }
        return (stack.isOf(Items.SHEARS) && name.equalsIgnoreCase("Defuse Kit"))
                || (stack.getItem() instanceof SpawnEggItem
                && (name.equalsIgnoreCase("Decoy") || name.equalsIgnoreCase("Inflatable Jerry")));
    }

    static boolean witherEssence(ItemStack stack) {
        if (!stack.isOf(Items.PLAYER_HEAD)) return false;
        String id = SkyblockItemData.id(stack);
        return id.equals("ESSENCE_WITHER") || id.equals("WITHER_ESSENCE") || WITHER_ESSENCE_HEAD.equals(profileId(stack))
                || displayName(stack).equalsIgnoreCase("Wither Essence");
    }

    private static String displayName(ItemStack stack) {
        return Formatting.strip(stack.getName().getString()).strip();
    }

    private static UUID profileId(ItemStack stack) {
        var profile = stack.get(DataComponentTypes.PROFILE);
        return profile == null ? null : EntityAccess.profileId(profile);
    }

    private Integer glow(Entity entity) {
        if (!targets.contains(entity) || !DungeonContext.active()) return null;
        var settings = ClientConfig.configuration().dungeons.scoreSecrets;
        return settings.dungeonsItemSecretsDisplay ? color.resolve(settings.dungeonsItemSecretsColor) : null;
    }

    public static float itemScale(ItemEntity entity) {
        if (!INSTANCE.targets.contains(entity) || !DungeonContext.active()) return 1;
        var settings = ClientConfig.configuration().dungeons.scoreSecrets;
        return settings.dungeonsItemSecretsBig && Float.isFinite(settings.dungeonsScaleItemDrop)
                ? Math.clamp(settings.dungeonsScaleItemDrop, 0.1F, 5F) : 1;
    }

    private void clear() {
        targets.clear();
        ticksUntilScan = 0;
    }
}
