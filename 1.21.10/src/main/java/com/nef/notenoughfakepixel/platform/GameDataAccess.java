package com.nef.notenoughfakepixel.platform;

import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.AbstractNbtNumber;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.DyeColor;
import net.minecraft.util.Identifier;

public final class GameDataAccess {
    private GameDataAccess() {}

    public static Identifier soundId(SoundEvent sound) {
        return sound.id();
    }

    public static DyeColor dyeByName(String name) {
        return DyeColor.byId(name, null);
    }

    public static DyeColor dyeByIndex(int index) {
        return DyeColor.byIndex(index);
    }

    public static String dyeName(DyeColor dye) {
        return dye.asString();
    }

    public static NbtCompound compound(NbtCompound nbt, String key) {
        return nbt.getCompoundOrEmpty(key);
    }

    public static int integer(NbtCompound nbt, String key) {
        return nbt.getInt(key, 0);
    }

    public static boolean hasNumber(NbtCompound nbt, String key) {
        return nbt.get(key) instanceof AbstractNbtNumber;
    }
}
