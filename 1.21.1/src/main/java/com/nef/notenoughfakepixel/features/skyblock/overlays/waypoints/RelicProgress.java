package com.nef.notenoughfakepixel.features.skyblock.overlays.waypoints;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.nef.notenoughfakepixel.utils.AtomicFiles;
import net.minecraft.util.math.BlockPos;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

final class RelicProgress {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private final Path file;
    private Map<String, Set<BlockPos>> profiles = Map.of();
    private boolean readFailed;

    RelicProgress(Path file) {
        this.file = file;
    }

    void load() throws IOException {
        try (var reader = Files.newBufferedReader(file)) {
            profiles = parseProfiles(JsonParser.parseReader(reader));
            readFailed = false;
        } catch (NoSuchFileException ignored) {
            profiles = Map.of();
            readFailed = false;
        } catch (IOException | JsonParseException exception) {
            readFailed = true;
            throw new IOException("Could not load " + file, exception);
        }
    }

    private static Map<String, Set<BlockPos>> parseProfiles(JsonElement document) {
        if (!(document instanceof JsonObject root) || !(root.get("profiles") instanceof JsonObject saved)) {
            throw new JsonParseException("Missing saved relic profiles");
        }

        var loaded = new LinkedHashMap<String, Set<BlockPos>>();
        for (var entry : saved.entrySet()) {
            if (!entry.getValue().isJsonArray()) throw new JsonParseException("Invalid saved relic profile");
            var positions = new LinkedHashSet<BlockPos>();
            for (var row : entry.getValue().getAsJsonArray()) {
                BlockPos position = FairySoulFiles.parsePosition(row);
                if (position == null) throw new JsonParseException("Invalid saved relic position");
                positions.add(position);
            }
            loaded.put(entry.getKey(), Set.copyOf(positions));
        }
        return loaded;
    }

    Set<BlockPos> found(String profile) {
        return profiles.getOrDefault(profile, Set.of());
    }

    void record(String profile, BlockPos position) throws IOException {
        if (found(profile).contains(position)) return;

        var updated = new LinkedHashMap<>(profiles);
        var coordinates = new LinkedHashSet<>(found(profile));
        coordinates.add(position);
        updated.put(profile, Set.copyOf(coordinates));
        save(updated);
    }

    void reset(String profile) throws IOException {
        if (!readFailed && !profiles.containsKey(profile)) return;
        var updated = new LinkedHashMap<>(profiles);
        updated.remove(profile);
        save(updated);
    }

    private void save(Map<String, Set<BlockPos>> updated) throws IOException {
        if (readFailed) throw new IOException("Existing relic progress could not be read");

        var saved = new LinkedHashMap<String, List<String>>();
        updated.forEach((profile, positions) -> saved.put(profile, positions.stream()
                .map(pos -> pos.getX() + "," + pos.getY() + "," + pos.getZ())
                .sorted().toList()));
        AtomicFiles.writeString(file, GSON.toJson(new SavedRelics(saved)) + "\n");
        profiles = updated;
    }

    private record SavedRelics(Map<String, List<String>> profiles) {}
}
