package com.nef.notenoughfakepixel.mixin;

import com.nef.notenoughfakepixel.features.skyblock.diana.DianaBurrows;
import com.nef.notenoughfakepixel.features.skyblock.diana.DianaContext;
import com.nef.notenoughfakepixel.features.skyblock.mining.crystalhollows.waypoints.CrystalHollowsWaypoints;
import com.nef.notenoughfakepixel.features.skyblock.qol.customaliases.CustomAliases;
import com.nef.notenoughfakepixel.features.skyblock.qol.shortcuts.SkyblockShortcuts;
import net.minecraft.client.Keyboard;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Keyboard.class)
abstract class KeyboardMixin {
    @Shadow @Final private MinecraftClient client;

    @Inject(method = "onKey", at = @At("HEAD"), cancellable = true)
    private void nef$handleSkyblockShortcuts(long window, int action, KeyInput input,
                                            CallbackInfo callback) {
        int key = input.key();
        if (window == client.getWindow().getHandle() && ((DianaContext.active() && DianaBurrows.INSTANCE.warpKey(client, key, action))
                || CrystalHollowsWaypoints.handleKey(client, key, action)
                || SkyblockShortcuts.handleKey(client, key, action)
                || CustomAliases.INSTANCE.handleKey(client, key, action))) {
            callback.cancel();
        }
    }
}
