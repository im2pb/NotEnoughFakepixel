package com.nef.notenoughfakepixel.config.features;

import com.google.gson.annotations.Expose;
import io.github.notenoughupdates.moulconfig.annotations.*;
import org.lwjgl.glfw.GLFW;

public class ProtectionConfig {
    @Expose
    @ConfigOption(name = "Enabled", desc = "Protect items by their SkyBlock item UUID.")
    @ConfigEditorBoolean
    public boolean enabled = true;

    @Expose
    @ConfigOption(name = "Protect Hovered Item", desc = "Toggle protection for the item under the cursor in an inventory")
    @ConfigEditorKeybind(defaultKey = GLFW.GLFW_KEY_UNKNOWN)
    public int protectKey = GLFW.GLFW_KEY_UNKNOWN;

    @Expose
    @ConfigOption(name = "Show Protected Star", desc = "Show a small star on protected items.")
    @ConfigEditorBoolean
    public boolean showProtectedStar = true;

    @Expose
    @ConfigOption(name = "Star Opacity", desc = "Opacity of the protected-item indicator.")
    @ConfigEditorSlider(minValue = 0f, maxValue = 1f, minStep = 0.05f)
    public float starOpacity = 1f;

    @Expose
    @ConfigOption(name = "Chat Notifications", desc = "Notify when an item is protected or an unsafe action is blocked.")
    @ConfigEditorBoolean
    public boolean showChatNotifications = true;
}
