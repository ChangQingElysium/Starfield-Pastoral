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

import static com.stardew.craft.block.utility.UpholsteredChairBlock.UPHOLSTERY;

/** A rarecrow keeps its selected finish when broken from either cell. */
public final class PaintedRarecrowBlock extends ScarecrowBlock implements PaintedFurniture {
    public PaintedRarecrowBlock(Properties properties, int variant) {
        this(properties, variant, 9);
    }

    public PaintedRarecrowBlock(Properties properties, int variant, int radius) {
        super(properties, "stardewcraft:block/scarecrow/" + variant, variant, radius);
        registerDefaultState(defaultBlockState().setValue(UPHOLSTERY, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(UPHOLSTERY);
    }

    @Override public ItemStack getCloneItemStack(net.minecraft.world.level.BlockGetter level, BlockPos pos, BlockState state) {
        return packed(state);
    }

    @Override protected ItemStack extensionRemovalDrop(Level level, BlockPos root) {
        return packed(level.getBlockState(root));
    }

    @Override public List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        return state.getValue(PART) == Part.MAIN ? List.of(packed(state)) : List.of();
    }
}
