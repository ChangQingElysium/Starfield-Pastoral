package com.stardew.craft.interior;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.block.decor.ParkBenchBlock;
import com.stardew.craft.core.ModDimensions;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.LevelTickEvent;

/** Turn the original pair toward the path so the Town (63,15) seat and (64,16) stop both work. */
@EventBusSubscriber(modid = StardewCraft.MODID)
public final class TownGardenBench extends SavedData {
    private static final BlockPos CORNER = new BlockPos(80, 66, -57);
    private boolean checked;

    @SubscribeEvent
    public static void onLoaded(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != ModDimensions.STARDEW_VALLEY
                || level.getGameTime() % 80 != 0 || !level.hasChunkAt(CORNER)) return;
        var data = level.getDataStorage().computeIfAbsent(
                com.stardew.craft.port.PortSavedData.loader(new com.stardew.craft.port.PortSavedData.Factory<>(TownGardenBench::new, TownGardenBench::load)), com.stardew.craft.port.PortSavedData.constructor(new com.stardew.craft.port.PortSavedData.Factory<>(TownGardenBench::new, TownGardenBench::load)), "stardewcraft_town_garden_bench");
        if (data.checked) return;
        BlockPos oldEnd = CORNER.south(), newEnd = CORNER.east();
        var bench = ModBlocks.PARK_BENCH.get().defaultBlockState().setValue(ParkBenchBlock.VARIANT, 2);
        var oldFirst = bench.setValue(ParkBenchBlock.FACING, Direction.EAST).setValue(ParkBenchBlock.RIGHT, true);
        var oldLast = bench.setValue(ParkBenchBlock.FACING, Direction.EAST).setValue(ParkBenchBlock.LEFT, true);
        if (matches(level, CORNER, oldFirst) && matches(level, oldEnd, oldLast)
                && level.isEmptyBlock(newEnd) && level.isEmptyBlock(newEnd.above())
                && level.getBlockState(newEnd.below()).isFaceSturdy(level, newEnd.below(), Direction.UP)
                && !level.getBlockState(newEnd.east()).is(ModBlocks.PARK_BENCH.get())
                && !level.getBlockState(CORNER.west()).is(ModBlocks.PARK_BENCH.get())) {
            if (!level.getEntities(null, new AABB(CORNER).expandTowards(1, 1, 1)).isEmpty()) return;
            var south = bench.setValue(ParkBenchBlock.FACING, Direction.SOUTH);
            var air = Blocks.AIR.defaultBlockState();
            MapDecorStaticBlock.replaceStructureCell(level, oldEnd.above(), air, 2 | 16);
            MapDecorStaticBlock.replaceStructureCell(level, oldEnd, air, 2 | 16);
            place(level, CORNER, south.setValue(ParkBenchBlock.LEFT, true));
            place(level, newEnd, south.setValue(ParkBenchBlock.RIGHT, true));
        }
        data.checked = true;
        data.setDirty();
    }

    private static boolean matches(ServerLevel level, BlockPos pos, BlockState main) {
        return level.getBlockState(pos) == main && level.getBlockState(pos.above())
                == main.setValue(ParkBenchBlock.PART, MapDecorStaticBlock.Part.EXTENSION);
    }

    private static void place(ServerLevel level, BlockPos pos, BlockState main) {
        level.setBlock(pos, main, 2 | 16);
        level.setBlock(pos.above(), main.setValue(ParkBenchBlock.PART, MapDecorStaticBlock.Part.EXTENSION), 2 | 16);
    }

    private static TownGardenBench load(CompoundTag tag, HolderLookup.Provider registries) {
        var data = new TownGardenBench();
        data.checked = tag.getBoolean("Checked");
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag) { net.minecraft.core.HolderLookup.Provider registries = com.stardew.craft.port.PortRegistries.lookup();
        tag.putBoolean("Checked", checked);
        return tag;
    }
}
