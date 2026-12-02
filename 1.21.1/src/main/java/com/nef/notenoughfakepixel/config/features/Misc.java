package com.nef.notenoughfakepixel.config.features;

import com.google.gson.annotations.Expose;
import com.nef.notenoughfakepixel.features.skyblock.dungeons.TerminalSimulator;
import io.github.notenoughupdates.moulconfig.annotations.ConfigEditorBoolean;
import io.github.notenoughupdates.moulconfig.annotations.ConfigEditorButton;
import io.github.notenoughupdates.moulconfig.annotations.ConfigEditorDropdown;
import io.github.notenoughupdates.moulconfig.annotations.ConfigEditorSlider;
import io.github.notenoughupdates.moulconfig.annotations.ConfigOption;

public class Misc {
    @Expose
    @ConfigOption(name = "Chat History Limit", desc = "Maximum lines kept in the current chat history")
    @ConfigEditorSlider(minValue = 100, maxValue = 5000, minStep = 100)
    public int qolChatHistoryLines = 1000;


    @Expose
    @ConfigOption(name = "Scrollable Tooltips", desc = "Scroll tall item tooltips with the mouse wheel or arrow keys")
    @ConfigEditorBoolean
    public boolean qolScrollableTooltips = true;

    @Expose
    @ConfigOption(name = "Copy Chat Message", desc = "Add a clipboard button to chat messages")
    @ConfigEditorBoolean
    public boolean qolCopyChatMsg = true;

    @Expose
    @ConfigOption(name = "Copy Chat Button", desc = "Button to copy chat")
    @ConfigEditorDropdown(values = {
            "Legacy Emoji",
            "[COPY]"
    })
    public String copyChatString = "Legacy Emoji";


    @Expose
    @ConfigOption(name = "Always Sprint", desc = "Sprint automatically whenever normal movement allows it")
    @ConfigEditorBoolean
    public boolean qolAlwaysSprint = true;

    @Expose
    @ConfigOption(name = "Mod Sounds", desc = "Play notification and feedback sounds added by NotEnoughFakepixel")
    @ConfigEditorBoolean
    public boolean enableSounds = true;

    @ConfigOption(name = "Terminal Simulator", desc = "Practice four Dungeon terminals locally")
    @ConfigEditorButton(buttonText = "Open")
    public transient Runnable termSim = TerminalSimulator::openFromConfig;

}

