package com.stardew.craft.block.building;

import com.stardew.craft.block.shape.ModelVoxelShapeCache;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class HutchTankBlock extends BuildingDetailBlock {
    private static final IntegerProperty CELL = IntegerProperty.create("cell", 0, 15);

    public HutchTankBlock(Properties properties) {
        super(properties, state -> tankShape(state.getValue(CELL)));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(CELL);
    }

    private static VoxelShape tankShape(int cell) {
        int layer = cell / 4;
        String prefix = "stardewcraft:block/hutch_tank_";
        VoxelShape shell = ModelVoxelShapeCache.requiredShape(prefix + (layer == 3 ? "shoulder_" : "glass_") + cell);
        if (layer == 0) {
            shell = Shapes.or(shell, ModelVoxelShapeCache.requiredShape(prefix + "seat_" + cell));
        }
        // Seal the hollow glass up to the pipe, including the air above the painted liquid.
        int x = (cell & 1) == 0 ? 8 : 0;
        int z = (cell & 2) == 0 ? 8 : 0;
        return Shapes.or(shell, box(x, layer == 0 ? 8 : 0, z, x + 8, 16, z + 8));
    }
}
