package com.stardew.craft.block.building;

import java.util.Locale;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;

public final class RoofPavingBlock extends FacingBuildingBlock {
    // Letter identifies the slab design, digits are local x and z within that slab.
    private enum Piece implements StringRepresentable {
        A00, A10, A20, B00, B10, C00, C10, C01, C11,
        D00, D10, D20, D01, D11, D21, E00, F00, F10, F01, F11;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    private static final EnumProperty<Piece> PIECE = EnumProperty.create("piece", Piece.class);

    public RoofPavingBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(PIECE, Piece.E00));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(PIECE);
    }
}
