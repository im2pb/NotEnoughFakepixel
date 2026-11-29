package com.nef.notenoughfakepixel.features.skyblock.mining.crystalhollows.waypoints.gui;

import com.nef.notenoughfakepixel.config.gui.Config;
import com.nef.notenoughfakepixel.features.skyblock.mining.crystalhollows.waypoints.ChWaypoint;
import com.nef.notenoughfakepixel.features.skyblock.mining.crystalhollows.waypoints.CrystalWaypoints;
import com.nef.notenoughfakepixel.utils.ColorUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.util.EnumChatFormatting;
import org.lwjgl.input.Keyboard;

import java.io.IOException;
import java.util.Collections;

import static com.nef.notenoughfakepixel.features.skyblock.mining.crystalhollows.waypoints.gui.WaypointGuiStyle.*;

public class GuiWaypointCreate extends GuiScreen {
    private static final int PANEL_HEIGHT = 204;
    private static final int TEMPORARY = 0;
    private static final int USE_POSITION = 1;
    private static final int USE_DEFAULT = 2;
    private static final int SAVE = 3;
    private static final int CANCEL = 4;
    private static final int PRESET_START = 5;
    private static final Preset[] PALETTE = Preset.values();

    private final GuiWaypointManager parent;
    private final ChWaypoint editing;
    private final String initialColor;
    private GuiTextField nameField;
    private GuiTextField xField;
    private GuiTextField yField;
    private GuiTextField zField;
    private GuiTextField colorField;
    private GuiTextField[] fields;
    private boolean temporary;
    private String error;
    private Integer previewColor;
    private int left;
    private int top;
    private int panelWidth;

    public GuiWaypointCreate() {
        this(null, null);
    }

    GuiWaypointCreate(GuiWaypointManager parent, ChWaypoint editing) {
        this.parent = parent;
        this.editing = editing;
        temporary = editing != null && editing.isTemporarySafe();
        initialColor = editing == null || editing.getColorRgb() == null ? "" : hexColor(editing.getColorRgb());
    }

    @Override
    public void initGui() {
        Keyboard.enableRepeatEvents(true);
        boolean initialized = fields != null;
        EntityPlayerSP player = mc.thePlayer;
        String name = initialized ? nameField.getText() : editing == null ? "" : editing.name;
        String x = initialized ? xField.getText() : coordinate(editing != null ? editing.x : player == null ? 0 : player.posX);
        String y = initialized ? yField.getText() : coordinate(editing != null ? editing.y : player == null ? 0 : player.posY);
        String z = initialized ? zField.getText() : coordinate(editing != null ? editing.z : player == null ? 0 : player.posZ);
        String color = initialized ? colorField.getText() : initialColor;
        panelWidth = Math.min(416, width - 24);
        left = (width - panelWidth) / 2;
        top = Math.max(0, (height - PANEL_HEIGHT) / 2);
        int start = left + 14;
        int formWidth = panelWidth - 28;
        int end = start + formWidth;
        int coordinateWidth = (formWidth - 12) / 3;
        nameField = field(0, name, start, top + 39, formWidth, 256);
        xField = field(1, x, start, top + 73, coordinateWidth, 256);
        yField = field(2, y, start + coordinateWidth + 6, top + 73, coordinateWidth, 256);
        zField = field(3, z, end - coordinateWidth, top + 73, coordinateWidth, 256);
        colorField = field(4, color, start + 24, top + 110, 74, 16);
        fields = new GuiTextField[]{nameField, xField, yField, zField, colorField};
        nameField.setFocused(true);

        if (editing == null) buttonList.add(new GuiButton(USE_POSITION, end - 96, top + 56, 96, 14, "Use my position"));
        buttonList.add(new GuiButton(USE_DEFAULT, start + 104, top + 110, 66, 18, "Use Default"));
        buttonList.add(new GuiButton(TEMPORARY, end - 88, top + 110, 88, 18, temporaryLabel()));
        for (int i = 0; i < PALETTE.length; i++) {
            buttonList.add(new PresetButton(PRESET_START + i, start + 22 * i, top + 136, PALETTE[i]));
        }
        buttonList.add(new GuiButton(CANCEL, start, top + 175, 78, 20, "Cancel"));
        buttonList.add(new GuiButton(SAVE, end - 104, top + 175, 104, 20, "Save Waypoint"));
    }

    private GuiTextField field(int id, String value, int x, int y, int width, int limit) {
        GuiTextField field = new GuiTextField(id, fontRendererObj, x, y, width, 18);
        field.setMaxStringLength(Math.max(limit, value.length()));
        field.setText(value);
        return field;
    }

    @Override
    protected void actionPerformed(GuiButton button) {
        switch (button.id) {
            case TEMPORARY:
                temporary = !temporary;
                button.displayString = temporaryLabel();
                break;
            case USE_POSITION:
                EntityPlayerSP player = mc.thePlayer;
                if (player != null) {
                    xField.setText(coordinate(player.posX));
                    yField.setText(coordinate(player.posY));
                    zField.setText(coordinate(player.posZ));
                    error = null;
                }
                break;
            case USE_DEFAULT:
                colorField.setText("");
                error = null;
                break;
            case SAVE:
                save();
                break;
            case CANCEL:
                close();
                break;
            default:
                colorField.setText(hexColor(PALETTE[button.id - PRESET_START].rgb));
                error = null;
                break;
        }
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) throws IOException {
        switch (keyCode) {
            case Keyboard.KEY_ESCAPE:
                close();
                return;
            case Keyboard.KEY_RETURN:
            case Keyboard.KEY_NUMPADENTER:
                save();
                return;
            case Keyboard.KEY_TAB:
                int focused = -1;
                for (int i = 0; i < fields.length; i++) {
                    if (fields[i].isFocused()) {
                        focused = i;
                        fields[i].setFocused(false);
                        break;
                    }
                }
                int next = focused < 0 ? 0 : (focused + (isShiftKeyDown() ? fields.length - 1 : 1)) % fields.length;
                fields[next].setFocused(true);
                return;
        }
        for (GuiTextField field : fields) {
            String previous = field.getText();
            if (field.textboxKeyTyped(typedChar, keyCode)) {
                if (!previous.equals(field.getText())) error = null;
                return;
            }
        }
        super.keyTyped(typedChar, keyCode);
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
        for (GuiTextField field : fields) field.mouseClicked(mouseX, mouseY, mouseButton);
        super.mouseClicked(mouseX, mouseY, mouseButton);
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        panel(width, height, left, top, panelWidth, PANEL_HEIGHT);
        drawRect(left + 9, top + 95, left + panelWidth - 9, top + 155, WELL);
        fontRendererObj.drawStringWithShadow(editing == null ? "New Waypoint" : "Edit Waypoint", left + 14, top + 13, ACCENT);
        fontRendererObj.drawStringWithShadow("Name", nameField.xPosition, top + 28, GRAY);
        fontRendererObj.drawStringWithShadow("X", xField.xPosition, top + 62, GRAY);
        fontRendererObj.drawStringWithShadow("Y", yField.xPosition, top + 62, GRAY);
        fontRendererObj.drawStringWithShadow("Z", zField.xPosition, top + 62, GRAY);
        fontRendererObj.drawStringWithShadow("Marker color", left + 14, top + 99, GRAY);
        for (GuiTextField field : fields) field.drawTextBox();

        String input = colorField.getText();
        previewColor = parseColor(input);
        boolean invalid = previewColor == null && !input.trim().isEmpty();
        int color = previewColor != null ? previewColor : invalid ? WELL
                : ColorUtils.getColor(Config.feature.mining.waypointSettings.crystalWaypointColor).getRGB();
        swatch(left + 14, top + 110, 18, color, invalid ? RED : GRAY);
        if (input.isEmpty() && !colorField.isFocused()) {
            fontRendererObj.drawStringWithShadow("Default", colorField.xPosition + 4, top + 115, GRAY);
        }
        if (error != null) {
            fontRendererObj.drawStringWithShadow(fontRendererObj.trimStringToWidth(error, panelWidth - 28),
                    left + 14, top + 160, RED);
        }

        super.drawScreen(mouseX, mouseY, partialTicks);
        for (GuiButton button : buttonList) {
            if (button instanceof PresetButton && button.isMouseOver()) {
                Preset preset = ((PresetButton) button).preset;
                drawHoveringText(Collections.singletonList(preset.label + "  " + hexColor(preset.rgb)), mouseX, mouseY);
                break;
            }
        }
    }

    private String temporaryLabel() {
        return temporary ? "Temporary" : "Permanent";
    }

    private void save() {
        String name = EnumChatFormatting.getTextWithoutFormattingCodes(nameField.getText()).trim().replace(':', ';');
        if (name.isEmpty()) {
            error = "Enter a waypoint name.";
            return;
        }
        String input = colorField.getText();
        Integer color = parseColor(input);
        if (color == null && !input.trim().isEmpty()) {
            error = "Enter a six-digit color such as #56DECF.";
            return;
        }
        double x;
        double y;
        double z;
        try {
            x = readCoordinate(xField);
            y = readCoordinate(yField);
            z = readCoordinate(zField);
        } catch (IllegalArgumentException exception) {
            error = "Enter valid coordinates.";
            return;
        }
        CrystalWaypoints store = CrystalWaypoints.getInstance();
        if (editing == null) {
            ChWaypoint waypoint = ChWaypoint.ofTemp(x, y, z, name, temporary);
            if (color != null) waypoint.setColorRgb(color);
            store.addWaypoint(waypoint);
        } else {
            if (input.equals(initialColor)) color = editing.getColorRgb();
            if (!store.updateWaypoint(new ChWaypoint(x, y, z, editing.id, name, temporary, color, editing.isToggledSafe()))) {
                error = "This waypoint was removed.";
                return;
            }
        }
        store.saveIfDirty();
        close();
    }

    private static double readCoordinate(GuiTextField field) {
        double value = Double.parseDouble(field.getText().replace(',', '.'));
        if (!Double.isFinite(value)) throw new IllegalArgumentException("Invalid coordinate");
        return value;
    }

    private void close() {
        mc.displayGuiScreen(parent);
    }

    @Override
    public void updateScreen() {
        for (GuiTextField field : fields) field.updateCursorCounter();
    }

    @Override
    public void onGuiClosed() {
        Keyboard.enableRepeatEvents(false);
    }

    private final class PresetButton extends GuiButton {
        private final Preset preset;

        private PresetButton(int id, int x, int y, Preset preset) {
            super(id, x, y, 17, 17, preset.label);
            this.preset = preset;
        }

        @Override
        public void drawButton(Minecraft client, int mouseX, int mouseY) {
            hovered = mouseX >= xPosition && mouseX < xPosition + width && mouseY >= yPosition && mouseY < yPosition + height;
            boolean selected = previewColor != null && (previewColor & 0xFFFFFF) == preset.rgb;
            if (selected) drawRect(xPosition - 1, yPosition - 1, xPosition + width + 1, yPosition + height + 1, ACCENT);
            swatch(xPosition, yPosition, width, preset.rgb, hovered || selected ? WHITE : BORDER);
        }
    }

    private enum Preset {
        RED("Red", 0xF46C68), ORANGE("Orange", 0xFFAA55), GOLD("Gold", 0xF9D65C), GREEN("Green", 0x78DB81),
        TEAL("Teal", 0x56DECF), BLUE("Blue", 0x75A9FF), VIOLET("Violet", 0xB394FF), PINK("Pink", 0xF48FC9);

        private final String label;
        private final int rgb;

        Preset(String label, int rgb) {
            this.label = label;
            this.rgb = rgb;
        }
    }
}
