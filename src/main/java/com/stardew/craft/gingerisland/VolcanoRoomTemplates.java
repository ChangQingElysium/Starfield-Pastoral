package com.stardew.craft.gingerisland;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.HashMap;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;

/** Builds a reversible cell list off-thread. Ordinary rooms were excavated from building dirt. */
final class VolcanoRoomTemplates {
    private VolcanoRoomTemplates() {}

    static CompoundTag read(ResourceManager resources, String name) throws IOException {
        var id = new ResourceLocation("stardewcraft", "structures/ginger_island/volcano_" + name + ".nbt");
        try (var stream = resources.open(id)) {
            return com.stardew.craft.port.PortNbtIo.readCompressed(stream, new NbtAccounter(32L << 20));
        }
    }

    private static final String BAKED_BONE_CHAMBER = "eight_layout_9_chamber_2_2";

    /** Current generators draw daily names. A saved unversioned bone chamber used the old skeleton. */
    static CompoundTag readSavedFloor(ResourceManager resources, String name, List<BlockPos> switches) throws IOException {
        var root = readFloor(resources, name, switches);
        if (BAKED_BONE_CHAMBER.equals(name)) {
            var updates = new HashMap<Integer, CompoundTag>();
            projectFrame(read(resources, BAKED_BONE_CHAMBER + "_legacy_bone_cells"), BlockPos.ZERO,
                    root.getList("palette", Tag.TAG_COMPOUND), updates);
            applyUpdates(root, updates, name);
        }
        return root;
    }

    /** A missing switch list identifies the original baked template in an existing save. */
    static CompoundTag readFloor(ResourceManager resources, String name, List<BlockPos> switches) throws IOException {
        var root = read(resources, VolcanoDailyPieces.baseName(name));
        VolcanoDailyPieces.compose(root,name);
        if (switches == null) return root;
        var layout = VolcanoDailyPieces.plan(name);
        boolean wasLocked = !layout.switches().isEmpty();
        boolean locked = !layout.exitButtons(switches).isEmpty();
        if ((layout.index() == 30 || layout.switchCandidates().isEmpty()) && layout.branches().isEmpty()) return root;
        var palette = root.getList("palette", Tag.TAG_COMPOUND);
        var updates = new HashMap<Integer, CompoundTag>();
        if (wasLocked != locked) {
            var frame = read(resources, locked ? "exit_locked" : "exit_bare");
            projectFrame(frame, layout.end().offset(-1, 5, -2), palette, updates);
        }
        var air = new CompoundTag();
        air.putString("Name", "minecraft:air");
        // VolcanoDungeon.isTileClearForMineObjects reserves every gray source cell.
        // Earlier baked plans occasionally put a loose mine stone on an unused candidate.
        var empty = replacement(palette, air);
        if (layout.index() != 30) {
            for (var reserved : layout.switchCandidates()) updates.put(index(reserved), empty);
        }
        if (!layout.branches().isEmpty()) {
            var frame = read(resources, "branch_gate");
            for (var branch : layout.branches()) {
                if (branch.buttons().stream().anyMatch(switches::contains)) {
                    projectFrame(frame, branch.door().offset(-1, 0, -2), palette, updates);
                }
            }
        }
        var plate = new CompoundTag();
        plate.putString("Name", "stardewcraft:ginger_volcano_floor_switch");
        var properties = new CompoundTag();
        properties.putString("facing", "north");
        properties.putString("pressed", "false");
        plate.put("Properties", properties);
        for (var at : switches) updates.put(index(at), replacement(palette, plate));
        applyUpdates(root, updates, name);
        return root;
    }

    private static void applyUpdates(CompoundTag root, HashMap<Integer, CompoundTag> updates, String name) throws IOException {
        for (var tag : root.getList("blocks", Tag.TAG_COMPOUND)) {
            var cell = (CompoundTag) tag;
            var change = updates.remove(index(cell));
            if (change == null) continue;
            cell.remove("nbt");
            cell.merge(change);
            if (updates.isEmpty()) break;
        }
        if (!updates.isEmpty()) throw new IOException("Cell outside volcano template " + name + ": " + updates.keySet());
    }

    private static void projectFrame(CompoundTag frame, BlockPos base, ListTag palette, HashMap<Integer, CompoundTag> updates) {
        var materials = frame.getList("palette", Tag.TAG_COMPOUND);
        for (var tag : frame.getList("blocks", Tag.TAG_COMPOUND)) {
            var part = (CompoundTag) tag;
            var xyz = part.getList("pos", Tag.TAG_INT);
            var target = base.offset(xyz.getInt(0), xyz.getInt(1), xyz.getInt(2));
            var cell = replacement(palette, materials.getCompound(part.getInt("state")));
            if (part.contains("nbt")) cell.put("nbt", part.getCompound("nbt"));
            updates.put(index(target), cell);
        }
    }

    private static CompoundTag replacement(ListTag palette, CompoundTag state) {
        int id = palette.indexOf(state);
        if (id < 0) {
            id = palette.size();
            palette.add(state);
        }
        var cell = new CompoundTag();
        cell.putInt("state", id);
        return cell;
    }

    private static int index(BlockPos pos) {
        return pos.getX() + 64 * (pos.getZ() + 64 * pos.getY());
    }

    static CompoundTag renewal(CompoundTag old, CompoundTag next) {
        var previous = new LinkedHashMap<Integer,CompoundTag>();
        for (var value : old.getList("blocks", Tag.TAG_COMPOUND)) {
            var cell = (CompoundTag)value;
            previous.put(index(cell),cell);
        }
        var blocks = next.getList("blocks",Tag.TAG_COMPOUND);
        for (var value : blocks) {
            var cell = (CompoundTag)value;
            var before = previous.remove(index(cell));
            if (before != null) remember(cell,before);
        }
        var palette = next.getList("palette",Tag.TAG_COMPOUND);
        var dirt = new CompoundTag();
        dirt.putString("Name","stardewcraft:dirt");
        int backfill = palette.size();
        palette.add(dirt);
        for (var before : previous.values()) {
            var cell = new CompoundTag();
            cell.put("pos",before.get("pos"));
            cell.putInt("state",backfill);
            remember(cell,before);
            blocks.add(cell);
        }
        next.put("previousPalette",old.getList("palette",Tag.TAG_COMPOUND));
        return next;
    }

    private static void remember(CompoundTag cell, CompoundTag before) {
        cell.putInt("before",before.getInt("state"));
        if (before.contains("nbt")) cell.put("beforeTag",before.getCompound("nbt"));
    }

    private static int index(CompoundTag cell) {
        var xyz = cell.getList("pos",Tag.TAG_INT);
        return xyz.getInt(0) + 64 * (xyz.getInt(2) + 64 * xyz.getInt(1));
    }
}
