package com.nef.notenoughfakepixel.features.skyblock.dungeons;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import com.google.gson.reflect.TypeToken;
import com.nef.notenoughfakepixel.config.ClientConfig;
import net.fabricmc.loader.api.FabricLoader;
import com.nef.notenoughfakepixel.utils.AtomicFiles;
import com.nef.notenoughfakepixel.variables.DungeonFloor;

import java.io.File;
import java.io.IOException;
import java.io.Reader;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

public final class DungeonPBTracker {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Type MAP_TYPE = new TypeToken<Map<String, Long>>() {}.getType();
    private static final Map<String, Long> PBS = new HashMap<>();
    private static File file;

    private DungeonPBTracker() {
    }

    public static long get(DungeonFloor floor) {
        load();
        Long value = PBS.get(key(floor));
        return value == null ? -1L : value;
    }

    public static boolean updateIfBetter(DungeonFloor floor, long durationMs) throws IOException {
        if (!ClientConfig.configuration().dungeons.general.personalBest || durationMs < 0) return false;
        long previous = get(floor);
        if (previous != -1L && previous <= durationMs) return false;
        save(floor, durationMs);
        return true;
    }

    public static boolean remove(DungeonFloor floor) throws IOException {
        load();
        if (!PBS.containsKey(key(floor))) return false;
        save(floor, null);
        return true;
    }

    public static String format(long ms, boolean includeMillis) {
        long seconds = ms / 1000L;
        String minutesAndSeconds = String.format(Locale.ROOT, "%d:%02d", seconds / 60L, seconds % 60L);
        return includeMillis ? minutesAndSeconds + String.format(Locale.ROOT, ".%03d", ms % 1000L) : minutesAndSeconds;
    }

    private static String key(DungeonFloor floor) {
        return floor.name().toLowerCase(Locale.ROOT) + "_total";
    }

    private static void load() {
        if (file != null) return;
        file = FabricLoader.getInstance().getConfigDir().resolve("Notenoughfakepixel/dungeon-pb.json").toFile();
        if (!file.isFile()) return;
        try (Reader reader = Files.newBufferedReader(file.toPath(), StandardCharsets.UTF_8)) {
            Map<String, Long> saved = GSON.fromJson(reader, MAP_TYPE);
            if (saved != null) PBS.putAll(saved);
        } catch (IOException | JsonParseException ignored) {
        }
    }

    private static void save(DungeonFloor floor, Long durationMs) throws IOException {
        String key = key(floor);
        Map<String, Long> updated = new HashMap<>(PBS);
        if (durationMs == null) updated.remove(key);
        else updated.put(key, durationMs);
        AtomicFiles.writeString(file.toPath(), GSON.toJson(updated, MAP_TYPE));
        PBS.clear();
        PBS.putAll(updated);
    }
}
