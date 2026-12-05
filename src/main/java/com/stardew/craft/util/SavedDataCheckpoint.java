package com.stardew.craft.util;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.neoforge.common.IOUtilities;

/** Checked overworld save for operations that must reach disk before another ledger changes. */
public final class SavedDataCheckpoint {
    private SavedDataCheckpoint() {}

    public static void write(MinecraftServer server, String name, SavedData data) {
        if (!server.isSameThread()) throw new IllegalStateException("Checkpoint requires server thread");
        // Drain older snapshots even when vanilla already cleared the dirty flag.
        IOUtilities.waitUntilIOWorkerComplete();
        if (!data.isDirty()) return;
        var root = new CompoundTag();
        root.put("data", data.save(new CompoundTag(), server.registryAccess()));
        NbtUtils.addCurrentDataVersion(root);
        var path = server.getWorldPath(LevelResource.ROOT).resolve("data/" + name + ".dat");
        try {
            Files.createDirectories(path.getParent());
            IOUtilities.writeNbtCompressed(root, path);
            data.setDirty(false);
        } catch (IOException exception) {
            throw new UncheckedIOException("Cannot checkpoint " + name, exception);
        }
    }
}
