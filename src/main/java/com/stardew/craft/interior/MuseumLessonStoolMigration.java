package com.stardew.craft.interior;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.block.utility.DyeableChairBlock;
import com.stardew.craft.core.ModDimensions;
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

/** Adds the teacher's stool to the shipped museum layout once. */
@EventBusSubscriber(modid = StardewCraft.MODID)
public final class MuseumLessonStoolMigration extends SavedData {
    private static final BlockPos SEAT = new BlockPos(127, 38, 38);
    private static final String DATA_NAME = "stardewcraft_museum_lesson_stool";
    private boolean checked;

    @SubscribeEvent
    public static void tick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != ModDimensions.STARDEW_VALLEY
                || level.getGameTime() % 40 != 0 || !level.hasChunkAt(SEAT)) return;
        var progress = level.getDataStorage().computeIfAbsent(
                com.stardew.craft.port.PortSavedData.loader(new com.stardew.craft.port.PortSavedData.Factory<>(MuseumLessonStoolMigration::new, MuseumLessonStoolMigration::load)), com.stardew.craft.port.PortSavedData.constructor(new com.stardew.craft.port.PortSavedData.Factory<>(MuseumLessonStoolMigration::new, MuseumLessonStoolMigration::load)), DATA_NAME);
        if (progress.checked || !level.getBlockState(SEAT.below()).is(ModBlocks.FLOORING_BLOCK.get())
                || !level.getBlockState(SEAT.south()).is(ModBlocks.SPRUCE_TABLE.get())) return;

        if (level.isEmptyBlock(SEAT)) {
            if (!level.getEntitiesOfClass(LivingEntity.class, new AABB(SEAT)).isEmpty()) return;
            var stool = ModBlocks.STOOL.get().defaultBlockState()
                    .setValue(MapDecorStaticBlock.FACING, Direction.SOUTH)
                    .setValue(DyeableChairBlock.COLOR, 8);
            if (!level.setBlockAndUpdate(SEAT, stool)) return;
        }
        progress.checked = true;
        progress.setDirty();
    }

    private static MuseumLessonStoolMigration load(CompoundTag tag, HolderLookup.Provider registries) {
        var progress = new MuseumLessonStoolMigration();
        progress.checked = tag.getBoolean("Checked");
        return progress;
    }

    @Override
    public CompoundTag save(CompoundTag tag) { net.minecraft.core.HolderLookup.Provider registries = com.stardew.craft.port.PortRegistries.lookup();
        tag.putBoolean("Checked", checked);
        return tag;
    }
}
