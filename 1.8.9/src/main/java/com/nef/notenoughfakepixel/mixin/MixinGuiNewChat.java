package com.nef.notenoughfakepixel.mixin;

import com.nef.notenoughfakepixel.config.gui.Config;
import net.minecraft.client.gui.GuiNewChat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

@Mixin(GuiNewChat.class)
public class MixinGuiNewChat {
    @ModifyConstant(method = "setChatLine", constant = @Constant(intValue = 100), require = 2)
    private int nef$chatHistoryLimit(int vanillaLimit) {
        if (Config.feature == null) return vanillaLimit;
        return Math.max(vanillaLimit, Math.min(5000, Config.feature.misc.qolChatHistoryLines));
    }
}
