package com.nef.notenoughfakepixel.alerts;

import com.nef.notenoughfakepixel.serverdata.SkyblockData;
import com.nef.notenoughfakepixel.variables.Area;
import com.nef.notenoughfakepixel.variables.Location;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.Formatting;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class AlertText {
    private static final Pattern VARIABLES = Pattern.compile("\\$\\{(player|location|ping|time|area)}");
    private static final Pattern CAPTURES = Pattern.compile("\\$\\$([0-9]{1,4})\\$\\$");
    private static final Pattern COLORS = Pattern.compile("&([0-9a-fk-or])", Pattern.CASE_INSENSITIVE);
    private static final DateTimeFormatter SYSTEM_TIME = DateTimeFormatter.ofPattern("hh:mm a");

    private AlertText() {}

    static String expand(String template, MinecraftClient client, boolean regex) {
        return VARIABLES.matcher(template).replaceAll(token -> {
            String value = valueOf(token.group(1), client);
            return Matcher.quoteReplacement(regex ? Pattern.quote(value) : value);
        });
    }

    static String captures(String template, Matcher match) {
        return CAPTURES.matcher(template).replaceAll(token -> {
            int index = Integer.parseInt(token.group(1));
            if (index > match.groupCount()) return Matcher.quoteReplacement(token.group());
            String value = match.group(index);
            return value == null ? "" : Matcher.quoteReplacement(value);
        });
    }

    static String colorize(String message) {
        return COLORS.matcher(message).replaceAll("§$1");
    }

    private static String valueOf(String variable, MinecraftClient client) {
        return switch (variable) {
            case "player" -> client.player == null ? "Unknown Player" : Formatting.strip(client.player.getDisplayName().getString());
            case "location" -> locationName();
            case "ping" -> ping(client);
            case "time" -> LocalTime.now().format(SYSTEM_TIME);
            case "area" -> SkyblockData.currentArea() == Area.NONE ? "Unknown Area" : SkyblockData.currentArea().displayName();
            default -> throw new IllegalArgumentException(variable);
        };
    }

    private static String ping(MinecraftClient client) {
        var handler = client.getNetworkHandler();
        if (handler == null || client.player == null) return "Unknown Ping";

        var player = handler.getPlayerListEntry(client.player.getUuid());
        return player == null ? "Unknown Ping" : player.getLatency() + "ms";
    }

    private static String locationName() {
        Location location = SkyblockData.currentLocation();
        if (location == Location.NONE) return "Unknown Location";
        var name = new StringBuilder();
        for (String word : location.name().toLowerCase(Locale.ROOT).split("_")) {
            if (!name.isEmpty()) name.append(' ');
            name.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
        }
        return name.toString();
    }
}
