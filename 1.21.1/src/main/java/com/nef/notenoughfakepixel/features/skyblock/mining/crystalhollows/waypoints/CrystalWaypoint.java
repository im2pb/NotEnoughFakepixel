package com.nef.notenoughfakepixel.features.skyblock.mining.crystalhollows.waypoints;

import net.minecraft.util.Formatting;
import net.minecraft.util.StringHelper;

import java.math.BigDecimal;
import java.util.Locale;
import java.util.UUID;
import java.util.regex.Pattern;

record CrystalWaypoint(String id, String name, double x, double y, double z,
                       boolean temporary, Integer colorRgb, boolean toggled) {
    private static final Pattern DECIMAL = Pattern.compile("[+-]?(?:[0-9]+(?:[.,][0-9]+)?|[.,][0-9]+)");
    private static final Pattern HEX_COLOR = Pattern.compile("#?[0-9a-fA-F]{6}");

    static CrystalWaypoint create(String name, double x, double y, double z, boolean temporary) {
        return new CrystalWaypoint(UUID.randomUUID().toString(), cleanName(name), x, y, z, temporary, null, true);
    }

    CrystalWaypoint withVisibility(boolean visible) {
        return new CrystalWaypoint(id, name, x, y, z, temporary, colorRgb, visible);
    }

    CrystalWaypoint withColor(Integer color) {
        return new CrystalWaypoint(id, name, x, y, z, temporary, color, toggled);
    }

    static Integer parseColor(String text) {
        String hex = text.strip();
        if (!HEX_COLOR.matcher(hex).matches()) return null;
        return 0xFF000000 | Integer.parseInt(hex, hex.startsWith("#") ? 1 : 0, hex.length(), 16);
    }

    static String hexColor(int color) {
        return String.format(Locale.ROOT, "#%06X", color & 0xFFFFFF);
    }

    boolean samePositionAndName(CrystalWaypoint other) {
        return name.equalsIgnoreCase(other.name) && x == other.x && y == other.y && z == other.z;
    }

    static String cleanName(String name) {
        return StringHelper.stripInvalidChars(Formatting.strip(name)).strip();
    }

    static double coordinate(String input) {
        String value = input.strip();
        if (!DECIMAL.matcher(value).matches()) throw new IllegalArgumentException("Enter signed decimal coordinates.");
        return Double.parseDouble(value.replace(',', '.'));
    }

    static boolean validPosition(double x, double y, double z) {
        return x >= -30_000_000 && x < 30_000_000 && y >= -20_000_000 && y < 20_000_000
                && z >= -30_000_000 && z < 30_000_000;
    }

    static String decimal(double coordinate) {
        return BigDecimal.valueOf(coordinate).stripTrailingZeros().toPlainString();
    }

    String coordinates() {
        return decimal(x) + ", " + decimal(y) + ", " + decimal(z);
    }

    String validationError() {
        if (name.isBlank()) return "Enter a waypoint name.";
        return validPosition(x, y, z) ? null : "Coordinates are outside Minecraft's world bounds.";
    }
}
