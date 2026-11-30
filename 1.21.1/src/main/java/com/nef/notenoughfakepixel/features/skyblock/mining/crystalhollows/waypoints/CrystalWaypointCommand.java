package com.nef.notenoughfakepixel.features.skyblock.mining.crystalhollows.waypoints;

import com.nef.notenoughfakepixel.platform.TextActions;
import com.nef.notenoughfakepixel.platform.EntityAccess;
import com.mojang.brigadier.Command;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.nef.notenoughfakepixel.env.registers.RegisterCommand;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.command.CommandRegistryAccess;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.Arrays;
import java.util.function.BiFunction;
import java.util.function.ToIntFunction;

import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.argument;
import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.literal;

@RegisterCommand
public final class CrystalWaypointCommand implements ClientCommandRegistrationCallback {
    @Override
    public void register(CommandDispatcher<FabricClientCommandSource> dispatcher, CommandRegistryAccess registryAccess) {
        dispatcher.register(literal("chw").executes(inHollows(source -> {
                    CrystalHollowsWaypoints.requestManager();
                    return Command.SINGLE_SUCCESS;
                }))
                .then(literal("list").executes(inHollows(this::list)))
                .then(literal("new").then(argument("name", StringArgumentType.greedyString()).executes(action("name", this::create))))
                .then(literal("add").then(argument("name x y z", StringArgumentType.greedyString())
                        .executes(action("name x y z", this::add))))
                .then(literal("copycoords").then(argument("x y z", StringArgumentType.greedyString())
                        .executes(action("x y z", this::copyCoordinates))))
                .then(literal("del").then(argument("id", StringArgumentType.greedyString()).executes(action("id",
                        (source, id) -> reply(source, CrystalHollowsWaypoints.store().remove(id), "Waypoint deleted.")))))
                .then(literal("copy").then(argument("id", StringArgumentType.greedyString()).executes(action("id", this::copy))))
                .then(literal("share").then(argument("id", StringArgumentType.greedyString()).executes(action("id", this::share)))));
    }

    private static Command<FabricClientCommandSource> action(String argument, BiFunction<FabricClientCommandSource, String, Integer> action) {
        return context -> inHollows(source -> action.apply(source, StringArgumentType.getString(context, argument))).run(context);
    }

    private static Command<FabricClientCommandSource> inHollows(ToIntFunction<FabricClientCommandSource> action) {
        return context -> {
            var source = context.getSource();
            String error = CrystalHollowsWaypoints.locationError(source.getClient());
            return error == null ? action.applyAsInt(source) : reply(source, error, null);
        };
    }

    private int create(FabricClientCommandSource source, String name) {
        var pos = EntityAccess.position(source.getPlayer());
        var entry = CrystalWaypoint.create(name, pos.x, pos.y, pos.z, false);
        return reply(source, CrystalHollowsWaypoints.store().put(entry), "Waypoint saved.");
    }

    private int add(FabricClientCommandSource source, String input) {
        String[] parts = input.strip().split("\\s+");
        int firstCoordinate = parts.length - 3;
        if (firstCoordinate < 1) return reply(source, "Use /chw add <name> <x> <y> <z>.", null);
        String name = String.join(" ", Arrays.copyOf(parts, firstCoordinate));
        try {
            var entry = CrystalWaypoint.create(name, CrystalWaypoint.coordinate(parts[firstCoordinate]),
                    CrystalWaypoint.coordinate(parts[firstCoordinate + 1]), CrystalWaypoint.coordinate(parts[firstCoordinate + 2]), true);
            var store = CrystalHollowsWaypoints.store();
            if (store.entries().stream().anyMatch(entry::samePositionAndName)) {
                return reply(source, null, "That waypoint is already in your list.");
            }
            return reply(source, store.put(entry), "Temporary waypoint saved.");
        } catch (IllegalArgumentException exception) {
            return reply(source, exception.getMessage(), null);
        }
    }

    private int list(FabricClientCommandSource source) {
        var store = CrystalHollowsWaypoints.store();
        if (store.readError() != null) return reply(source, store.readError(), null);
        if (store.entries().isEmpty()) return reply(source, null, "No waypoints saved.");
        for (var entry : store.entries()) {
            source.sendFeedback(Text.literal(entry.name() + " (" + entry.coordinates() + ") ")
                    .formatted(entry.toggled() ? Formatting.YELLOW : Formatting.GRAY)
                    .append(button("[COPY]", "copy", entry.id(), Formatting.AQUA)).append(" ")
                    .append(button("[SHARE]", "share", entry.id(), Formatting.GOLD)).append(" ")
                    .append(button("[DELETE]", "del", entry.id(), Formatting.RED)));
        }
        return Command.SINGLE_SUCCESS;
    }

    private static Text button(String label, String command, String id, Formatting formatting) {
        return Text.literal(label).formatted(formatting)
                .styled(style -> style.withClickEvent(TextActions.runCommand("/chw " + command + " " + id)));
    }

    private int copy(FabricClientCommandSource source, String id) {
        var stored = CrystalHollowsWaypoints.store().find(id);
        if (stored == null) return reply(source, "Waypoint not found.", null);
        CrystalHollowsWaypoints.copy(source.getClient(), stored.x(), stored.y(), stored.z());
        return reply(source, null, "Coordinates copied.");
    }

    private int copyCoordinates(FabricClientCommandSource source, String input) {
        String[] parts = input.strip().split("\\s+");
        if (parts.length != 3) return reply(source, "Use /chw copycoords <x> <y> <z>.", null);
        try {
            double x = CrystalWaypoint.coordinate(parts[0]);
            double y = CrystalWaypoint.coordinate(parts[1]);
            double z = CrystalWaypoint.coordinate(parts[2]);
            if (!CrystalWaypoint.validPosition(x, y, z)) return reply(source, "Coordinates are outside Minecraft's world bounds.", null);
            CrystalHollowsWaypoints.copy(source.getClient(), x, y, z);
            return reply(source, null, "Coordinates copied.");
        } catch (IllegalArgumentException exception) {
            return reply(source, exception.getMessage(), null);
        }
    }

    private int share(FabricClientCommandSource source, String id) {
        var stored = CrystalHollowsWaypoints.store().find(id);
        if (stored == null) return reply(source, "Waypoint not found.", null);
        return reply(source, CrystalHollowsWaypoints.share(source.getClient(), stored), null);
    }

    private static int reply(FabricClientCommandSource source, String error, String success) {
        if (error != null) {
            source.sendError(Text.literal(error));
            return 0;
        }
        if (success != null) source.sendFeedback(Text.literal(success).formatted(Formatting.GREEN));
        return Command.SINGLE_SUCCESS;
    }
}
