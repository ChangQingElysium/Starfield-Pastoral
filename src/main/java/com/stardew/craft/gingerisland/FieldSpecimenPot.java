package com.stardew.craft.gingerisland;

import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.sound.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

public final class FieldSpecimenPot extends MapDecorStaticBlock {
    static final IntegerProperty SPECIMEN = IntegerProperty.create("specimen",0,2);
    public FieldSpecimenPot(Properties properties, String model) {
        super(properties,model);
        registerDefaultState(defaultBlockState().setValue(SPECIMEN,0));
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(SPECIMEN);
    }
    @javax.annotation.Nullable
    public net.minecraft.network.chat.Component plantedName(net.minecraft.world.level.BlockGetter level, BlockPos pos, BlockState state) {
        var main = findMainPos(level, pos, state);
        if (main == null) return null;
        var root = level.getBlockState(main);
        if (!root.is(this)) return null;
        return switch (root.getValue(SPECIMEN)) {
            case 1 -> net.minecraft.network.chat.Component.translatable("block.stardewcraft.field_specimen_flowers");
            case 2 -> net.minecraft.network.chat.Component.translatable("block.stardewcraft.bonsai_3");
            default -> null;
        };
    }

    @Override protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (state.getValue(SPECIMEN)!=0)
            level.playSound(null,pos,ModSounds.LEAFRUSTLE.get(),SoundSource.BLOCKS,1,1);
    }
}
