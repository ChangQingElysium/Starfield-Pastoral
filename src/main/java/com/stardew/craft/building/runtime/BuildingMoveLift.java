package com.stardew.craft.building.runtime;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;

import java.util.UUID;

/** New previews reserve the building in place. Only older saves contain a physical lift. */
public record BuildingMoveLift(UUID owner, UUID document, BuildingRecord before,
                               CompoundTag preview, BuildingTransfer snapshot) {
    public BuildingMoveLift(UUID owner, UUID document, BuildingTransfer snapshot, CompoundTag preview) {
        this(owner, document, snapshot.before(), preview, snapshot);
    }

    public BuildingMoveLift {
        if (snapshot != null && (!before.equals(snapshot.before())
                || !before.anchor().equals(snapshot.after().anchor())
                || before.facing() != snapshot.after().facing()
                || !before.claim().equals(snapshot.after().claim()))) {
            throw new IllegalArgumentException("Move lift snapshot changes building placement");
        }
        preview = preview.copy();
    }

    public boolean hidden() {
        return snapshot != null && !snapshot.extras().getBoolean("KeepCabinDoor");
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putUUID("Owner", owner);
        tag.putUUID("Document", document);
        if (snapshot == null) tag.put("Source", before.save());
        else tag.put("Snapshot", snapshot.save());
        tag.put("Preview", preview.copy());
        return tag;
    }

    public static BuildingMoveLift load(CompoundTag tag, HolderLookup.Provider registries) {
        if (!tag.contains("Snapshot")) {
            return new BuildingMoveLift(tag.getUUID("Owner"), tag.getUUID("Document"),
                    BuildingRecord.load(tag.getCompound("Source")), tag.getCompound("Preview"), null);
        }
        return new BuildingMoveLift(tag.getUUID("Owner"), tag.getUUID("Document"),
                BuildingTransfer.load(tag.getCompound("Snapshot"), registries),
                tag.getCompound("Preview"));
    }
}
