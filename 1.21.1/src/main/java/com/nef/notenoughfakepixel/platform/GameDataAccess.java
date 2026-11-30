package com.nef.notenoughfakepixel.platform;

import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.DyeColor;
import net.minecraft.util.Identifier;

public final class GameDataAccess {
    private GameDataAccess() {}

    public static Identifier soundId(SoundEvent sound) {
        return sound.getId();
    }

    public static DyeColor dyeByName(String name) {
        return DyeColor.byName(name, null);
    }

    public static DyeColor dyeByIndex(int index) {
        return DyeColor.byId(index);
    }

    public static String dyeName(DyeColor dye) {
        return dye.getName();
    }

    public static NbtCompound compound(NbtCompound nbt, String key) {
        return nbt.getCompound(key);
    }

    public static int integer(NbtCompound nbt, String key) {
        return nbt.getInt(key);
    }

    public static boolean hasNumber(NbtCompound nbt, String key) {
        return nbt.contains(key, NbtElement.NUMBER_TYPE);
    }
}
