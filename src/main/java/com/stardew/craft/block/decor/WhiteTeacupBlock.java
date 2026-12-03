package com.stardew.craft.block.decor;

import com.stardew.craft.blockentity.TableDisplayBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.state.BlockState;
import javax.annotation.Nullable;

/** Small tabletop ceramic; preserves the existing furniture ID and saved part/facing properties. */
public final class WhiteTeacupBlock extends MapDecorStaticBlock {
    public WhiteTeacupBlock(Properties properties) {
        super(properties, "stardewcraft:decor/common/white_teacup", 3.5, 0, 5.5, 10.5, 6, 10.5);
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        if (!context.getLevel().getFluidState(context.getClickedPos()).isEmpty()) return null;
        return super.getStateForPlacement(context);
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        if (state.getValue(PART) != Part.MAIN) return super.canSurvive(state, level, pos);
        return level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP)
                && (!(level.getBlockEntity(pos.below()) instanceof TableDisplayBlockEntity display)
                    || !display.hasDisplayItem());
    }
}
