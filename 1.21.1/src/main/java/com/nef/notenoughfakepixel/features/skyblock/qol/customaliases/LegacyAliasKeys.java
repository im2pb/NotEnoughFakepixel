package com.nef.notenoughfakepixel.features.skyblock.qol.customaliases;

import java.util.Arrays;

import static org.lwjgl.glfw.GLFW.*;

final class LegacyAliasKeys {
    private static final int[] KEYS = new int[222];

    static {
        Arrays.fill(KEYS, GLFW_KEY_UNKNOWN);
        // LWJGL 2 stores scan codes in keyboard order, while GLFW uses key symbols.
        row(1, GLFW_KEY_ESCAPE, GLFW_KEY_1, GLFW_KEY_2, GLFW_KEY_3, GLFW_KEY_4, GLFW_KEY_5, GLFW_KEY_6,
                GLFW_KEY_7, GLFW_KEY_8, GLFW_KEY_9, GLFW_KEY_0, GLFW_KEY_MINUS, GLFW_KEY_EQUAL,
                GLFW_KEY_BACKSPACE, GLFW_KEY_TAB);
        row(16, GLFW_KEY_Q, GLFW_KEY_W, GLFW_KEY_E, GLFW_KEY_R, GLFW_KEY_T, GLFW_KEY_Y, GLFW_KEY_U,
                GLFW_KEY_I, GLFW_KEY_O, GLFW_KEY_P, GLFW_KEY_LEFT_BRACKET, GLFW_KEY_RIGHT_BRACKET,
                GLFW_KEY_ENTER, GLFW_KEY_LEFT_CONTROL);
        row(30, GLFW_KEY_A, GLFW_KEY_S, GLFW_KEY_D, GLFW_KEY_F, GLFW_KEY_G, GLFW_KEY_H, GLFW_KEY_J, GLFW_KEY_K,
                GLFW_KEY_L, GLFW_KEY_SEMICOLON, GLFW_KEY_APOSTROPHE, GLFW_KEY_GRAVE_ACCENT, GLFW_KEY_LEFT_SHIFT,
                GLFW_KEY_BACKSLASH);
        row(44, GLFW_KEY_Z, GLFW_KEY_X, GLFW_KEY_C, GLFW_KEY_V, GLFW_KEY_B, GLFW_KEY_N, GLFW_KEY_M, GLFW_KEY_COMMA,
                GLFW_KEY_PERIOD, GLFW_KEY_SLASH, GLFW_KEY_RIGHT_SHIFT, GLFW_KEY_KP_MULTIPLY, GLFW_KEY_LEFT_ALT,
                GLFW_KEY_SPACE, GLFW_KEY_CAPS_LOCK);
        for (int key = 59; key <= 68; key++) KEYS[key] = GLFW_KEY_F1 + key - 59;
        row(69, GLFW_KEY_NUM_LOCK, GLFW_KEY_SCROLL_LOCK, GLFW_KEY_KP_7, GLFW_KEY_KP_8, GLFW_KEY_KP_9,
                GLFW_KEY_KP_SUBTRACT, GLFW_KEY_KP_4, GLFW_KEY_KP_5, GLFW_KEY_KP_6, GLFW_KEY_KP_ADD, GLFW_KEY_KP_1,
                GLFW_KEY_KP_2, GLFW_KEY_KP_3, GLFW_KEY_KP_0, GLFW_KEY_KP_DECIMAL);
        row(87, GLFW_KEY_F11, GLFW_KEY_F12);
        for (int key = 100; key <= 105; key++) KEYS[key] = GLFW_KEY_F13 + key - 100;
        KEYS[113] = GLFW_KEY_F19;
        KEYS[141] = GLFW_KEY_KP_EQUAL;
        row(156, GLFW_KEY_KP_ENTER, GLFW_KEY_RIGHT_CONTROL);
        row(181, GLFW_KEY_KP_DIVIDE, GLFW_KEY_UNKNOWN, GLFW_KEY_PRINT_SCREEN, GLFW_KEY_RIGHT_ALT);
        KEYS[197] = GLFW_KEY_PAUSE;
        row(199, GLFW_KEY_HOME, GLFW_KEY_UP, GLFW_KEY_PAGE_UP, GLFW_KEY_UNKNOWN, GLFW_KEY_LEFT,
                GLFW_KEY_UNKNOWN, GLFW_KEY_RIGHT, GLFW_KEY_UNKNOWN, GLFW_KEY_END, GLFW_KEY_DOWN,
                GLFW_KEY_PAGE_DOWN, GLFW_KEY_INSERT, GLFW_KEY_DELETE);
        row(219, GLFW_KEY_LEFT_SUPER, GLFW_KEY_RIGHT_SUPER, GLFW_KEY_MENU);
    }

    private LegacyAliasKeys() {}

    static int toGlfw(int key) {
        return key > 0 && key < KEYS.length ? KEYS[key] : GLFW_KEY_UNKNOWN;
    }

    static int toLegacy(int glfwKey) {
        if (glfwKey <= 0) return 0;
        for (int key = 1; key < KEYS.length; key++) {
            if (KEYS[key] == glfwKey) return key;
        }
        return 0;
    }

    private static void row(int first, int... keys) {
        System.arraycopy(keys, 0, KEYS, first, keys.length);
    }
}
