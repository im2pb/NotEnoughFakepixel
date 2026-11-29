package com.nef.notenoughfakepixel.features.skyblock.qol.itemdisplay;

import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.text.TextVisitFactory;
import net.minecraft.util.Formatting;

import java.util.BitSet;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

final class GoldenEnchants {
    private static final int ENCHANT_BLUE = Formatting.BLUE.getColorValue();
    private static final List<String> MAX_ENCHANTS = List.of(
            "Aiming IV", "Dragon Tracer V", "Angler VI", "Aqua Affinity I",
            "Bane of Arthropods VII", "Big Brain V", "Blast Protection VII", "Blessing VI",
            "Caster VI", "Cayenne V", "Chance V", "Cleave VI",
            "Counter-Strike V", "Critical VII", "Cubism VI", "Charm V",
            "Corruption V", "Delicate V", "Depth Strider III", "Divine Gift III",
            "Dragon Hunter V", "Efficiency X", "Ender Slayer VII", "Execute VI",
            "Experience IV", "Feather Falling X", "Fire Aspect III", "Fire Protection VII",
            "First Strike V", "Flame II", "Fortune IV", "Frail VI",
            "Frost Walker II", "Ferocious Mana X", "Giant Killer VII", "Growth VII",
            "Harvesting VI", "Hardened Mana X", "Impaling III", "Infinite Quiver X",
            "Knockback II", "Lethality VI", "Life Steal V", "Looting V",
            "Luck VII", "Luck of the Sea VI", "Lure VI", "Magnet VI",
            "Mana Steal III", "Mana Vampire X", "Overload V", "Piercing I",
            "Piscary VI", "Power VII", "Pristine V", "Projectile Protection VII",
            "Prosecute VI", "Protection VII", "Punch II", "Rainbow II",
            "Rejuvenate V", "Replenish I", "Respiration III", "Respite V",
            "Scavenger V", "Sharpness VII", "Silk Touch I", "Smarty Pants V",
            "Smelting Touch I", "Smite VII", "Snipe IV", "Spiked Hook VI",
            "Sugar Rush III", "Syphon V", "Smoldering V", "Strong Mana X",
            "Tabasco III", "Telekinesis I", "Thorns III", "Thunderbolt VI",
            "Thunderlord VII", "Titan Killer VII", "Triple-Strike V", "True Protection I",
            "Turbo-Cacti V", "Turbo-Cane V", "Turbo-Carrot V", "Turbo-Cocoa V",
            "Turbo-Melon V", "Turbo-Mushrooms V", "Turbo-Potato V", "Turbo-Pumpkin V",
            "Turbo-Warts V", "Turbo-Wheat V", "Vampirism VI", "Venomous VI",
            "Vicious V", "Compact X", "Cultivating X", "Expertise X",
            "Hecatomb X", "Champion X"
    );
    private static final Pattern MAX_ENCHANT = Pattern.compile("(?:^|,\\s*)("
            + MAX_ENCHANTS.stream().map(Pattern::quote).collect(Collectors.joining("|")) + ")(?=\\s*(?:,|$))");

    private GoldenEnchants() {}

    static Text colorize(Text line) {
        var matcher = MAX_ENCHANT.matcher(TextVisitFactory.removeFormattingCodes(line));
        if (!matcher.find()) return line;
        var gold = new BitSet();
        do {
            gold.set(matcher.start(1), matcher.end(1));
        } while (matcher.find());

        var output = Text.empty();
        var run = new StringBuilder();
        Style[] current = {Style.EMPTY};
        int[] offset = {0};
        boolean[] changed = {false};
        TextVisitFactory.visitFormatted(line, Style.EMPTY, (index, style, codePoint) -> {
            Style next = style;
            if (gold.get(offset[0]) && style.getColor() != null && style.getColor().getRgb() == ENCHANT_BLUE) {
                next = style.withColor(Formatting.GOLD);
                changed[0] = true;
            }
            if (!current[0].equals(next)) {
                if (!run.isEmpty()) output.append(Text.literal(run.toString()).setStyle(current[0]));
                run.setLength(0);
                current[0] = next;
            }
            run.appendCodePoint(codePoint);
            offset[0] += Character.charCount(codePoint);
            return true;
        });
        if (!changed[0]) return line;
        if (!run.isEmpty()) output.append(Text.literal(run.toString()).setStyle(current[0]));
        return output;
    }
}
