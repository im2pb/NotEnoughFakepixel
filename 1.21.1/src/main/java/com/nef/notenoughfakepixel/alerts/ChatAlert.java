package com.nef.notenoughfakepixel.alerts;

import com.google.gson.annotations.SerializedName;
import com.nef.notenoughfakepixel.serverdata.SkyblockData;
import net.minecraft.client.MinecraftClient;

import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

record ChatAlert(Mode mode, Scope location, String message, String alert, boolean toggled) {
    ChatAlert {
        toggled = toggled && mode != null && location != null;
        if (mode == null) mode = Mode.CONTAINS;
        if (location == null) location = Scope.ANYWHERE;
        if (message == null) message = "";
        if (alert == null) alert = "";
    }

    ChatAlert withEnabled(boolean enabled) {
        return new ChatAlert(mode, location, message, alert, enabled);
    }

    String validationError(MinecraftClient client) {
        if (message.isBlank()) return "Enter a chat match.";
        if (alert.isBlank()) return "Enter the alert text.";
        if (mode == Mode.REGEX) {
            try {
                Pattern.compile(AlertText.expand(message, client, true));
            } catch (PatternSyntaxException exception) {
                return "Invalid regex. " + exception.getDescription();
            }
        }
        return null;
    }

    enum Mode {
        @SerializedName("Starts With") STARTS_WITH("Starts With"),
        @SerializedName("Contains") CONTAINS("Contains"),
        @SerializedName("Ends With") ENDS_WITH("Ends With"),
        @SerializedName("Regex") REGEX("Regex");

        private final String label;

        Mode(String label) {
            this.label = label;
        }

        String label() {
            return label;
        }
    }

    enum Scope {
        @SerializedName("Anywhere") ANYWHERE("Anywhere"),
        @SerializedName(value = "Skyblock", alternate = "SkyBlock") SKYBLOCK("SkyBlock"),
        @SerializedName("Dungeons") DUNGEONS("Dungeons");

        private final String label;

        Scope(String label) {
            this.label = label;
        }

        String label() {
            return label;
        }

        boolean applies() {
            return switch (this) {
                case ANYWHERE -> true;
                case SKYBLOCK -> SkyblockData.isSkyblock();
                case DUNGEONS -> SkyblockData.isSkyblock() && SkyblockData.currentLocation().isDungeon();
            };
        }
    }
}
