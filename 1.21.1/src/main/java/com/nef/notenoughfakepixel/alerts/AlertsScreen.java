package com.nef.notenoughfakepixel.alerts;

import com.nef.notenoughfakepixel.alerts.ChatAlert.Mode;
import com.nef.notenoughfakepixel.alerts.ChatAlert.Scope;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ConfirmScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.tooltip.Tooltip;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.CyclingButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;

import java.util.ArrayList;

final class AlertsScreen extends Screen {
    private static final int ROW_TOP = 38;
    private static final int ROW_HEIGHT = 34;
    private static final int ROW_CONTROLS_WIDTH = 144;
    private static final int WHITE = 0xFFFFFFFF;
    private static final int GRAY = 0xFFBBBBBB;
    private static final int RED = 0xFFFF7777;
    private static final String VARIABLES = "${player}  ${location}  ${area}  ${ping}  ${time}";

    private final Screen parent;
    private final Alerts alerts;
    private int page;
    private int pageSize;
    private int pageCount;
    private int left;
    private int listWidth;
    private String error;

    AlertsScreen(Screen parent, Alerts alerts) {
        super(Text.literal("NEF Alerts"));
        this.parent = parent;
        this.alerts = alerts;
    }

    @Override
    protected void init() {
        var entries = alerts.entries();
        listWidth = Math.min(480, width - 24);
        left = (width - listWidth) / 2;
        pageSize = Math.max(1, (height - ROW_TOP - 50) / ROW_HEIGHT);
        pageCount = Math.max(1, (entries.size() + pageSize - 1) / pageSize);
        page = MathHelper.clamp(page, 0, pageCount - 1);

        if (pageCount > 1) {
            var previous = addDrawableChild(button("<", left + listWidth - 46, 10, 20, () -> changePage(-1)));
            var next = addDrawableChild(button(">", left + listWidth - 22, 10, 20, () -> changePage(1)));
            previous.active = page > 0;
            next.active = page + 1 < pageCount;
        }

        int first = page * pageSize;
        int controls = left + listWidth - ROW_CONTROLS_WIDTH;
        for (int index = first; index < Math.min(first + pageSize, entries.size()); index++) {
            int selected = index;
            ChatAlert entry = entries.get(index);
            int y = ROW_TOP + (index - first) * ROW_HEIGHT + 6;
            var toggle = addDrawableChild(button(entry.toggled() ? "On" : "Off", controls, y, 34,
                    () -> change(selected, entry.withEnabled(!entry.toggled()))));
            toggle.setTooltip(Tooltip.of(Text.literal(entry.toggled() ? "Disable alert" : "Enable alert")));
            addDrawableChild(button("Edit", controls + 38, y, 44,
                    () -> client.setScreen(new Editor(this, selected, entry))));
            addDrawableChild(button("Remove", controls + 86, y, 54, () -> confirmRemoval(selected)));
        }

        var add = addDrawableChild(button("Add Alert", width / 2 - 104, height - 28, 100,
                () -> client.setScreen(new Editor(this, -1, new ChatAlert(Mode.CONTAINS, Scope.ANYWHERE, "", "", true)))));
        add.active = alerts.readError() == null;
        addDrawableChild(button("Done", width / 2 + 4, height - 28, 100, this::close));
    }

    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
        super.renderBackground(context, mouseX, mouseY, delta);
        int rows = Math.min(pageSize, alerts.entries().size() - page * pageSize);
        for (int row = 0; row < rows; row++) {
            int y = ROW_TOP + row * ROW_HEIGHT;
            context.fill(left, y, left + listWidth, y + ROW_HEIGHT - 2, 0xB023252A);
        }
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
        context.drawCenteredTextWithShadow(textRenderer, title, width / 2, 16, WHITE);
        if (pageCount > 1) {
            context.drawTextWithShadow(textRenderer, (page + 1) + " / " + pageCount, left + 4, 16, GRAY);
        }

        var entries = alerts.entries();
        if (entries.isEmpty() && alerts.readError() == null) {
            context.drawCenteredTextWithShadow(textRenderer, "No alerts yet.", width / 2, ROW_TOP + 12, GRAY);
        }
        int first = page * pageSize;
        int textWidth = Math.max(1, listWidth - ROW_CONTROLS_WIDTH - 12);
        for (int index = first; index < Math.min(first + pageSize, entries.size()); index++) {
            ChatAlert entry = entries.get(index);
            int y = ROW_TOP + (index - first) * ROW_HEIGHT;
            String summary = entry.mode().label() + " · " + entry.location().label() + " · " + entry.message();
            context.drawTextWithShadow(textRenderer, textRenderer.trimToWidth(AlertText.colorize(entry.alert()), textWidth),
                    left + 6, y + 5, entry.toggled() ? WHITE : GRAY);
            context.drawTextWithShadow(textRenderer, textRenderer.trimToWidth(summary, textWidth), left + 6, y + 18, GRAY);
        }

        String status = error == null ? alerts.readError() : error;
        if (status != null) context.drawCenteredTextWithShadow(textRenderer, status, width / 2, height - 42, RED);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        if (vertical != 0 && mouseX >= left && mouseX < left + listWidth && mouseY >= ROW_TOP && mouseY < height - 48
                && changePage(vertical < 0 ? 1 : -1)) return true;
        return super.mouseScrolled(mouseX, mouseY, horizontal, vertical);
    }

    private boolean changePage(int step) {
        int next = MathHelper.clamp(page + step, 0, pageCount - 1);
        if (next == page) return false;
        page = next;
        clearAndInit();
        return true;
    }

    private void change(int index, ChatAlert alert) {
        error = save(index, alert);
        if (error == null) clearAndInit();
    }

    private void confirmRemoval(int index) {
        client.setScreen(new ConfirmScreen(confirmed -> {
            if (confirmed) error = save(index, null);
            client.setScreen(this);
        }, Text.literal("Remove this alert?"), Text.literal("The alert will be removed from your saved rules.")));
    }

    private String save(int index, ChatAlert alert) {
        var updated = new ArrayList<>(alerts.entries());
        if (index < 0) updated.add(alert);
        else if (alert == null) updated.remove(index);
        else updated.set(index, alert);
        String result = alerts.save(updated);
        if (result == null) error = null;
        if (result == null && index < 0) page = (updated.size() - 1) / pageSize;
        return result;
    }

    @Override
    public void close() {
        client.setScreen(parent);
    }

    private static ButtonWidget button(String label, int x, int y, int width, Runnable action) {
        return ButtonWidget.builder(Text.literal(label), button -> action.run()).dimensions(x, y, width, 20).build();
    }

    private static final class Editor extends Screen {
        private final AlertsScreen parent;
        private final int index;
        private final boolean enabled;
        private Mode mode;
        private Scope scope;
        private String match;
        private String alert;
        private String error;
        private int left;
        private int top;

        private Editor(AlertsScreen parent, int index, ChatAlert rule) {
            super(Text.literal(index < 0 ? "Add Alert" : "Edit Alert"));
            this.parent = parent;
            this.index = index;
            enabled = rule.toggled();
            mode = rule.mode();
            scope = rule.location();
            match = rule.message();
            alert = rule.alert();
        }

        @Override
        protected void init() {
            int formWidth = Math.min(360, width - 28);
            int half = (formWidth - 8) / 2;
            left = (width - formWidth) / 2;
            top = Math.max(4, (height - 154) / 2);

            var matchField = field("Chat match", match, left, top + 27, formWidth);
            matchField.setTooltip(Tooltip.of(Text.literal("Regex matches the full chat entry.\nAvailable variables\n" + VARIABLES)));
            matchField.setChangedListener(value -> { match = value; error = null; });
            var alertField = field("Alert text", alert, left, top + 63, formWidth);
            alertField.setTooltip(Tooltip.of(Text.literal("Use &a for green and $$1$$ for a regex capture.\nAvailable variables\n" + VARIABLES)));
            alertField.setChangedListener(value -> { alert = value; error = null; });
            setInitialFocus(matchField);

            addDrawableChild(CyclingButtonWidget.builder((Mode value) -> Text.literal(value.label()))
                    .values(Mode.values()).initially(mode)
                    .build(left, top + 90, half, 20, Text.literal("Match"), (button, value) -> {
                        mode = value;
                        error = null;
                    }));
            addDrawableChild(CyclingButtonWidget.builder((Scope value) -> Text.literal(value.label()))
                    .values(Scope.values()).initially(scope)
                    .build(left + formWidth - half, top + 90, half, 20, Text.literal("Location"), (button, value) -> scope = value));
            addDrawableChild(button("Save", left, top + 132, half, this::save));
            addDrawableChild(button("Cancel", left + formWidth - half, top + 132, half, this::close));
        }

        private TextFieldWidget field(String label, String value, int x, int y, int width) {
            var widget = new TextFieldWidget(textRenderer, x, y, width, 20, Text.literal(label));
            widget.setMaxLength(Math.max(1024, value.length()));
            widget.setText(value);
            return addDrawableChild(widget);
        }

        @Override
        public void render(DrawContext context, int mouseX, int mouseY, float delta) {
            super.render(context, mouseX, mouseY, delta);
            context.drawCenteredTextWithShadow(textRenderer, title, width / 2, top, WHITE);
            context.drawTextWithShadow(textRenderer, "Chat match", left, top + 15, WHITE);
            context.drawTextWithShadow(textRenderer, "Alert text", left, top + 51, WHITE);
            if (error != null) {
                context.drawCenteredTextWithShadow(textRenderer, textRenderer.trimToWidth(error, width - 20),
                        width / 2, top + 116, RED);
            }
        }

        private void save() {
            var rule = new ChatAlert(mode, scope, match, alert, enabled);
            error = rule.validationError(client);
            if (error == null) error = parent.save(index, rule);
            if (error == null) close();
        }

        @Override
        public void close() {
            client.setScreen(parent);
        }
    }
}
