package com.nef.notenoughfakepixel.features.protection;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import com.google.gson.reflect.TypeToken;
import net.fabricmc.loader.api.FabricLoader;
import com.nef.notenoughfakepixel.utils.AtomicFiles;

import java.io.File;
import java.io.IOException;
import java.io.Reader;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

public final class ProtectedItemStore {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Type SET_TYPE = new TypeToken<Set<String>>() {}.getType();
    private Set<String> ids = new HashSet<>();
    private File file;

    public void load() {
        if (file != null) return;
        file = FabricLoader.getInstance().getConfigDir().resolve("Notenoughfakepixel/protected-items.json").toFile();
        File temp = new File(file.getPath() + ".tmp");
        if (temp.isFile() && (!file.isFile() || temp.lastModified() >= file.lastModified())) {
            try {
                Set<String> recovered = readIds(temp);
                if (recovered != null) {
                    ids = recovered;
                    moveIfPossible(temp, file);
                    return;
                }
            } catch (IOException | JsonParseException ignored) {
                temp.delete();
            }
        }
        if (!file.isFile()) return;

        try {
            Set<String> saved = readIds(file);
            if (saved != null) ids = saved;
        } catch (IOException | JsonParseException ignored) {
            moveIfPossible(file, new File(file.getPath() + ".corrupted-" + System.currentTimeMillis()));
        }
    }

    public boolean isEmpty() {
        load();
        return ids.isEmpty();
    }

    public boolean contains(UUID uuid) {
        if (uuid == null) return false;
        load();
        return ids.contains(uuid.toString());
    }

    public boolean toggle(UUID uuid) throws IOException {
        load();
        String value = uuid.toString();
        Set<String> updated = new HashSet<>(ids);
        boolean protectedNow = updated.add(value);
        if (!protectedNow) updated.remove(value);
        save(updated);
        return protectedNow;
    }

    public Set<String> snapshot() {
        load();
        return Collections.unmodifiableSet(new HashSet<>(ids));
    }

    public void clear() throws IOException {
        load();
        save(Collections.emptySet());
    }

    private void save(Set<String> updated) throws IOException {
        AtomicFiles.writeString(file.toPath(), GSON.toJson(updated, SET_TYPE));
        ids = updated;
    }

    private static Set<String> readIds(File source) throws IOException {
        try (Reader reader = Files.newBufferedReader(source.toPath(), StandardCharsets.UTF_8)) {
            Set<String> raw = GSON.fromJson(reader, SET_TYPE);
            if (raw == null) return null;
            Set<String> result = new HashSet<>();
            for (String id : raw) {
                if (id == null) continue;
                try {
                    result.add(UUID.fromString(id).toString());
                } catch (IllegalArgumentException ignored) {
                    // Ignore invalid IDs without discarding the other entries.
                }
            }
            return result;
        }
    }

    private static void moveIfPossible(File from, File to) {
        try {
            Files.move(from.toPath(), to.toPath(), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException ignored) {
        }
    }
}
