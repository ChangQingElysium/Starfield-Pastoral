package com.stardew.craft.festival.fair;

import com.stardew.craft.block.shape.ModelVoxelShapeCache;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class FairAnimalPenBlock extends Block {
    private static final IntegerProperty BEDDING = IntegerProperty.create("bedding", 0, 3);
    private static final IntegerProperty BARRIER = IntegerProperty.create("barrier", 0, 2);
    private static final VoxelShape BED = box(0, 0, 0, 16, 1, 16);
    private static final VoxelShape FRONT = box(0, 0, 0, 16, 10, 2);
    private static final VoxelShape LEFT = box(0, 0, 0, 2, 10, 16);
    private static final VoxelShape[][] SHAPES = new VoxelShape[3][4];

    static {
        var bases = new VoxelShape[]{BED, Shapes.or(BED, FRONT), Shapes.or(BED, FRONT, LEFT)};
        for (int i = 0; i < bases.length; i++) {
            for (int turn = 0; turn < 4; turn++) SHAPES[i][turn] = ModelVoxelShapeCache.rotateY(bases[i], turn);
        }
    }

    public FairAnimalPenBlock() {
        super(Properties.of().noOcclusion().noLootTable().strength(-1, 3600000)
                .sound(SoundType.GRASS).pushReaction(PushReaction.BLOCK));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(BEDDING, BARRIER, BlockStateProperties.HORIZONTAL_FACING);
    }

    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        int turn = (ModelVoxelShapeCache.horizontalIndex(state.getValue(BlockStateProperties.HORIZONTAL_FACING)) + 2) % 4;
        return SHAPES[state.getValue(BARRIER)][turn];
    }

}
