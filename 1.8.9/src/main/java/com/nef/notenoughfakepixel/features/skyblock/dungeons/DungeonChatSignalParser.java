package com.nef.notenoughfakepixel.features.skyblock.dungeons;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class DungeonChatSignalParser {
    private static final Pattern CLEAR_TIME = Pattern.compile(
            "^Defeated\\s+.+?\\s+in\\s+(?=\\d)(?:(\\d{1,2})h\\s*)?(?:(\\d{1,2})m\\s*)?(?:(\\d{1,2})s)?[.!]?$");

    private DungeonChatSignalParser() {}

    public static long parseClearTime(String message) {
        Matcher match = CLEAR_TIME.matcher(message);
        if (!match.matches()) return -1;
        long hours = match.group(1) == null ? 0 : Integer.parseInt(match.group(1));
        long minutes = match.group(2) == null ? 0 : Integer.parseInt(match.group(2));
        long seconds = match.group(3) == null ? 0 : Integer.parseInt(match.group(3));
        if (minutes > 59 || seconds > 59) return -1;
        return ((hours * 60 + minutes) * 60 + seconds) * 1000;
    }
}
