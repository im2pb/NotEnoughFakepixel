package com.nef.notenoughfakepixel.commands;

import com.nef.notenoughfakepixel.env.registers.RegisterCommand;
import com.nef.notenoughfakepixel.features.protection.ItemProtection;
import com.nef.notenoughfakepixel.utils.ChatUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.command.CommandBase;
import net.minecraft.command.ICommandSender;
import net.minecraft.item.ItemStack;

import java.io.IOException;
import java.util.Collections;
import java.util.List;
import java.util.Set;

@RegisterCommand
public class ProtectItemCommand extends CommandBase {

    @Override public String getCommandName() { return "nefprotect"; }
    @Override public String getCommandUsage(ICommandSender sender) { return "/nefprotect [list|clear]"; }
    @Override public int getRequiredPermissionLevel() { return 0; }
    @Override public List<String> getCommandAliases() { return Collections.singletonList("protectitem"); }

    @Override
    public void processCommand(ICommandSender sender, String[] args) {
        if (args.length > 0 && "list".equalsIgnoreCase(args[0])) {
            Set<String> ids = ItemProtection.getStore().snapshot();
            ChatUtils.notifyChat("§7[NEF] Protected items: §f" + ids.size());
            for (String id : ids) ChatUtils.notifyChat("§8- §f" + id);
            return;
        }

        if (args.length > 0 && "clear".equalsIgnoreCase(args[0])) {
            try {
                ItemProtection.getStore().clear();
                ChatUtils.notifyChat("§e[NEF] Protected item list cleared.");
            } catch (IOException error) {
                ChatUtils.notifyChat("§c[NEF] Could not save item protection.");
            }
            return;
        }

        EntityPlayerSP player = Minecraft.getMinecraft().thePlayer;
        ItemStack held = player == null ? null : player.getHeldItem();
        if (!ItemProtection.toggle(held)) ChatUtils.notifyChat("§c[NEF] This item has no SkyBlock UUID and cannot be protected.");
    }
}
