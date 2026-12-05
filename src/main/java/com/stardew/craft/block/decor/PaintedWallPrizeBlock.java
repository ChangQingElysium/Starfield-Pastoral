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

/** Wall furniture with one paint finish shared by all occupied cells. */
public class PaintedWallPrizeBlock extends DesertPrizeFurniture implements PaintedFurniture {
    public PaintedWallPrizeBlock(String model, int width, int height,
                                double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
        this(Properties.of().noOcclusion().strength(.6F).sound(net.minecraft.world.level.block.SoundType.WOOD),
                model, width, height, minX, minY, minZ, maxX, maxY, maxZ);
    }

    public PaintedWallPrizeBlock(Properties properties, String model, int width, int height,
                                 double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
        super(properties, model, width, height, 1, Mount.WALL,
                minX, minY, minZ, maxX, maxY, maxZ);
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
