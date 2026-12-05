package com.stardew.craft.communitycenter.block;

import com.stardew.craft.port.PortBlockProperties;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

public final class CinemaWainscotBlock extends Block {
    public static final BooleanProperty JOJA = BooleanProperty.create("joja");

    public static final IntegerProperty COURSE = IntegerProperty.create("course", 0, 3);

    public CinemaWainscotBlock() {
        super(PortBlockProperties.ofFullCopy(Blocks.TERRACOTTA).noLootTable().strength(-1, 3600000)
                .pushReaction(PushReaction.BLOCK));
        registerDefaultState(defaultBlockState().setValue(JOJA, false).setValue(COURSE, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(JOJA, COURSE);
    }
}
