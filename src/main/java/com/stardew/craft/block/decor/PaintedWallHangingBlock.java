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

/** Two-part wall decor whose selected material can be painted and packed up. */
public class PaintedWallHangingBlock extends WallDecalBlock implements PaintedFurniture {
    public PaintedWallHangingBlock(Properties properties, String model, double minX, double minY, double minZ,
                                  double maxX, double maxY) {
        super(properties, model, minX, minY, minZ, maxX, maxY);
        registerDefaultState(defaultBlockState().setValue(UPHOLSTERY, 0));
    }

    public PaintedWallHangingBlock(Properties properties, String model) {
        this(properties, model, false);
    }

    public PaintedWallHangingBlock(Properties properties, String model, boolean boxCollision) {
        super(properties, model, boxCollision);
        registerDefaultState(defaultBlockState().setValue(UPHOLSTERY, 0));
    }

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
