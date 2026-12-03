package com.stardew.craft.interior;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.decor.BedDecorBlock;
import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.core.ModDimensions;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.LevelTickEvent;

import java.util.LinkedHashMap;

/** Upgrade the shipped single bed once, leaving customized bedrooms and later player edits alone. */
@EventBusSubscriber(modid = StardewCraft.MODID)
public final class WillowLaneBedMigration extends SavedData {
    private static final BlockPos FOOT = new BlockPos(-14, 39, 19);
    private static final BlockPos SAM_FOOT = new BlockPos(-9, 39, 27);
    private static final String DATA_NAME = "stardewcraft_willow_lane_double_bed";
    private boolean checked;
    private boolean samChecked;

    private WillowLaneBedMigration() {}

    @SubscribeEvent
    public static void tick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != ModDimensions.STARDEW_VALLEY
                || level.getGameTime() % 40 != 0) return;
        var progress = level.getDataStorage().computeIfAbsent(
                com.stardew.craft.port.PortSavedData.loader(new com.stardew.craft.port.PortSavedData.Factory<>(WillowLaneBedMigration::new, WillowLaneBedMigration::load)), com.stardew.craft.port.PortSavedData.constructor(new com.stardew.craft.port.PortSavedData.Factory<>(WillowLaneBedMigration::new, WillowLaneBedMigration::load)), DATA_NAME);
        if (!progress.checked && ready(level, FOOT) && upgradeOrPreserve(level, FOOT, FOOT)) {
            progress.checked = true;
            progress.setDirty();
        }
        // The unoccupied strip west of Sam's mattress keeps his lamp and storage in place.
        if (!progress.samChecked && ready(level, SAM_FOOT) && upgradeOrPreserve(level, SAM_FOOT, SAM_FOOT.west())) {
            progress.samChecked = true;
            progress.setDirty();
        }
    }

    private static boolean ready(ServerLevel level, BlockPos pos) {
        return level.hasChunkAt(pos) && !level.getBlockState(pos.below()).isAir();
    }

    private static boolean upgradeOrPreserve(ServerLevel level, BlockPos oldFoot, BlockPos newFoot) {
        var single = ModBlocks.BED_1.get().defaultBlockState().setValue(MapDecorStaticBlock.FACING, Direction.SOUTH);
        var wide = ModBlocks.BED_2.get().defaultBlockState().setValue(MapDecorStaticBlock.FACING, Direction.SOUTH);
        var before = new LinkedHashMap<BlockPos, BlockState>();
        var after = new LinkedHashMap<BlockPos, BlockState>();
        for (var pos : ((BedDecorBlock) wide.getBlock()).placementPositions(newFoot, Direction.SOUTH)) {
            var state = level.getBlockState(pos);
            var part = pos.equals(newFoot) ? MapDecorStaticBlock.Part.MAIN : MapDecorStaticBlock.Part.EXTENSION;
            if (level.getBlockEntity(pos) != null || (pos.getX() == oldFoot.getX()
                    ? !state.equals(single.setValue(MapDecorStaticBlock.PART,
                            pos.equals(oldFoot) ? MapDecorStaticBlock.Part.MAIN : MapDecorStaticBlock.Part.EXTENSION))
                    : !state.isAir())) return true;
            before.put(pos, state);
            after.put(pos, wide.setValue(MapDecorStaticBlock.PART, part));
        }
        // Avoid growing the bed through a resident or player standing in its new half.
        if (!level.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class,
                new net.minecraft.world.phys.AABB(newFoot.equals(oldFoot) ? oldFoot.east() : newFoot).expandTowards(0, 1, -1)).isEmpty()) return false;
        after.forEach((pos, state) -> MapDecorStaticBlock.replaceStructureCell(level, pos, state, 18));
        if (!after.entrySet().stream().allMatch(e -> level.getBlockState(e.getKey()).equals(e.getValue()))) {
            before.forEach((pos, state) -> MapDecorStaticBlock.replaceStructureCell(level, pos, state, 18));
            return false;
        }
        return true;
    }

    private static WillowLaneBedMigration load(CompoundTag tag, HolderLookup.Provider registries) {
        var progress = new WillowLaneBedMigration();
        progress.checked = tag.getBoolean("Checked");
        progress.samChecked = tag.getBoolean("SamChecked");
        return progress;
    }

    @Override
    public CompoundTag save(CompoundTag tag) { net.minecraft.core.HolderLookup.Provider registries = com.stardew.craft.port.PortRegistries.lookup();
        tag.putBoolean("Checked", checked);
        tag.putBoolean("SamChecked", samChecked);
        return tag;
    }
}
