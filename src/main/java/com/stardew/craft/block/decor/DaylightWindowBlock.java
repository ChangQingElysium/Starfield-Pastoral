package com.stardew.craft.block.decor;

import com.stardew.craft.farm.HouseholdFurniture;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;

/** Furniture type 13 admits daylight until the valley's seasonal lamp time. */
public class DaylightWindowBlock extends DaylightFurnitureBlock {
    public DaylightWindowBlock(String model, int height, double x, double y, double z, double maxX, double maxY) {
        this(model, height, x, y, z, maxX, maxY, SoundType.WOOD);
    }

    protected DaylightWindowBlock(String model, int height, double x, double y, double z, double maxX, double maxY, SoundType sound) {
        super(Properties.of().noOcclusion().strength(.6F).sound(sound)
                        .lightLevel(state -> state.getValue(DAYLIGHT) && state.getValue(CELL)==0 ? 7 : 0),
                model,height,Mount.WALL,x,y,z,maxX,maxY,16);
    }

    @Override protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState before, boolean moved) {
        super.onPlace(state, level, pos, before, moved);
        if (level instanceof ServerLevel server && server.getServer().isSameThread() && state.getValue(PART) == Part.MAIN
                && (!before.is(this) || before.getValue(PART) != Part.MAIN)) HouseholdFurniture.windowPlaced(server, pos);
    }

    @Override public void onRemove(BlockState state, Level level, BlockPos pos, BlockState after, boolean moved) {
        if (level instanceof ServerLevel server && server.getServer().isSameThread() && state.getValue(PART) == Part.MAIN
                && (!after.is(this) || after.getValue(PART) != Part.MAIN)) HouseholdFurniture.windowRemoved(server, pos);
        super.onRemove(state, level, pos, after, moved);
    }

    @Override protected boolean canSurvive(BlockState state, net.minecraft.world.level.LevelReader level, BlockPos pos) {
        if (!super.canSurvive(state,level,pos)) return false;
        var root = state.getValue(PART)==Part.MAIN ? pos : findMainPos(level,pos,state);
        if (root==null) return false;
        var facing = state.getValue(FACING);
        for (var cell : placementPositions(root,facing)) {
            var backing = cell.relative(facing.getOpposite());
            if (!level.getBlockState(backing).isFaceSturdy(level,backing,facing)) return false;
        }
        return true;
    }
}
