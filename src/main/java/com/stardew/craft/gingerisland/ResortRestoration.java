package com.stardew.craft.gingerisland;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import com.stardew.craft.block.decor.MapDecorStaticBlock;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.AABB;

import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import java.util.Map;

@net.neoforged.fml.common.EventBusSubscriber(modid = "stardewcraft")
public final class ResortRestoration {
    public static final BlockPos ORIGIN = new BlockPos(166, 59, 1885);

    @net.neoforged.bus.api.SubscribeEvent
    public static void tick(net.neoforged.neoforge.event.tick.LevelTickEvent.Post event) {
        if (event.getLevel() instanceof ServerLevel level && level.dimension().equals(com.stardew.craft.core.ModDimensions.STARDEW_VALLEY)
                && level.isPositionEntityTicking(IslandParrotWorks.RESORT.perch)) IslandParrotWorks.RESORT.visit(level);
        if (event.getLevel() instanceof ServerLevel level && level.dimension() == IslandInstanceSlots.DIMENSION) {
            var sites = IslandInstanceSlots.get(level.getServer());
            var seen = new java.util.HashSet<BlockPos>();
            for (var player : level.players()) {
                var offset = IslandInstanceSlots.translation(level, player.blockPosition());
                if (sites.owner(player.blockPosition()).isEmpty() || !seen.add(offset)) continue;
                var perch = IslandParrotWorks.RESORT.perch.offset(offset);
                if (level.hasChunkAt(perch) && level.isPositionEntityTicking(perch)) IslandParrotWorks.RESORT.visit(level, offset);
            }
        }
    }

    public enum Result { READY, PLACED, ALREADY_RESTORED, CONFLICT, UNAVAILABLE }

    private ResortRestoration() {}

    private static StructureTemplate template(ServerLevel level, String name) {
        return level.getStructureManager().get(ResourceLocation.fromNamespaceAndPath(
                "stardewcraft", "ginger_island/resort_" + name)).orElse(null);
    }

    private static final Map<StructureTemplate, Map<BlockPos, BlockState>> palettes = new WeakHashMap<>();

    static Map<BlockPos, BlockState> states(ServerLevel level, StructureTemplate structure) {
        return palettes.computeIfAbsent(structure, template -> readCells(level, template));
    }

    private static Map<BlockPos, BlockState> readCells(ServerLevel level, StructureTemplate structure) {
        var data = structure.save(new CompoundTag());
        var palette = data.getList("palette", Tag.TAG_COMPOUND);
        var states = new BlockState[palette.size()];
        for (int index = 0; index < palette.size(); index++)
            states[index] = NbtUtils.readBlockState(level.holderLookup(Registries.BLOCK), palette.getCompound(index));
        var cells = new HashMap<BlockPos, BlockState>();
        for (var raw : data.getList("blocks", Tag.TAG_COMPOUND)) {
            var entry = (CompoundTag) raw;
            var pos = entry.getList("pos", Tag.TAG_INT);
            cells.put(new BlockPos(pos.getInt(0), pos.getInt(1), pos.getInt(2)), states[entry.getInt("state")]);
        }
        return cells;
    }

    public static Result apply(ServerLevel level, BlockPos origin, boolean write) {
        return apply(level, origin, write, false);
    }

    static Result construction(ServerLevel level, boolean write) {
        return apply(level, ORIGIN, write, true);
    }

    /** Paid construction on the island copy at {@code offset} (instance translation; ZERO in the valley). */
    static Result construction(ServerLevel level, boolean write, BlockPos offset) {
        return apply(level, ORIGIN.offset(offset), write, true);
    }

    // One canonical builder parcel in the Stardew Valley dimension. Only convert a
    // recognized first-layout site, never a furnished resort or player construction.
    static boolean initializeRuins(ServerLevel level) {
        return initializeRuins(level, BlockPos.ZERO);
    }

    /** Instance copies are generated from the same initial region, so they take the same migration, recorded per farm. */
    public static boolean initializeRuins(ServerLevel level, BlockPos offset) {
        var key = ResourceLocation.fromNamespaceAndPath("stardewcraft", "resort_initial_ruins");
        if (level.dimension() == IslandInstanceSlots.DIMENSION) {
            var farm = IslandContext.farmInstance(level, ORIGIN.offset(offset));
            if (farm.isEmpty()) return false;
            key = key.withSuffix("/" + farm.get());
        }
        var storage = level.getServer().getCommandStorage();
        if (storage.get(key).getInt("revision") >= 2) return true;
        if (level.getGameTime() % 40 != 0) return false;
        var legacy = template(level, "legacy_before");
        var first = template(level, "initialize_ruins");
        var previous = template(level, "v1_before");
        var reposition = template(level, "reposition");
        var furnished = template(level, "restore_changes");
        if (legacy == null || first == null || previous == null || reposition == null || furnished == null) return false;
        var origin = ORIGIN.offset(offset);
        if (!migrate(level, origin, previous, reposition, furnished, 74)) {
            if (!migrate(level, origin, legacy, first, furnished, 276)
                    || !migrate(level, origin, previous, reposition, furnished, 74)) return false;
        }
        var marker = new CompoundTag();
        marker.putInt("revision", 2);
        storage.set(key, marker);
        return true;
    }

    private static boolean migrate(ServerLevel level, BlockPos origin, StructureTemplate legacy, StructureTemplate initial,
                                   StructureTemplate furnished, int count) {
        var source = states(level, legacy);
        var ruins = states(level, initial);
        for (var relative : states(level, furnished).keySet()) {
            if (ruins.containsKey(relative)) continue;
            var pos = origin.offset(relative);
            if (!level.hasChunkAt(pos) || level.getBlockState(pos) != source.get(relative)
                    || level.getBlockEntity(pos) != null) return false;
        }
        var result = replace(level, origin, true, true, legacy, initial, count);
        return result == Result.PLACED || result == Result.ALREADY_RESTORED;
    }

    private static Result apply(ServerLevel level, BlockPos origin, boolean write, boolean paidWork) {
        var before = template(level, "before");
        var patch = template(level, "restore_changes");
        return replace(level, origin, write, paidWork, before, patch, 450);
    }

    private static Result replace(ServerLevel level, BlockPos origin, boolean write, boolean paidWork,
                                  StructureTemplate before, StructureTemplate patch, int expectedChanges) {
        var size = new BlockPos(30, 8, 19);
        if (before == null || patch == null || !size.equals(before.getSize()) || !size.equals(patch.getSize()))
            return Result.UNAVAILABLE;
        var baseline = states(level, before);
        var changes = states(level, patch);
        if (baseline.size() != 4560 || changes.size() != expectedChanges) return Result.UNAVAILABLE;
        var remaining = new LinkedHashSet<BlockPos>();
        for (var entry : changes.entrySet()) {
            var relative = entry.getKey();
            var expected = baseline.get(relative);
            if (expected == null || expected == entry.getValue()) return Result.UNAVAILABLE;
            var pos = origin.offset(relative);
            if (level.isOutsideBuildHeight(pos) || !level.getWorldBorder().isWithinBounds(pos) || !level.hasChunkAt(pos))
                return Result.UNAVAILABLE;
            var actual = level.getBlockState(pos);
            if (actual == entry.getValue()) continue;
            boolean temporarySpot = paidWork && expected.isAir()
                    && actual.getBlock() instanceof com.stardew.craft.block.nature.SurfaceArtifactSpotBlock;
            if ((actual != expected && !temporarySpot) || level.getBlockEntity(pos) != null) return Result.CONFLICT;
            remaining.add(relative);
        }
        if (remaining.isEmpty()) return Result.ALREADY_RESTORED;
        boolean partial = remaining.size() != changes.size();
        if (partial && !(write && paidWork)) return Result.CONFLICT;
        var playersInWay = new LinkedHashSet<ServerPlayer>();
        for (var relative : remaining) {
            var box = new AABB(origin.offset(relative));
            for (var entity : level.getEntities((net.minecraft.world.entity.Entity) null, box, e -> !e.isSpectator())) {
                if (paidWork && entity instanceof ServerPlayer player && !player.isPassenger()) playersInWay.add(player);
                else return Result.CONFLICT;
            }
        }
        if (!write) return Result.READY;
        // A visitor can walk into the footprint during the eight-second performance.
        // Find a dry, clear step beside them before moving anyone or placing any furniture.
        var exits = new HashMap<ServerPlayer, Vec3>();
        for (var player : playersInWay) {
            var exit = clearStep(level, player, origin, changes.keySet(), exits.values());
            if (exit == null) return Result.CONFLICT;
            exits.put(player, exit);
        }
        exits.forEach((player, exit) -> player.teleportTo(level, exit.x, exit.y, exit.z, player.getYRot(), player.getXRot()));
        var data = patch.save(new CompoundTag());
        int flags = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
        for (var raw : data.getList("blocks", Tag.TAG_COMPOUND)) {
            var block = (CompoundTag) raw;
            var coords = block.getList("pos", Tag.TAG_INT);
            var relative = new BlockPos(coords.getInt(0), coords.getInt(1), coords.getInt(2));
            if (!remaining.contains(relative)) continue;
            var pos = origin.offset(relative);
            var next = changes.get(relative);
            MapDecorStaticBlock.replaceStructureCell(level, pos, next, flags);
            if (block.contains("nbt", Tag.TAG_COMPOUND)) {
                var entity = level.getBlockEntity(pos);
                if (entity == null) return Result.UNAVAILABLE;
                entity.loadWithComponents(block.getCompound("nbt"), level.registryAccess());
                entity.setChanged();
                level.sendBlockUpdated(pos, next, next, flags);
            }
        }
        return changes.entrySet().stream().allMatch(cell -> level.getBlockState(origin.offset(cell.getKey())) == cell.getValue())
                ? Result.PLACED : Result.UNAVAILABLE;
    }

    private static Vec3 clearStep(ServerLevel level, ServerPlayer player, BlockPos origin, Set<BlockPos> changes,
                                  java.util.Collection<Vec3> reserved) {
        for (var tile : BlockPos.withinManhattan(player.blockPosition().atY(origin.getY()+1), 6, 0, 6)) {
            var feet = Vec3.atBottomCenterOf(tile);
            var bounds = player.getBoundingBox().move(feet.subtract(player.position()));
            if (changes.contains(tile.below().subtract(origin)) || !level.getBlockState(tile.below()).isFaceSturdy(level, tile.below(), Direction.UP)
                    || !level.getFluidState(tile).isEmpty() || !level.noCollision(player, bounds)
                    || reserved.stream().anyMatch(other -> other.distanceToSqr(feet) < 1)) continue;
            if (changes.stream().noneMatch(relative -> bounds.intersects(new AABB(origin.offset(relative))))) return feet;
        }
        return null;
    }

}
