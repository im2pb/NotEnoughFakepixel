package com.nef.notenoughfakepixel.features.skyblock.qol.itemdisplay;

import com.nef.notenoughfakepixel.platform.GameDataAccess;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

enum StackingEnchant {
    CULTIVATING("Cultivating", 1_000, 4_000, 20_000, 75_000, 200_000, 1_200_000, 3_500_000, 15_000_000, 80_000_000),
    COMPACT("Compact", 100, 400, 1_000, 3_500, 10_000, 35_000, 100_000, 350_000, 500_000),
    EXPERTISE("Expertise", 50, 50, 150, 250, 500, 1_500, 3_000, 4_500, 5_000),
    CHAMPION("Champion", 50_000, 50_000, 150_000, 250_000, 500_000, 500_000, 500_000, 500_000, 500_000),
    TOXOPHILITE("Toxophilite", 50_000, 50_000, 150_000, 250_000, 500_000, 500_000, 500_000, 500_000, 500_000);

    private static final String COUNTER = "stacking_enchant_counter";
    private static final List<String> LEVELS = List.of("I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X");
    private static final StackingEnchant[] ENCHANTS = values();
    private final String display;
    private final int[] thresholds;
    private final Pattern loreLine;

    StackingEnchant(String display, int... thresholds) {
        this.display = display;
        this.thresholds = thresholds;
        loreLine = Pattern.compile("(?:^|,\\s*)" + display + " ([IVX]+)(?=\\s*(?:,|$))", Pattern.CASE_INSENSITIVE);
    }

    static Text tooltip(ItemStack stack, NbtCompound attributes) {
        if (stack.isOf(Items.ENCHANTED_BOOK)) return null;
        int counter = GameDataAccess.integer(attributes, COUNTER);
        if (counter < 0) return null;

        var enchants = GameDataAccess.compound(attributes, "enchantments");
        for (StackingEnchant enchant : ENCHANTS) {
            int level = GameDataAccess.integer(enchants, enchant.name().toLowerCase(Locale.ROOT));
            if (level == 0) level = GameDataAccess.integer(enchants, enchant.name());
            if (level > 0) return enchant.progress(level, counter);
        }
        if (!GameDataAccess.hasNumber(attributes, COUNTER)) return null;

        var lore = stack.get(DataComponentTypes.LORE);
        if (lore == null) return null;
        for (Text line : lore.lines()) {
            String plain = Formatting.strip(line.getString()).strip();
            for (StackingEnchant enchant : ENCHANTS) {
                var match = enchant.loreLine.matcher(plain);
                if (!match.find()) continue;
                int level = LEVELS.indexOf(match.group(1).toUpperCase(Locale.ROOT)) + 1;
                if (level > 0) return enchant.progress(level, counter);
            }
        }
        return null;
    }

    private Text progress(int level, int counter) {
        var line = Text.empty().append(Text.literal(display + ": ").formatted(Formatting.GOLD, Formatting.BOLD))
                .append(Text.literal(String.format(Locale.ROOT, "%,d", counter)).formatted(Formatting.YELLOW));
        if (level > thresholds.length) return line.append(Text.literal(" (MAX LEVEL)").formatted(Formatting.GRAY));

        // Fakepixel resets the counter on each tier upgrade.
        int goal = thresholds[level - 1];
        return line.append(Text.literal(" (Next level at ").formatted(Formatting.GRAY))
                .append(Text.literal(String.format(Locale.ROOT, "%,d", goal)).formatted(Formatting.GREEN))
                .append(Text.literal(")").formatted(Formatting.GRAY));
    }
}
