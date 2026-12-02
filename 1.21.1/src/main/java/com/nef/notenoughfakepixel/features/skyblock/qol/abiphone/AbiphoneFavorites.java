package com.nef.notenoughfakepixel.features.skyblock.qol.abiphone;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import net.fabricmc.loader.api.FabricLoader;
import com.nef.notenoughfakepixel.utils.AtomicFiles;

import java.io.File;
import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

final class AbiphoneFavorites {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final int MAX_FAVORITES = 200;

    private static final class State {
        boolean favoritesOnly;
        List<String> favorites;
    }

    private static final Set<String> FAVORITES = new LinkedHashSet<>();
    private static boolean favoritesOnly;
    private static boolean loaded;

    private AbiphoneFavorites() {
    }

    static boolean isFavorite(String contact) {
        load();
        return FAVORITES.contains(AbiphoneHeads.normalize(contact));
    }

    static void toggleFavorite(String contact) {
        load();
        String key = AbiphoneHeads.normalize(contact);
        if (key.isEmpty()) return;
        if (!FAVORITES.remove(key)) {
            if (FAVORITES.size() >= MAX_FAVORITES) return;
            FAVORITES.add(key);
        }
        save();
    }

    static boolean isFavoritesOnly() {
        load();
        return favoritesOnly;
    }

    static void toggleFavoritesOnly() {
        load();
        favoritesOnly = !favoritesOnly;
        save();
    }

    private static File file() {
        return FabricLoader.getInstance().getConfigDir().resolve("Notenoughfakepixel/abiphone-favorites.json").toFile();
    }

    private static void load() {
        if (loaded) return;
        loaded = true;
        File file = file();
        if (!file.isFile()) return;
        try (Reader reader = Files.newBufferedReader(file.toPath(), StandardCharsets.UTF_8)) {
            State state = GSON.fromJson(reader, State.class);
            if (state == null) return;
            favoritesOnly = state.favoritesOnly;
            if (state.favorites != null) {
                for (String name : state.favorites) {
                    if (FAVORITES.size() >= MAX_FAVORITES) break;
                    String key = AbiphoneHeads.normalize(name);
                    if (!key.isEmpty()) FAVORITES.add(key);
                }
            }
        } catch (IOException | JsonParseException ignored) {
            FAVORITES.clear();
            favoritesOnly = false;
        }
    }

    private static void save() {
        State state = new State();
        state.favoritesOnly = favoritesOnly;
        state.favorites = new ArrayList<>(FAVORITES);

        try {
            AtomicFiles.writeString(file().toPath(), GSON.toJson(state));
        } catch (IOException ignored) {
        }
    }
}
