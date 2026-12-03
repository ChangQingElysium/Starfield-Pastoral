package com.stardew.craft.block.utility;

import com.stardew.craft.block.decor.PaintedFurniture;
import com.stardew.craft.block.shape.ModelVoxelShapeCache;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;

import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import static com.stardew.craft.block.utility.UpholsteredChairBlock.UPHOLSTERY;

/** Both drawers share an inventory. Repainting changes only the enamel on its two blocks. */
public final class PaintedDresserBlock extends FurnitureStorageBlock implements PaintedFurniture {
    private static final String MODEL = "stardewcraft:block/dressers/joja_dresser/original_";
    private final VoxelShape[] mainShapes = ModelVoxelShapeCache.horizontalShapes(MODEL + "1_0", Direction.NORTH);
    private final VoxelShape[] extensionShapes = ModelVoxelShapeCache.horizontalShapes(MODEL + "0_0", Direction.NORTH);

    public PaintedDresserBlock(Properties properties) {
        super(properties, 2, 6);
        registerDefaultState(defaultBlockState().setValue(UPHOLSTERY, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(UPHOLSTERY);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        var shapes = state.getValue(PART) == Part.MAIN ? mainShapes : extensionShapes;
        return shapes[ModelVoxelShapeCache.horizontalIndex(state.getValue(FACING))];
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return getShape(state, level, pos, context);
    }

    @Override
    protected ItemStack furnitureStack(BlockState state) {
        return packed(state);
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        return packed(state);
    }
}
