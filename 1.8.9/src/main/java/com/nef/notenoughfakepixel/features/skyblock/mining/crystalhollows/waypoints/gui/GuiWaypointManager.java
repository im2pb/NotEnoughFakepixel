package com.nef.notenoughfakepixel.features.skyblock.mining.crystalhollows.waypoints.gui;

import com.nef.notenoughfakepixel.config.gui.Config;
import com.nef.notenoughfakepixel.features.skyblock.mining.crystalhollows.waypoints.ChWaypoint;
import com.nef.notenoughfakepixel.features.skyblock.mining.crystalhollows.waypoints.CrystalWaypoints;
import com.nef.notenoughfakepixel.utils.ColorUtils;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.gui.GuiYesNo;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.MathHelper;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

import static com.nef.notenoughfakepixel.features.skyblock.mining.crystalhollows.waypoints.gui.WaypointGuiStyle.*;

public class GuiWaypointManager extends GuiScreen {
    private static final int LIST_TOP = 65;
    private static final int ROW_HEIGHT = 44;
    private static final int EDIT = 0;
    private static final int COPY = 1;
    private static final int SHARE = 2;
    private static final int TOGGLE = 3;
    private static final int DELETE = 4;

    private final CrystalWaypoints store = CrystalWaypoints.getInstance();
    private final List<WaypointRow> rows = new ArrayList<>();
    private List<ChWaypoint> filtered;
    private GuiTextField search;
    private GuiButton clearTemporary;
    private String query = "";
    private String status = "";
    private int left;
    private int panelWidth;
    private int visibleRows;
    private int firstRow;
    private int total;

    @Override
    public void initGui() {
        Keyboard.enableRepeatEvents(true);
        panelWidth = Math.min(540, width - 24);
        left = (width - panelWidth) / 2;
        visibleRows = Math.max(1, (listBottom() - LIST_TOP - 8) / ROW_HEIGHT);
        search = new GuiTextField(0, fontRendererObj, left + 12, 39, panelWidth - 24, 20);
        search.setMaxStringLength(256);
        search.setText(query);
        int buttonWidth = (panelWidth - 36) / 3;
        int y = height - 36;
        buttonList.add(new GuiButton(0, left + 12, y, buttonWidth, 20, "Add Waypoint"));
        clearTemporary = new GuiButton(1, left + 18 + buttonWidth, y, buttonWidth, 20, "Clear Temp");
        buttonList.add(clearTemporary);
        buttonList.add(new GuiButton(2, left + panelWidth - 12 - buttonWidth, y, buttonWidth, 20, "Done"));
        refreshEntries();
    }

    private void refreshEntries() {
        List<ChWaypoint> entries = store.getAll();
        total = entries.size();
        String match = query.trim().toLowerCase(Locale.ROOT);
        filtered = entries.stream().filter(entry -> entry.name.toLowerCase(Locale.ROOT).contains(match))
                .collect(Collectors.toList());
        clearTemporary.enabled = entries.stream().anyMatch(ChWaypoint::isTemporarySafe);
        scrollTo(firstRow);
    }

    private void scrollTo(int row) {
        firstRow = MathHelper.clamp_int(row, 0, Math.max(0, filtered.size() - visibleRows));
        rows.clear();
        int rowWidth = panelWidth - 44;
        for (int i = firstRow; i < Math.min(filtered.size(), firstRow + visibleRows); i++) {
            rows.add(new WaypointRow(filtered.get(i), left + 16, LIST_TOP + 4 + (i - firstRow) * ROW_HEIGHT, rowWidth));
        }
    }

    private int listBottom() {
        return height - 55;
    }

    private int scrollbarX() {
        return left + panelWidth - 19;
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        panel(width, height, left, 8, panelWidth, height - 16);
        fontRendererObj.drawStringWithShadow("Crystal Hollows Waypoints", left + 12, 20, ACCENT);
        String tally = filtered.size() == total ? total + " waypoints" : filtered.size() + " / " + total;
        fontRendererObj.drawStringWithShadow(tally, left + panelWidth - 12 - fontRendererObj.getStringWidth(tally), 20, GRAY);
        search.drawTextBox();
        if (query.isEmpty() && !search.isFocused()) {
            fontRendererObj.drawStringWithShadow("Search by name", left + 16, 45, GRAY);
        }

        drawRect(left + 12, LIST_TOP, left + panelWidth - 12, listBottom(), BORDER);
        drawRect(left + 13, LIST_TOP + 1, left + panelWidth - 13, listBottom() - 1, WELL);
        if (rows.isEmpty()) {
            drawCenteredString(fontRendererObj, total == 0 ? "No waypoints saved." : "No matching waypoints.",
                    width / 2, (LIST_TOP + listBottom()) / 2 - 4, GRAY);
        } else {
            int defaultColor = ColorUtils.getColor(Config.feature.mining.waypointSettings.crystalWaypointColor).getRGB();
            for (WaypointRow row : rows) row.draw(mouseX, mouseY, defaultColor);
        }
        if (filtered.size() > visibleRows) {
            int trackHeight = listBottom() - LIST_TOP - 8;
            int thumbHeight = Math.max(8, trackHeight * visibleRows / filtered.size());
            int thumbY = LIST_TOP + 4 + (trackHeight - thumbHeight) * firstRow / (filtered.size() - visibleRows);
            drawRect(scrollbarX(), thumbY, scrollbarX() + 4, thumbY + thumbHeight, ACCENT);
        }
        fontRendererObj.drawStringWithShadow(fontRendererObj.trimStringToWidth(status, panelWidth - 24),
                left + 12, height - 50, ACCENT);
        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    @Override
    protected void actionPerformed(GuiButton button) {
        switch (button.id) {
            case 0:
                mc.displayGuiScreen(new GuiWaypointCreate(this, null));
                break;
            case 1:
                mc.displayGuiScreen(new GuiYesNo((confirmed, id) -> {
                    if (confirmed) {
                        store.removeAllTemp();
                        store.saveIfDirty();
                        status = "Temporary waypoints cleared.";
                    }
                    mc.displayGuiScreen(this);
                }, "Clear temporary waypoints?", "All temporary waypoints will be deleted from your save.", 1));
                break;
            case 2:
                mc.displayGuiScreen(null);
                break;
        }
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) throws IOException {
        if (search.textboxKeyTyped(typedChar, keyCode)) {
            if (!query.equals(search.getText())) {
                query = search.getText();
                firstRow = 0;
                refreshEntries();
            }
        } else if (keyCode == Keyboard.KEY_PRIOR || keyCode == Keyboard.KEY_NEXT) {
            scrollTo(firstRow + (keyCode == Keyboard.KEY_PRIOR ? -visibleRows : visibleRows));
        } else {
            super.keyTyped(typedChar, keyCode);
        }
    }

    @Override
    public void handleMouseInput() throws IOException {
        super.handleMouseInput();
        int wheel = Mouse.getEventDWheel();
        if (wheel == 0) return;
        int mouseX = Mouse.getEventX() * width / mc.displayWidth;
        int mouseY = height - Mouse.getEventY() * height / mc.displayHeight - 1;
        if (mouseX >= left + 12 && mouseX < left + panelWidth - 12 && mouseY >= LIST_TOP && mouseY < listBottom()) {
            scrollTo(firstRow + (wheel > 0 ? -1 : 1));
        }
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
        search.mouseClicked(mouseX, mouseY, mouseButton);
        if (mouseButton == 0 && mouseY >= LIST_TOP && mouseY < listBottom()) {
            if (mouseX >= scrollbarX() - 2 && mouseX < scrollbarX() + 6 && filtered.size() > visibleRows) {
                int row = Math.round((mouseY - LIST_TOP) * (filtered.size() - visibleRows) / (float) (listBottom() - LIST_TOP));
                scrollTo(row);
                return;
            }
            for (WaypointRow row : rows) {
                if (row.click(mouseX, mouseY)) return;
            }
        }
        super.mouseClicked(mouseX, mouseY, mouseButton);
    }

    @Override
    public void updateScreen() {
        search.updateCursorCounter();
    }

    @Override
    public void onGuiClosed() {
        Keyboard.enableRepeatEvents(false);
        store.saveIfDirty();
    }

    private void rowAction(int action, ChWaypoint entry) {
        switch (action) {
            case EDIT:
                mc.displayGuiScreen(new GuiWaypointCreate(this, entry));
                break;
            case COPY:
                setClipboardString("x" + coordinate(entry.x).replace('.', ',') + ", y"
                        + coordinate(entry.y).replace('.', ',') + ", z" + coordinate(entry.z).replace('.', ','));
                status = "Coordinates copied.";
                break;
            case SHARE:
                if (mc.thePlayer != null) {
                    String name = EnumChatFormatting.getTextWithoutFormattingCodes(entry.name).replace(':', ';');
                    mc.thePlayer.sendChatMessage(String.format(Locale.ROOT, "CHW:%s:%.1f:%.1f:%.1f", name, entry.x, entry.y, entry.z));
                    status = "Waypoint shared.";
                }
                break;
            case TOGGLE:
                entry.setToggled(!entry.isToggledSafe());
                store.markDirty();
                store.saveIfDirty();
                refreshEntries();
                break;
            case DELETE:
                if (store.removeById(entry.id)) {
                    store.saveIfDirty();
                    refreshEntries();
                    status = "Waypoint deleted.";
                }
                break;
        }
    }

    private final class WaypointRow {
        private final ChWaypoint entry;
        private final String coordinates;
        private final String displayState;
        private final GuiButton[] actions;
        private final int x;
        private final int y;
        private final int rowWidth;

        private WaypointRow(ChWaypoint entry, int x, int y, int rowWidth) {
            this.entry = entry;
            this.x = x;
            this.y = y;
            this.rowWidth = rowWidth;
            coordinates = String.format(Locale.ROOT, "%.1f, %.1f, %.1f", entry.x, entry.y, entry.z);
            displayState = (entry.isTemporarySafe() ? "Temporary" : "Permanent") + (entry.isToggledSafe() ? "" : " \u00b7 Hidden");
            int start = x + rowWidth - 123;
            actions = new GuiButton[]{
                    new GuiButton(EDIT, start, y + 4, 33, 16, "Edit"),
                    new GuiButton(COPY, start + 37, y + 4, 34, 16, "Copy"),
                    new GuiButton(SHARE, start + 75, y + 4, 40, 16, "Share"),
                    new GuiButton(TOGGLE, start, y + 22, 53, 16, entry.isToggledSafe() ? "Hide" : "Show"),
                    new GuiButton(DELETE, start + 57, y + 22, 58, 16, "Delete")
            };
        }

        private void draw(int mouseX, int mouseY, int defaultColor) {
            boolean hovered = mouseX >= x && mouseX < x + rowWidth && mouseY >= y && mouseY < y + ROW_HEIGHT - 2;
            drawRect(x, y, x + rowWidth, y + ROW_HEIGHT - 2, hovered ? HOVER : ROW);
            Integer color = entry.getColorRgb();
            swatch(x + 7, y + 7, 10, color == null ? defaultColor : color, GRAY);
            int textWidth = Math.max(0, rowWidth - 151);
            fontRendererObj.drawStringWithShadow(fontRendererObj.trimStringToWidth(entry.name, textWidth), x + 23, y + 6,
                    entry.isToggledSafe() ? WHITE : GRAY);
            fontRendererObj.drawStringWithShadow(fontRendererObj.trimStringToWidth(coordinates, textWidth), x + 23, y + 17, GRAY);
            fontRendererObj.drawStringWithShadow(fontRendererObj.trimStringToWidth(displayState, textWidth), x + 23, y + 28,
                    entry.isTemporarySafe() && entry.isToggledSafe() ? ACCENT : GRAY);
            for (GuiButton button : actions) button.drawButton(mc, mouseX, mouseY);
        }

        private boolean click(int mouseX, int mouseY) {
            for (GuiButton button : actions) {
                if (button.mousePressed(mc, mouseX, mouseY)) {
                    button.playPressSound(mc.getSoundHandler());
                    rowAction(button.id, entry);
                    return true;
                }
            }
            return false;
        }
    }
}
