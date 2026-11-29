package com.nef.notenoughfakepixel.features.skyblock.mining.crystalhollows.waypoints.gui;

import net.minecraft.client.gui.Gui;

import java.math.BigDecimal;
import java.util.Locale;
import java.util.regex.Pattern;

final class WaypointGuiStyle {
    static final int PANEL = 0xFA151F2A;
    static final int WELL = 0xFF101820;
    static final int ROW = 0xFF1D2A36;
    static final int HOVER = 0xFF283C4B;
    static final int BORDER = 0xFF405666;
    static final int ACCENT = 0xFF80E4DA;
    static final int WHITE = 0xFFF4F8FC;
    static final int GRAY = 0xFFAABBC9;
    static final int RED = 0xFFFF9191;

    private static final Pattern HEX = Pattern.compile("#?[0-9a-fA-F]{6}");

    private WaypointGuiStyle() {}

    static void panel(int screenWidth, int screenHeight, int x, int y, int width, int height) {
        Gui.drawRect(0, 0, screenWidth, screenHeight, 0xA0000000);
        Gui.drawRect(x, y, x + width, y + height, BORDER);
        Gui.drawRect(x + 1, y + 1, x + width - 1, y + height - 1, PANEL);
        Gui.drawRect(x + 1, y + 1, x + width - 1, y + 3, ACCENT);
    }

    static void swatch(int x, int y, int size, int color, int border) {
        Gui.drawRect(x, y, x + size, y + size, border);
        Gui.drawRect(x + 1, y + 1, x + size - 1, y + size - 1, color | 0xFF000000);
    }

    static Integer parseColor(String text) {
        String hex = text.trim();
        if (!HEX.matcher(hex).matches()) return null;
        return 0xFF000000 | Integer.parseInt(hex.startsWith("#") ? hex.substring(1) : hex, 16);
    }

    static String hexColor(int color) {
        return String.format(Locale.ROOT, "#%06X", color & 0xFFFFFF);
    }

    static String coordinate(double coordinate) {
        return Double.isFinite(coordinate) ? BigDecimal.valueOf(coordinate).stripTrailingZeros().toPlainString()
                : Double.toString(coordinate);
    }
}
