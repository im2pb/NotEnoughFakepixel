package com.nef.notenoughfakepixel.features.skyblock.qol;

import com.nef.notenoughfakepixel.config.ClientConfig;
import com.nef.notenoughfakepixel.serverdata.SkyblockData;
import com.nef.notenoughfakepixel.utils.SkyblockItemData;
import net.minecraft.block.FlowerBlock;
import net.minecraft.block.TallFlowerBlock;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.Formatting;

import java.util.Locale;
import java.util.Set;

public final class BlockPlacingItems {
    private static final Set<String> ITEM_IDS = Set.of("FLOWER_OF_TRUTH", "BAT_WAND", "BOUQUET_OF_LIES",
            "SUPERBOOM_TNT", "INFINITE_SUPERBOOM_TNT", "WEIRD_TUBA");

    private BlockPlacingItems() {}

    public static boolean preventsPlacement(ItemStack stack) {
        return stack.getItem() instanceof BlockItem && SkyblockData.isSkyblock()
                && ClientConfig.configuration().qol.qolBlockPlacingItems && isAbilityItem(stack);
    }

    static boolean isAbilityItem(ItemStack stack) {
        String id = SkyblockItemData.id(stack);
        if (!id.isEmpty()) return ITEM_IDS.contains(id);
        if (!stack.contains(DataComponentTypes.CUSTOM_NAME)) return false;

        String name = Formatting.strip(stack.getName().getString()).toLowerCase(Locale.ROOT);
        if (stack.isOf(Items.TNT)) return name.contains("superboom tnt") || name.contains("infinityboom tnt");
        if (stack.isOf(Items.HOPPER)) return name.contains("weird tuba");
        return stack.getItem() instanceof BlockItem item && (item.getBlock() instanceof FlowerBlock
                || item.getBlock() instanceof TallFlowerBlock) && (name.contains("flower of truth")
                || name.contains("spirit sceptre") || name.contains("bouquet of lies"));
    }
}
