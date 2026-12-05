package com.stardew.craft.block.mine;

import com.mojang.serialization.MapCodec;
import com.stardew.craft.mining.QuarryReaper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionHand;
import com.stardew.craft.port.net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.phys.BlockHitResult;
import com.stardew.craft.port.PortBlockInteraction;
import net.minecraft.world.phys.shapes.*;

/** Map-only assembly. The south-facing template starts at its north-west foot. */
public final class QuarryReaperBlock extends Block implements PortBlockInteraction {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final IntegerProperty SECTION = IntegerProperty.create("section", 0, 11);
    public static final BooleanProperty CLAIMED = BooleanProperty.create("claimed");
    private static final VoxelShape[][] SHAPES = new VoxelShape[4][12];

    private static final VoxelShape[][] HELD = new VoxelShape[4][12];

    static {
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            for (int section = 0; section < 12; section++) {
                VoxelShape shape = Shapes.empty();
                // The removable ornament never becomes a step or changes server collision.
                if (section < 4) shape = part(facing, section, 7, 0, 6, 29, 6, 26);
                shape = Shapes.or(shape, part(facing, section, 10, 6, 10, 25, 29, 23),
                        part(facing, section, 6, 15, 13, 28, 26, 27),
                        part(facing, section, 14, 29, 10, 26, 41, 24));
                SHAPES[facing.get2DDataValue()][section] = shape.optimize();
                HELD[facing.get2DDataValue()][section] = Shapes.or(shape,
                        part(facing,section,1,21,25,6,33,28),
                        part(facing,section,3,31,25,10,36,28),
                        part(facing,section,3,17,25,7,22,28),
                        part(facing,section,9,29,25,16,34,28),
                        part(facing,section,15,24,25,21,30,28),
                        part(facing,section,21,18,25,27,25,28),
                        part(facing,section,26,14,25,31,20,28)).optimize();
            }
        }
    }

    public QuarryReaperBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.SOUTH).setValue(SECTION, 0).setValue(CLAIMED, false));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, SECTION, CLAIMED);
    }

    public static BlockPos offset(Direction facing, int section) {
        return BlockPos.ZERO.relative(facing.getCounterClockWise(), section & 1)
                .relative(facing, (section >> 1) & 1).above(section >> 2);
    }

    private static VoxelShape part(Direction facing, int section, int x, int y, int z, int X, int Y, int Z) {
        int dx = 16 * (section & 1), dy = 16 * (section >> 2), dz = 16 * ((section >> 1) & 1);
        x = Math.max(0, x-dx);
        y = Math.max(0, y-dy);
        z = Math.max(0, z-dz);
        X = Math.min(16, X-dx);
        Y = Math.min(16, Y-dy);
        Z = Math.min(16, Z-dz);
        if (x >= X || y >= Y || z >= Z) return Shapes.empty();
        return switch (facing) {
            case WEST -> box(16-Z,y,x,16-z,Y,X);
            case NORTH -> box(16-X,y,16-Z,16-x,Y,16-z);
            case EAST -> box(z,y,16-X,Z,Y,16-x);
            default -> box(x,y,z,X,Y,Z);
        };
    }

    @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        var shapes = state.getValue(CLAIMED) ? SHAPES : HELD;
        return shapes[state.getValue(FACING).get2DDataValue()][state.getValue(SECTION)];
    }

    @Override public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES[state.getValue(FACING).get2DDataValue()][state.getValue(SECTION)];
    }

    @Override public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override public BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override public void onRemove(BlockState state, Level level, BlockPos pos, BlockState replacement, boolean moving) {
        if (!level.isClientSide && !replacement.is(this)) {
            Direction facing = state.getValue(FACING);
            BlockPos root = pos.subtract(offset(facing,state.getValue(SECTION)));
            for (int i = 0; i < 12; i++) {
                BlockPos at = root.offset(offset(facing,i));
                BlockState other = level.getBlockState(at);
                if (other.is(this) && other.getValue(FACING)==facing && other.getValue(SECTION)==i)
                    level.removeBlock(at,false);
            }
        }
        super.onRemove(state,level,pos,replacement,moving);
    }

    // PORT(1.20.1): replay the 1.21 useItemOn/useWithoutItem dispatch.
    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        return PortBlockInteraction.dispatch(this, state, level, pos, player, hand, hit);
    }

    @Override public ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                                         Player player, InteractionHand hand, BlockHitResult hit) {
        useWithoutItem(state,level,pos,player,hit);
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override public InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer server && !player.isSpectator()) {
            BlockPos root = pos.subtract(offset(state.getValue(FACING),state.getValue(SECTION)));
            if (root.equals(QuarryReaper.ROOT)) QuarryReaper.interact(server);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
