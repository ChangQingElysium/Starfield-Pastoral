package com.stardew.craft.blockentity;

import com.stardew.craft.animal.runtime.FarmFeed;
import com.stardew.craft.animal.runtime.LivestockHomes;
import com.stardew.craft.building.runtime.BuildingRecord;
import com.stardew.craft.building.runtime.BuildingProtection;
import com.stardew.craft.building.runtime.BuildingWorldData;
import com.stardew.craft.model.AnimatedModel;
import com.stardew.craft.model.ModelAnimation;
import com.stardew.craft.block.utility.AutoPetterBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

public class AutoPetterBlockEntity extends net.minecraft.world.level.block.entity.BlockEntity implements AnimatedModel {
    private static final String TAG_BUILDING_ID = "buildingId";
    private static final int CHECK_INTERVAL_TICKS = 20;

    private String buildingId = "";
    private boolean working;
    private boolean hasUpperCell;

    public AutoPetterBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.AUTO_PETTER.get(), pos, state);
    }

    @SuppressWarnings("null")
    public static void serverTick(Level level, BlockPos pos, BlockState state, AutoPetterBlockEntity be) {
        if (!(level instanceof ServerLevel serverLevel) || serverLevel.getGameTime() % CHECK_INTERVAL_TICKS != 0) {
            return;
        }
        if (!be.hasUpperCell) {
            // Legacy single-cell saves may have a player-built ceiling. Wait for real air.
            var upper = pos.above();
            var above = level.getBlockState(upper);
            var block = (AutoPetterBlock) state.getBlock();
            be.hasUpperCell = above.is(block) && above.getValue(AutoPetterBlock.PART) == AutoPetterBlock.Part.EXTENSION
                    && above.getValue(AutoPetterBlock.FACING) == state.getValue(AutoPetterBlock.FACING);
            if (above.isAir() && !level.isOutsideBuildHeight(upper) && level.getWorldBorder().isWithinBounds(upper)
                    && !BuildingProtection.deniesReplacement(serverLevel, upper, state)) {
                be.hasUpperCell = block.placeExtensions(level, pos, state);
            }
        }
        be.refreshWorkingState(serverLevel, pos, state);
    }

    public boolean isWorking() {
        return working;
    }

    @SuppressWarnings("null")
    private void refreshWorkingState(ServerLevel level, BlockPos pos, BlockState state) {
        var home = FarmFeed.home(level, pos);
        // Existing residents still receive overnight care when a self-built home
        // temporarily fails admission. Only the room, never the full yard, is serviced.
        boolean workingNow = home != null
                && (home.phase() == BuildingRecord.Phase.READY || home.phase() == BuildingRecord.Phase.UPGRADING)
                && !LivestockHomes.suspended(BuildingWorldData.get(level.getServer()), home)
                && LivestockHomes.housingFamily(home) && LivestockHomes.bounds(home).contains(pos);
        if (working != workingNow) {
            working = workingNow;
            setChanged();
        }

        if (state.hasProperty(AutoPetterBlock.WORKING) && state.getValue(AutoPetterBlock.WORKING) != workingNow) {
            level.setBlock(pos, state.setValue(AutoPetterBlock.WORKING, workingNow), 3);
        }
    }

    @SuppressWarnings("null")
    @Override
    protected void saveAdditional(@SuppressWarnings("null") CompoundTag tag, @SuppressWarnings("null") net.minecraft.core.HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (!buildingId.isBlank()) {
            tag.putString(TAG_BUILDING_ID, buildingId);
        }
        tag.putBoolean("working", working);
    }

    @SuppressWarnings("null")
    @Override
    protected void loadAdditional(@SuppressWarnings("null") CompoundTag tag, @SuppressWarnings("null") net.minecraft.core.HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        buildingId = tag.getString(TAG_BUILDING_ID);
        working = tag.getBoolean("working");
    }

    @SuppressWarnings("null")
    @Override
    public ModelAnimation modelAnimation(boolean moving, float partialTick) {
        if (level == null || !getBlockState().getValue(AutoPetterBlock.WORKING)) return null;
        return ModelAnimation.loop("turn").withTime((level.getGameTime() + (double) partialTick) / 20.0);
    }

    @SuppressWarnings("null")
    public AABB getRenderBoundingBox() {
        return new AABB(worldPosition).expandTowards(0, 0.5, 0).inflate(0.02);
    }
}