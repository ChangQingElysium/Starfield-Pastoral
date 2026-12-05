package com.stardew.craft.communitycenter.block;

import com.stardew.craft.block.decor.MapDecorStaticBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.PushReaction;

public final class CinemaCounterMachineBlock extends MapDecorStaticBlock {
    public static final BooleanProperty JOJA = BooleanProperty.create("joja");

    public CinemaCounterMachineBlock(String model, int light) {
        super(Properties.of().strength(-1, 3600000).sound(SoundType.METAL)
                .lightLevel(state -> state.getValue(PART) == Part.MAIN ? light : 0)
                .noOcclusion().noLootTable().pushReaction(PushReaction.BLOCK), "stardewcraft:block/cinema/" + model + "_main");
        registerDefaultState(defaultBlockState().setValue(JOJA, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(JOJA);
    }
}
