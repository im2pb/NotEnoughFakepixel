package com.nef.notenoughfakepixel.features.skyblock.qol.customaliases;

import com.nef.notenoughfakepixel.features.skyblock.dungeons.DungeonContext;
import com.nef.notenoughfakepixel.serverdata.SkyblockData;

import java.util.Locale;

record Alias(String location, String command, String alias, boolean toggled, int key, Integer glfwKey) {
    static final int MAX_COMMAND_LENGTH = 256;

    Scope scope() {
        for (Scope scope : Scope.values()) {
            if (scope.label().equalsIgnoreCase(location)) return scope;
        }
        return Scope.ANYWHERE;
    }

    String name() {
        return withoutSlash(alias).toLowerCase(Locale.ROOT);
    }

    String target() {
        return withoutSlash(command);
    }

    int boundKey() {
        return glfwKey == null ? LegacyAliasKeys.toGlfw(key) : glfwKey;
    }

    Alias withEnabled(boolean enabled) {
        return new Alias(location, command, alias, enabled, key, glfwKey);
    }

    static String withoutSlash(String text) {
        if (text == null) return "";
        String stripped = text.strip();
        return stripped.startsWith("/") ? stripped.substring(1).strip() : stripped;
    }

    enum Scope {
        ANYWHERE("Anywhere"), SKYBLOCK("Skyblock"), DUNGEONS("Dungeons");

        private final String label;

        Scope(String label) {
            this.label = label;
        }

        String label() {
            return label;
        }

        boolean active() {
            return switch (this) {
                case ANYWHERE -> true;
                case SKYBLOCK -> SkyblockData.isSkyblock();
                case DUNGEONS -> DungeonContext.active();
            };
        }
    }
}
