package com.nef.notenoughfakepixel.features.inventory.search;

import com.nef.notenoughfakepixel.config.ClientConfig;
import com.nef.notenoughfakepixel.config.features.SearchBarConfig;
import com.nef.notenoughfakepixel.env.registers.RegisterEvents;
import com.nef.notenoughfakepixel.mixin.HandledScreenAccessor;
import com.nef.notenoughfakepixel.platform.GuiMatrix;
import com.nef.notenoughfakepixel.platform.ScreenInput;
import com.nef.notenoughfakepixel.utils.CalculatorEngine;
import com.nef.notenoughfakepixel.utils.ConfigColor;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

@RegisterEvents
public final class SearchBar implements ClientModInitializer {
    private static final int TEXT_LIMIT = 120;
    private static final int CLEAR_WIDTH = 16;
    private static SearchBar active;

    private final ConfigColor background = new ConfigColor();
    private final ConfigColor border = new ConfigColor();
    private final ConfigColor textColor = new ConfigColor();
    private final SearchMatcher matcher = new SearchMatcher();
    private HandledScreen<?> screen;
    private SearchContainerPolicy.Kind kind;
    private TextFieldWidget field;
    private String query = "";
    private String calculation;
    private boolean persist;
    private boolean dirty;
    private boolean swallowedClick;
    private int x, y, width, height;

    @Override
    public void onInitializeClient() {
        active = this;
        ScreenEvents.AFTER_INIT.register((client, next, screenWidth, screenHeight) -> {
            if (!(next instanceof HandledScreen<?> inventory) || !settings().enabled) return;
            var type = SearchContainerPolicy.resolve(inventory);
            if (type != SearchContainerPolicy.Kind.NONE) initialize(client, inventory, type);
        });
    }

    private void initialize(MinecraftClient client, HandledScreen<?> inventory, SearchContainerPolicy.Kind type) {
        var settings = settings();
        boolean sameScreen = screen == inventory;
        screen = inventory;
        if (!sameScreen) matcher.clear();
        kind = type;
        persist = switch (kind) {
            case STORAGE -> settings.persistStorageSearch;
            case ITEM_LIST -> settings.persistItemListSearch;
            default -> settings.persistSearchText;
        };
        String initial = sameScreen ? query : persist ? readQuery(settings) : "";

        if (sameScreen && field != null && field.isFocused()) inventory.setFocused(null);
        field = new TextFieldWidget(client.textRenderer, 0, 0, 100, 18, Text.literal("Inventory Search"));
        field.setMaxLength(TEXT_LIMIT);
        field.setDrawsBackground(false);
        field.setText(initial == null ? "" : initial);
        changeQuery(field.getText());
        field.setChangedListener(this::changeQuery);
        layout(inventory);

        ScreenEvents.afterRender(inventory).register((ignored, context, mouseX, mouseY, delta) ->
                draw(client, inventory, context, mouseX, mouseY, delta));
        ScreenInput.allowMouseClick(inventory, (ignored, mouseX, mouseY, button) ->
                !mouseClick(inventory, mouseX, mouseY, button));
        ScreenInput.allowMouseRelease(inventory, (ignored, mouseX, mouseY, button) -> {
            if (screen != inventory || !swallowedClick) return true;
            swallowedClick = false;
            return false;
        });
        ScreenInput.allowKeyPress(inventory, (ignored, key, scan, mods) ->
                !keyPress(client, inventory, key, scan, mods));
        ScreenEvents.remove(inventory).register(ignored -> {
            if (screen != inventory) return;
            screen = null;
            field = null;
            swallowedClick = false;
            matcher.clear();
            if (dirty) ClientConfig.saveConfiguration();
            dirty = false;
        });
    }

    private void changeQuery(String newQuery) {
        query = newQuery;
        var settings = settings();
        if (persist && !query.equals(readQuery(settings))) {
            switch (kind) {
                case STORAGE -> settings.storageSearchText = query;
                case ITEM_LIST -> settings.itemListSearchText = query;
                default -> settings.searchText = query;
            }
            dirty = true;
        }
        Double value = CalculatorEngine.evaluateExpression(query);
        calculation = value == null ? null : CalculatorEngine.format(value);
        if (calculation != null) {
            dirty |= !query.equals(settings.lastCalculationInput) || !calculation.equals(settings.lastCalculationResult);
            settings.lastCalculationInput = query;
            settings.lastCalculationResult = calculation;
        }
    }

    private String readQuery(SearchBarConfig settings) {
        return switch (kind) {
            case STORAGE -> settings.storageSearchText;
            case ITEM_LIST -> settings.itemListSearchText;
            default -> settings.searchText;
        };
    }

    private boolean keyPress(MinecraftClient client, HandledScreen<?> inventory, int key, int scan, int mods) {
        if (screen != inventory || !settings().enabled || !field.isFocused()) return false;
        switch (key) {
            case GLFW.GLFW_KEY_ESCAPE -> inventory.setFocused(null);
            case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER -> {
                if (calculation != null) {
                    var config = settings();
                    if (config.calcEnterCopyResult) client.keyboard.setClipboard(calculation);
                    if (config.calcEnterClearText) field.setText("");
                }
            }
            default -> ScreenInput.keyPressed(field, key, scan, mods);
        }
        return true;
    }

    private boolean mouseClick(HandledScreen<?> inventory, double mouseX, double mouseY, int button) {
        if (screen != inventory || !settings().enabled) return false;
        if (mouseX < x || mouseX >= x + width || mouseY < y || mouseY >= y + height) {
            if (field.isFocused()) inventory.setFocused(null);
            swallowedClick = false;
            return false;
        }
        swallowedClick = true;
        if (button != 0) return true;
        inventory.setFocused(field);
        if (!query.isEmpty() && mouseX >= x + width - CLEAR_WIDTH) field.setText("");
        else ScreenInput.clickTextField(field, mouseX, mouseY);
        return true;
    }

    private void layout(HandledScreen<?> inventory) {
        var access = (HandledScreenAccessor) inventory;
        var config = settings();
        int maxWidth = Math.max(12, Math.min(240, Math.min(inventory.width - 4, access.nef$backgroundWidth() - 4)));
        width = Math.clamp(finiteRound(config.width, 140), Math.min(60, maxWidth), maxWidth);
        height = Math.clamp(finiteRound(config.height, 18), 12, 30);
        int centered = config.centered ? (access.nef$backgroundWidth() - width) / 2 : 0;
        x = Math.clamp(access.nef$left() + centered + finiteRound(config.x, 0), 2,
                Math.max(2, inventory.width - width - 2));
        int preferredY = access.nef$top() - height - 20 + finiteRound(config.y, 8);
        y = Math.clamp(preferredY, 2, Math.max(2, inventory.height - height - 2));
        field.setX(x + 5);
        field.setY(y + Math.max(0, (height - 8) / 2));
        field.setWidth(Math.max(8, width - CLEAR_WIDTH - 9));
    }

    private static int finiteRound(float value, int fallback) {
        return Float.isFinite(value) ? Math.clamp(Math.round(value), -4096, 4096) : fallback;
    }

    private void draw(MinecraftClient client, HandledScreen<?> inventory, DrawContext context, int mouseX, int mouseY,
                      float tickDelta) {
        var config = settings();
        if (screen != inventory || !config.enabled) return;
        GuiMatrix.flush(context);
        int edge = border.resolve(config.border);
        int text = textColor.resolve(config.textColor);
        context.fill(x, y, x + width, y + height, background.resolve(config.background));
        GuiMatrix.border(context, x, y, width, height, edge);
        field.setEditableColor(text);
        if (query.isEmpty() && !field.isFocused()) {
            String placeholder = config.placeholder == null ? "Search..." : config.placeholder;
            context.drawTextWithShadow(client.textRenderer,
                    client.textRenderer.trimToWidth(placeholder, field.getWidth()), field.getX(), field.getY(), text);
        } else {
            field.render(context, mouseX, mouseY, tickDelta);
        }
        if (!query.isEmpty()) {
            int divider = x + width - CLEAR_WIDTH;
            context.fill(divider, y + 3, divider + 1, y + height - 3, edge);
            context.drawCenteredTextWithShadow(client.textRenderer, "×", divider + CLEAR_WIDTH / 2, field.getY(), text);
        }
        if (calculation != null) {
            String result = "= " + calculation;
            int resultWidth = client.textRenderer.getWidth(result);
            int resultX = x + width + 5;
            int resultY = field.getY();
            if (resultX + resultWidth >= inventory.width) {
                resultX = x;
                resultY = Math.max(2, y - 10);
            }
            context.drawTextWithShadow(client.textRenderer, result, resultX, resultY, 0xFFFFFFFF);
        }
    }

    public static void drawSlotDimming(DrawContext context, HandledScreen<?> inventory) {
        SearchBar state = active;
        var config = settings();
        if (state == null || state.screen != inventory || !config.enabled || !config.showItemHighlight
                || state.query.isBlank()) return;
        var accessor = (HandledScreenAccessor) inventory;
        int left = accessor.nef$left();
        int top = accessor.nef$top();
        GuiMatrix.flush(context);
        for (var slot : inventory.getScreenHandler().slots) {
            if (!slot.isEnabled() || state.matcher.matches(slot.getStack(), state.query)) continue;
            GuiMatrix.fillOverlay(context, left + slot.x, top + slot.y, left + slot.x + 16, top + slot.y + 16, 0x80000000);
        }
    }

    private static SearchBarConfig settings() {
        return ClientConfig.configuration().searchBar;
    }
}
