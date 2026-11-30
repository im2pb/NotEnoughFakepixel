package com.nef.notenoughfakepixel.features.skyblock.overlays.inventory.equipment;

import com.nef.notenoughfakepixel.mixin.RecipeBookScreenAccessor;
import com.nef.notenoughfakepixel.platform.ScreenInput;
import com.nef.notenoughfakepixel.platform.GuiMatrix;
import com.nef.notenoughfakepixel.config.ClientConfig;
import com.nef.notenoughfakepixel.env.registers.RegisterInstance;
import com.nef.notenoughfakepixel.features.skyblock.overlays.inventory.equipment.EquipmentStore.Profile;
import com.nef.notenoughfakepixel.mixin.HandledScreenAccessor;
import com.nef.notenoughfakepixel.serverdata.SkyblockData;
import com.nef.notenoughfakepixel.utils.SkyblockItemData;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientWorldEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.block.StainedGlassPaneBlock;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.GenericContainerScreen;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.GenericContainerScreenHandler;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;
import org.lwjgl.glfw.GLFW;

import java.util.Arrays;
import java.util.BitSet;
import java.util.List;
import java.util.Objects;

public final class EquipmentOverlay implements ClientModInitializer {
    private static final Identifier PANEL_TEXTURE = Identifier.of("notenoughfakepixel", "equipment.png");
    private static final int WIDTH = 31;
    private static final int HEIGHT = 86;
    private static final int LEFT_OVERLAP = 7;
    private static final int RIGHT_OVERLAP = 6;
    private static final int SLOT_X = 8;
    private static final int SLOT_Y = 8;
    private static final int SLOT_SIZE = 16;
    private static final int SLOT_PITCH = 18;
    private static final int NARROW_WIDTH = 379;
    private static final int[] MENU_SLOTS = {10, 19, 28, 37};
    private static final List<Text> SLOT_NAMES = List.of(Text.literal("Necklace"), Text.literal("Cloak"),
            Text.literal("Belt"), Text.literal("Gloves or Bracelet"));
    private static final Text OPEN = Text.literal("Click to open Equipment").formatted(Formatting.YELLOW);

    @RegisterInstance
    public static final EquipmentOverlay INSTANCE = new EquipmentOverlay();

    private final EquipmentStore store = new EquipmentStore(
            FabricLoader.getInstance().getConfigDir().resolve("Notenoughfakepixel/equipment-fabric.snbt"));
    private final ItemStack[] pending = new ItemStack[MENU_SLOTS.length];
    private GenericContainerScreenHandler observedMenu;
    private Profile profile;
    private List<ItemStack> snapshot = List.of();
    private long nextCommandAt;

    private EquipmentOverlay() {}

    @Override
    public void onInitializeClient() {
        store.load();
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if (!(screen instanceof InventoryScreen inventory)) return;

            var consumedButtons = new BitSet();
            ScreenEvents.afterRender(inventory).register((ignored, context, mouseX, mouseY, delta) ->
                    render(client, inventory, context, mouseX, mouseY));
            ScreenInput.allowMouseClick(inventory, (ignored, mouseX, mouseY, button) -> {
                boolean allowed = allowClick(client, inventory, mouseX, mouseY, button);
                consumedButtons.set(button, !allowed);
                return allowed;
            });
            ScreenInput.allowMouseRelease(inventory, (ignored, mouseX, mouseY, button) -> {
                boolean allowed = !consumedButtons.get(button);
                consumedButtons.clear(button);
                return allowed;
            });
        });
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            updateProfile(client);
            if (observedMenu != null && (!(client.currentScreen instanceof GenericContainerScreen menu)
                    || menu.getScreenHandler() != observedMenu)) clearMenu();
        });
        ClientWorldEvents.AFTER_CLIENT_WORLD_CHANGE.register((client, world) -> clearMenu());
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(() -> {
            profile = null;
            snapshot = List.of();
            nextCommandAt = 0;
            clearMenu();
        }));
    }

    public void contentsReceived(MinecraftClient client, int syncId, List<ItemStack> contents) {
        var menu = equipmentMenu(client, syncId);
        if (menu == null || contents.size() < menu.getRows() * 9) return;

        observe(client, menu);
        for (int i = 0; i < MENU_SLOTS.length; i++) pending[i] = equippedItem(contents.get(MENU_SLOTS[i]));
        publish(client);
    }

    public void slotReceived(MinecraftClient client, int syncId, int slot, ItemStack stack) {
        for (int i = 0; i < MENU_SLOTS.length; i++) {
            if (slot != MENU_SLOTS[i]) continue;
            var menu = equipmentMenu(client, syncId);
            if (menu == null) return;

            observe(client, menu);
            pending[i] = equippedItem(stack);
            publish(client);
            return;
        }
    }

    private static GenericContainerScreenHandler equipmentMenu(MinecraftClient client, int syncId) {
        if (syncId <= 0 || client.player == null || client.world == null || !SkyblockData.isSkyblock()
                || !(client.currentScreen instanceof GenericContainerScreen screen)) return null;

        var menu = screen.getScreenHandler();
        if (menu.syncId != syncId || menu != client.player.currentScreenHandler || menu.getRows() < 5) return null;

        String title = Formatting.strip(screen.getTitle().getString()).strip();
        return title.equals("Your Equipment and Stats") || title.equals("Your Equipment") ? menu : null;
    }

    private static ItemStack equippedItem(ItemStack stack) {
        // Fakepixel uses a gray pane for an empty equipment slot.
        if (stack.getItem() instanceof BlockItem item && item.getBlock() instanceof StainedGlassPaneBlock
                && SkyblockItemData.id(stack).isEmpty()) return ItemStack.EMPTY;
        return stack.copy();
    }

    private void observe(MinecraftClient client, GenericContainerScreenHandler menu) {
        updateProfile(client);
        if (menu != observedMenu) {
            clearMenu();
            observedMenu = menu;
        }
    }

    private void publish(MinecraftClient client) {
        for (ItemStack item : pending) {
            if (item == null) return;
        }
        snapshot = List.of(pending);
        store.save(profile, client.world.getRegistryManager(), snapshot);
    }

    private void updateProfile(MinecraftClient client) {
        Profile current = client.player == null || client.world == null
                ? null : new Profile(client.player.getUuid(), SkyblockData.currentProfile());
        if (Objects.equals(profile, current)) return;

        profile = current;
        snapshot = current == null ? List.of() : store.read(current, client.world.getRegistryManager());
        clearMenu();
    }

    private void clearMenu() {
        observedMenu = null;
        Arrays.fill(pending, null);
    }

    private void render(MinecraftClient client, InventoryScreen inventory, DrawContext context, int mouseX, int mouseY) {
        Panel panel = panel(client, inventory);
        if (panel == null) return;

        GuiMatrix.texture(context, PANEL_TEXTURE, panel.x(), panel.y(), 0F, 0F, WIDTH, HEIGHT, WIDTH, HEIGHT);
        int hovered = -1;
        for (int index = 0; index < MENU_SLOTS.length; index++) {
            int x = panel.x() + SLOT_X;
            int y = panel.y() + SLOT_Y + index * SLOT_PITCH;
            if (index < snapshot.size()) {
                ItemStack item = snapshot.get(index);
                if (!item.isEmpty()) {
                    context.drawItem(item, x, y);
                    GuiMatrix.stackOverlay(context, client.textRenderer, item, x, y);
                }
            }
            if (mouseX >= x && mouseX < x + SLOT_SIZE && mouseY >= y && mouseY < y + SLOT_SIZE) hovered = index;
        }

        if (!panel.contains(mouseX, mouseY) || !inventory.getScreenHandler().getCursorStack().isEmpty()) return;
        if (hovered >= 0 && hovered < snapshot.size() && !snapshot.get(hovered).isEmpty()) {
            context.drawItemTooltip(client.textRenderer, snapshot.get(hovered), mouseX, mouseY);
        } else {
            List<Text> lines = hovered >= 0 ? List.of(SLOT_NAMES.get(hovered), OPEN) : List.of(OPEN);
            context.drawTooltip(client.textRenderer, lines, mouseX, mouseY);
        }
    }

    private boolean allowClick(MinecraftClient client, InventoryScreen inventory, double mouseX, double mouseY, int button) {
        Panel panel = panel(client, inventory);
        if (panel == null || !panel.contains(mouseX, mouseY)) return true;

        long now = Util.getMeasuringTimeMs();
        var handler = client.getNetworkHandler();
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && inventory.getScreenHandler().getCursorStack().isEmpty()
                && handler != null && now >= nextCommandAt) {
            handler.sendChatCommand("equipment");
            nextCommandAt = now + 1_000;
        }
        return false;
    }

    private static Panel panel(MinecraftClient client, InventoryScreen inventory) {
        if (client.currentScreen != inventory || client.player == null || client.player.currentScreenHandler != inventory.getScreenHandler()
                || !SkyblockData.isSkyblock() || !ClientConfig.configuration().overlays.equipment) return null;

        var bounds = (HandledScreenAccessor) inventory;
        return panelBounds(bounds.nef$left(), bounds.nef$top(), bounds.nef$backgroundWidth(), inventory.width,
                ((RecipeBookScreenAccessor) inventory).nef$recipeBook().isOpen());
    }

    private static Panel panelBounds(int inventoryX, int inventoryY, int inventoryWidth, int screenWidth, boolean recipeBookOpen) {
        if (recipeBookOpen && screenWidth < NARROW_WIDTH) return null;

        int left = inventoryX - WIDTH + LEFT_OVERLAP;
        if (!recipeBookOpen && left >= 0) return new Panel(left, inventoryY);

        int right = inventoryX + inventoryWidth - RIGHT_OVERLAP;
        return right + WIDTH <= screenWidth ? new Panel(right, inventoryY) : null;
    }

    private record Panel(int x, int y) {
        boolean contains(double mouseX, double mouseY) {
            return mouseX >= x && mouseX < x + WIDTH && mouseY >= y && mouseY < y + HEIGHT;
        }
    }
}
