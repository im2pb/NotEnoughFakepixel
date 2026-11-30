package com.nef.notenoughfakepixel.config;

import com.nef.notenoughfakepixel.Configuration;
import com.nef.notenoughfakepixel.config.gui.annotations.ConfigTitleDisplay;
import com.nef.notenoughfakepixel.config.gui.editors.GuiOptionEditorTitleDisplay;
import io.github.notenoughupdates.moulconfig.managed.ManagedConfigBuilder;

final class MoulConfigEditors {
    private MoulConfigEditors() {}

    static void register(ManagedConfigBuilder<Configuration> builder) {
        builder.customProcessor(ConfigTitleDisplay.class, GuiOptionEditorTitleDisplay::new);
    }
}
