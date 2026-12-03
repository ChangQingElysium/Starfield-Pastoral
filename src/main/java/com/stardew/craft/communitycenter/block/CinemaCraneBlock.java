package com.stardew.craft.communitycenter.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.BlockHitResult;
import com.stardew.craft.port.PortBlockInteraction;

/** A permanent cinema fixture. Each cell owns only the part of the cabinet inside its block. */
public final class CinemaCraneBlock extends Block implements PortBlockInteraction {
    public static final IntegerProperty CELL = IntegerProperty.create("cell", 0, 11);
    private static final AABB[] ENVELOPE = {
            new AABB(3,0,6,29,2,28), new AABB(2,2,5,30,13,30),
            new AABB(2,13,1,30,15,29), new AABB(2,15,5,30,34,29),
            new AABB(21,15,2,26,21,6), new AABB(8,15,2,12,17,6),
            new AABB(1,34,4,31,37,29), new AABB(2,37,8,5,39,25),
            new AABB(27,37,8,30,39,25), new AABB(6,37,5,26,43,11)
    };
    private static final VoxelShape[][] SHAPES = new VoxelShape[4][12];
    static {
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            for (int i=0; i<12; i++) SHAPES[facing.get2DDataValue()][i]=shape(i,facing);
        }
    }

    public CinemaCraneBlock() {
        super(Properties.of().strength(-1,3600000).noOcclusion().noLootTable()
                .sound(SoundType.METAL).pushReaction(PushReaction.BLOCK));
        registerDefaultState(defaultBlockState().setValue(CELL,0)
                .setValue(BlockStateProperties.HORIZONTAL_FACING,Direction.NORTH));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> builder) {
        builder.add(CELL,BlockStateProperties.HORIZONTAL_FACING);
    }

    public static BlockPos offset(int cell, Direction facing) {
        return BlockPos.ZERO.relative(facing.getClockWise(),cell%2)
                .relative(facing.getOpposite(),(cell/2)%2).above(cell/4);
    }

    private static VoxelShape shape(int cell,Direction facing) {
        var offset=offset(cell,Direction.NORTH);
        var local=new AABB(0,0,0,16,16,16);
        VoxelShape result=Shapes.empty();
        for (var envelope:ENVELOPE) {
            var b=envelope.move(-16*offset.getX(),-16*offset.getY(),-16*offset.getZ());
            if (!b.intersects(local)) continue;
            b=b.intersect(local);
            var part=switch(facing) {
                case EAST -> box(16-b.maxZ,b.minY,b.minX,16-b.minZ,b.maxY,b.maxX);
                case SOUTH -> box(16-b.maxX,b.minY,16-b.maxZ,16-b.minX,b.maxY,16-b.minZ);
                case WEST -> box(b.minZ,b.minY,16-b.maxX,b.maxZ,b.maxY,16-b.minX);
                default -> box(b.minX,b.minY,b.minZ,b.maxX,b.maxY,b.maxZ);
            };
            result=Shapes.or(result,part);
        }
        return result.optimize();
    }

    @Override public VoxelShape getShape(BlockState state,BlockGetter level,BlockPos pos,CollisionContext ctx) {
        return SHAPES[state.getValue(BlockStateProperties.HORIZONTAL_FACING).get2DDataValue()][state.getValue(CELL)];
    }

    // PORT(1.20.1): replay the 1.21 useItemOn/useWithoutItem dispatch.
    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        return PortBlockInteraction.dispatch(this, state, level, pos, player, hand, hit);
    }

    @Override public net.minecraft.world.InteractionResult useWithoutItem(BlockState state,Level level,BlockPos pos,
            Player player,net.minecraft.world.phys.BlockHitResult hit) {
        if (player instanceof net.minecraft.server.level.ServerPlayer visitor) {
            var root=pos.subtract(offset(state.getValue(CELL),state.getValue(BlockStateProperties.HORIZONTAL_FACING)));
            com.stardew.craft.communitycenter.CinemaCrane.use(visitor,root,hit);
        }
        return net.minecraft.world.InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override public BlockState rotate(BlockState state,Rotation rotation) {
        return state.setValue(BlockStateProperties.HORIZONTAL_FACING,rotation.rotate(state.getValue(BlockStateProperties.HORIZONTAL_FACING)));
    }

    @Override public BlockState mirror(BlockState state,Mirror mirror) {
        if (mirror==Mirror.NONE) return state;
        return rotate(state,mirror.getRotation(state.getValue(BlockStateProperties.HORIZONTAL_FACING))).setValue(CELL,state.getValue(CELL)^1);
    }

    @Override public void playerWillDestroy(Level level,BlockPos pos,BlockState state,Player player) {
        if (!level.isClientSide && player.isCreative()) {
            var facing=state.getValue(BlockStateProperties.HORIZONTAL_FACING);
            int cell=state.getValue(CELL);
            var root=pos.subtract(offset(cell,facing));
            for (int i=0; i<12; i++) {
                var part=root.offset(offset(i,facing));
                var found=level.getBlockState(part);
                if (i!=cell && found.is(this) && found.getValue(CELL)==i
                        && found.getValue(BlockStateProperties.HORIZONTAL_FACING)==facing) level.removeBlock(part,false);
            }
        }
        super.playerWillDestroy(level,pos,state,player);
    }
}
