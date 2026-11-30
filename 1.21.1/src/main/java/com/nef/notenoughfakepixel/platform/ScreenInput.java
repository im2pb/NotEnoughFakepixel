package com.nef.notenoughfakepixel.platform;

import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.gui.screen.Screen;

public final class ScreenInput {
    private ScreenInput() {}

    public static void allowKeyPress(Screen screen, KeyFilter handler) {
        ScreenKeyboardEvents.allowKeyPress(screen).register(handler::handle);
    }

    public static void allowKeyRelease(Screen screen, KeyFilter handler) {
        ScreenKeyboardEvents.allowKeyRelease(screen).register(handler::handle);
    }

    public static void afterKeyPress(Screen screen, KeyListener handler) {
        ScreenKeyboardEvents.afterKeyPress(screen).register(handler::handle);
    }

    public static void afterKeyRelease(Screen screen, KeyListener handler) {
        ScreenKeyboardEvents.afterKeyRelease(screen).register(handler::handle);
    }

    public static void allowMouseClick(Screen screen, MouseFilter handler) {
        ScreenMouseEvents.allowMouseClick(screen).register(handler::handle);
    }

    public static void allowMouseRelease(Screen screen, MouseFilter handler) {
        ScreenMouseEvents.allowMouseRelease(screen).register(handler::handle);
    }

    public static void beforeMouseClick(Screen screen, MouseListener handler) {
        ScreenMouseEvents.beforeMouseClick(screen).register(handler::handle);
    }

    @FunctionalInterface public interface KeyFilter { boolean handle(Screen screen, int key, int scanCode, int modifiers); }
    @FunctionalInterface public interface KeyListener { void handle(Screen screen, int key, int scanCode, int modifiers); }
    @FunctionalInterface public interface MouseFilter { boolean handle(Screen screen, double x, double y, int button); }
    @FunctionalInterface public interface MouseListener { void handle(Screen screen, double x, double y, int button); }
}
