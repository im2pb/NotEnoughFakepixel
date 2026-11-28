package com.nef.notenoughfakepixel.features.skyblock.overlays.inventory.equipment;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.nef.notenoughfakepixel.utils.AtomicFiles;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.StringNbtReader;
import net.minecraft.registry.RegistryWrapper;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

final class EquipmentStore {
    private static final org.slf4j.Logger LOGGER = LoggerFactory.getLogger("notenoughfakepixel.equipment");
    private static final int SLOT_COUNT = 4;

    private final Path file;
    private NbtCompound profiles = new NbtCompound();
    private boolean readFailed;

    EquipmentStore(Path file) {
        this.file = file;
    }

    void load() {
        try {
            profiles = StringNbtReader.parse(Files.readString(file));
        } catch (NoSuchFileException ignored) {
            // The cache is created on the first equipment menu sync.
        } catch (IOException | CommandSyntaxException exception) {
            readFailed = true;
            LOGGER.warn("Could not load equipment cache {}", file, exception);
        }
    }

    List<ItemStack> read(Profile profile, RegistryWrapper.WrapperLookup registries) {
        if (profile.name() == null) return List.of();

        var items = profiles.getCompound(profile.player().toString()).getList(profile.name(), NbtElement.COMPOUND_TYPE);
        if (items.size() != SLOT_COUNT) return List.of();

        return ItemStack.OPTIONAL_CODEC.listOf().parse(registries.getOps(NbtOps.INSTANCE), items)
                .ifError(error -> LOGGER.warn("Could not decode equipment for {}: {}", profile.name(), error.message()))
                .result()
                .filter(stacks -> stacks.size() == SLOT_COUNT)
                .map(List::copyOf).orElseGet(List::of);
    }

    void save(Profile profile, RegistryWrapper.WrapperLookup registries, List<ItemStack> items) {
        if (readFailed || profile.name() == null) return;

        var encoded = ItemStack.OPTIONAL_CODEC.listOf().encodeStart(registries.getOps(NbtOps.INSTANCE), items)
                .ifError(error -> LOGGER.warn("Could not encode equipment for {}: {}", profile.name(), error.message()))
                .result();
        if (!(encoded.orElse(null) instanceof NbtList snapshot) || snapshot.size() != SLOT_COUNT) return;

        String player = profile.player().toString();
        var saved = profiles.getCompound(player);
        if (snapshot.equals(saved.get(profile.name()))) return;

        var updated = profiles.copy();
        var updatedPlayer = updated.getCompound(player);
        updatedPlayer.put(profile.name(), snapshot);
        updated.put(player, updatedPlayer);
        try {
            AtomicFiles.writeString(file, updated.toString());
            profiles = updated;
        } catch (IOException exception) {
            LOGGER.warn("Could not save equipment cache {}", file, exception);
        }
    }

    record Profile(UUID player, String name) {}
}
