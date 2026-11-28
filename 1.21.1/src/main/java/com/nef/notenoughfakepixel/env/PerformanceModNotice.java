package com.nef.notenoughfakepixel.env;

import com.nef.notenoughfakepixel.env.registers.RegisterEvents;
import com.nef.notenoughfakepixel.serverdata.SkyblockData;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.ClickEvent;
import net.minecraft.text.HoverEvent;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

@RegisterEvents
public final class PerformanceModNotice implements ClientModInitializer {
    private static final String SODIUM_URL = "https://modrinth.com/mod/sodium/versions?c=release&g=1.21.1&l=fabric";
    private boolean checked;

    @Override
    public void onInitializeClient() {
        ClientTickEvents.END_CLIENT_TICK.register(this::checkOnSkyblockEntry);
    }

    private void checkOnSkyblockEntry(MinecraftClient client) {
        if (checked || client.player == null || !SkyblockData.isSkyblock()) return;

        checked = true;
        if (!hasPerformanceMod(FabricLoader.getInstance())) {
            client.inGameHud.getChatHud().addMessage(notice());
        }
    }

    private static boolean hasPerformanceMod(FabricLoader loader) {
        return loader.isModLoaded("sodium") || loader.isModLoaded("optifine") || loader.isModLoaded("optifabric")
                // OptiFine can also be on the active classpath without Fabric mod metadata.
                || PerformanceModNotice.class.getClassLoader().getResource("net/optifine/Config.class") != null;
    }

    private static Text notice() {
        return Text.literal("[NEF] ").formatted(Formatting.BLUE)
                .append(Text.literal("Try Sodium for better performance on Fabric. ").formatted(Formatting.YELLOW))
                .append(Text.literal("[Download Sodium]").formatted(Formatting.AQUA, Formatting.UNDERLINE)
                        .styled(style -> style.withClickEvent(new ClickEvent(ClickEvent.Action.OPEN_URL, SODIUM_URL))
                                .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT,
                                        Text.literal("Open Sodium downloads for Fabric 1.21.1")))));
    }
}
