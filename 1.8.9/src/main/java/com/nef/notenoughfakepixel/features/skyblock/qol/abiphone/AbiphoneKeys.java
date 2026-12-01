package com.nef.notenoughfakepixel.features.skyblock.qol.abiphone;

import com.nef.notenoughfakepixel.config.gui.Config;
import com.nef.notenoughfakepixel.env.registers.RegisterEvents;
import com.nef.notenoughfakepixel.serverdata.SkyblockData;
import com.nef.notenoughfakepixel.utils.KeybindHelper;
import net.minecraft.client.Minecraft;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.InputEvent;
import org.lwjgl.input.Keyboard;

@RegisterEvents
public final class AbiphoneKeys {

    @SubscribeEvent
    public void onKeyInput(InputEvent.KeyInputEvent event) {
        if (!Keyboard.isRepeatEvent()) openIfPressed(false);
    }

    @SubscribeEvent
    public void onMouseInput(InputEvent.MouseInputEvent event) {
        openIfPressed(true);
    }

    private void openIfPressed(boolean mouse) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.thePlayer == null || mc.theWorld == null || mc.currentScreen != null) return;
        if (Config.feature == null || !Config.feature.qol.qolAbiphone) return;
        if (!SkyblockData.getCurrentGamemode().isSkyblock()) return;

        int key = Config.feature.qol.qolAbiphoneKey;
        if ((key < 0) != mouse || !KeybindHelper.isKeyPressed(key)) return;
        mc.displayGuiScreen(new AbiphonePanel(Config.feature.qol.qolAbiphoneContacts));
    }
}
