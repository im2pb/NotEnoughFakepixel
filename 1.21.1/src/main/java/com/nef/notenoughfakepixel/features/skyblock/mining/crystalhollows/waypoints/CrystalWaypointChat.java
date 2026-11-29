package com.nef.notenoughfakepixel.features.skyblock.mining.crystalhollows.waypoints;

import net.minecraft.text.ClickEvent;
import net.minecraft.text.HoverEvent;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.Locale;
import java.util.regex.Pattern;

final class CrystalWaypointChat {
    private static final String NUMBER = "([+-]?(?:[0-9]+(?:[.,][0-9]+)?|[.,][0-9]+))";
    // Match the waypoint payload independently of Fakepixel's sender decorations, as in 1.8.9.
    private static final Pattern SHARE_PAYLOAD = Pattern.compile("\\bCHW\\h*:\\h*([^:\\r\\n]+)\\h*:\\h*"
            + NUMBER + "\\h*:\\h*" + NUMBER + "\\h*:\\h*" + NUMBER + "$", Pattern.CASE_INSENSITIVE);
    private static final int CHAT_LIMIT = 256;

    private CrystalWaypointChat() {}

    static String shareMessage(CrystalWaypoint waypoint) {
        return String.format(Locale.ROOT, "CHW:%s:%.1f:%.1f:%.1f", waypoint.name().replace(':', ';'),
                waypoint.x(), waypoint.y(), waypoint.z());
    }

    static boolean fitsChat(String message) {
        return message.length() <= CHAT_LIMIT;
    }

    static CrystalWaypoint parseShare(String line) {
        var match = SHARE_PAYLOAD.matcher(Formatting.strip(line).strip());
        if (!match.find()) return null;

        String name = CrystalWaypoint.cleanName(match.group(1));
        double x = CrystalWaypoint.coordinate(match.group(2));
        double y = CrystalWaypoint.coordinate(match.group(3));
        double z = CrystalWaypoint.coordinate(match.group(4));
        return !name.isEmpty() && CrystalWaypoint.validPosition(x, y, z)
                ? new CrystalWaypoint("", name, x, y, z, true, null, true) : null;
    }

    static Text addImportButton(Text original, Text displayed) {
        CrystalWaypoint shared = parseShare(original.getString());
        if (shared == null) return displayed;

        String command = "/chw add " + shared.name() + " " + CrystalWaypoint.decimal(shared.x()) + " "
                + CrystalWaypoint.decimal(shared.y()) + " " + CrystalWaypoint.decimal(shared.z());
        var button = Text.literal("[ADD]").formatted(Formatting.AQUA, Formatting.BOLD)
                .styled(style -> style.withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, command))
                        .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT,
                                Text.literal("Add " + shared.name() + " as a temporary waypoint"))));
        return Text.empty().append(displayed).append(" ").append(button);
    }

    static String clipboardCoordinates(double x, double y, double z) {
        return "x" + CrystalWaypoint.decimal(x).replace('.', ',') + ", y"
                + CrystalWaypoint.decimal(y).replace('.', ',') + ", z" + CrystalWaypoint.decimal(z).replace('.', ',');
    }
}
