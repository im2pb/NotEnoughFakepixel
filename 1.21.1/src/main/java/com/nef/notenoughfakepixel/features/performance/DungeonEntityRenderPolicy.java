package com.nef.notenoughfakepixel.features.performance;

import java.util.Locale;
import java.util.regex.Pattern;

public final class DungeonEntityRenderPolicy {

    private static final Pattern WHITESPACE = Pattern.compile("\\s+");

    private DungeonEntityRenderPolicy() { }

    public static boolean mustAlwaysRenderNamedDungeonMarker(String formattedName) {
        if (formattedName == null || formattedName.isEmpty()) return false;

        StringBuilder plain = new StringBuilder(formattedName.length());
        for (int i = 0; i < formattedName.length(); i++) {
            char c = formattedName.charAt(i);
            if (c == '\u00a7' && i + 1 < formattedName.length()) {
                i++; // Ignore the Minecraft formatting code itself.
                continue;
            }
            plain.append(c);
        }

        String name = WHITESPACE.matcher(plain.toString().strip().toLowerCase(Locale.ROOT)).replaceAll(" ");
        if (name.isEmpty()) return false;

        if (name.equals("key") || name.contains("blood key") || name.contains("wither key")) return true;

        if (name.contains("superboom tnt") || name.startsWith("blessing of ")
                || name.contains("terminal") || name.contains("device") || name.contains("lever")
                || name.contains("the watcher") || name.contains("fairy")) return true;

        return name.equals("decoy")
                || name.equals("inflatable jerry")
                || name.equals("spirit leap");
    }
}
