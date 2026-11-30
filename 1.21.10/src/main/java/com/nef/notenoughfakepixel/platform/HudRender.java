package com.nef.notenoughfakepixel.platform;

import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.List;

public final class HudRender {
    private static final List<HudElement> CALLBACKS = new ArrayList<>();

    static {
        HudElementRegistry.addLast(Identifier.of("notenoughfakepixel", "overlays"), (context, ticks) -> {
            for (HudElement callback : CALLBACKS) callback.render(context, ticks);
        });
    }

    private HudRender() {}

    public static void register(HudElement callback) {
        CALLBACKS.add(callback);
    }
}
