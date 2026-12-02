package com.nef.notenoughfakepixel.features.skyblock.qol.abiphone;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import com.google.gson.reflect.TypeToken;
import com.nef.notenoughfakepixel.config.ClientConfig;
import com.nef.notenoughfakepixel.env.registers.RegisterEvents;
import com.nef.notenoughfakepixel.platform.EntityAccess;
import com.nef.notenoughfakepixel.serverdata.SkyblockData;
import com.nef.notenoughfakepixel.utils.AtomicFiles;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ingame.GenericContainerScreen;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.Formatting;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.regex.Pattern;

@RegisterEvents
public final class AbiphoneHeads implements ClientModInitializer {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Type MAP_TYPE = new TypeToken<Map<String, String>>() {}.getType();
    private static final Pattern HASH = Pattern.compile("[0-9a-fA-F]{40,64}");
    private static final String SKIN_URL = "http://textures.minecraft.net/texture/";
    private static final int MAX_ENTRIES = 500;
    private static final String DEFAULTS_RESOURCE = "/assets/notenoughfakepixel/data/abiphone/default_heads.json";

    private static final Map<String, String> DEFAULTS = new TreeMap<>();
    private static final Map<String, String> HEADS = new TreeMap<>();
    private static final Map<String, ItemStack> CACHE = new HashMap<>();
    private static boolean loaded;
    private int tick;

    static ItemStack headFor(String contact) {
        load();
        return CACHE.computeIfAbsent(contact, name -> buildHead(find(normalize(name))));
    }

    static String normalize(String name) {
        if (name == null) return "";
        String stripped = Formatting.strip(name);
        StringBuilder out = new StringBuilder(stripped.length());
        for (int i = 0; i < stripped.length(); i++) {
            char c = Character.toLowerCase(stripped.charAt(i));
            if ((c >= 'a' && c <= 'z') || (c >= '0' && c <= '9')) out.append(c);
        }
        return out.toString();
    }

    private static String find(String key) {
        if (key.isEmpty()) return null;
        String own = lookup(HEADS, key);
        return own != null ? own : lookup(DEFAULTS, key);
    }

    private static String lookup(Map<String, String> heads, String key) {
        String exact = heads.get(key);
        if (exact != null) return exact;

        String best = null;
        int bestGap = Integer.MAX_VALUE;
        for (Map.Entry<String, String> entry : heads.entrySet()) {
            String other = entry.getKey();
            boolean related = (key.length() >= 4 && (other.startsWith(key) || other.endsWith(key)))
                    || (other.length() >= 4 && (key.startsWith(other) || key.endsWith(other)));
            if (!related) continue;
            int gap = Math.abs(other.length() - key.length());
            if (gap < bestGap) {
                bestGap = gap;
                best = entry.getValue();
            }
        }
        return best;
    }


    private static ItemStack buildHead(String skin) {
        ItemStack stack = new ItemStack(Items.PLAYER_HEAD);
        String texture = toTextureValue(skin);
        if (texture != null) {
            UUID id = UUID.nameUUIDFromBytes(texture.getBytes(StandardCharsets.UTF_8));
            stack.set(DataComponentTypes.PROFILE, EntityAccess.skullProfile(id, texture));
        }
        return stack;
    }

    private static String toTextureValue(String skin) {
        if (skin == null) return null;
        String trimmed = skin.trim();
        if (trimmed.isEmpty()) return null;
        String url = null;
        if (HASH.matcher(trimmed).matches()) url = SKIN_URL + trimmed;
        else if (trimmed.startsWith("http")) url = trimmed;
        if (url == null) return trimmed;
        String json = "{\"textures\":{\"SKIN\":{\"url\":\"" + url.replace("\"", "") + "\"}}}";
        return Base64.getEncoder().encodeToString(json.getBytes(StandardCharsets.UTF_8));
    }

    @Override
    public void onInitializeClient() {
        ClientTickEvents.END_CLIENT_TICK.register(this::scanMenu);
    }

    private void scanMenu(MinecraftClient client) {
        if (++tick < 10) return;
        tick = 0;
        if (!(client.currentScreen instanceof GenericContainerScreen chest)
                || !ClientConfig.configuration().qol.qolAbiphone || !SkyblockData.isSkyblock()) return;
        String title = normalize(chest.getTitle().getString());
        if (!title.contains("abiphone") && !title.contains("contacts")) return;
        load();
        boolean changed = false;
        var inventory = chest.getScreenHandler().getInventory();
        for (int slot = 0; slot < inventory.size(); slot++) {
            ItemStack stack = inventory.getStack(slot);
            if (!stack.isOf(Items.PLAYER_HEAD)) continue;
            var profile = stack.get(DataComponentTypes.PROFILE);
            if (profile == null) continue;
            var textures = EntityAccess.textures(profile);
            if (textures.isEmpty()) continue;
            String value = textures.iterator().next().value();
            String key = normalize(stack.getName().getString());
            if (value.isBlank() || key.length() < 2 || key.length() > 40
                    || (!HEADS.containsKey(key) && HEADS.size() >= MAX_ENTRIES)) continue;
            if (!value.equals(HEADS.put(key, value))) changed = true;
        }
        if (changed) {
            CACHE.clear();
            save();
        }
    }

    private static File file() {
        return FabricLoader.getInstance().getConfigDir().resolve("Notenoughfakepixel/abiphone-heads.json").toFile();
    }

    private static void load() {
        if (loaded) return;
        loaded = true;
        try (InputStream stream = AbiphoneHeads.class.getResourceAsStream(DEFAULTS_RESOURCE)) {
            if (stream != null) {
                readHeads(new InputStreamReader(stream, StandardCharsets.UTF_8), DEFAULTS, Integer.MAX_VALUE);
            }
        } catch (IOException | JsonParseException ignored) {
        }

        File file = file();
        if (!file.isFile()) return;
        try (Reader reader = Files.newBufferedReader(file.toPath(), StandardCharsets.UTF_8)) {
            readHeads(reader, HEADS, MAX_ENTRIES);
        } catch (IOException | JsonParseException ignored) {
        }
    }

    private static void readHeads(Reader reader, Map<String, String> target, int limit) {
        Map<String, String> map = GSON.fromJson(reader, MAP_TYPE);
        if (map == null) return;
        for (Map.Entry<String, String> entry : map.entrySet()) {
            if (target.size() >= limit) break;
            String key = normalize(entry.getKey());
            String value = entry.getValue();
            if (key.isEmpty() || value == null || value.trim().isEmpty()) continue;
            target.put(key, value.trim());
        }
    }

    private static void save() {
        try {
            AtomicFiles.writeString(file().toPath(), GSON.toJson(HEADS, MAP_TYPE));
        } catch (IOException ignored) {
        }
    }
}
