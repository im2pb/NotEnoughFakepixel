package com.nef.notenoughfakepixel.features.skyblock.qol.customaliases;

import net.minecraft.client.input.KeyInput;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ConfirmScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.tooltip.Tooltip;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.CyclingButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;

final class AliasScreen extends Screen {
    private static final int ROW_TOP = 34;
    private static final int ROW_HEIGHT = 32;
    private static final int CONTROLS = 127;
    private static final int WHITE = 0xFFFFFFFF;
    private static final int GRAY = 0xFFBBBBBB;
    private static final int RED = 0xFFFF7777;

    private final Screen parent;
    private final CustomAliases aliases;
    private int page;
    private int pageSize;
    private int pageCount;
    private int left;
    private int listWidth;
    private String error;

    AliasScreen(Screen parent, CustomAliases aliases) {
        super(Text.literal("NEF Aliases"));
        this.parent = parent;
        this.aliases = aliases;
    }

    @Override
    protected void init() {
        var entries = aliases.entries();
        listWidth = Math.min(460, width - 20);
        left = (width - listWidth) / 2;
        pageSize = Math.max(1, (height - ROW_TOP - 44) / ROW_HEIGHT);
        pageCount = Math.max(1, (entries.size() + pageSize - 1) / pageSize);
        page = MathHelper.clamp(page, 0, pageCount - 1);

        int first = page * pageSize;
        int controls = left + listWidth - CONTROLS;
        for (int index = first; index < Math.min(first + pageSize, entries.size()); index++) {
            int selected = index;
            Alias alias = entries.get(index);
            int y = ROW_TOP + (index - first) * ROW_HEIGHT + 5;
            var toggle = addDrawableChild(button(alias.toggled() ? "On" : "Off", controls, y, 30, () -> {
                if (save(selected, alias.withEnabled(!alias.toggled())) == null) clearAndInit();
            }));
            toggle.setTooltip(Tooltip.of(Text.literal(alias.toggled() ? "Disable alias" : "Enable alias")));
            addDrawableChild(button("Edit", controls + 33, y, 36,
                    () -> client.setScreen(new Editor(this, selected, alias))));
            addDrawableChild(button("Remove", controls + 72, y, 51, () -> confirmRemoving(selected)));
        }

        if (pageCount > 1) {
            addDrawableChild(button("<", left, 7, 20, () -> changePage(-1))).active = page > 0;
            addDrawableChild(button(">", left + listWidth - 20, 7, 20, () -> changePage(1))).active = page + 1 < pageCount;
        }
        var add = addDrawableChild(button("Add Alias", width / 2 - 92, height - 26, 88, () -> {
            var blank = new Alias(Alias.Scope.ANYWHERE.label(), "", "", true, 0, null);
            client.setScreen(new Editor(this, -1, blank));
        }));
        add.active = aliases.readError() == null;
        addDrawableChild(button("Done", width / 2 + 4, height - 26, 88, this::close));
    }

    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
        super.renderBackground(context, mouseX, mouseY, delta);
        int rows = Math.min(pageSize, aliases.entries().size() - page * pageSize);
        for (int row = 0; row < rows; row++) {
            int y = ROW_TOP + row * ROW_HEIGHT;
            context.fill(left, y, left + listWidth, y + ROW_HEIGHT - 2, 0xB023252A);
        }
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
        context.drawCenteredTextWithShadow(textRenderer, title, width / 2, 13, WHITE);
        if (pageCount > 1) context.drawCenteredTextWithShadow(textRenderer, (page + 1) + " / " + pageCount,
                width / 2, 24, GRAY);

        var entries = aliases.entries();
        if (entries.isEmpty() && aliases.readError() == null) {
            context.drawCenteredTextWithShadow(textRenderer, "No aliases yet.", width / 2, ROW_TOP + 10, GRAY);
        }
        int first = page * pageSize;
        int textWidth = Math.max(1, listWidth - CONTROLS - 10);
        for (int index = first; index < Math.min(first + pageSize, entries.size()); index++) {
            Alias alias = entries.get(index);
            int y = ROW_TOP + (index - first) * ROW_HEIGHT;
            String command = "/" + alias.name() + " → /" + alias.target();
            String details = alias.scope().label() + " · " + keyLabel(alias.boundKey(), alias.key());
            context.drawTextWithShadow(textRenderer, textRenderer.trimToWidth(command, textWidth),
                    left + 6, y + 6, alias.toggled() ? WHITE : GRAY);
            context.drawTextWithShadow(textRenderer, textRenderer.trimToWidth(details, textWidth), left + 6, y + 17, GRAY);
            if (mouseX >= left && mouseX < left + textWidth && mouseY >= y && mouseY < y + ROW_HEIGHT
                    && (textRenderer.getWidth(command) > textWidth || textRenderer.getWidth(details) > textWidth)) {
                context.drawTooltip(textRenderer, java.util.List.of(Text.literal(command), Text.literal(details)), mouseX, mouseY);
            }
        }

        String status = error == null ? aliases.readError() : error;
        if (status != null) context.drawCenteredTextWithShadow(textRenderer, status, width / 2, height - 39, RED);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        if (vertical != 0 && mouseX >= left && mouseX < left + listWidth && mouseY >= ROW_TOP
                && mouseY < height - 40 && changePage(vertical < 0 ? 1 : -1)) return true;
        return super.mouseScrolled(mouseX, mouseY, horizontal, vertical);
    }

    private boolean changePage(int step) {
        int next = MathHelper.clamp(page + step, 0, pageCount - 1);
        if (next == page) return false;
        page = next;
        clearAndInit();
        return true;
    }

    private void confirmRemoving(int index) {
        client.setScreen(new ConfirmScreen(confirmed -> {
            if (confirmed) save(index, null);
            client.setScreen(this);
        }, Text.literal("Remove this alias?"), Text.literal("The shortcut and its keybind will be removed.")));
    }

    private String save(int index, Alias alias) {
        var updated = new ArrayList<>(aliases.entries());
        if (index < 0) updated.add(alias);
        else if (alias == null) updated.remove(index);
        else updated.set(index, alias);
        error = aliases.save(updated);
        if (error == null && index < 0) page = (updated.size() - 1) / pageSize;
        return error;
    }

    @Override
    public void close() {
        client.setScreen(parent);
    }

    private static ButtonWidget button(String label, int x, int y, int width, Runnable action) {
        return ButtonWidget.builder(Text.literal(label), button -> action.run()).dimensions(x, y, width, 20).build();
    }

    private static String keyLabel(int glfwKey, int legacyKey) {
        if (glfwKey > 0) return InputUtil.Type.KEYSYM.createFromCode(glfwKey).getLocalizedText().getString();
        return legacyKey > 0 ? "Legacy key " + legacyKey : "Unbound";
    }

    private static final class Editor extends Screen {
        private final AliasScreen parent;
        private final int index;
        private final boolean enabled;
        private Alias.Scope scope;
        private String name;
        private String command;
        private int legacyKey;
        private Integer modernKey;
        private boolean listening;
        private ButtonWidget keyButton;
        private String error;
        private int left;
        private int top;

        private Editor(AliasScreen parent, int index, Alias alias) {
            super(Text.literal(index < 0 ? "Add Alias" : "Edit Alias"));
            this.parent = parent;
            this.index = index;
            enabled = alias.toggled();
            scope = alias.scope();
            name = alias.alias() == null ? "" : alias.alias();
            command = alias.command() == null ? "" : alias.command();
            legacyKey = alias.key();
            modernKey = alias.glfwKey();
        }

        @Override
        protected void init() {
            int formWidth = Math.min(330, width - 24);
            int half = (formWidth - 8) / 2;
            left = (width - formWidth) / 2;
            top = Math.max(4, (height - 152) / 2);

            var nameField = field("Alias", name, top + 27, formWidth, 64);
            nameField.setChangedListener(value -> { name = value; error = null; });
            var commandField = field("Command", command, top + 62, formWidth, Alias.MAX_COMMAND_LENGTH + 1);
            commandField.setTooltip(Tooltip.of(Text.literal("Example /warp dungeon_hub")));
            commandField.setChangedListener(value -> { command = value; error = null; });
            setInitialFocus(nameField);

            addDrawableChild(CyclingButtonWidget.builder((Alias.Scope value) -> Text.literal(value.label()))
                    .values(Alias.Scope.values()).initially(scope)
                    .build(left, top + 88, half, 20, Text.literal("Location"), (button, value) -> scope = value));
            keyButton = addDrawableChild(button(keyButtonLabel(), left + formWidth - half, top + 88, half, () -> {
                listening = true;
                keyButton.setMessage(Text.literal(keyButtonLabel()));
            }));
            keyButton.setTooltip(Tooltip.of(Text.literal("Click to change the key. Use Backspace to clear it.")));
            addDrawableChild(button("Save", left, top + 131, half, this::save));
            addDrawableChild(button("Cancel", left + formWidth - half, top + 131, half, this::close));
        }

        private TextFieldWidget field(String label, String value, int y, int width, int length) {
            var widget = new TextFieldWidget(textRenderer, left, y, width, 20, Text.literal(label));
            widget.setMaxLength(Math.max(length, value.length()));
            widget.setText(value);
            return addDrawableChild(widget);
        }

        private String keyButtonLabel() {
            int key = modernKey == null ? LegacyAliasKeys.toGlfw(legacyKey) : modernKey;
            return listening ? "Press a key" : "Key · " + keyLabel(key, legacyKey);
        }

        @Override
        public boolean keyPressed(KeyInput input) {
            int key = input.key();
            if (!listening) return super.keyPressed(input);
            if (key > 0 && key != GLFW.GLFW_KEY_ESCAPE) {
                int selected = key == GLFW.GLFW_KEY_BACKSPACE || key == GLFW.GLFW_KEY_DELETE ? 0 : key;
                legacyKey = LegacyAliasKeys.toLegacy(selected);
                modernKey = selected > 0 && legacyKey == 0 ? Integer.valueOf(selected) : null;
            }
            listening = false;
            keyButton.setMessage(Text.literal(keyButtonLabel()));
            return true;
        }

        @Override
        public void render(DrawContext context, int mouseX, int mouseY, float delta) {
            super.render(context, mouseX, mouseY, delta);
            context.drawCenteredTextWithShadow(textRenderer, title, width / 2, top, WHITE);
            context.drawTextWithShadow(textRenderer, "Alias", left, top + 15, WHITE);
            context.drawTextWithShadow(textRenderer, "Command", left, top + 50, WHITE);
            if (error != null) context.drawCenteredTextWithShadow(textRenderer,
                    textRenderer.trimToWidth(error, width - 20), width / 2, top + 114, RED);
        }

        private void save() {
            var alias = new Alias(scope.label(), "/" + Alias.withoutSlash(command), Alias.withoutSlash(name),
                    enabled, legacyKey, modernKey);
            error = parent.aliases.validationError(index, alias);
            if (error == null) error = parent.save(index, alias);
            if (error == null) close();
        }

        @Override
        public void close() {
            client.setScreen(parent);
        }
    }
}
