package com.stardew.craft.block.decor;

import com.stardew.craft.blockentity.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

public final class FrogTerrariumBlock extends DesertPrizeFurniture implements EntityBlock {
    /** Zero preserves the furnished model. In an inhabited tank the two low bits of (display-1) select its frogs. */
    public static final IntegerProperty DISPLAY = IntegerProperty.create("frog_display", 0, 4);
    public static final int EMPTY = 1;

    public FrogTerrariumBlock() {
        super("stardewcraft:block/farmhouse/sebastian_frog_terrarium/0", 3, 2, 1,
                Mount.FLOOR, SoundType.GLASS, 1, 0, 0, 47, 22, 16);
        registerDefaultState(defaultBlockState().setValue(DISPLAY, 0));
    }

    public static int occupants(RandomSource random, boolean allowCompanion) {
        int mask = random.nextDouble() < .85 ? 1 : 0;
        if (allowCompanion && random.nextBoolean()) mask |= 2;
        return EMPTY + mask;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(DISPLAY);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(CELL) == 1 ? new Residents(pos, state) : null;
    }

    public static final class Residents extends BlockEntity {
        public Residents(BlockPos pos, BlockState state) {
            super(ModBlockEntities.TERRARIUM_RESIDENTS.get(), pos, state);
        }
    }
}
