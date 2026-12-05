package com.stardew.craft.block.decor;

import com.stardew.craft.blockentity.ModBlockEntities;
import com.stardew.craft.blockentity.WickedStatueBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class WickedStatueBlock extends DesertPrizeFurniture implements EntityBlock {
    private static final VoxelShape SHAPE = Shapes.or(box(0,0,1,16,4,15),
            box(2,4,2,14,16,14), box(1,16,2,15,24,14), box(0,24,3,16,30,13));

    public WickedStatueBlock() {
        super(Properties.of().strength(1.5f, 4).sound(SoundType.STONE).noOcclusion()
                        .lightLevel(s -> s.getValue(BlockStateProperties.LIT) && s.getValue(PART) == Part.EXTENSION ? 4 : 0),
                "stardewcraft:block/wicked_statue_lower", 1, 2, 1, Mount.FLOOR, 0,0,1,16,30,15);
        registerDefaultState(defaultBlockState().setValue(BlockStateProperties.LIT, false));
    }

    @Override protected VoxelShape canonicalShape() { return SHAPE; }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(BlockStateProperties.LIT);
    }

    @Override public RenderShape getRenderShape(BlockState state) {
        return state.getValue(BlockStateProperties.LIT) ? RenderShape.ENTITYBLOCK_ANIMATED : RenderShape.MODEL;
    }

    @Override protected boolean triggerEvent(BlockState state, Level level, BlockPos pos, int event, int value) {
        var statue = level.getBlockEntity(pos);
        return statue != null && statue.triggerEvent(event, value);
    }

    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(PART) == Part.MAIN ? new WickedStatueBlockEntity(pos, state) : null;
    }

    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide || type != ModBlockEntities.WICKED_STATUE.get()) return null;
        return (world, pos, block, entity) -> ((WickedStatueBlockEntity) entity).checkEncounter();
    }
}
