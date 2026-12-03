package com.stardew.craft.interior;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.decor.HarveyPlaneShelfBlock;
import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.core.ModDimensions;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.LevelTickEvent;

/** Install HarveyRoom's window, receiver and model collection once in the original clinic interior. */
@EventBusSubscriber(modid = StardewCraft.MODID)
public final class HarveyRoomFurnishings extends SavedData {
    private static final BlockPos WINDOW = new BlockPos(6, 48, -37);
    private static final BlockPos RECEIVER = WINDOW.east(2);
    private boolean checked;

    @SubscribeEvent
    public static void tick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != ModDimensions.STARDEW_VALLEY
                || level.getGameTime() % 20 != 0 || !level.hasChunkAt(WINDOW)) return;
        var data = level.getDataStorage().computeIfAbsent(
                com.stardew.craft.port.PortSavedData.loader(new com.stardew.craft.port.PortSavedData.Factory<>(HarveyRoomFurnishings::new, HarveyRoomFurnishings::load)), com.stardew.craft.port.PortSavedData.constructor(new com.stardew.craft.port.PortSavedData.Factory<>(HarveyRoomFurnishings::new, HarveyRoomFurnishings::load)), "stardewcraft_harvey_room");
        if (data.checked || level.getBlockState(WINDOW.north()).isAir()) return;
        var table = ModBlocks.SPRUCE_TABLE.get();
        if (level.getBlockState(RECEIVER.below()).is(table) && level.getBlockState(RECEIVER.west().below()).is(table)
                && level.getBlockState(WINDOW.north()).is(ModBlocks.getWallpaperStyleBlock("68").get())) {
            install(level, WINDOW, ModBlocks.SHOP_WINDOW_1.get().defaultBlockState());
            install(level, RECEIVER, ModBlocks.HARVEY_RECEIVER.get().defaultBlockState());
            for (int row = 0; row < 2; row++) {
                for (int slot = 0; slot < 3; slot++) {
                    install(level, WINDOW.offset(5 + slot, row, 0), ModBlocks.HARVEY_PLANE_SHELF.get()
                            .defaultBlockState().setValue(HarveyPlaneShelfBlock.LIVERY, (row + slot) % 3));
                }
            }
        }
        data.checked = true;
        data.setDirty();
    }

    private static void install(ServerLevel level, BlockPos origin, BlockState decor) {
        var block = (MapDecorStaticBlock) decor.getBlock();
        var state = decor.setValue(MapDecorStaticBlock.FACING, Direction.SOUTH);
        var cells = block.placementPositions(origin, Direction.SOUTH);
        if (!state.canSurvive(level, origin)) return;
        for (var pos : cells) {
            var existing = level.getBlockState(pos);
            // Two invisible map lights occupy the air over the original desk.
            boolean deskLight = origin.equals(RECEIVER) && pos.getY() == origin.getY() + 1 && existing.is(Blocks.LIGHT);
            if (!(existing.isAir() || deskLight) || level.getBlockEntity(pos) != null) return;
        }
        level.setBlock(origin, state, 2);
        for (var pos : cells) {
            if (!pos.equals(origin)) level.setBlock(pos, state.setValue(MapDecorStaticBlock.PART, MapDecorStaticBlock.Part.EXTENSION), 2);
        }
        for (var pos : cells) level.updateNeighborsAt(pos, block);
    }

    private static HarveyRoomFurnishings load(CompoundTag tag, HolderLookup.Provider registries) {
        var data = new HarveyRoomFurnishings();
        data.checked = tag.getBoolean("Checked");
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag) { net.minecraft.core.HolderLookup.Provider registries = com.stardew.craft.port.PortRegistries.lookup();
        tag.putBoolean("Checked", checked);
        return tag;
    }
}
