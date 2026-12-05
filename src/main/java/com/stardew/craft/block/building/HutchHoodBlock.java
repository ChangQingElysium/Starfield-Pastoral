package com.stardew.craft.block.building;

import com.stardew.craft.block.shape.ModelVoxelShapeCache;
import java.util.Locale;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;

public final class HutchHoodBlock extends BuildingDetailBlock {
    private enum Part implements StringRepresentable {
        WEST, LEFT, CENTER, RIGHT, EAST;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    private static final EnumProperty<Part> PART = EnumProperty.create("part", Part.class);

    public HutchHoodBlock(Properties properties) {
        super(properties, state -> ModelVoxelShapeCache.requiredShape(
                "stardewcraft:block/hutch_hood_" + state.getValue(PART).getSerializedName()));
        registerDefaultState(defaultBlockState().setValue(PART, Part.CENTER));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(PART);
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        if (mirror == Mirror.NONE) {
            return state;
        }
        Part part = switch (state.getValue(PART)) {
            case WEST -> Part.EAST;
            case EAST -> Part.WEST;
            case LEFT -> Part.RIGHT;
            case RIGHT -> Part.LEFT;
            default -> state.getValue(PART);
        };
        return super.mirror(state, mirror).setValue(PART, part);
    }
}
