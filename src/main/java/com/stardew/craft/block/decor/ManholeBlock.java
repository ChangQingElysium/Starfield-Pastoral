package com.stardew.craft.block.decor;

import com.stardew.craft.event.InteriorPortalInteractionEvents;
import com.stardew.craft.sewer.SewerAccessManager;
import com.stardew.craft.core.ModDimensions;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Nine owned cells, one thin cast-iron cover and one item drop. */
public final class ManholeBlock extends MapDecorStaticBlock {
    public static final IntegerProperty CELL = IntegerProperty.create("cell", 0, 8);
    public static final int CELL_COUNT = 9;
    private static final VoxelShape[][] SHAPES = makeShapes();

    private static VoxelShape[][] makeShapes() {
        // Four stepped corners on a 48 × 48 plate, clipped in each occupied block's coordinates.
        int[][] bands = {{0,1,7},{1,3,4},{3,5,2},{5,43,0},{43,45,2},{45,47,4},{47,48,7}};
        VoxelShape[][] shapes = new VoxelShape[4][CELL_COUNT];
        for (int cell = 0; cell < CELL_COUNT; cell++) {
            BlockPos offset = offset(cell, Direction.NORTH);
            int x0 = (1 + offset.getX()) * 16;
            int z0 = (1 + offset.getZ()) * 16;
            VoxelShape shape = Shapes.empty();
            for (int[] band : bands) {
                int z1 = Math.max(0, band[0] - z0), z2 = Math.min(16, band[1] - z0);
                if (z1 >= z2) continue;
                int x1 = Math.max(0, band[2] - x0), x2 = Math.min(16, 48 - band[2] - x0);
                shape = Shapes.joinUnoptimized(shape, Block.box(x1, 0, z1, x2, 2, z2), BooleanOp.OR);
            }
            shape = shape.optimize();
            for (Direction facing : Direction.Plane.HORIZONTAL)
                shapes[facing.get2DDataValue()][cell] = rotateShapeForFacing(shape, facing);
        }
        return shapes;
    }

    public ManholeBlock(Properties properties) {
        super(properties, "stardewcraft:block/decor/manhole");
        registerDefaultState(defaultBlockState().setValue(CELL, 0));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(CELL);
    }

    public static BlockPos offset(int cell, Direction facing) {
        // Keep the original four cell offsets; extend around the central anchor.
        int x, z;
        switch (cell) {
            case 0 -> { x=0; z=0; }
            case 1 -> { x=1; z=0; }
            case 2 -> { x=0; z=1; }
            case 3 -> { x=1; z=1; }
            case 4 -> { x=-1; z=-1; }
            case 5 -> { x=0; z=-1; }
            case 6 -> { x=1; z=-1; }
            case 7 -> { x=-1; z=0; }
            case 8 -> { x=-1; z=1; }
            default -> throw new IllegalArgumentException("Invalid manhole cell: "+cell);
        }
        return switch(facing) {
            case EAST -> new BlockPos(-z,0,x);
            case SOUTH -> new BlockPos(-x,0,-z);
            case WEST -> new BlockPos(z,0,-x);
            default -> new BlockPos(x,0,z);
        };
    }

    @Override protected java.util.Set<CellOffset> occupiedOffsets(Direction facing) {
        var offsets = new java.util.LinkedHashSet<CellOffset>();
        // Cleanup must remove the central owner before its surrounding cells.
        // Bounding-box iteration starts at (-1,-1), which would refund repeatedly.
        for (int cell=0;cell<CELL_COUNT;cell++) {
            var offset=offset(cell,facing);
            offsets.add(new CellOffset(offset.getX(),0,offset.getZ()));
        }
        return offsets;
    }

    @Override protected BlockState extensionState(BlockState main, BlockPos offset) {
        for(int cell=1;cell<CELL_COUNT;cell++) if(offset(cell,main.getValue(FACING)).equals(offset))
            return main.setValue(PART,Part.EXTENSION).setValue(CELL,cell);
        throw new IllegalArgumentException("Outside manhole footprint: "+offset);
    }

    @Override protected CellOffset findOffsetForExtension(BlockGetter level,BlockPos pos,BlockState state) {
        if(state.getValue(CELL)==0)return null;
        BlockPos offset=offset(state.getValue(CELL),state.getValue(FACING));
        BlockState main=level.getBlockState(pos.subtract(offset));
        return main.is(this)&&main.getValue(PART)==Part.MAIN&&main.getValue(CELL)==0
                &&main.getValue(FACING)==state.getValue(FACING)
                ?new CellOffset(offset.getX(),0,offset.getZ()):null;
    }

    @Override public VoxelShape getShape(BlockState state,BlockGetter level,BlockPos pos,CollisionContext context) {
        return SHAPES[state.getValue(FACING).get2DDataValue()][state.getValue(CELL)];
    }

    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (state.getValue(PART) == Part.MAIN && ModDimensions.STARDEW_VALLEY.equals(level.dimension())
                && SewerAccessManager.TOWN_COVER.equals(pos)) {
            if (player instanceof ServerPlayer serverPlayer)
                InteriorPortalInteractionEvents.handlePortalInteraction(serverPlayer, SewerAccessManager.TOWN_ENTRY_TARGET);
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        return super.useWithoutItem(state, level, pos, player, hit);
    }

    @Override protected ItemStack extensionRemovalDrop(Level level, BlockPos main, Player player) {
        return player.hasCorrectToolForDrops(level.getBlockState(main)) ? extensionRemovalDrop(level, main) : ItemStack.EMPTY;
    }

    @Override protected boolean canPlaceAtFacing(Level level,BlockPos pos,Direction facing,BlockPlaceContext context) {
        if(!super.canPlaceAtFacing(level,pos,facing,context))return false;
        for(int cell=0;cell<CELL_COUNT;cell++) {
            BlockPos at=pos.offset(offset(cell,facing));
            if(!level.hasChunkAt(at))return false;
            if(context.getPlayer()!=null&&!context.getPlayer().mayUseItemAt(at,context.getClickedFace(),context.getItemInHand()))return false;
            var cellState = displayStateAt(defaultBlockState().setValue(FACING,facing), at.subtract(pos));
            if(!level.isUnobstructed(cellState,at,CollisionContext.empty()))return false;
        }
        return true;
    }
}
