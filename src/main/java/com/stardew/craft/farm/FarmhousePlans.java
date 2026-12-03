package com.stardew.craft.farm;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.blockentity.DecorBlockEntity;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** Sparse construction plans anchored to the original front door of each built-in farm. */
final class FarmhousePlans {
    private static final int UPDATE_FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;

    private FarmhousePlans() {}

    static boolean supported(FarmInstance farm) {
        return farm.getFarmLayoutId().getNamespace().equals(StardewCraft.MODID)
                && farm.getFarmLayoutId().getPath().equals(farm.getFarmType().getId())
                && (farm.mainHouse() != null || farm.getFarmLayout().spawnOffset().equals(farm.getFarmType().getLayout().spawnOffset()));
    }

    static boolean compatible(ServerLevel level, FarmInstance farm, int tier) {
        var plan = read(level, farm, tier);
        return !plan.isEmpty() && plan.stream().allMatch(cell -> cell.compatible(level));
    }

    static boolean install(ServerLevel level, FarmInstance farm, int tier) {
        var plan = read(level, farm, tier);
        if (plan.isEmpty() || !plan.stream().allMatch(cell -> cell.compatible(level)
                && (cell.placed(level) || level.getEntities((Entity) null, new AABB(cell.pos()),
                entity -> !entity.isSpectator()).isEmpty()))) return false;

        for (var cell : plan) {
            if (!cell.placed(level) && !level.setBlock(cell.pos(), cell.after(), UPDATE_FLAGS)) return false;
        }
        return true;
    }

    static BlockPos frontDoor(FarmInstance farm) {
        if (farm.mainHouse() != null) return farm.mainHouse().frontDoor();
        boolean beach = farm.getFarmType() == FarmType.BEACH;
        return farm.getOrigin().offset(beach ? 155 : 199, 26, beach ? 94 : 88);
    }

    private static List<Cell> read(ServerLevel level, FarmInstance farm, int tier) {
        if (!supported(farm)) return List.of();
        var door = frontDoor(farm);
        var id = new ResourceLocation(StardewCraft.MODID,
                "farmhouse/" + farm.getFarmLayoutId().getPath() + "/tier_" + tier + ".nbt");
        var resource = level.getServer().getResourceManager().getResource(id);
        if (resource.isEmpty()) return List.of();
        try (var stream = resource.get().open()) {
            var root = com.stardew.craft.port.PortNbtIo.readCompressed(stream, new NbtAccounter(4L << 20));
            var states = root.getList("palette", Tag.TAG_COMPOUND);
            var palette = new ArrayList<BlockState>(states.size());
            for (int i = 0; i < states.size(); i++) {
                palette.add(NbtUtils.readBlockState(level.holderLookup(Registries.BLOCK), states.getCompound(i)));
            }
            var blocks = root.getList("cells", Tag.TAG_COMPOUND);
            var plan = new ArrayList<Cell>(blocks.size());
            for (var raw : blocks) {
                var cell = (CompoundTag) raw;
                var pos = cell.getList("pos", Tag.TAG_INT);
                plan.add(new Cell(door.offset(pos.getInt(0), pos.getInt(1), pos.getInt(2)),
                        palette.get(cell.getInt("from")), palette.get(cell.getInt("to")), cell.getString("floor")));
            }
            return plan;
        } catch (IOException | RuntimeException error) {
            StardewCraft.LOGGER.error("Cannot read farmhouse upgrade {}", id, error);
            return List.of();
        }
    }

    private record Cell(BlockPos pos, BlockState before, BlockState after, String floorStyle) {
        boolean placed(ServerLevel level) {
            return level.getBlockState(pos) == after;
        }

        boolean compatible(ServerLevel level) {
            var current = level.getBlockState(pos);
            if (current == after) return true;
            var existing = level.getBlockEntity(pos);
            if (floorStyle.isEmpty()) return current == before && existing == null;
            // The strip index is recalculated on load. The block entity owns the selected style.
            return current.is(before.getBlock()) && existing instanceof DecorBlockEntity floor
                    && floorStyle.equals(floor.getStyleId()) && floor.getSegmentOverride() == -1;
        }
    }
}
