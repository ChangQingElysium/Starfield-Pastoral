package com.stardew.craft.block.decor;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.shapes.VoxelShape;

import static com.stardew.craft.block.utility.UpholsteredChairBlock.UPHOLSTERY;

/** Shares the clock, shade palette and single-item drops of multi-cell floor lamps. */
public class PaintedStandingLampBlock extends DaylightFurnitureBlock implements PaintedFurniture {
    private final VoxelShape shape;

    protected PaintedStandingLampBlock(String model, SoundType material, float hardness, VoxelShape shape) {
        this(model, material, hardness, shape, 2);
    }

    protected PaintedStandingLampBlock(String model, SoundType material, float hardness, VoxelShape shape, int height) {
        super(Properties.of().noOcclusion().strength(hardness).sound(material)
                        .lightLevel(state -> !state.getValue(DAYLIGHT) && state.getValue(CELL) == height - 1 ? 13 : 0),
                model, height, Mount.FLOOR, shape.bounds().minX * 16, shape.bounds().minY * 16,
                shape.bounds().minZ * 16, shape.bounds().maxX * 16, shape.bounds().maxY * 16, shape.bounds().maxZ * 16);
        this.shape = shape;
        registerDefaultState(defaultBlockState().setValue(UPHOLSTERY, 0));
    }

    @Override protected VoxelShape canonicalShape() { return shape; }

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
