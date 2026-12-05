package com.stardew.craft.block.decor;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import static com.stardew.craft.block.utility.UpholsteredChairBlock.UPHOLSTERY;

public final class ClassicLampBlock extends DesertPrizeFurniture.Light implements PaintedFurniture {
    private static final VoxelShape SHAPE = Shapes.or(
            box(4, 0, 3, 12, 1.5, 13), box(3, 0, 4, 13, 1.5, 12),
            box(6, 1.5, 6, 10, 3, 10), box(7, 3, 7, 9, 20.625, 9),
            box(0.75, 20.625, 4.75, 15.25, 31.875, 11.25),
            box(4.75, 20.625, 0.75, 11.25, 31.875, 15.25),
            box(2.5, 20.625, 2.5, 13.5, 31.875, 13.5));

    public ClassicLampBlock() {
        super("classic_lamp_off_0", false);
        registerDefaultState(defaultBlockState().setValue(UPHOLSTERY, 0));
    }

    @Override protected VoxelShape canonicalShape() { return SHAPE; }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(UPHOLSTERY);
    }

    @Override public ItemStack getCloneItemStack(net.minecraft.world.level.BlockGetter level, BlockPos pos, BlockState state) {
        return packed(state);
    }

    @Override public List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        return state.getValue(PART) == Part.MAIN ? List.of(packed(state)) : List.of();
    }

    @Override protected ItemStack extensionRemovalDrop(Level level, BlockPos mainPos) {
        return packed(level.getBlockState(mainPos));
    }
}
