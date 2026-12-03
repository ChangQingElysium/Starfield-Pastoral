package com.stardew.craft.block.decor;

import com.stardew.craft.api.v1.world.StardewLocation;
import com.stardew.craft.api.v1.world.StardewLocations;
import com.stardew.craft.event.FarmAreaProtectionEvents;
import com.stardew.craft.item.WallPanelItem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import javax.annotation.Nullable;
import java.util.List;

/** Each panel occupies one wall cell. Adjacent panels only share the visual joint. */
public final class WallPanelBlock extends Block {
    public static final IntegerProperty STYLE = IntegerProperty.create("style", 0, 2);
    public static final IntegerProperty CELL = IntegerProperty.create("cell", 0, 3);
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final int TOP = 0, MIDDLE = 1, BOTTOM = 2, SINGLE = 3;

    public WallPanelBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH).setValue(STYLE, 0).setValue(CELL, SINGLE));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, STYLE, CELL);
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rot) {
        return state.setValue(FACING, rot.rotate(state.getValue(FACING)));
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        return rotate(state, mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        int style = state.getValue(STYLE);
        int cell = state.getValue(CELL);
        VoxelShape shape = style == 0
                ? box(1, 0, 13, 15, cell == TOP || cell == SINGLE ? 14 : 16, 16)
                : box(0, 0, 12, 16, 16, 16);
        if (style == 2) {
            shape = Shapes.or(shape, box(5, 0, 8, 11, 5, 12), box(4, 5, 7.75, 13, 13, 11));
        }
        return MapDecorStaticBlock.rotateShapeForFacing(shape, state.getValue(FACING));
    }

    @Override
    @Nullable
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        if (!(context.getItemInHand().getItem() instanceof WallPanelItem item)) return null;
        var level = context.getLevel();
        var pos = context.getClickedPos();
        Direction clicked = context.getClickedFace();
        BlockState support = level.getBlockState(pos.relative(clicked.getOpposite()));
        Direction facing = support.is(this) ? support.getValue(FACING) : clicked;
        if (!facing.getAxis().isHorizontal() || !level.getBlockState(pos).isAir()) return null;
        if (level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, pos.getX(), pos.getZ()) <= pos.getY()
                && !StardewLocations.find(level, pos).map(StardewLocation::indoor).orElse(false)) return null;
        if (context.getPlayer() instanceof ServerPlayer player
                && !FarmAreaProtectionEvents.canModifyDecorationAt(player, player.serverLevel(), pos)) return null;
        BlockState state = defaultBlockState().setValue(FACING, facing).setValue(STYLE, item.style());
        return state.canSurvive(level, pos) ? withJoints(state, level, pos) : null;
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        Direction facing = state.getValue(FACING);
        BlockPos wall = pos.relative(facing.getOpposite());
        return level.getBlockState(wall).isFaceSturdy(level, wall, facing);
    }

    private boolean joins(BlockState state, BlockState neighbor) {
        return neighbor.is(this) && state.getValue(FACING) == neighbor.getValue(FACING)
                && (state.getValue(STYLE) == 0) == (neighbor.getValue(STYLE) == 0);
    }

    private BlockState withJoints(BlockState state, LevelReader level, BlockPos pos) {
        boolean above = joins(state, level.getBlockState(pos.above()));
        boolean below = joins(state, level.getBlockState(pos.below()));
        int cell = above ? (below ? MIDDLE : BOTTOM) : (below ? TOP : SINGLE);
        return state.setValue(CELL, cell);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction side, BlockState neighbor,
            LevelAccessor level, BlockPos pos, BlockPos other) {
        if (side == state.getValue(FACING).getOpposite() && !state.canSurvive(level, pos)) {
            return Blocks.AIR.defaultBlockState();
        }
        return side.getAxis().isVertical() ? withJoints(state, level, pos) : state;
    }

    @Override
    protected boolean canBeReplaced(BlockState state, Fluid fluid) {
        return false;
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        return WallPanelItem.stack(state.getValue(STYLE));
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        return List.of(WallPanelItem.stack(state.getValue(STYLE)));
    }
}
