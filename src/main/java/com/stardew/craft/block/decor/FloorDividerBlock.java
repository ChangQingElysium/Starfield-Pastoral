package com.stardew.craft.block.decor;

import com.stardew.craft.api.v1.world.StardewLocation;
import com.stardew.craft.api.v1.world.StardewLocations;
import com.stardew.craft.item.FloorDividerItem;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import javax.annotation.Nullable;
import java.util.List;

/** One carpet state for each original item, alternating right and left from (F)2637. */
public final class FloorDividerBlock extends CarpetDecorBlock {
    public static final IntegerProperty VARIANT = IntegerProperty.create("variant", 0, 15);
    private static final int[] WIDTH = {5, 5, 5, 3, 3, 3, 3, 5};
    private static final int[] HEIGHT = {2, 2, 2, 2, 1, 2, 2, 2};

    public FloorDividerBlock(Properties properties) {
        super(properties, "stardewcraft:block/floor_divider/2637");
        registerDefaultState(defaultBlockState().setValue(VARIANT, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(VARIANT);
    }

    @Override
    @Nullable
    public BlockState carpetForPlacement(UseOnContext context) {
        var level = context.getLevel();
        var pos = context.getClickedPos().above();
        if (level.isOutsideBuildHeight(pos) || !level.getBlockState(pos).isAir()
                || !level.getFluidState(pos).isEmpty()) return null;
        // Registered interiors and roofed player buildings both support indoor rugs.
        if (level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, pos.getX(), pos.getZ()) <= pos.getY()
                && !StardewLocations.find(level, pos).map(StardewLocation::indoor).orElse(false)) return null;

        int variant = context.getItemInHand().getItem() instanceof FloorDividerItem item ? item.variant() : 0;
        return defaultBlockState().setValue(VARIANT, variant).setValue(FACING, context.getHorizontalDirection());
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        if (mirror == Mirror.NONE) return state;
        return super.mirror(state, mirror).setValue(VARIANT, state.getValue(VARIANT) ^ 1);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        int variant = state.getValue(VARIANT);
        int width = WIDTH[variant / 2];
        int start = variant % 2 == 0 ? 16 - width : 0;
        return rotateShapeForFacing(box(start, 0, 0, start + width, HEIGHT[variant / 2], 16), state.getValue(FACING));
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        return FloorDividerItem.stack(state.getValue(VARIANT));
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        return List.of(FloorDividerItem.stack(state.getValue(VARIANT)));
    }
}
