package com.nef.notenoughfakepixel.features.skyblock.qol.itemdisplay;

import com.nef.notenoughfakepixel.config.ClientConfig;
import com.nef.notenoughfakepixel.serverdata.SkyblockData;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.text.TextVisitFactory;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;

import java.util.regex.Pattern;

public enum SkyblockRarity {
    COMMON(Formatting.WHITE), UNCOMMON(Formatting.GREEN), RARE(Formatting.BLUE), EPIC(Formatting.DARK_PURPLE),
    LEGENDARY(Formatting.GOLD), MYTHIC(Formatting.LIGHT_PURPLE), DIVINE(Formatting.AQUA), SUPREME(Formatting.DARK_RED),
    SPECIAL(Formatting.RED), VERY_SPECIAL(Formatting.RED);

    // The GUI shader multiplies the rarity color by a white mask with the legacy texture's alpha.
    public static final Identifier BACKGROUND = Identifier.of("notenoughfakepixel", "skyblock/textures/gui/rarity.png");
    private static final Pattern FOOTER = Pattern.compile(
            "(?:[ak]\\s+)?(VERY SPECIAL|COMMON|UNCOMMON|RARE|EPIC|LEGENDARY|MYTHIC|DIVINE|SUPREME|SPECIAL)"
                    + "(?:\\s+[A-Z][A-Z'-]*)*(?:\\s+[ak])?");
    private static final Pattern PET_NAME = Pattern.compile("^\\[Lvl \\d+]\\s+\\S");
    private static final SkyblockRarity[] RARITIES = values();
    private final int rgb;

    SkyblockRarity(Formatting color) {
        rgb = color.getColorValue();
    }

    public static int backgroundColor(ItemStack stack) {
        if (stack.isEmpty() || !SkyblockData.isSkyblock()) return 0;
        var settings = ClientConfig.configuration().qol.visualTweaks;
        int alpha = Math.round(Math.clamp(settings.qolItemRarityOpacity, 0f, 1f) * 255f);
        if (!settings.qolItemRarity || alpha == 0) return 0;
        SkyblockRarity rarity = of(stack);
        return rarity == null ? 0 : (alpha << 24) | rarity.rgb;
    }

    public static SkyblockRarity of(ItemStack stack) {
        var lore = stack.get(DataComponentTypes.LORE);
        if (lore != null) {
            for (Text line : lore.lines().reversed()) {
                SkyblockRarity rarity = fromFooter(line);
                if (rarity != null) return rarity;
            }
        }
        Text name = stack.get(DataComponentTypes.CUSTOM_NAME);
        return name == null ? null : fromPetName(name);
    }

    static SkyblockRarity fromFooter(Text text) {
        var match = FOOTER.matcher(Formatting.strip(text.getString()).strip());
        return match.matches() ? valueOf(match.group(1).replace(' ', '_')) : null;
    }

    private static SkyblockRarity fromPetName(Text name) {
        if (!PET_NAME.matcher(Formatting.strip(name.getString()).strip()).find()) return null;
        boolean[] afterLevel = {false};
        SkyblockRarity[] rarity = {null};
        TextVisitFactory.visitFormatted(name, Style.EMPTY, (index, style, codePoint) -> {
            if (!afterLevel[0]) {
                afterLevel[0] = codePoint == ']';
                return true;
            }
            if (Character.isSpaceChar(codePoint) || Character.isWhitespace(codePoint)) return true;
            var color = style.getColor();
            if (color != null) {
                for (SkyblockRarity candidate : RARITIES) {
                    if (color.getRgb() == candidate.rgb) {
                        rarity[0] = candidate;
                        break;
                    }
                }
            }
            return false;
        });
        return rarity[0];
    }
}
