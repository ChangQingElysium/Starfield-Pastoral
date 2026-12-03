package com.stardew.craft.block.decor;

import com.stardew.craft.block.shape.ModelVoxelShapeCache;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import javax.annotation.Nonnull;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Wall kitchen cabinet with two fixed styles: tins (0) or bowls (1) on top. */
@SuppressWarnings("null")
public class KitchenWallCabinetBlock extends MapDecorWallThinBlock {
    private final Map<BlockState, VoxelShape> shapes = new ConcurrentHashMap<>();

    public KitchenWallCabinetBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FurnitureStyle.STYLE, 0));
    }

    @Override
    protected void createBlockStateDefinition(@Nonnull StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(FurnitureStyle.STYLE);
    }

    @Override
    public VoxelShape getShape(@Nonnull BlockState state, @Nonnull BlockGetter level, @Nonnull BlockPos pos, @Nonnull CollisionContext context) {
        return shapes.computeIfAbsent(state, key -> {
            String variant = "facing=" + key.getValue(FACING).getSerializedName() + ",variant=" + key.getValue(FurnitureStyle.STYLE);
            VoxelShape shape = ModelVoxelShapeCache.variantShape(BuiltInRegistries.BLOCK.getKey(this).toString(), variant);
            return shape.isEmpty() ? Shapes.block() : shape;
        });
    }

    @Override
    public VoxelShape getCollisionShape(@Nonnull BlockState state, @Nonnull BlockGetter level, @Nonnull BlockPos pos, @Nonnull CollisionContext context) {
        return getShape(state, level, pos, context);
    }

    @Override
    protected List<ItemStack> getDrops(@Nonnull BlockState state, @Nonnull LootParams.Builder params) {
        return List.of(FurnitureStyle.stack(this, state.getValue(FurnitureStyle.STYLE)));
    }

    @Override
    public ItemStack getCloneItemStack(@Nonnull LevelReader level, @Nonnull BlockPos pos, @Nonnull BlockState state) {
        return FurnitureStyle.stack(this, state.getValue(FurnitureStyle.STYLE));
    }
}
