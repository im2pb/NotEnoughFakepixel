package com.nef.notenoughfakepixel.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.nef.notenoughfakepixel.config.ClientConfig;
import com.nef.notenoughfakepixel.features.skyblock.mining.crystalhollows.waypoints.CrystalHollowsWaypoints;
import com.nef.notenoughfakepixel.features.skyblock.qol.CopyChatMessage;
import net.minecraft.client.gui.hud.ChatHud;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

@Mixin(ChatHud.class)
abstract class ChatHudMixin {
    @ModifyConstant(method = {
            "addVisibleMessage",
            "addMessage(Lnet/minecraft/client/gui/hud/ChatHudLine;)V"
    }, constant = @Constant(intValue = 100), require = 2)
    private int nef$chatHistoryLimit(int vanillaLimit) {
        return Math.clamp(ClientConfig.configuration().misc.qolChatHistoryLines, vanillaLimit, 5000);
    }

    @ModifyExpressionValue(method = "addVisibleMessage", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/hud/ChatHudLine;content()Lnet/minecraft/text/Text;"))
    private Text nef$addChatButtons(Text message) {
        var settings = ClientConfig.configuration().misc;
        Text displayed = settings.qolCopyChatMsg ? CopyChatMessage.withCopyButton(message, settings.copyChatString) : message;
        return CrystalHollowsWaypoints.decorateChat(message, displayed);
    }
}
