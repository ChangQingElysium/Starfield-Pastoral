package com.stardew.craft.block.building;

import com.stardew.craft.block.shape.ModelVoxelShapeCache;
import net.minecraft.core.BlockPos;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class HutchWallBlock extends BuildingDetailBlock {
    private enum Finish implements StringRepresentable {
        A, B;

        @Override
        public String getSerializedName() {
            return this == A ? "a" : "b";
        }
    }

    private static final EnumProperty<Finish> PART = EnumProperty.create("part", Finish.class);

    public HutchWallBlock(Properties properties, String model) {
        super(properties, state -> ModelVoxelShapeCache.requiredShape(
                state.getValue(PART) == Finish.A ? model : model + "_b"));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(PART);
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.block();
    }
}
