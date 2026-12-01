package com.nef.notenoughfakepixel.features.protection;

import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.StringUtils;

import java.util.Locale;
import java.util.UUID;

final class ProtectionUtils {
    private ProtectionUtils() {}

    static UUID getItemUuid(ItemStack stack) {
        if (stack == null || stack.stackSize <= 0 || !stack.hasTagCompound()) return null;
        if (!stack.getTagCompound().hasKey("ExtraAttributes", 10)) return null;
        NBTTagCompound extra = stack.getTagCompound().getCompoundTag("ExtraAttributes");
        String value = extra.hasKey("uuid", 8) ? extra.getString("uuid") : extra.hasKey("UUID", 8) ? extra.getString("UUID") : "";
        if (value.isEmpty()) return null;
        try { return UUID.fromString(value); } catch (IllegalArgumentException ignored) { return null; }
    }

    static String cleanText(String title) {
        return StringUtils.stripControlCodes(title == null ? "" : title).trim().toLowerCase(Locale.ROOT);
    }
}
