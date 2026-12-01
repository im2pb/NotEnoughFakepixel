package com.nef.notenoughfakepixel.features.inventory.search;

import com.nef.notenoughfakepixel.config.features.SearchBarConfig;
import com.nef.notenoughfakepixel.config.gui.Config;
import com.nef.notenoughfakepixel.env.registers.RegisterEvents;
import com.nef.notenoughfakepixel.mixin.accesors.AccessorGuiContainer;
import com.nef.notenoughfakepixel.utils.CalculatorEngine;
import com.nef.notenoughfakepixel.utils.ColorUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.item.ItemStack;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.Slot;
import net.minecraftforge.client.event.GuiOpenEvent;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;

import java.awt.Color;

@RegisterEvents
public class SearchBar {
    private static final int MAX_TEXT_LENGTH = 120;
    private static final int CLEAR_BUTTON_WIDTH = 16;
    private static final int TEXT_INSET_X = 5;
    private static final int DEFAULT_WIDTH = 140;
    private static final int DEFAULT_HEIGHT = 18;

    private GuiScreen activeScreen;
    private GuiTextField field;
    private int outerX;
    private int outerY;
    private int fieldOuterWidth;
    private int fieldOuterHeight;
    private String activeQuery = "";
    private SearchContainerPolicy.Kind activeConsumer = SearchContainerPolicy.Kind.PLAYER_INVENTORY;
    private String cachedCalculation;
    private String cachedCalculationInput;

    private static GuiContainer cachedContextGui;
    private static Container cachedContextContainer;
    private static SearchContainerPolicy.Kind cachedContextKind = SearchContainerPolicy.Kind.NONE;

    @SubscribeEvent
    public void onGuiOpen(GuiOpenEvent event) {
        if (activeScreen != null && activeScreen != event.gui) saveCurrentQuery();
        activeScreen = event.gui;
        field = null;
        SearchMatcher.clearCache();
        invalidateGuiQueryCache();
        invalidateCalculation();

        if (isSearchEnabled() && isSupportedGui(event.gui)) {
            activeConsumer = resolveConsumer((GuiContainer) event.gui);
            setConsumerQuery(getInitialQuery());
        }
    }

    @SubscribeEvent
    public void onDrawPost(GuiScreenEvent.DrawScreenEvent.Post event) {
        if (!isSearchEnabled() || !isSupportedGui(event.gui)) {
            deactivateSearchField();
            return;
        }

        GuiContainer gui = (GuiContainer) event.gui;
        ensureField(gui);
        if (field == null) return;
        updateConsumer(gui);
        updateFieldGeometry(gui);
        drawField();
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onKeyboard(GuiScreenEvent.KeyboardInputEvent.Pre event) {
        if (!isSearchEnabled() || !isSupportedGui(event.gui)) {
            deactivateSearchField();
            return;
        }

        if (field == null || !field.isFocused()) return;
        if (!Keyboard.getEventKeyState()) return;
        int key = Keyboard.getEventKey();
        Minecraft mc = Minecraft.getMinecraft();

        int inventoryKey = mc != null && mc.gameSettings != null && mc.gameSettings.keyBindInventory != null
                ? mc.gameSettings.keyBindInventory.getKeyCode() : 0;

        if (key == Keyboard.KEY_ESCAPE) {
            field.setFocused(false);
            event.setCanceled(true);
            return;
        }
        boolean isInventoryKey = inventoryKey != 0 && key == inventoryKey;
        char typedCharacter = Keyboard.getEventCharacter();
        boolean printableInventoryKey = isInventoryKey
                && typedCharacter >= 32 && typedCharacter != 127
                && !Character.isISOControl(typedCharacter);
        if (isInventoryKey && !printableInventoryKey) {
            field.setFocused(false);
            updateQueryState();
            return;
        }

        if (key == Keyboard.KEY_RETURN || key == Keyboard.KEY_NUMPADENTER) {
            calculateIfNeeded();
            if (cachedCalculation != null) {
                SearchBarConfig config = getConfig();
                if (config != null) {
                    if (config.calcEnterCopyResult) {
                        try {
                            com.nef.notenoughfakepixel.utils.Utils.copyToClipboard(cachedCalculation);
                        } catch (RuntimeException ignored) { }
                    }
                    if (config.calcEnterClearText) {
                        field.setText("");
                        updateQueryState();
                    }
                }
                event.setCanceled(true);
                return;
            }
        }

        String previousText = field.getText();
        field.textboxKeyTyped(Keyboard.getEventCharacter(), key);
        if (!previousText.equals(field.getText())) {
            updateQueryState();
        }
        event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onMouse(GuiScreenEvent.MouseInputEvent.Pre event) {
        if (!isSearchEnabled() || !isSupportedGui(event.gui)) {
            deactivateSearchField();
            return;
        }

        Minecraft mc = Minecraft.getMinecraft();
        if (field == null || mc == null || mc.displayWidth <= 0 || mc.displayHeight <= 0) return;

        updateFieldGeometry((GuiContainer) event.gui);
        int button = Mouse.getEventButton();
        if (button < 0 || !Mouse.getEventButtonState()) return;

        ScaledResolution resolution = new ScaledResolution(mc);
        int mouseX = (int) ((long) Mouse.getEventX() * resolution.getScaledWidth() / mc.displayWidth);
        int mouseY = resolution.getScaledHeight()
                - (int) ((long) Mouse.getEventY() * resolution.getScaledHeight() / mc.displayHeight) - 1;
        if (isInsideField(mouseX, mouseY)) {
            if (button == 0 && !activeQuery.isEmpty()
                    && mouseX >= outerX + fieldOuterWidth - CLEAR_BUTTON_WIDTH) {
                field.setText("");
                field.setFocused(true);
                updateQueryState();
            } else if (button == 0) {
                int clickX = clamp(mouseX, field.xPosition, field.xPosition + field.width);
                field.mouseClicked(clickX, field.yPosition + 1, button);
                field.setFocused(true);
            }
            event.setCanceled(true);
        } else if (field.isFocused()) {
            field.setFocused(false);
            updateQueryState();
        }
    }

    private static boolean isSupportedGui(GuiScreen screen) {
        return screen instanceof GuiContainer && getContextKind((GuiContainer) screen) != SearchContainerPolicy.Kind.NONE;
    }

    public static String slotQuery(GuiContainer gui) {
        SearchBarConfig config = getConfig();
        if (config == null || !config.enabled || !config.showItemHighlight || !isSupportedGui(gui)) return null;
        String query = queryForConsumer(config, resolveConsumer(gui));
        return query.trim().isEmpty() ? null : query;
    }

    public static void renderUnmatchedSlot(Slot slot, String query) {
        if (query == null) return;
        ItemStack stack = slot.getStack();
        if (stack != null && stack.stackSize > 0 && SearchMatcher.matches(stack, query)) return;

        int x = slot.xDisplayPosition;
        int y = slot.yDisplayPosition;
        boolean depthEnabled = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
        GlStateManager.disableDepth();
        try {
            Gui.drawRect(x, y, x + 16, y + 16, 0x80000000);
        } finally {
            GlStateManager.color(1f, 1f, 1f, 1f);
            if (depthEnabled) GlStateManager.enableDepth();
        }
    }

    private void ensureField(GuiContainer screen) {
        if (field != null && activeScreen == screen) return;
        activeScreen = screen;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null || mc.fontRendererObj == null) return;

        activeConsumer = resolveConsumer(screen);
        field = new GuiTextField(991, mc.fontRendererObj, 0, 0, 100, DEFAULT_HEIGHT);
        field.setMaxStringLength(MAX_TEXT_LENGTH);
        field.setEnableBackgroundDrawing(false);
        field.setFocused(false);

        field.setText(getInitialQuery());
        updateQueryState();
    }

    private void updateFieldGeometry(GuiContainer gui) {
        SearchBarConfig config = getConfig();
        if (config == null || field == null || gui == null) return;

        int screenWidth = Math.max(1, gui.width);
        int screenHeight = Math.max(1, gui.height);
        int panelLeft;
        int panelTop;
        int panelWidth;

        try {
            AccessorGuiContainer accessor = (AccessorGuiContainer) gui;
            panelLeft = accessor.getGuiLeft();
            panelTop = accessor.getGuiTop();
            panelWidth = accessor.getXSize();
            if (panelWidth <= 0 || panelWidth > screenWidth * 2) panelWidth = screenWidth;
        } catch (RuntimeException ignored) {
            panelLeft = 0;
            panelTop = 0;
            panelWidth = screenWidth;
        }

        int screenWidthWithMargins = Math.max(1, screenWidth - 4);
        int minWidth = Math.min(60, screenWidthWithMargins);
        int maxWidth = Math.min(240, screenWidthWithMargins);
        if (panelWidth > 0) {
            int panelMaxWidth = Math.max(minWidth, panelWidth - 4);
            maxWidth = Math.min(maxWidth, panelMaxWidth);
        }
        maxWidth = Math.max(minWidth, maxWidth);

        int width = sanitizeDimension(config.width, DEFAULT_WIDTH, minWidth, maxWidth);
        int maxHeight = Math.max(12, Math.min(30, screenHeight - 4));
        int height = sanitizeDimension(config.height, DEFAULT_HEIGHT, 12, maxHeight);

        int configuredX = sanitizeCoordinate(config.x);
        int configuredY = sanitizeCoordinate(config.y);
        int desiredX = config.centered
                ? panelLeft + (panelWidth - width) / 2 + configuredX
                : panelLeft + configuredX;

        int desiredY = panelTop - height - 20 + configuredY;

        int xMargin = screenWidth >= width + 4 ? 2 : 0;
        int yMargin = screenHeight >= height + 4 ? 2 : 0;
        outerX = clamp(desiredX, xMargin, Math.max(xMargin, screenWidth - width - xMargin));
        outerY = clamp(desiredY, yMargin, Math.max(yMargin, screenHeight - height - yMargin));
        fieldOuterWidth = width;
        fieldOuterHeight = height;

        field.xPosition = outerX + TEXT_INSET_X;
        field.yPosition = outerY + Math.max(0, (height - 8) / 2);
        field.width = Math.max(12, width - CLEAR_BUTTON_WIDTH - (TEXT_INSET_X * 2));
        field.height = height;
    }

    private void drawField() {
        SearchBarConfig config = getConfig();
        Minecraft mc = Minecraft.getMinecraft();
        if (config == null || field == null || mc == null || mc.fontRendererObj == null) return;

        try {
            Color bg = safeColor(config.background, new Color(0, 0, 0, 160));
            Color border = safeColor(config.border, new Color(255, 255, 255, 180));
            Color text = safeColor(config.textColor, Color.WHITE);

            int x = outerX;
            int y = outerY;
            int width = fieldOuterWidth;
            int height = fieldOuterHeight;
            if (width <= 0 || height <= 0) return;

            Gui.drawRect(x, y, x + width, y + height, bg.getRGB());
            Gui.drawRect(x, y, x + width, y + 1, border.getRGB());
            Gui.drawRect(x, y + height - 1, x + width, y + height, border.getRGB());
            Gui.drawRect(x, y, x + 1, y + height, border.getRGB());
            Gui.drawRect(x + width - 1, y, x + width, y + height, border.getRGB());
            field.setTextColor(text.getRGB());

            if (field.getText().isEmpty() && !field.isFocused()) {
                String placeholder = config.placeholder == null ? "Search..." : config.placeholder;
                placeholder = mc.fontRendererObj.trimStringToWidth(placeholder, Math.max(0, field.width));
                mc.fontRendererObj.drawStringWithShadow(placeholder, field.xPosition, field.yPosition, text.getRGB());
            } else {
                field.drawTextBox();
            }

            if (!field.getText().isEmpty() && width >= CLEAR_BUTTON_WIDTH + 30) {
                int dividerX = x + width - CLEAR_BUTTON_WIDTH;
                Gui.drawRect(dividerX, y + 3, dividerX + 1, y + height - 3, border.getRGB());
                String clearGlyph = "x";
                int glyphWidth = mc.fontRendererObj.getStringWidth(clearGlyph);
                mc.fontRendererObj.drawStringWithShadow(clearGlyph,
                        dividerX + (CLEAR_BUTTON_WIDTH - glyphWidth) / 2,
                        y + Math.max(2, (height - 8) / 2), text.getRGB());
            }

            calculateIfNeeded();
            if (cachedCalculation != null) {
                mc.fontRendererObj.drawStringWithShadow("= " + cachedCalculation, x + width + 5,
                        y + Math.max(2, (height - 8) / 2), 0xFFFFFFFF);
            }
        } catch (RuntimeException ignored) { }
    }

    private static Color safeColor(String value, Color fallback) {
        try {
            Color parsed = ColorUtils.getColor(value);
            return parsed == null ? fallback : parsed;
        } catch (RuntimeException ignored) {
            return fallback;
        }
    }

    private void calculateIfNeeded() {
        if (activeQuery.equals(cachedCalculationInput)) return;
        cachedCalculationInput = activeQuery;
        Double value = CalculatorEngine.evaluateExpression(activeQuery);
        cachedCalculation = value == null ? null : CalculatorEngine.format(value);
        SearchBarConfig config = getConfig();
        if (cachedCalculation != null && config != null) {
            config.lastCalculationInput = activeQuery;
            config.lastCalculationResult = cachedCalculation;
        }
    }

    private void invalidateCalculation() {
        cachedCalculationInput = null;
        cachedCalculation = null;
    }

    private void deactivateSearchField() {
        if (field != null && field.isFocused()) field.setFocused(false);
    }

    private void setConsumerQuery(String query) {
        activeQuery = query;
        SearchBarConfig config = getConfig();
        if (config == null) return;
        switch (activeConsumer) {
            case STORAGE: config.storageSearchText = query; break;
            case ITEM_LIST: config.itemListSearchText = query; break;
            default: config.searchText = query; break;
        }
    }

    private void updateQueryState() {
        setConsumerQuery(field.getText());
        calculateIfNeeded();
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        SearchMatcher.beginClientTick();
        if (field != null && field.isFocused()) field.updateCursorCounter();
    }

    private void updateConsumer(GuiContainer gui) {
        SearchContainerPolicy.Kind next = resolveConsumer(gui);
        if (next == activeConsumer) return;
        saveCurrentQuery();
        activeConsumer = next;
        field.setText(getInitialQuery());
        updateQueryState();
    }

    private String getInitialQuery() {
        SearchBarConfig config = getConfig();
        return config != null && shouldPersist(config) ? queryForConsumer(config, activeConsumer) : "";
    }

    private boolean shouldPersist(SearchBarConfig config) {
        switch (activeConsumer) {
            case STORAGE: return config.persistStorageSearch;
            case ITEM_LIST: return config.persistItemListSearch;
            default: return config.persistSearchText;
        }
    }

    private void saveCurrentQuery() {
        if (field == null) return;
        updateQueryState();
        SearchBarConfig config = getConfig();
        if (config != null && shouldPersist(config)) {
            try {
                Config.saveConfig();
            } catch (RuntimeException ignored) { }
        }
    }

    private boolean isInsideField(int mouseX, int mouseY) {
        return mouseX >= outerX && mouseX < outerX + fieldOuterWidth
                && mouseY >= outerY && mouseY < outerY + fieldOuterHeight;
    }

    private static int sanitizeDimension(float value, int fallback, int min, int max) {
        int safeMax = Math.max(min, max);
        if (Float.isNaN(value) || Float.isInfinite(value)) return clamp(fallback, min, safeMax);
        return clamp(Math.round(value), min, safeMax);
    }

    private static int sanitizeCoordinate(float value) {
        if (Float.isNaN(value) || Float.isInfinite(value)) return 0;
        return clamp(Math.round(value), -4096, 4096);
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    private static SearchContainerPolicy.Kind getContextKind(GuiContainer gui) {
        if (gui == null) return SearchContainerPolicy.Kind.NONE;
        if (cachedContextGui != gui || cachedContextContainer != gui.inventorySlots) {
            updateContextCache(gui);
        }
        return cachedContextKind;
    }

    private static void updateContextCache(GuiContainer gui) {
        cachedContextGui = gui;
        cachedContextContainer = gui == null ? null : gui.inventorySlots;
        cachedContextKind = gui == null ? SearchContainerPolicy.Kind.NONE : SearchContainerPolicy.resolve(gui);
    }

    private static SearchContainerPolicy.Kind resolveConsumer(GuiContainer gui) {
        SearchContainerPolicy.Kind kind = getContextKind(gui);
        return kind == SearchContainerPolicy.Kind.STORAGE || kind == SearchContainerPolicy.Kind.ITEM_LIST
                ? kind : SearchContainerPolicy.Kind.PLAYER_INVENTORY;
    }

    private static String queryForConsumer(SearchBarConfig config, SearchContainerPolicy.Kind consumer) {
        String query;
        switch (consumer) {
            case STORAGE: query = config.storageSearchText; break;
            case ITEM_LIST: query = config.itemListSearchText; break;
            default: query = config.searchText; break;
        }
        return query == null ? "" : query;
    }

    private static void invalidateGuiQueryCache() {
        cachedContextGui = null;
        cachedContextContainer = null;
        cachedContextKind = SearchContainerPolicy.Kind.NONE;
    }

    private static SearchBarConfig getConfig() {
        return Config.feature == null ? null : Config.feature.searchBar;
    }

    private static boolean isSearchEnabled() {
        SearchBarConfig config = getConfig();
        return config != null && config.enabled;
    }
}
