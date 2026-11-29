package com.nef.notenoughfakepixel.features.skyblock.mining.crystalhollows.waypoints;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.nef.notenoughfakepixel.utils.AtomicFiles;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

final class CrystalWaypointStore {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Logger LOGGER = LoggerFactory.getLogger("notenoughfakepixel");

    private final Path file;
    private List<CrystalWaypoint> entries = List.of();
    private String readError;

    CrystalWaypointStore(Path file) {
        this.file = file;
    }

    void load() {
        try {
            var json = JsonParser.parseString(Files.readString(file));
            if (!json.isJsonArray()) throw new JsonParseException("Expected a waypoint array");
            var waypoints = new LinkedHashMap<String, CrystalWaypoint>();
            for (var element : json.getAsJsonArray()) {
                if (element.isJsonNull()) continue;
                CrystalWaypoint waypoint = read(element.getAsJsonObject());
                waypoints.put(waypoint.id().toLowerCase(Locale.ROOT), waypoint);
            }
            entries = List.copyOf(waypoints.values());
        } catch (NoSuchFileException ignored) {
            // The first saved waypoint creates the file.
        } catch (IOException | JsonParseException | IllegalStateException | IllegalArgumentException exception) {
            readError = "Could not read chwaypoints.json. The file is unchanged.";
            LOGGER.warn("Could not load Crystal Hollows waypoints from {}", file, exception);
        }
    }

    private static CrystalWaypoint read(JsonObject json) {
        CrystalWaypoint saved = GSON.fromJson(json, CrystalWaypoint.class);
        if (!json.has("x") || json.get("x").isJsonNull() || !json.has("y") || json.get("y").isJsonNull()
                || !json.has("z") || json.get("z").isJsonNull()
                || !CrystalWaypoint.validPosition(saved.x(), saved.y(), saved.z())) {
            throw new JsonParseException("Invalid waypoint position");
        }
        String id = saved.id() == null || saved.id().isBlank() ? UUID.randomUUID().toString() : saved.id();
        String name = saved.name() == null ? "" : CrystalWaypoint.cleanName(saved.name());
        boolean visible = !json.has("toggled") || json.get("toggled").isJsonNull() || saved.toggled();
        return new CrystalWaypoint(id, name.isEmpty() ? "Waypoint" : name, saved.x(), saved.y(), saved.z(),
                saved.temporary(), saved.colorRgb(), visible);
    }

    List<CrystalWaypoint> entries() {
        return entries;
    }

    String readError() {
        return readError;
    }

    CrystalWaypoint find(String id) {
        return entries.stream().filter(waypoint -> waypoint.id().equalsIgnoreCase(id)).findFirst().orElse(null);
    }

    String put(CrystalWaypoint waypoint) {
        String invalid = waypoint.validationError();
        if (invalid != null) return invalid;
        var updated = new ArrayList<>(entries);
        CrystalWaypoint previous = find(waypoint.id());
        int index = previous == null ? -1 : entries.indexOf(previous);
        if (index == -1) updated.add(waypoint);
        else updated.set(index, waypoint);
        return save(updated);
    }

    String remove(String id) {
        var updated = new ArrayList<>(entries);
        if (!updated.remove(find(id))) return "Waypoint not found.";
        return save(updated);
    }

    String clearTemporary() {
        return save(entries.stream().filter(waypoint -> !waypoint.temporary()).toList());
    }

    private String save(List<CrystalWaypoint> updated) {
        if (readError != null) return readError;
        try {
            AtomicFiles.writeString(file, GSON.toJson(updated) + '\n');
            entries = List.copyOf(updated);
            return null;
        } catch (IOException exception) {
            LOGGER.warn("Could not save Crystal Hollows waypoints to {}", file, exception);
            return "Could not save chwaypoints.json.";
        }
    }
}
