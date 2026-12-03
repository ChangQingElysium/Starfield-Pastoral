package com.stardew.craft.interior;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.decor.MapDecorStaticBlock;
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

@EventBusSubscriber(modid = StardewCraft.MODID)
public final class MaruRoomFurnishings extends SavedData {
    private static final BlockPos DEVICE = new BlockPos(28, 58, -124);
    private boolean checked;

    @SubscribeEvent
    public static void tick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != ModDimensions.STARDEW_VALLEY
                || level.getGameTime() % 80 != 0 || !level.hasChunkAt(DEVICE)) return;
        var data = level.getDataStorage().computeIfAbsent(
                com.stardew.craft.port.PortSavedData.loader(new com.stardew.craft.port.PortSavedData.Factory<>(MaruRoomFurnishings::new, MaruRoomFurnishings::load)), com.stardew.craft.port.PortSavedData.constructor(new com.stardew.craft.port.PortSavedData.Factory<>(MaruRoomFurnishings::new, MaruRoomFurnishings::load)), "stardewcraft_maru_device");
        if (data.checked || level.isEmptyBlock(DEVICE.below())
                || !level.getBlockState(DEVICE.north()).is(ModBlocks.SCATTERED_PAPERS.get())
                || !level.getBlockState(DEVICE.offset(-4, 0, -1)).is(ModBlocks.BED_1.get())) return;
        if (level.isEmptyBlock(DEVICE) && level.getBlockEntity(DEVICE) == null) {
            if (!level.getEntitiesOfClass(LivingEntity.class, new AABB(DEVICE)).isEmpty()) return;
            if (!level.setBlock(DEVICE, ModBlocks.MARU_DEVICE.get().defaultBlockState()
                    .setValue(MapDecorStaticBlock.FACING, Direction.SOUTH), 3)) return;
        }
        data.checked = true;
        data.setDirty();
    }

    private static MaruRoomFurnishings load(CompoundTag tag, HolderLookup.Provider registries) {
        var data = new MaruRoomFurnishings();
        data.checked = tag.getBoolean("Checked");
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag) { net.minecraft.core.HolderLookup.Provider registries = com.stardew.craft.port.PortRegistries.lookup();
        tag.putBoolean("Checked", checked);
        return tag;
    }
}
