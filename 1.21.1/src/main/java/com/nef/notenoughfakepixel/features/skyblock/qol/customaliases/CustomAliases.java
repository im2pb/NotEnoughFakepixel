package com.nef.notenoughfakepixel.features.skyblock.qol.customaliases;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import com.google.gson.reflect.TypeToken;
import com.nef.notenoughfakepixel.env.registers.RegisterInstance;
import com.nef.notenoughfakepixel.utils.AtomicFiles;
import com.nef.notenoughfakepixel.utils.Logger;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import org.lwjgl.glfw.GLFW;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.lang.reflect.Type;
import java.nio.charset.Charset;
import java.nio.charset.MalformedInputException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.regex.Pattern;

public final class CustomAliases implements ClientModInitializer {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static final Type LIST_TYPE = new TypeToken<List<Alias>>() {}.getType();
    private static final Pattern NAME = Pattern.compile("[a-z0-9_][a-z0-9_.-]*");
    private static final org.slf4j.Logger LOGGER = LoggerFactory.getLogger("notenoughfakepixel.aliases");

    @RegisterInstance
    public static final CustomAliases INSTANCE = new CustomAliases(
            FabricLoader.getInstance().getConfigDir().resolve("Notenoughfakepixel/nefalias.json"));

    private final Path file;
    private List<Alias> entries = List.of();
    private boolean readFailed;
    private boolean dispatching;

    private CustomAliases(Path file) {
        this.file = file;
    }

    @Override
    public void onInitializeClient() {
        load();
        ClientSendMessageEvents.ALLOW_COMMAND.register(command -> allowCommand(MinecraftClient.getInstance(), command));
    }

    public static void open() {
        var client = MinecraftClient.getInstance();
        client.setScreen(new AliasScreen(client.currentScreen, INSTANCE));
    }

    List<Alias> entries() {
        return entries;
    }

    String readError() {
        return readFailed ? "Could not read nefalias.json." : null;
    }

    private void load() {
        try {
            List<Alias> loaded = GSON.fromJson(readJson(), LIST_TYPE);
            if (loaded == null) throw new JsonParseException("Expected an aliases array");
            entries = loaded.stream().filter(Objects::nonNull).toList();
            readFailed = false;
        } catch (NoSuchFileException ignored) {
            entries = List.of();
            readFailed = false;
        } catch (IOException | JsonParseException exception) {
            readFailed = true;
            LOGGER.warn("Could not load aliases from {}", file, exception);
        }
    }

    private String readJson() throws IOException {
        try {
            return Files.readString(file);
        } catch (MalformedInputException ignored) {
            return Files.readString(file, Charset.forName("windows-1252"));
        }
    }

    String save(List<Alias> updated) {
        if (readFailed) return readError();

        try {
            AtomicFiles.writeString(file, legacyJson(updated));
            entries = List.copyOf(updated);
            return null;
        } catch (IOException exception) {
            LOGGER.warn("Could not save aliases to {}", file, exception);
            return "Could not save nefalias.json.";
        }
    }

    private static String legacyJson(List<Alias> updated) {
        String json = GSON.toJson(updated, LIST_TYPE);
        var escaped = new StringBuilder(json.length());
        for (int i = 0; i < json.length(); i++) {
            char character = json.charAt(i);
            if (character < 128) escaped.append(character);
            else escaped.append("\\u").append(HexFormat.of().toHexDigits(character));
        }
        return escaped.append('\n').toString();
    }

    String validationError(int index, Alias alias) {
        if (!NAME.matcher(alias.name()).matches()) return "Use one command name, such as /dh.";
        if (!validTarget(alias.target())) return "Enter a command of up to 256 characters.";
        if (alias.name().equals(commandName(alias.target()))) return "An alias cannot run itself.";
        if (clientCommandExists(alias.name())) return "That name is already used by a client command.";
        for (int i = 0; i < entries.size(); i++) {
            if (i != index && entries.get(i).name().equals(alias.name())) return "That alias already exists.";
        }
        return null;
    }

    private boolean allowCommand(MinecraftClient client, String command) {
        if (dispatching || client.player == null || client.world == null || entries.isEmpty()) return true;
        String name = commandName(command);
        if (clientCommandExists(name)) return true;

        String expanded = expandCommand(command);
        if (expanded == null) return true;
        dispatch(client.getNetworkHandler(), expanded);
        return false;
    }

    String expandCommand(String command) {
        String name = commandName(command);
        for (Alias alias : entries) {
            if (alias.name().equals(name) && active(alias) && !name.equals(commandName(alias.target()))) {
                return alias.target() + command.substring(name.length());
            }
        }
        return null;
    }

    public boolean handleKey(MinecraftClient client, int key, int action) {
        if (client.currentScreen != null || client.player == null || client.world == null || key <= 0
                || (action != GLFW.GLFW_PRESS && action != GLFW.GLFW_REPEAT)) return false;

        for (Alias alias : entries) {
            if (alias.boundKey() != key || !active(alias)) continue;
            if (action == GLFW.GLFW_PRESS) dispatch(client.getNetworkHandler(), alias.target());
            return true;
        }
        return false;
    }

    private void dispatch(ClientPlayNetworkHandler handler, String command) {
        if (handler == null) return;
        if (!validTarget(command)) {
            Logger.feedbackError("The expanded command is too long or contains invalid characters.");
            return;
        }

        dispatching = true;
        try {
            handler.sendChatCommand(command);
        } finally {
            dispatching = false;
        }
    }

    private static boolean active(Alias alias) {
        return alias.toggled() && alias.scope().active() && NAME.matcher(alias.name()).matches() && validTarget(alias.target());
    }

    private static boolean clientCommandExists(String name) {
        var dispatcher = ClientCommandManager.getActiveDispatcher();
        return dispatcher != null && dispatcher.getRoot().getChild(name) != null;
    }

    private static String commandName(String command) {
        int space = command.indexOf(' ');
        return (space == -1 ? command : command.substring(0, space)).toLowerCase(Locale.ROOT);
    }

    private static boolean validTarget(String command) {
        return !command.isEmpty() && !command.equals("/") && command.length() <= Alias.MAX_COMMAND_LENGTH
                && command.chars().noneMatch(character -> character < ' ' || character == 127 || character == '§');
    }
}
