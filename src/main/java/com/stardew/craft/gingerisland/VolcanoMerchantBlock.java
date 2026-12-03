package com.stardew.craft.gingerisland;

import com.stardew.craft.blockentity.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Legacy saved block, removed when the resident shopkeeper arrives. */
public final class VolcanoMerchantBlock extends Block implements EntityBlock {
    private static final VoxelShape BODY = Block.box(2, 0, 3, 14, 16, 13);
    public VolcanoMerchantBlock(Properties properties) { super(properties); }
    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) { return BODY; }
    @Override public RenderShape getRenderShape(BlockState state) { return RenderShape.INVISIBLE; }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new Merchant(pos,state); }
    public static final class Merchant extends BlockEntity {
        public Merchant(BlockPos pos, BlockState state) { super(ModBlockEntities.VOLCANO_MERCHANT.get(), pos, state); }
    }
}
