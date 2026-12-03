package com.stardew.craft.gingerisland;

import com.stardew.craft.block.decor.MapDecorStaticBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

public final class GourmandStatueBlock extends MapDecorStaticBlock {
    public GourmandStatueBlock() {
        super(Properties.of().mapColor(MapColor.STONE).sound(SoundType.STONE).strength(1.5F, 6F)
                        .noOcclusion().pushReaction(PushReaction.BLOCK),
                "stardewcraft:block/ginger_island/gourmand_statue", 2, 0, 0, 30, 29, 16);
    }

    @Override
    protected boolean canPlaceAtFacing(Level level, BlockPos pos, Direction facing, BlockPlaceContext context) {
        if (!super.canPlaceAtFacing(level, pos, facing, context)) return false;
        for (BlockPos cell : placementPositions(pos, facing)) {
            if (!level.getFluidState(cell).isEmpty()) return false;
            if (cell.getY() == pos.getY()) {
                BlockPos floor = cell.below();
                if (!level.getBlockState(floor).isFaceSturdy(level, floor, Direction.UP)) return false;
            }
        }
        return true;
    }
}
