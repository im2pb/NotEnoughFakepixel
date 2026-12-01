package com.nef.notenoughfakepixel.commands;

import com.nef.notenoughfakepixel.env.registers.RegisterCommand;
import com.nef.notenoughfakepixel.features.skyblock.dungeons.DungeonPBTracker;
import com.nef.notenoughfakepixel.utils.ChatUtils;
import com.nef.notenoughfakepixel.variables.DungeonFloor;
import net.minecraft.command.CommandBase;
import net.minecraft.command.ICommandSender;

import java.io.IOException;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

@RegisterCommand
public class PBCommand extends CommandBase {

    @Override public String getCommandName() { return "pb"; }
    @Override public List<String> getCommandAliases() { return Collections.singletonList("nef-pb"); }
    @Override public String getCommandUsage(ICommandSender sender) { return "/pb <f1-f7|m1-m7> [reset]"; }
    @Override public int getRequiredPermissionLevel() { return 0; }

    @Override
    public void processCommand(ICommandSender sender, String[] args) {
        if (args.length == 0) {
            ChatUtils.notifyChat("§c[NEF] Usage: /pb m7  (fastest full run)  |  /pb m7 reset");
            return;
        }

        String floor = args[0].toUpperCase(Locale.ROOT);
        DungeonFloor dungeonFloor = DungeonFloor.getFloor(floor);
        if (dungeonFloor == DungeonFloor.NONE) {
            ChatUtils.notifyChat("§c[NEF] Unknown dungeon floor.");
            return;
        }

        if (args.length >= 2 && args[1].equalsIgnoreCase("reset")) {
            try {
                ChatUtils.notifyChat(DungeonPBTracker.remove(dungeonFloor)
                        ? "§7[NEF] Fastest §f" + floor + " §7run cleared. The next finished run will set it again."
                        : "§7[NEF] No fastest " + floor + " run was saved.");
            } catch (IOException ignored) {
                ChatUtils.notifyChat("§c[NEF] Could not clear the dungeon personal best.");
            }
            return;
        }

        long value = DungeonPBTracker.get(dungeonFloor);
        ChatUtils.notifyChat(value < 0
                ? "§7[NEF] No " + floor + " run saved yet."
                : "§a[NEF] Fastest §f" + floor + " §arun: §f" + DungeonPBTracker.format(value, true));
    }
}
