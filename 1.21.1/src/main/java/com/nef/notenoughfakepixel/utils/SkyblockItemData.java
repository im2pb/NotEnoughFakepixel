package com.nef.notenoughfakepixel.utils;

import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.NbtComponent;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;

public final class SkyblockItemData {
    private SkyblockItemData() {
    }

    public static String id(ItemStack stack) {
        return id(stack.get(DataComponentTypes.CUSTOM_DATA));
    }

    public static boolean isAspect(String id) {
        return "ASPECT_OF_THE_END".equals(id) || "ASPECT_OF_THE_VOID".equals(id);
    }

    public static String id(NbtComponent customData) {
        return attribute(customData, "id");
    }

    public static String modifier(ItemStack stack) {
        return attribute(stack.get(DataComponentTypes.CUSTOM_DATA), "modifier");
    }

    private static String attribute(NbtComponent customData, String key) {
        if (customData == null) return "";

        NbtCompound nbt = customData.copyNbt();
        String value = nbt.getCompound("ExtraAttributes").getString(key);
        return value.isEmpty() ? nbt.getString(key) : value;
    }
}
