package com.stardew.craft.interior;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.block.utility.FlooringBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.LevelTickEvent;

/** Place the ranch map prop once in an unchanged, empty space beside Jas's coloring book. */
@EventBusSubscriber(modid = StardewCraft.MODID)
public final class JasDollhousePlacement extends SavedData {
    private static final BlockPos MAIN = new BlockPos(-93, 34, 9);
    private boolean checked;

    @SubscribeEvent
    public static void tick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != ModDimensions.STARDEW_VALLEY
                || level.getGameTime() % 80 != 0 || !level.hasChunkAt(MAIN)) return;
        var progress = level.getDataStorage().computeIfAbsent(
                com.stardew.craft.port.PortSavedData.loader(new com.stardew.craft.port.PortSavedData.Factory<>(JasDollhousePlacement::new, JasDollhousePlacement::load)), com.stardew.craft.port.PortSavedData.constructor(new com.stardew.craft.port.PortSavedData.Factory<>(JasDollhousePlacement::new, JasDollhousePlacement::load)), "stardewcraft_jas_dollhouse");
        if (progress.checked || level.getBlockState(MAIN.below()).isAir()) return;
        if (placeOrPreserve(level)) {
            progress.checked = true;
            progress.setDirty();
        }
    }

    private static boolean placeOrPreserve(ServerLevel level) {
        var floor = ModBlocks.FLOORING_BLOCK.get().defaultBlockState().setValue(FlooringBlock.STYLE, 12);
        if (!level.getBlockState(MAIN.west(2)).is(ModBlocks.BOOK_STACK_2.get())
                || !level.getBlockState(MAIN.south(3).west(6)).is(ModBlocks.BED_1.get())
                || !level.getBlockState(MAIN.below()).equals(floor.setValue(FlooringBlock.PART, 3))
                || !level.getBlockState(MAIN.west().below()).equals(floor.setValue(FlooringBlock.PART, 2))) return true;
        var block = (MapDecorStaticBlock) ModBlocks.JAS_DOLLHOUSE.get();
        var cells = block.placementPositions(MAIN, Direction.SOUTH);
        for (var pos : cells) {
            if (!level.getBlockState(pos).isAir() || level.getBlockEntity(pos) != null) return true;
            if (!level.getEntitiesOfClass(LivingEntity.class, new AABB(pos)).isEmpty()) return false;
        }
        var state = block.defaultBlockState().setValue(MapDecorStaticBlock.FACING, Direction.SOUTH);
        if (!level.setBlock(MAIN, state, 3)) return false;
        if (block.placeExtensions(level, MAIN, state)) return true;
        MapDecorStaticBlock.runWithDropsSuppressed(() -> level.removeBlock(MAIN, false));
        return false;
    }

    private static JasDollhousePlacement load(CompoundTag tag, HolderLookup.Provider registries) {
        var progress = new JasDollhousePlacement();
        progress.checked = tag.getBoolean("Checked");
        return progress;
    }

    @Override
    public CompoundTag save(CompoundTag tag) { net.minecraft.core.HolderLookup.Provider registries = com.stardew.craft.port.PortRegistries.lookup();
        tag.putBoolean("Checked", checked);
        return tag;
    }
}
