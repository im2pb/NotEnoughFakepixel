package com.nef.notenoughfakepixel.features.performance;

import java.util.Locale;

public final class DungeonEntityRenderPolicy {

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

        String name = plain.toString().trim().toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
        if (name.isEmpty()) return false;

        if (name.equals("key") || name.contains("blood key") || name.contains("wither key")) return true;

        if (name.contains("superboom tnt") || name.startsWith("blessing of ")) return true;

        return name.equals("decoy")
                || name.equals("inflatable jerry")
                || name.equals("spirit leap");
    }

    public static boolean isWithinNamedMarkerRadius(double entityX, double entityY, double entityZ, double markerX, double markerY, double markerZ) {
        double dx = entityX - markerX;
        double dy = entityY - markerY;
        double dz = entityZ - markerZ;
        return dx * dx + dy * dy + dz * dz <= 6.25D;
    }

}
