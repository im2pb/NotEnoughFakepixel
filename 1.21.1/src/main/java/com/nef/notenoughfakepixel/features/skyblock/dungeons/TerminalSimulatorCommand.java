package com.nef.notenoughfakepixel.features.skyblock.dungeons;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.CommandDispatcher;
import com.nef.notenoughfakepixel.env.registers.RegisterCommand;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.command.CommandRegistryAccess;

import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.literal;

@RegisterCommand
public final class TerminalSimulatorCommand implements ClientCommandRegistrationCallback {
    @Override
    public void register(CommandDispatcher<FabricClientCommandSource> dispatcher, CommandRegistryAccess registryAccess) {
        dispatcher.register(literal("termsim").executes(context -> {
            var client = context.getSource().getClient();
            client.send(() -> client.setScreen(new TerminalSimulator(null)));
            return Command.SINGLE_SUCCESS;
        }));
    }
}
