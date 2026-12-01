package com.nef.notenoughfakepixel.features.skyblock.dungeons;

public final class DungeonPhaseDetector {

    public enum Signal {
        NONE,
        BLOOD_OPEN,
        BLOOD_CLEAR,
        BOSS_START,
        EXTRA_STATS
    }

    private DungeonPhaseDetector() {}

    public static Signal detect(String message) {
        if (message.endsWith(" ✍")) message = message.substring(0, message.length() - 2).trim();
        if (message.endsWith(" [COPY]")) message = message.substring(0, message.length() - 7).trim();
        if (message.equals("The BLOOD DOOR has been opened!") || message.equals("A shiver runs down your spine...")) {
            return Signal.BLOOD_OPEN;
        }
        if (message.equals("> EXTRA STATS <")) return Signal.EXTRA_STATS;

        if (message.startsWith("[BOSS] The Watcher:")) {
            return message.endsWith("You have proven yourself. You may pass.") ? Signal.BLOOD_CLEAR : Signal.BLOOD_OPEN;
        }

        if (message.startsWith("[BOSS] ")) return Signal.BOSS_START;
        return Signal.NONE;
    }
}
