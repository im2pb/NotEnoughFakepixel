package com.nef.notenoughfakepixel.platform;

import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;

public final class HudRender {
    private HudRender() {}

    public static void register(HudRenderCallback callback) {
        HudRenderCallback.EVENT.register(callback);
    }
}
