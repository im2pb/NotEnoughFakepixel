package com.nef.notenoughfakepixel.features.skyblock.dungeons;

import com.nef.notenoughfakepixel.platform.GameDataAccess;
import com.nef.notenoughfakepixel.config.ClientConfig;
import com.nef.notenoughfakepixel.config.features.QualityOfLife.ItemSalvaging;
import com.nef.notenoughfakepixel.serverdata.SkyblockData;
import com.nef.notenoughfakepixel.utils.Logger;
import com.nef.notenoughfakepixel.utils.ModSounds;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ingame.GenericContainerScreen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.screen.GenericContainerScreenHandler;
import net.minecraft.screen.slot.Slot;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

public final class SalvageProtection {
    private static final Pattern RARITY_FOOTER = Pattern.compile(
            "(?:k\\s+)?(COMMON|UNCOMMON|RARE|EPIC|LEGENDARY|MYTHIC|DIVINE|VERY SPECIAL|SPECIAL)(?:\\s+[A-Z]+)*(?:\\s+k)?");
    private static final Pattern IMPORTANT_NAME = Pattern.compile(
            "\\b(?:Wither Cloak Sword|Jerry-chine Gun|Bonzo's Staff|Bonzo's Mask|Spirit Mask|Juju Shortbow|Shadow Assassin|Tarantula)\\b");
    private static final String MENU_TITLE = "Salvage Item";

    private SalvageProtection() {}

    public static boolean blocksClick(MinecraftClient client, int syncId, int slotId) {
        if (!(client.currentScreen instanceof GenericContainerScreen screen)) return false;

        var handler = screen.getScreenHandler();
        if (handler.syncId != syncId) return false;
        Layout layout = layout(client, screen, slotId);
        if (layout == null) return false;

        var config = ClientConfig.configuration();
        boolean important = config.dungeons.general.dungeonsSalvageItemsPrevention;
        ItemSalvaging raritySettings = config.qol.itemSalvaging;
        if (!important && !rarityProtectionEnabled(raritySettings)) return false;

        for (int slot : layout.items) {
            ItemStack stack = handler.getSlot(slot).getStack();
            String reason = protectionReason(stack, important, raritySettings);
            if (reason == null) continue;

            String name = Formatting.strip(stack.getName().getString());
            Logger.feedbackError("Salvage blocked for " + name + " (" + reason + "). Remove it from the salvage slots to continue.");
            ModSounds.play(client, PositionedSoundInstance.master(SoundEvents.ENTITY_VILLAGER_NO, 1.0F));
            return true;
        }
        return false;
    }

    public static List<Text> tooltip(MinecraftClient client, HandledScreen<?> screen, Slot slot, ItemStack stack,
                                     List<Text> tooltip) {
        if (!(screen instanceof GenericContainerScreen chest) || screen != client.currentScreen || slot == null
                || slot.getStack() != stack || !stack.isOf(Items.BEACON) || layout(client, chest, slot.id) == null) {
            return tooltip;
        }

        var config = ClientConfig.configuration();
        if (!config.dungeons.general.dungeonsSalvageItemsPrevention && !rarityProtectionEnabled(config.qol.itemSalvaging)) {
            return tooltip;
        }
        var lines = new ArrayList<>(tooltip);
        lines.add(Text.empty());
        lines.add(Text.literal("[NEF] Salvage protection enabled").formatted(Formatting.AQUA));
        return lines;
    }

    private static Layout layout(MinecraftClient client, GenericContainerScreen screen, int slotId) {
        GenericContainerScreenHandler handler = screen.getScreenHandler();
        if (client.player == null || handler != client.player.currentScreenHandler || !SkyblockData.isSkyblock()
                || ((slotId != 31) && (slotId != 40))
                || !MENU_TITLE.equals(Formatting.strip(screen.getTitle().getString()).strip())) return null;

        // The current menu dispatches by slot even if the server hasn't refreshed the beacon yet.
        if (handler.getRows() == 6 && slotId == 40) return Layout.BATCH;
        if (handler.getRows() >= 4 && slotId == 31 && handler.getSlot(slotId).getStack().isOf(Items.BEACON)) {
            return Layout.SINGLE;
        }
        return null;
    }

    private static String protectionReason(ItemStack stack, boolean important, ItemSalvaging settings) {
        if (stack.isEmpty()) return null;

        Rarity rarity = rarity(stack);
        boolean coveredByRaritySwitch = switch (rarity) {
            case EPIC -> settings.salvageEpicPrevention;
            case LEGENDARY -> settings.salvageLegendaryPrevention;
            case MYTHIC -> settings.salvageMythicPrevention;
            default -> false;
        };
        if (coveredByRaritySwitch || (important && rarity.ordinal() >= Rarity.LEGENDARY.ordinal())) {
            return rarity.name().replace('_', ' ');
        }
        if (!important) return null;

        String name = Formatting.strip(stack.getName().getString());
        if (hasStars(stack) || name.indexOf('✪') >= 0) return "starred item";
        return IMPORTANT_NAME.matcher(name).find() ? "protected dungeon item" : null;
    }

    private static boolean hasStars(ItemStack stack) {
        var data = stack.get(DataComponentTypes.CUSTOM_DATA);
        if (data == null) return false;
        var root = data.copyNbt();
        return hasStarTags(GameDataAccess.compound(root, "ExtraAttributes")) || hasStarTags(root);
    }

    private static boolean hasStarTags(NbtCompound tag) {
        return GameDataAccess.integer(tag, "stars") > 0 || GameDataAccess.integer(tag, "master_stars") > 0 || GameDataAccess.integer(tag, "upgrade_level") > 0;
    }

    private static Rarity rarity(ItemStack stack) {
        var lore = stack.get(DataComponentTypes.LORE);
        if (lore != null) {
            for (Text line : lore.lines().reversed()) {
                // Recombobulated items retain the obfuscated 'k' at each end after formatting is stripped.
                var match = RARITY_FOOTER.matcher(Formatting.strip(line.getString()).strip());
                if (match.matches()) return Rarity.valueOf(match.group(1).replace(' ', '_'));
            }
        }
        return Rarity.NONE;
    }

    private static boolean rarityProtectionEnabled(ItemSalvaging settings) {
        return settings.salvageEpicPrevention || settings.salvageLegendaryPrevention || settings.salvageMythicPrevention;
    }

    private enum Layout {
        SINGLE(22),
        BATCH(10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24, 25);

        private final int[] items;

        Layout(int... items) {
            this.items = items;
        }
    }

    private enum Rarity {
        NONE, COMMON, UNCOMMON, RARE, EPIC, LEGENDARY, MYTHIC, DIVINE, SPECIAL, VERY_SPECIAL
    }
}
