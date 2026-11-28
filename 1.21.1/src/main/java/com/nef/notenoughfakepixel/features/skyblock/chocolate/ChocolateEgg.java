package com.nef.notenoughfakepixel.features.skyblock.chocolate;

import com.nef.notenoughfakepixel.utils.SkullTextures;
import net.minecraft.util.Formatting;

import java.util.Locale;
import java.util.regex.Pattern;

enum ChocolateEgg {
    BREAKFAST("Breakfast", Formatting.GOLD, "a49333d85b8a315d0336eb2df37d8a714ca24c51b8c6074f1b5b927deb516c24"),
    LUNCH("Lunch", Formatting.BLUE, "7ae6d2d31d8167bcaf95293b68a4acd872d66e751db5a34f2cbc6766a0356d0a"),
    DINNER("Dinner", Formatting.GREEN, "b2cd5df9d7f1fa8341fcce2f3c118e2f517e4d2d99df2c51d61d93ed7f83e13");

    private static final String HUNT = "HOPPITY'S HUNT\\s+";
    private static final String EGG = "Chocolate (Breakfast|Lunch|Dinner) Egg";
    private static final Pattern SPAWN = Pattern.compile(HUNT + "A " + EGG + " has appeared!");
    private static final Pattern FOUND = Pattern.compile(HUNT + "You found a " + EGG + "(?: .+)?!");
    private static final Pattern ALREADY_COLLECTED =
            Pattern.compile("You have already collected this " + EGG + "! Try again when it respawns!");
    private static final ChocolateEgg[] TYPES = values();

    private final String label;
    private final Formatting color;
    private final String textureAddress;

    ChocolateEgg(String meal, Formatting color, String texture) {
        label = "Chocolate " + meal + " Egg";
        this.color = color;
        textureAddress = "textures.minecraft.net/texture/" + texture;
    }

    String label() {
        return label;
    }

    Formatting color() {
        return color;
    }

    static ChocolateEgg spawned(String line) {
        return fromMessage(SPAWN, line);
    }

    static ChocolateEgg collected(String line) {
        ChocolateEgg egg = fromMessage(FOUND, line);
        return egg != null ? egg : fromMessage(ALREADY_COLLECTED, line);
    }

    static ChocolateEgg fromTexture(String value) {
        String url = SkullTextures.skinUrl(value);
        for (ChocolateEgg type : TYPES) {
            if (SkullTextures.matches(url, type.textureAddress)) return type;
        }
        return null;
    }

    private static ChocolateEgg fromMessage(Pattern pattern, String line) {
        var match = pattern.matcher(line);
        return match.matches() ? valueOf(match.group(1).toUpperCase(Locale.ROOT)) : null;
    }
}
