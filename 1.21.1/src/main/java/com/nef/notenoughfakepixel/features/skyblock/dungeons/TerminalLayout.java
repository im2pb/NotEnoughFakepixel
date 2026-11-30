package com.nef.notenoughfakepixel.features.skyblock.dungeons;

record TerminalLayout(float left, float top, float scale, int columns, int rows) {
    static final int CELL = 20;
    private static final int SCREEN_PADDING = 10;

    static TerminalLayout fit(int width, int height, int columns, int rows, int sideInset, int titleHeight,
                              int bottomInset, float setting, double guiScale) {
        int gridWidth = columns * CELL;
        int panelHeight = rows * CELL + titleHeight + bottomInset;
        double requested = Float.isFinite(setting) ? Math.clamp(setting, 1.0F, 5.0F) : 1.0;
        double available = Math.min((width - SCREEN_PADDING) / (double) (gridWidth + 2 * sideInset),
                (height - SCREEN_PADDING) / (double) panelHeight);
        double fitted = Math.min(requested, available);
        // Map each GUI texel to a whole number of framebuffer pixels when the panel fits.
        double pixelsPerTexel = Math.floor(fitted * guiScale + 1e-6);
        double scale = pixelsPerTexel >= 1 ? pixelsPerTexel / guiScale : Math.max(0.25, fitted);
        float left = snap((width - gridWidth * scale) / 2, guiScale);
        float top = snap((height - panelHeight * scale) / 2 + titleHeight * scale, guiScale);
        return new TerminalLayout(left, top, (float) scale, columns, rows);
    }

    int cellAt(double mouseX, double mouseY) {
        double x = (mouseX - left) / scale;
        double y = (mouseY - top) / scale;
        if (x < 0 || y < 0 || x >= columns * CELL || y >= rows * CELL) return -1;
        return ((int) y / CELL) * columns + (int) x / CELL;
    }

    private static float snap(double position, double guiScale) {
        return (float) (Math.round(position * guiScale) / guiScale);
    }
}
