package com.nef.notenoughfakepixel.platform;

import net.minecraft.text.ClickEvent;
import net.minecraft.text.HoverEvent;
import net.minecraft.text.Text;

public final class TextActions {
    private TextActions() {}

    public static ClickEvent openUrl(String url) {
        return new ClickEvent(ClickEvent.Action.OPEN_URL, url);
    }

    public static ClickEvent copy(String text) {
        return new ClickEvent(ClickEvent.Action.COPY_TO_CLIPBOARD, text);
    }

    public static ClickEvent runCommand(String command) {
        return new ClickEvent(ClickEvent.Action.RUN_COMMAND, command);
    }

    public static HoverEvent showText(Text text) {
        return new HoverEvent(HoverEvent.Action.SHOW_TEXT, text);
    }

    public static boolean runsCommand(ClickEvent event, String command) {
        return event != null && event.getAction() == ClickEvent.Action.RUN_COMMAND && event.getValue().equals(command);
    }
}
