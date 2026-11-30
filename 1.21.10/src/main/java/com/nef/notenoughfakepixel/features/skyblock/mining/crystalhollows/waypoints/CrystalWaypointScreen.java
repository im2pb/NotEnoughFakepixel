package com.nef.notenoughfakepixel.features.skyblock.mining.crystalhollows.waypoints;

import net.minecraft.client.input.KeyInput;
import com.nef.notenoughfakepixel.platform.GuiMatrix;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ConfirmScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.tooltip.Tooltip;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.ElementListWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.glfw.GLFW;

import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

final class CrystalWaypointScreen extends Screen {
    private static final int PANEL = 0xFA151F2A;
    private static final int WELL = 0xFF101820;
    private static final int ROW = 0xFF1D2A36;
    private static final int ROW_HOVERED = 0xFF283C4B;
    private static final int BORDER = 0xFF405666;
    private static final int ACCENT = 0xFF80E4DA;
    private static final int WHITE = 0xFFF4F8FC;
    private static final int GRAY = 0xFFAABBC9;
    private static final int RED = 0xFFFF9191;
    private static final int GREEN = 0xFF91E5A5;

    private final CrystalWaypointStore store = CrystalHollowsWaypoints.store();
    private List<CrystalWaypoint> shownEntries;
    private WaypointList list;
    private ButtonWidget clearTemporary;
    private String query = "";
    private String status;
    private boolean error;
    private int left;
    private int panelWidth;
    private int defaultColor;

    CrystalWaypointScreen() {
        super(Text.literal("Crystal Hollows Waypoints"));
    }

    @Override
    protected void init() {
        double scroll = list == null ? 0 : list.getScrollY();
        panelWidth = Math.min(540, width - 24);
        left = (width - panelWidth) / 2;
        var search = new TextFieldWidget(textRenderer, left + 12, 39, panelWidth - 24, 20, Text.literal("Search waypoints"));
        search.setPlaceholder(Text.literal("Search by name"));
        search.setMaxLength(256);
        search.setText(query);
        search.setChangedListener(text -> {
            query = text;
            list.updateRows(0);
        });
        addDrawableChild(search);
        list = addDrawableChild(new WaypointList());

        int buttonWidth = (panelWidth - 36) / 3;
        int y = height - 36;
        var add = addDrawableChild(button("Add Waypoint", left + 12, y, buttonWidth, () -> {
            if (CrystalHollowsWaypoints.locationError(client) == null) {
                client.setScreen(new Editor(this, null, client.player.getEntityPos()));
            }
        }));
        clearTemporary = addDrawableChild(button("Clear Temp", left + 18 + buttonWidth, y, buttonWidth, this::confirmClear));
        clearTemporary.setTooltip(Tooltip.of(Text.literal("Clear all temporary waypoints")));
        addDrawableChild(button("Done", left + panelWidth - 12 - buttonWidth, y, buttonWidth, this::close));
        add.active = store.readError() == null;
        refreshEntries(scroll);
    }

    private void refreshEntries(double scroll) {
        shownEntries = store.entries();
        list.updateRows(scroll);
        clearTemporary.active = shownEntries.stream().anyMatch(CrystalWaypoint::temporary);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        defaultColor = CrystalHollowsWaypoints.defaultColor();
        super.render(context, mouseX, mouseY, delta);
        context.drawTextWithShadow(textRenderer, title, left + 12, 20, ACCENT);
        int count = list.children().size();
        String tally = count == shownEntries.size() ? count + " waypoints" : count + " / " + shownEntries.size();
        context.drawTextWithShadow(textRenderer, tally, left + panelWidth - 12 - textRenderer.getWidth(tally), 20, GRAY);
        if (count == 0 && store.readError() == null) {
            String empty = shownEntries.isEmpty() ? "No waypoints saved." : "No matching waypoints.";
            context.drawCenteredTextWithShadow(textRenderer, empty, width / 2, (list.getY() + list.getBottom()) / 2, GRAY);
        }
        String message = status == null ? store.readError() : status;
        if (message != null) {
            context.drawTextWithShadow(textRenderer, textRenderer.trimToWidth(message, panelWidth - 24),
                    left + 12, height - 50, error || status == null ? RED : GREEN);
        }
    }

    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
        drawPanel(context, width, height, left, 8, panelWidth, height - 16);
    }

    @Override
    public void tick() {
        if (CrystalHollowsWaypoints.locationError(client) != null) close();
        else if (shownEntries != store.entries()) refreshEntries(list.getScrollY());
    }

    private void confirmClear() {
        client.setScreen(new ConfirmScreen(confirmed -> {
            if (confirmed && CrystalHollowsWaypoints.locationError(client) == null) {
                report(store.clearTemporary(), "Temporary waypoints cleared.");
            }
            client.setScreen(this);
        }, Text.literal("Clear temporary waypoints?"),
                Text.literal("All temporary waypoints will be deleted from your save.")));
    }

    private void report(String failure, String success) {
        status = failure == null ? success : failure;
        error = failure != null;
    }

    private static ButtonWidget button(String label, int x, int y, int width, Runnable action) {
        return button(label, x, y, width, 20, action);
    }

    private static ButtonWidget button(String label, int x, int y, int width, int height, Runnable action) {
        return ButtonWidget.builder(Text.literal(label), button -> action.run()).dimensions(x, y, width, height).build();
    }

    private static void drawPanel(DrawContext context, int screenWidth, int screenHeight, int x, int y, int width, int height) {
        context.fill(0, 0, screenWidth, screenHeight, 0xA0000000);
        context.fill(x, y, x + width, y + height, PANEL);
        GuiMatrix.border(context, x, y, width, height, BORDER);
        context.fill(x + 1, y + 1, x + width - 1, y + 3, ACCENT);
    }

    private static void swatch(DrawContext context, int x, int y, int size, int color, int border) {
        context.fill(x, y, x + size, y + size, color | 0xFF000000);
        GuiMatrix.border(context, x, y, size, size, border);
    }

    private final class WaypointList extends ElementListWidget<WaypointRow> {
        private WaypointList() {
            super(CrystalWaypointScreen.this.client, panelWidth - 24,
                    Math.max(0, CrystalWaypointScreen.this.height - 120), 65, 44);
            setX(left + 12);
        }

        void updateRows(double scroll) {
            String match = query.strip().toLowerCase(Locale.ROOT);
            setFocused(null);
            replaceEntries(shownEntries.stream()
                    .filter(entry -> entry.name().toLowerCase(Locale.ROOT).contains(match))
                    .map(WaypointRow::new).toList());
            setScrollY(scroll);
        }

        @Override
        public int getRowWidth() {
            return getWidth() - 18;
        }

        @Override
        protected int getScrollbarX() {
            return getRight() - 7;
        }

        @Override
        protected void drawMenuListBackground(DrawContext context) {
            context.fill(getX(), getY(), getRight(), getBottom(), WELL);
        }

        @Override
        protected void drawHeaderAndFooterSeparators(DrawContext context) {
            GuiMatrix.border(context, getX(), getY(), getWidth(), getHeight(), BORDER);
        }
    }

    private final class WaypointRow extends ElementListWidget.Entry<WaypointRow> {
        private final CrystalWaypoint entry;
        private final List<ButtonWidget> buttons;
        private final String coordinates;
        private final String state;

        private WaypointRow(CrystalWaypoint entry) {
            this.entry = entry;
            coordinates = String.format(Locale.ROOT, "%.1f, %.1f, %.1f", entry.x(), entry.y(), entry.z());
            state = (entry.temporary() ? "Temporary" : "Permanent") + (entry.toggled() ? "" : " · Hidden");
            var toggle = button(entry.toggled() ? "Hide" : "Show", 0, 0, 53, 16, () -> {
                report(store.put(entry.withVisibility(!entry.toggled())), null);
            });
            toggle.setTooltip(Tooltip.of(Text.literal("Toggle marker visibility")));
            var edit = button("Edit", 0, 0, 33, 16, () -> client.setScreen(new Editor(CrystalWaypointScreen.this, entry, null)));
            var copy = button("Copy", 0, 0, 34, 16, () -> {
                CrystalHollowsWaypoints.copy(client, entry.x(), entry.y(), entry.z());
                report(null, "Coordinates copied.");
            });
            copy.setTooltip(Tooltip.of(Text.literal("Copy exact coordinates")));
            var share = button("Share", 0, 0, 40, 16, () -> report(CrystalHollowsWaypoints.share(client, entry), "Waypoint shared."));
            var delete = button("Delete", 0, 0, 58, 16, () -> report(store.remove(entry.id()), "Waypoint deleted."));
            buttons = List.of(edit, copy, share, toggle, delete);
        }

        @Override
        public void render(DrawContext context, int mouseX, int mouseY, boolean hovered, float delta) {
            int x = getContentX();
            int y = getContentY();
            int rowWidth = getContentWidth();
            int rowHeight = getContentHeight();
            context.fill(x, y, x + rowWidth, y + rowHeight - 2, hovered ? ROW_HOVERED : ROW);
            int color = entry.colorRgb() == null ? defaultColor : entry.colorRgb();
            swatch(context, x + 7, y + 7, 10, color, GRAY);
            int textX = x + 23;
            int actionsX = x + rowWidth - 123;
            int textWidth = Math.max(0, actionsX - textX - 5);
            context.drawTextWithShadow(textRenderer, textRenderer.trimToWidth(entry.name(), textWidth), textX, y + 6,
                    entry.toggled() ? WHITE : GRAY);
            context.drawTextWithShadow(textRenderer, textRenderer.trimToWidth(coordinates, textWidth), textX, y + 17, GRAY);
            context.drawTextWithShadow(textRenderer, textRenderer.trimToWidth(state, textWidth), textX, y + 28,
                    entry.temporary() && entry.toggled() ? ACCENT : GRAY);
            int buttonX = actionsX;
            for (int i = 0; i < buttons.size(); i++) {
                var button = buttons.get(i);
                if (i == 3) buttonX = actionsX;
                button.setPosition(buttonX, y + (i < 3 ? 4 : 22));
                button.render(context, mouseX, mouseY, delta);
                buttonX += button.getWidth() + 4;
            }
        }

        @Override
        public List<ButtonWidget> children() {
            return buttons;
        }

        @Override
        public List<ButtonWidget> selectableChildren() {
            return buttons;
        }
    }

    static final class Editor extends Screen {
        private static final int CARD_HEIGHT = 204;
        private static final List<Preset> PALETTE = List.of(
                new Preset("Red", 0xF46C68), new Preset("Orange", 0xFFAA55),
                new Preset("Gold", 0xF9D65C), new Preset("Green", 0x78DB81),
                new Preset("Teal", 0x56DECF), new Preset("Blue", 0x75A9FF),
                new Preset("Violet", 0xB394FF), new Preset("Pink", 0xF48FC9));

        private final CrystalWaypointScreen parent;
        private final CrystalWaypoint existing;
        private final String originalColorText;
        private String name;
        private String x;
        private String y;
        private String z;
        private String colorText;
        private Integer customColor;
        private boolean temporary;
        private String error;
        private int left;
        private int top;
        private int panelWidth;
        private int coordinateWidth;

        Editor(CrystalWaypointScreen parent, CrystalWaypoint existing, Vec3d playerPos) {
            super(Text.literal(existing == null ? "New Waypoint" : "Edit Waypoint"));
            this.parent = parent;
            this.existing = existing;
            name = existing == null ? "" : existing.name();
            temporary = existing != null && existing.temporary();
            originalColorText = existing == null || existing.colorRgb() == null ? "" : CrystalWaypoint.hexColor(existing.colorRgb());
            colorText = originalColorText;
            customColor = CrystalWaypoint.parseColor(colorText);
            x = CrystalWaypoint.decimal(existing == null ? playerPos.x : existing.x());
            y = CrystalWaypoint.decimal(existing == null ? playerPos.y : existing.y());
            z = CrystalWaypoint.decimal(existing == null ? playerPos.z : existing.z());
        }

        @Override
        protected void init() {
            panelWidth = Math.min(416, width - 24);
            int formWidth = panelWidth - 28;
            coordinateWidth = (formWidth - 12) / 3;
            left = (width - panelWidth) / 2;
            top = Math.max(0, (height - CARD_HEIGHT) / 2);
            int start = left + 14;
            int end = start + formWidth;

            var nameField = field("Name", name, start, top + 39, formWidth, 256, value -> name = value);
            field("X", x, start, top + 73, coordinateWidth, 256, value -> x = value);
            field("Y", y, start + coordinateWidth + 6, top + 73, coordinateWidth, 256, value -> y = value);
            field("Z", z, end - coordinateWidth, top + 73, coordinateWidth, 256, value -> z = value);

            var hex = field("Marker color", colorText, start + 24, top + 110, 74, 16, value -> {
                colorText = value;
                customColor = CrystalWaypoint.parseColor(value);
            });
            hex.setPlaceholder(Text.literal("Default"));
            hex.setTooltip(Tooltip.of(Text.literal("Enter a six-digit hex color such as #56DECF")));
            var reset = addDrawableChild(button("Use Default", start + 104, top + 110, 66, 18, () -> hex.setText("")));
            reset.setTooltip(Tooltip.of(Text.literal("Use the configured beacon color and a white waypoint name")));
            for (int i = 0; i < PALETTE.size(); i++) {
                var preset = PALETTE.get(i);
                addDrawableChild(new SwatchButton(start + i * 22, top + 136, preset,
                        () -> hex.setText(CrystalWaypoint.hexColor(preset.rgb()))));
            }

            var temp = ButtonWidget.builder(temporaryLabel(), button -> {
                temporary = !temporary;
                button.setMessage(temporaryLabel());
            }).dimensions(end - 88, top + 110, 88, 18).build();
            temp.setTooltip(Tooltip.of(Text.literal("Temporary waypoints can be removed together from the manager.")));
            addDrawableChild(temp);
            addDrawableChild(button("Cancel", start, top + 175, 78, this::close));
            addDrawableChild(button("Save Waypoint", end - 104, top + 175, 104, this::save));
            setInitialFocus(nameField);
        }

        private TextFieldWidget field(String label, String value, int x, int y, int width, int limit, Consumer<String> onChange) {
            var widget = new TextFieldWidget(textRenderer, x, y, width, 18, Text.literal(label));
            widget.setMaxLength(Math.max(limit, value.length()));
            widget.setText(value);
            widget.setChangedListener(text -> {
                onChange.accept(text);
                error = null;
            });
            return addDrawableChild(widget);
        }

        private Text temporaryLabel() {
            return Text.literal(temporary ? "Temporary" : "Permanent");
        }

        @Override
        public void tick() {
            if (CrystalHollowsWaypoints.locationError(client) != null) close();
        }

        @Override
        public void render(DrawContext context, int mouseX, int mouseY, float delta) {
            super.render(context, mouseX, mouseY, delta);
            int start = left + 14;
            context.drawTextWithShadow(textRenderer, title, start, top + 13, ACCENT);
            context.drawTextWithShadow(textRenderer, "Name", start, top + 28, GRAY);
            context.drawTextWithShadow(textRenderer, "X", start, top + 62, GRAY);
            context.drawTextWithShadow(textRenderer, "Y", start + coordinateWidth + 6, top + 62, GRAY);
            context.drawTextWithShadow(textRenderer, "Z", left + panelWidth - 14 - coordinateWidth, top + 62, GRAY);
            context.drawTextWithShadow(textRenderer, "Marker color", start, top + 99, GRAY);

            boolean invalid = customColor == null && !colorText.isBlank();
            int previewColor = customColor != null ? customColor : invalid ? WELL : CrystalHollowsWaypoints.defaultColor();
            swatch(context, start, top + 110, 18, previewColor, invalid ? RED : GRAY);
            if (error != null) {
                context.drawTextWithShadow(textRenderer, textRenderer.trimToWidth(error, panelWidth - 28),
                        start, top + 160, RED);
            }
        }

        @Override
        public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
            drawPanel(context, width, height, left, top, panelWidth, CARD_HEIGHT);
            context.fill(left + 9, top + 95, left + panelWidth - 9, top + 155, WELL);
        }

        @Override
        public boolean keyPressed(KeyInput input) {
            int keyCode = input.key();
            if ((keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER)
                    && getFocused() instanceof TextFieldWidget) {
                save();
                return true;
            }
            return super.keyPressed(input);
        }

        private void save() {
            error = CrystalHollowsWaypoints.locationError(client);
            if (error != null) return;
            if (customColor == null && !colorText.isBlank()) {
                error = "Enter a six-digit color such as #56DECF.";
                return;
            }
            try {
                double px = CrystalWaypoint.coordinate(x);
                double py = CrystalWaypoint.coordinate(y);
                double pz = CrystalWaypoint.coordinate(z);
                var waypoint = existing == null ? CrystalWaypoint.create(name, px, py, pz, temporary)
                        : new CrystalWaypoint(existing.id(), CrystalWaypoint.cleanName(name), px, py, pz,
                                temporary, existing.colorRgb(), existing.toggled());
                Integer selected = existing != null && colorText.equals(originalColorText) ? existing.colorRgb() : customColor;
                error = CrystalHollowsWaypoints.store().put(waypoint.withColor(selected));
                if (error == null) close();
            } catch (IllegalArgumentException exception) {
                error = exception.getMessage();
            }
        }

        @Override
        public void close() {
            client.setScreen(parent);
        }

        private record Preset(String name, int rgb) {}

        private final class SwatchButton extends ButtonWidget {
            private final int rgb;

            private SwatchButton(int x, int y, Preset preset, Runnable select) {
                super(x, y, 17, 17, Text.literal(preset.name()), button -> select.run(), DEFAULT_NARRATION_SUPPLIER);
                rgb = preset.rgb();
                setTooltip(Tooltip.of(Text.literal(preset.name() + "  " + CrystalWaypoint.hexColor(rgb))));
            }

            @Override
            protected void renderWidget(DrawContext context, int mouseX, int mouseY, float delta) {
                boolean chosen = customColor != null && (customColor & 0xFFFFFF) == rgb;
                swatch(context, getX(), getY(), getWidth(), rgb, isSelected() || chosen ? WHITE : BORDER);
                if (chosen) GuiMatrix.border(context, getX() - 1, getY() - 1, getWidth() + 2, getHeight() + 2, ACCENT);
            }
        }
    }
}
