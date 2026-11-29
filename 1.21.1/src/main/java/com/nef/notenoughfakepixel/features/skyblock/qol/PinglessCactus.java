package com.nef.notenoughfakepixel.features.skyblock.qol;

import com.nef.notenoughfakepixel.config.ClientConfig;
import com.nef.notenoughfakepixel.serverdata.SkyblockData;
import com.nef.notenoughfakepixel.utils.SkyblockItemData;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.item.ItemStack;

public final class PinglessCactus {
    private PinglessCactus() {}

    public static boolean predictsBreak(BlockState state, ItemStack held) {
        return state.isOf(Blocks.CACTUS) && SkyblockData.isSkyblock()
                && ClientConfig.configuration().qol.pinglessCactus.enabled
                && "CACTUS_KNIFE".equals(SkyblockItemData.id(held));
    }
}
