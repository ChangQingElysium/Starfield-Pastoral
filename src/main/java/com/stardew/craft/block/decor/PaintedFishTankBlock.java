package com.stardew.craft.block.decor;

import com.stardew.craft.blockentity.AquariumBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;

import static com.stardew.craft.block.utility.UpholsteredChairBlock.UPHOLSTERY;

/** Paintable aquariums share the normal tank inventory and a paintable frame. */
public final class PaintedFishTankBlock extends LargeFishTankBlock implements PaintedFurniture {
    public PaintedFishTankBlock(Properties properties, Design design) {
        super(properties, design);
        registerDefaultState(defaultBlockState().setValue(UPHOLSTERY, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(UPHOLSTERY);
    }

    @Override
    public boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        if (!super.canSurvive(state, level, pos)) return false;
        BlockPos main = findMainPos(level, pos, state);
        return main != null && (pos.getY() != main.getY() || canSupportCenter(level, pos.below(), Direction.UP));
    }

    @Override
    public ItemStack getCloneItemStack(net.minecraft.world.level.BlockGetter level, BlockPos pos, BlockState state) {
        BlockPos main = findMainPos(level, pos, state);
        return main != null && level.getBlockEntity(main) instanceof AquariumBlockEntity tank
                ? packed(tank) : packed(state);
    }
}
