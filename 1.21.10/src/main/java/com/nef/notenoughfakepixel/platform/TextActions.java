package com.nef.notenoughfakepixel.platform;

import net.minecraft.text.ClickEvent;
import net.minecraft.text.HoverEvent;
import net.minecraft.text.Text;

import java.net.URI;

public final class TextActions {
    private TextActions() {}

    public static ClickEvent openUrl(String url) {
        return new ClickEvent.OpenUrl(URI.create(url));
    }

    public static ClickEvent copy(String text) {
        return new ClickEvent.CopyToClipboard(text);
    }

    public static ClickEvent runCommand(String command) {
        return new ClickEvent.RunCommand(command);
    }

    public static HoverEvent showText(Text text) {
        return new HoverEvent.ShowText(text);
    }

    public static boolean runsCommand(ClickEvent event, String command) {
        return event instanceof ClickEvent.RunCommand action && action.command().equals(command);
    }
}
