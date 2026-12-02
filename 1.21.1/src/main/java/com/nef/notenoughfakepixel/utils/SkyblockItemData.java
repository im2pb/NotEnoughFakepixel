package com.nef.notenoughfakepixel.utils;

import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.NbtComponent;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;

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

    public static String attribute(ItemStack stack, String key) {
        return attribute(stack.get(DataComponentTypes.CUSTOM_DATA), key);
    }

    public static String modifier(ItemStack stack) {
        return attribute(stack.get(DataComponentTypes.CUSTOM_DATA), "modifier");
    }

    public static NbtCompound attributes(ItemStack stack) {
        var customData = stack.get(DataComponentTypes.CUSTOM_DATA);
        if (customData == null) return null;
        NbtCompound nbt = customData.copyNbt();
        return nbt.contains("ExtraAttributes", NbtElement.COMPOUND_TYPE) ? nbt.getCompound("ExtraAttributes") : nbt;
    }

    private static String attribute(NbtComponent customData, String key) {
        if (customData == null) return "";

        NbtCompound nbt = customData.copyNbt();
        String value = nbt.getCompound("ExtraAttributes").getString(key);
        return value.isEmpty() ? nbt.getString(key) : value;
    }
}
