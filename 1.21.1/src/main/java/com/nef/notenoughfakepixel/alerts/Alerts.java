package com.nef.notenoughfakepixel.alerts;

import com.nef.notenoughfakepixel.platform.GuiMatrix;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import com.google.gson.reflect.TypeToken;
import com.nef.notenoughfakepixel.env.registers.RegisterInstance;
import com.nef.notenoughfakepixel.utils.AtomicFiles;
import com.nef.notenoughfakepixel.utils.ModSounds;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientWorldEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import com.nef.notenoughfakepixel.platform.HudRender;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Util;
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
import java.util.Objects;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

public final class Alerts implements ClientModInitializer {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Type LIST_TYPE = new TypeToken<List<ChatAlert>>() {}.getType();
    private static final org.slf4j.Logger LOGGER = LoggerFactory.getLogger("notenoughfakepixel.alerts");
    private static final long DISPLAY_TIME_MS = 2_000;

    @RegisterInstance
    public static final Alerts INSTANCE = new Alerts(
            FabricLoader.getInstance().getConfigDir().resolve("Notenoughfakepixel/nefalerts.json"));

    private final Path file;
    private List<ChatAlert> entries = List.of();
    private List<Rule> rules = List.of();
    private boolean readFailed;
    private String displayed = "";
    private long expiresAt;

    private Alerts(Path file) {
        this.file = file;
    }

    @Override
    public void onInitializeClient() {
        load();
        ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
            if (!overlay) onChat(message);
        });
        ClientReceiveMessageEvents.CHAT.register((message, signed, sender, params, time) -> onChat(message));
        ClientWorldEvents.AFTER_CLIENT_WORLD_CHANGE.register((client, world) -> expiresAt = 0);
        HudRender.register((context, ticks) -> render(context));
    }

    public static void open() {
        MinecraftClient client = MinecraftClient.getInstance();
        client.setScreen(new AlertsScreen(client.currentScreen, INSTANCE));
    }

    List<ChatAlert> entries() {
        return entries;
    }

    String readError() {
        return readFailed ? "Could not read nefalerts.json." : null;
    }

    private void load() {
        try {
            List<ChatAlert> loaded = GSON.fromJson(readJson(), LIST_TYPE);
            if (loaded == null) throw new JsonParseException("Expected an alerts array");
            install(loaded.stream().filter(Objects::nonNull).toList());
        } catch (NoSuchFileException ignored) {
            // The file is created when the first alert is saved.
        } catch (IOException | JsonParseException exception) {
            readFailed = true;
            LOGGER.warn("Could not load alerts from {}", file, exception);
        }
    }

    private String readJson() throws IOException {
        try {
            return Files.readString(file);
        } catch (MalformedInputException ignored) {
            // Forge's old FileWriter used the Windows default encoding.
            return Files.readString(file, Charset.forName("windows-1252"));
        }
    }

    String save(List<ChatAlert> updated) {
        if (readFailed) return readError();

        try {
            AtomicFiles.writeString(file, legacyJson(updated));
            install(updated);
            return null;
        } catch (IOException exception) {
            LOGGER.warn("Could not save alerts to {}", file, exception);
            return "Could not save nefalerts.json.";
        }
    }

    private static String legacyJson(List<ChatAlert> updated) {
        String json = GSON.toJson(updated, LIST_TYPE);
        var ascii = new StringBuilder(json.length());
        for (int i = 0; i < json.length(); i++) {
            char character = json.charAt(i);
            if (character < 128) ascii.append(character);
            else ascii.append("\\u").append(HexFormat.of().toHexDigits(character));
        }
        return ascii.append('\n').toString();
    }

    private void install(List<ChatAlert> updated) {
        entries = List.copyOf(updated);
        rules = entries.stream().map(Rule::new).toList();
    }

    private void onChat(Text message) {
        if (rules.isEmpty()) return;

        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null) return;
        String plain = Formatting.strip(message.getString());
        for (Rule rule : rules) {
            String matched = rule.match(plain, client);
            if (matched == null) continue;

            displayed = AlertText.colorize(matched);
            expiresAt = Util.getMeasuringTimeMs() + DISPLAY_TIME_MS;
            ModSounds.playAtPlayer(client, SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), 2.0F, 2.0F);
            return;
        }
    }

    private void render(DrawContext context) {
        if (expiresAt <= Util.getMeasuringTimeMs()) return;

        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || client.options.hudHidden || displayed.isEmpty()) return;

        int width = context.getScaledWindowWidth();
        int height = context.getScaledWindowHeight();
        var font = client.textRenderer;
        float scale = Math.min(6.0F, Math.max(1, width - 16) / (float) Math.max(1, font.getWidth(displayed)));
        var matrices = new GuiMatrix(context);
        matrices.push();
        try {
            matrices.translate(width / 2.0F, Math.max(8, height / 2.0F - 15 * scale), 0);
            matrices.scale(scale, scale, 1);
            context.drawCenteredTextWithShadow(font, displayed, 0, 0, 0xFFFF5555);
        } finally {
            matrices.pop();
        }
    }

    private static final class Rule {
        private final ChatAlert alert;
        private String lastExpression;
        private Pattern pattern;

        private Rule(ChatAlert alert) {
            this.alert = alert;
        }

        String match(String message, MinecraftClient client) {
            if (!alert.toggled() || alert.message().isBlank() || !alert.location().applies()) return null;

            String expression = AlertText.expand(alert.message(), client, alert.mode() == ChatAlert.Mode.REGEX);
            if (alert.mode() == ChatAlert.Mode.REGEX) return regexMatch(expression, message, client);

            boolean matches = switch (alert.mode()) {
                case STARTS_WITH -> message.startsWith(expression);
                case CONTAINS -> message.contains(expression);
                case ENDS_WITH -> message.endsWith(expression);
                case REGEX -> false;
            };
            return matches ? AlertText.expand(alert.alert(), client, false) : null;
        }

        private String regexMatch(String expression, String message, MinecraftClient client) {
            if (!expression.equals(lastExpression)) {
                lastExpression = expression;
                try {
                    pattern = Pattern.compile(expression);
                } catch (PatternSyntaxException ignored) {
                    pattern = null;
                }
            }
            if (pattern == null) return null;

            // Bound each user-supplied expression's work on the render thread.
            var matcher = pattern.matcher(new MatchInput(message));
            try {
                if (!matcher.matches()) return null;
                return AlertText.captures(AlertText.expand(alert.alert(), client, false), matcher);
            } catch (MatchLimit | StackOverflowError ignored) {
                return null;
            }
        }
    }

    private static final class MatchInput implements CharSequence {
        private final String input;
        private int remaining = 100_000;

        private MatchInput(String input) {
            this.input = input;
        }

        @Override
        public int length() {
            return input.length();
        }

        @Override
        public char charAt(int index) {
            if (remaining-- == 0) throw new MatchLimit();
            return input.charAt(index);
        }

        @Override
        public CharSequence subSequence(int start, int end) {
            return input.subSequence(start, end);
        }

        @Override
        public String toString() {
            return input;
        }
    }

    private static final class MatchLimit extends RuntimeException {
        private MatchLimit() {
            super(null, null, false, false);
        }
    }
}
