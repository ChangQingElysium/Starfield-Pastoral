package com.stardew.craft.block.decor;

import com.stardew.craft.blockentity.JojaBillboardBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class JojaBillboardBlock extends RoadsideBillboardBlock implements EntityBlock {
    private static final VoxelShape COLLISION = Shapes.or(
            Block.box(0, 0, 0, 64, 2, 12), Block.box(0, 32, 2, 64, 80, 9),
            Block.box(6, 2, 5, 10, 32, 8), Block.box(54, 2, 5, 58, 32, 8),
            Block.box(5, 2, 4, 11, 3, 9), Block.box(53, 2, 4, 59, 3, 9));

    public JojaBillboardBlock(Properties properties) {
        super(properties, "stardewcraft:block/joja_billboard/spring/empty", COLLISION);
    }

    @Override public RenderShape getRenderShape(BlockState state) { return RenderShape.ENTITYBLOCK_ANIMATED; }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(PART) == Part.MAIN ? new JojaBillboardBlockEntity(pos, state) : null;
    }
}
