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
import net.minecraft.world.level.block.state.properties.BooleanProperty;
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
    public static final int COMPACT_CELLS = 12;
    public static final int WIDE_CELLS = 18;
    public static final IntegerProperty CELL = IntegerProperty.create("cell", 0, COMPACT_CELLS + WIDE_CELLS - 1);

    public static boolean isWide(BlockState state) {
        return state.getBlock() instanceof CinemaCraneBlock && state.getValue(CELL) >= COMPACT_CELLS;
    }
    public static final BooleanProperty JOJA=BooleanProperty.create("joja");
    // Same uniform fit as the native cell exporter. Keep controls proud of the front plate.
    private static AABB cabinetBox(double x,double y,double z,double X,double Y,double Z) {
        return new AABB(10+.75*x,.75*y,10+.75*z,10+.75*X,.75*Y,10+.75*Z);
    }
    private static final AABB[] ENVELOPE = {
            cabinetBox(-7,0,-1,23,2,17),cabinetBox(-8,2,-3,24,17,18),
            cabinetBox(-8,14,-6,24,17,-2),cabinetBox(11,7,-4,20,12,-3),
            cabinetBox(-4,6,-4,3,8,-3),cabinetBox(8,17,-6,21,18,-2),
            cabinetBox(17,18,-6,20,22,-3),cabinetBox(10,18,-5,13,19,-3),
            cabinetBox(-8,17,-3,24,55,18),cabinetBox(-7,55,-2,-3,61,3),
            cabinetBox(19,55,-2,23,61,3),cabinetBox(-1,54,-6,17,62,1),
            cabinetBox(0,62,-4,16,63,1),cabinetBox(1,63,-4,15,64,1)
    };
    private static final VoxelShape[][] SHAPES = new VoxelShape[4][COMPACT_CELLS + WIDE_CELLS];
    static {
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            for (int i=0; i<COMPACT_CELLS + WIDE_CELLS; i++) SHAPES[facing.get2DDataValue()][i]=shape(i,facing);
        }
    }

    public CinemaCraneBlock() {
        super(Properties.of().strength(-1,3600000).noOcclusion().noLootTable()
                .sound(SoundType.METAL).pushReaction(PushReaction.BLOCK));
        registerDefaultState(defaultBlockState().setValue(CELL,0).setValue(JOJA,false)
                .setValue(BlockStateProperties.HORIZONTAL_FACING,Direction.NORTH));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> builder) {
        builder.add(CELL,JOJA,BlockStateProperties.HORIZONTAL_FACING);
    }

    public static BlockPos offset(int cell, Direction facing) {
        int width = cell >= COMPACT_CELLS ? 3 : 2;
        int index = cell >= COMPACT_CELLS ? cell - COMPACT_CELLS : cell;
        return BlockPos.ZERO.relative(facing.getClockWise(),index % width)
                .relative(facing.getOpposite(),index / width % 2).above(index / (width * 2));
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
        int cell = state.getValue(CELL);
        int mirrored = isWide(state) ? cell + 2 - 2 * ((cell - COMPACT_CELLS) % 3) : cell ^ 1;
        return rotate(state,mirror.getRotation(state.getValue(BlockStateProperties.HORIZONTAL_FACING))).setValue(CELL,mirrored);
    }

    @Override public void playerWillDestroy(Level level,BlockPos pos,BlockState state,Player player) {
        if (!level.isClientSide && player.isCreative()) {
            var facing=state.getValue(BlockStateProperties.HORIZONTAL_FACING);
            int cell=state.getValue(CELL);
            var root=pos.subtract(offset(cell,facing));
            int first = isWide(state) ? COMPACT_CELLS : 0;
            int count = isWide(state) ? WIDE_CELLS : COMPACT_CELLS;
            for (int i=first; i<first + count; i++) {
                var part=root.offset(offset(i,facing));
                var found=level.getBlockState(part);
                if (i!=cell && found.is(this) && found.getValue(CELL)==i
                        && found.getValue(BlockStateProperties.HORIZONTAL_FACING)==facing) level.removeBlock(part,false);
            }
        }
        super.playerWillDestroy(level,pos,state,player);
    }
}
