package com.nef.notenoughfakepixel.features.skyblock.qol.itemdisplay;

import com.nef.notenoughfakepixel.config.ClientConfig;
import com.nef.notenoughfakepixel.serverdata.SkyblockData;
import com.nef.notenoughfakepixel.utils.SkyblockItemData;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

public final class ItemTooltipDetails {
    private static final String ADMIN_ORIGIN = "ALL_ITEMS_GUI_ACTOR";

    private ItemTooltipDetails() {}

    public static List<Text> decorate(ItemStack stack, List<Text> tooltip) {
        if (stack.isEmpty() || tooltip.isEmpty() || !SkyblockData.isSkyblock()) return tooltip;
        var config = ClientConfig.configuration().qol;
        boolean gold = config.visualTweaks.qolGoldenEnchants;
        boolean showAdmin = config.itemTooltipSettings.qolShowAdminTag && !SkyblockData.sandbox();
        boolean showStacking = config.itemTooltipSettings.qolShowStackingCounter;
        if (!gold && !showAdmin && !showStacking) return tooltip;

        var updated = new ArrayList<>(tooltip);
        if (gold) {
            for (int i = 1; i < updated.size(); i++) updated.set(i, GoldenEnchants.colorize(updated.get(i)));
        }
        if (!showAdmin && !showStacking) return updated;

        var attributes = SkyblockItemData.attributes(stack);
        if (attributes == null) return updated;
        String id = attributes.getString("id", "");
        if (id.isBlank()) id = SkyblockItemData.id(stack);
        if (id.isBlank()) return updated;

        int insertAt = footerIndex(updated);
        if (showStacking) {
            Text progress = StackingEnchant.tooltip(stack, attributes);
            if (progress != null) updated.add(insertAt++, progress);
        }
        if (showAdmin && updated.stream().noneMatch(line -> line.getString().contains("ADMIN ITEM"))) {
            AdminTag admin = adminTag(id, attributes);
            if (admin != null) updated.add(insertAt, admin.text());
        }
        return updated;
    }

    private static int footerIndex(List<Text> tooltip) {
        for (int index = tooltip.size() - 1; index > 0; index--) {
            if (SkyblockRarity.fromFooter(tooltip.get(index)) != null) return index;
        }
        return tooltip.size();
    }

    static AdminTag adminTag(String id, NbtCompound attributes) {
        String origin = attributes.getString("origin", "");
        int actorPosition = origin.indexOf(ADMIN_ORIGIN);
        String actor = actorPosition == -1 ? "" : origin.substring(actorPosition + ADMIN_ORIGIN.length()).replaceFirst("^_", "");
        if (id.equals("CUSTOM_ITEM")) return new AdminTag("Custom Item", actor);
        if (id.contains("PET_CUSTOM")) return new AdminTag("Custom Pet", actor);
        if (actorPosition >= 0) return new AdminTag("", actor);
        if (origin.toLowerCase(Locale.ROOT).contains("random")) return new AdminTag("Gambled item", "");
        if (outsideRange(attributes, "candy", 10)) return new AdminTag("Candies", "");
        if (outsideRange(attributes, "stars", 5)) return new AdminTag("Stars", "");
        if (outsideRange(attributes, "master_stars", 5)) return new AdminTag("Master Stars", "");
        if (outsideRange(attributes, "bid", 10)) return new AdminTag("Edited tags", "");
        if ((attributes.get("timestamp") instanceof net.minecraft.nbt.AbstractNbtNumber) && attributes.getLong("timestamp", 0) < 1_640_995_200L) {
            return new AdminTag("Invalid date", "");
        }

        var enchants = attributes.getCompoundOrEmpty("enchantments");
        for (String enchant : enchants.getKeys()) {
            if (outsideRange(enchants, enchant, 10)) {
                String display = Arrays.stream(enchant.toLowerCase(Locale.ROOT).split("_+"))
                        .filter(part -> !part.isEmpty())
                        .map(part -> Character.toUpperCase(part.charAt(0)) + part.substring(1))
                        .collect(Collectors.joining(" "));
                return new AdminTag(display + " " + enchants.getInt(enchant, 0), "");
            }
        }
        return attributes.getDouble("exp", 0) > 1.5E9 ? new AdminTag("Leveled up", "") : null;
    }

    private static boolean outsideRange(NbtCompound attributes, String key, int limit) {
        if (!(attributes.get(key) instanceof net.minecraft.nbt.AbstractNbtNumber)) return false;
        int value = attributes.getInt(key, 0);
        return value < 0 || value > limit;
    }

    record AdminTag(String reason, String actor) {
        Text text() {
            var text = Text.literal("⚠ ADMIN ITEM ⚠").formatted(Formatting.RED, Formatting.BOLD);
            var line = Text.empty().append(text);
            if (!actor.isEmpty()) line.append(Text.literal(" (").formatted(Formatting.GRAY))
                    .append(Text.literal(actor).formatted(Formatting.RED))
                    .append(Text.literal(")").formatted(Formatting.GRAY));
            if (!reason.isEmpty()) line.append(Text.literal(" - (" + reason + ")").formatted(Formatting.DARK_GRAY));
            return line;
        }
    }
}
