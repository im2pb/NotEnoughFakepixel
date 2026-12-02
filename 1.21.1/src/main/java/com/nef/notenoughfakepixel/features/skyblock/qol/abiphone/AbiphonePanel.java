package com.nef.notenoughfakepixel.features.skyblock.qol.abiphone;

import com.nef.notenoughfakepixel.config.ClientConfig;
import com.nef.notenoughfakepixel.platform.GuiMatrix;
import com.nef.notenoughfakepixel.platform.ScreenInput;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.util.InputUtil;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

public final class AbiphonePanel extends Screen {
    public static final String DEFAULT_CONTACTS = "st_jerry, blacksmith, kat, anita, jacob, rusty, odger, fred, alda, pablo, trevor, talbot, brynmor, plumber_joe, jax, walter, zog, einary, queen_mismyla, ophelia, hoppity, alchemist, jotraeline_greatforge, lumber_merchant, mort, wool_weaver, sirius, maddox, fear_mongerer, elizabeth, dusk, builder, oringo, maxwell";
    private static final Identifier CHEST = Identifier.ofVanilla("textures/gui/container/generic_54.png");
    private static final Pattern SEPARATOR = Pattern.compile("[,;\\n]");
    private static final int MAX_CONTACTS = 200;
    private static final int MAX_NAME_LENGTH = 32;
    private static final int COLUMNS = 9;
    private static final int GRID_COLUMNS = 7;
    private static final int PAGE_SIZE = 28;
    private static final int PREVIOUS = 45;
    private static final int FAVORITES = 47;
    private static final int CLOSE = 49;
    private static final int NEXT = 53;
    private static final int PANEL_WIDTH = 176;
    private static final int PANEL_HEIGHT = 125;

    private final List<String> contacts;
    private List<String> shown;
    private int page;
    private int left;
    private int top;
    private final ItemStack favoritesOn = new ItemStack(Items.LIME_DYE);
    private final ItemStack favoritesOff = new ItemStack(Items.RED_DYE);
    private final ItemStack back = new ItemStack(Items.BARRIER);
    private final ItemStack arrow = new ItemStack(Items.ARROW);

    public AbiphonePanel(String configured) {
        super(Text.literal("Abiphone"));
        List<String> parsed = parseContacts(configured);
        contacts = parsed.isEmpty() ? parseContacts(DEFAULT_CONTACTS) : parsed;
        refresh();
    }

    public static void editContacts() {
        var client = MinecraftClient.getInstance();
        client.setScreen(new ContactsEditor(client.currentScreen));
    }

    @Override
    protected void init() {
        left = (width - PANEL_WIDTH) / 2;
        top = (height - PANEL_HEIGHT - 4) / 2;
        ScreenInput.allowMouseClick(this, (screen, x, y, button) -> !click(x, y, button));
        ScreenInput.allowKeyPress(this, (screen, key, scan, mods) -> {
            var inventory = KeyBindingHelper.getBoundKeyOf(client.options.inventoryKey);
            if (inventory.equals(InputUtil.Type.KEYSYM.createFromCode(key))) {
                close();
                return false;
            }
            return true;
        });
    }

    private void refresh() {
        shown = AbiphoneFavorites.isFavoritesOnly() ? contacts.stream().filter(AbiphoneFavorites::isFavorite).toList() : contacts;
        page = Math.min(page, lastPage());
    }

    private int lastPage() {
        return Math.max(0, (shown.size() - 1) / PAGE_SIZE);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
        GuiMatrix.texture(context, CHEST, left, top, 0, 0, PANEL_WIDTH, PANEL_HEIGHT, 256, 256);
        GuiMatrix.texture(context, CHEST, left, top + PANEL_HEIGHT, 0, 218, PANEL_WIDTH, 4, 256, 256);
        context.drawText(textRenderer, title, left + 8, top + 6, 0xFF404040, false);

        if (shown.isEmpty()) {
            context.drawCenteredTextWithShadow(textRenderer, "No favorites yet", left + PANEL_WIDTH / 2,
                    top + 58, 0xFFFFE7AC);
        }

        int start = page * PAGE_SIZE;
        int end = Math.min(shown.size(), start + PAGE_SIZE);
        for (int i = start; i < end; i++) {
            int slot = contactSlot(i - start);
            drawItem(context, slot, AbiphoneHeads.headFor(shown.get(i)));
        }
        drawItem(context, FAVORITES, AbiphoneFavorites.isFavoritesOnly() ? favoritesOn : favoritesOff);
        drawItem(context, CLOSE, back);
        if (page > 0) drawItem(context, PREVIOUS, arrow);
        if (page < lastPage()) drawItem(context, NEXT, arrow);
        var matrix = new GuiMatrix(context);
        matrix.push();
        try {
            matrix.translate(0, 0, 250);
            for (int i = start; i < end; i++) {
                if (!AbiphoneFavorites.isFavorite(shown.get(i))) continue;
                int slot = contactSlot(i - start);
                context.drawTextWithShadow(textRenderer, "★", slotX(slot) + 10, slotY(slot) - 1, 0xFFFFD700);
            }
        } finally {
            matrix.pop();
        }
        int slot = slotAt(mouseX, mouseY);
        List<Text> tooltip = tooltip(slot);
        if (!tooltip.isEmpty()) {
            GuiMatrix.fillOverlay(context, slotX(slot), slotY(slot), slotX(slot) + 16, slotY(slot) + 16, 0x55FFFFFF);
            context.drawTooltip(textRenderer, tooltip, mouseX, mouseY);
        }
    }

    private void drawItem(DrawContext context, int slot, ItemStack item) {
        context.drawItem(item, slotX(slot), slotY(slot));
    }

    private List<Text> tooltip(int slot) {
        if (slot == CLOSE) return List.of(Text.literal("Close"));
        if (slot == FAVORITES) return List.of(Text.literal(AbiphoneFavorites.isFavoritesOnly()
                ? "Show all contacts" : "Show favorites only"));
        if (slot == PREVIOUS && page > 0) return List.of(Text.literal("Previous Page"));
        if (slot == NEXT && page < lastPage()) return List.of(Text.literal("Next Page"));
        String contact = contactAt(slot);
        if (contact == null) return List.of();
        boolean favorite = AbiphoneFavorites.isFavorite(contact);
        return List.of(Text.literal(displayName(contact)).formatted(Formatting.GREEN),
                Text.literal("Click to call").formatted(Formatting.GRAY),
                Text.literal(favorite ? "Right-click to unfavorite" : "Right-click to favorite").formatted(Formatting.GRAY));
    }

    private boolean click(double mouseX, double mouseY, int button) {
        int slot = slotAt(mouseX, mouseY);
        if (slot < 0 || (button != 0 && button != 1)) return false;
        if (button == 0) {
            switch (slot) {
                case CLOSE -> { close(); return true; }
                case FAVORITES -> {
                    AbiphoneFavorites.toggleFavoritesOnly();
                    page = 0;
                    refresh();
                    return true;
                }
                case PREVIOUS -> { changePage(-1); return true; }
                case NEXT -> { changePage(1); return true; }
                default -> {}
            }
        }
        String contact = contactAt(slot);
        if (contact == null) return false;
        if (button == 1) {
            AbiphoneFavorites.toggleFavorite(contact);
            refresh();
        } else {
            var network = client.getNetworkHandler();
            close();
            if (network != null) network.sendChatCommand("call " + contact);
        }
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        if (vertical == 0) return false;
        changePage(vertical > 0 ? -1 : 1);
        return true;
    }

    private void changePage(int delta) {
        page = Math.clamp(page + delta, 0, lastPage());
    }

    private int slotAt(double x, double y) {
        double relX = x - left - 8;
        double relY = y - top - 18;
        if (relX < 0 || relY < 0 || relX >= COLUMNS * 18 || relY >= 6 * 18
                || relX % 18 >= 16 || relY % 18 >= 16) return -1;
        return (int) (relY / 18) * COLUMNS + (int) (relX / 18);
    }

    private String contactAt(int slot) {
        if (slot < 0) return null;
        int row = slot / COLUMNS - 1;
        int col = slot % COLUMNS - 1;
        if (row < 0 || row >= 4 || col < 0 || col >= GRID_COLUMNS) return null;
        int index = page * PAGE_SIZE + row * GRID_COLUMNS + col;
        return index < shown.size() ? shown.get(index) : null;
    }

    private static int contactSlot(int index) {
        return (1 + index / GRID_COLUMNS) * COLUMNS + 1 + index % GRID_COLUMNS;
    }

    private int slotX(int slot) { return left + 8 + (slot % COLUMNS) * 18; }
    private int slotY(int slot) { return top + 18 + (slot / COLUMNS) * 18; }

    @Override
    public boolean shouldPause() { return false; }

    static List<String> parseContacts(String text) {
        if (text == null || text.trim().isEmpty()) return Collections.emptyList();
        Set<String> names = new LinkedHashSet<>();
        for (String raw : SEPARATOR.split(text)) {
            StringBuilder clean = new StringBuilder(raw.length());
            for (int i = 0; i < raw.length(); i++) {
                char c = raw.charAt(i);
                if (c == '§') { i++; continue; }
                if (c >= 32 && c != 127) clean.append(c);
            }
            String name = clean.toString().trim();
            if (name.isEmpty()) continue;
            if (name.length() > MAX_NAME_LENGTH) name = name.substring(0, MAX_NAME_LENGTH).trim();
            if (name.equalsIgnoreCase("elizabith")) name = "elizabeth";
            names.add(name);
            if (names.size() >= MAX_CONTACTS) break;
        }
        return new ArrayList<>(names);
    }

    static String displayName(String raw) {
        StringBuilder out = new StringBuilder(raw.length());
        boolean startOfWord = true;
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            if (c == '_' || c == ' ') {
                if (out.length() > 0 && out.charAt(out.length() - 1) != ' ') out.append(' ');
                startOfWord = true;
            } else {
                out.append(startOfWord ? Character.toUpperCase(c) : c);
                startOfWord = false;
            }
        }
        return out.toString().trim();
    }


    private static final class ContactsEditor extends Screen {
        private final Screen parent;
        private String draft;

        private ContactsEditor(Screen parent) {
            super(Text.literal("Abiphone Contacts"));
            this.parent = parent;
            this.draft = ClientConfig.configuration().qol.qolAbiphoneContacts;
        }

        @Override
        protected void init() {
            int inputWidth = Math.min(420, width - 24);
            var field = new TextFieldWidget(textRenderer, (width - inputWidth) / 2, height / 2 - 10,
                    inputWidth, 20, title);
            field.setMaxLength(MAX_CONTACTS * (MAX_NAME_LENGTH + 2));
            field.setText(draft == null ? "" : draft);
            field.setChangedListener(value -> draft = value);
            addDrawableChild(field);
            setInitialFocus(field);
            addDrawableChild(ButtonWidget.builder(Text.literal("Save"), button -> {
                ClientConfig.configuration().qol.qolAbiphoneContacts = String.join(", ", parseContacts(draft));
                ClientConfig.saveConfiguration();
                close();
            }).dimensions(width / 2 - 102, height / 2 + 23, 100, 20).build());
            addDrawableChild(ButtonWidget.builder(Text.literal("Cancel"), button -> close())
                    .dimensions(width / 2 + 2, height / 2 + 23, 100, 20).build());
        }

        @Override
        public void render(DrawContext context, int mouseX, int mouseY, float delta) {
            super.render(context, mouseX, mouseY, delta);
            context.drawCenteredTextWithShadow(textRenderer, title, width / 2, height / 2 - 45, 0xFFFFFFFF);
            context.drawCenteredTextWithShadow(textRenderer, "Separate contact names with commas.",
                    width / 2, height / 2 - 28, 0xFFCCCCCC);
        }

        @Override
        public void close() {
            client.setScreen(parent);
        }

        @Override
        public boolean shouldPause() { return false; }
    }
}
