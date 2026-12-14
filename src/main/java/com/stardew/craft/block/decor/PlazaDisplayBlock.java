package com.stardew.craft.block.decor;

import com.stardew.craft.block.shape.StateShapeCache;
import com.stardew.craft.gingerisland.IslandClimate;
import com.stardew.craft.blockentity.PlazaDisplayBlockEntity;
import com.stardew.craft.time.StardewTimeManager;
import java.util.LinkedHashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Stable 2x3x4 ownership across four entirely different seasonal arrangements. */
public final class PlazaDisplayBlock extends MapDecorStaticBlock implements EntityBlock {
    public static final IntegerProperty CELL = IntegerProperty.create("cell", 0, 23);
    private static volatile int clientSeason;
    private final StateShapeCache<Integer, VoxelShape> shapes = new StateShapeCache<>();
    // Model units. The 48-unit display frontage runs along Z. Leaves only enlarge the outline.
    private static final VoxelShape[] COLLISIONS = {
        Shapes.or(Block.box(2, 0, 3, 24, 16, 25), Block.box(15, 0, 27, 31, 14, 43),
                Block.box(1, 0, 31, 15, 10, 45)),
        Shapes.or(Block.box(4, 0, 17, 18, 8, 31), Block.box(17, 0, 1, 31, 8, 15),
                Block.box(17, 0, 33, 31, 8, 47), Block.box(0, 0, 1, 14, 7, 15),
                Block.box(0, 0, 33, 14, 7, 47), Block.box(8, 8, 21, 14, 52, 28),
                Block.box(22, 8, 6, 26, 34, 11), Block.box(22, 8, 37, 26, 33, 42)),
        Shapes.or(Block.box(17, 0, 3, 31, 15, 32), Block.box(1, 0, 17, 15, 15, 46),
                Block.box(1, 0, 1, 15, 12, 15), Block.box(17, 0, 32, 31, 12, 46)),
        Shapes.or(Block.box(13, 0, 21, 19, 6, 27), Block.box(5, 5, 10, 27, 23, 38),
                Block.box(8, 23, 15, 24, 38, 33), Block.box(12, 38, 20, 20, 53, 28))
    };
    private static final VoxelShape[] OUTLINES = {
        Shapes.or(COLLISIONS[0], Block.box(2, 16, 1, 25, 30, 27), Block.box(10, 30, 10, 17, 35, 18),
                Block.box(15, 14, 26, 31, 27, 44), Block.box(1, 10, 30, 15, 23, 46)),
        Shapes.or(COLLISIONS[1], Block.box(2, 41, 13, 20, 57, 33), Block.box(17, 25, 1, 31, 38, 16),
                Block.box(17, 24, 32, 31, 37, 47), Block.box(3, 7, 4, 11, 20, 12),
                Block.box(3, 7, 36, 11, 20, 44)),
        COLLISIONS[2],
        Shapes.or(COLLISIONS[3], Block.box(1, 4, 5, 31, 17, 43), Block.box(3, 17, 8, 29, 29, 40),
                Block.box(6, 29, 12, 26, 40, 36), Block.box(9, 40, 16, 23, 53, 32),
                Block.box(14, 53, 19, 18, 64, 29))
    };

    public PlazaDisplayBlock(Properties properties) {
        super(properties, "stardewcraft:block/plaza_display/spring/empty");
        registerDefaultState(defaultBlockState().setValue(CELL, 0));
    }
    public static void updateClientSeason(int season) { clientSeason = com.stardew.craft.port.PortJava.clamp(season, 0, 3); }
    private static int season(BlockGetter level) {
        return level instanceof ServerLevel ? com.stardew.craft.port.PortJava.clamp(StardewTimeManager.get().getCurrentSeason(), 0, 3) : clientSeason;
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder); builder.add(CELL);
    }
    public static BlockPos localOffset(int cell) { return new BlockPos(cell % 2, cell / 6, cell / 2 % 3); }
    public static BlockPos rotateOffset(BlockPos p, Direction facing) {
        return switch (facing) {
            case EAST -> new BlockPos(-p.getZ(), p.getY(), p.getX());
            case SOUTH -> new BlockPos(-p.getX(), p.getY(), -p.getZ());
            case WEST -> new BlockPos(p.getZ(), p.getY(), -p.getX());
            default -> p;
        };
    }
    @Override protected Set<CellOffset> localOccupiedOffsets() {
        var cells = new LinkedHashSet<CellOffset>();
        for (int cell = 0; cell < 24; cell++) {
            BlockPos p = localOffset(cell); cells.add(new CellOffset(p.getX(), p.getY(), p.getZ()));
        }
        return cells;
    }
    @Override protected BlockState extensionState(BlockState main, BlockPos offset) {
        Direction inverse = switch (main.getValue(FACING)) {
            case EAST -> Direction.WEST; case WEST -> Direction.EAST; default -> main.getValue(FACING);
        };
        BlockPos p = rotateOffset(offset, inverse);
        return main.setValue(PART, Part.EXTENSION).setValue(CELL, p.getX() + 2 * p.getZ() + 6 * p.getY());
    }
    @Override protected CellOffset findOffsetForExtension(BlockGetter level, BlockPos pos, BlockState state) {
        BlockPos p = rotateOffset(localOffset(state.getValue(CELL)), state.getValue(FACING));
        if (p.equals(BlockPos.ZERO)) return null;
        BlockState main = level.getBlockState(pos.subtract(p));
        return main.is(this) && main.getValue(PART) == Part.MAIN && main.getValue(CELL) == 0
                && main.getValue(FACING) == state.getValue(FACING) ? new CellOffset(p.getX(), p.getY(), p.getZ()) : null;
    }
    private VoxelShape shape(BlockState state, BlockGetter level, BlockPos pos, boolean outline) {
        int cell = state.getValue(CELL), season = level instanceof Level world ? IslandClimate.seasonAt(world, pos, season(level)) : season(level); Direction facing = state.getValue(FACING);
        int key = (((season * 24 + cell) * 4 + facing.get2DDataValue()) * 2) + (outline ? 1 : 0);
        return shapes.get(key, ignored -> {
            BlockPos p = localOffset(cell);
            VoxelShape whole = (outline ? OUTLINES : COLLISIONS)[season];
            return rotateShapeForFacing(Shapes.join(whole.move(-p.getX(), -p.getY(), -p.getZ()), Shapes.block(), BooleanOp.AND), facing);
        });
    }
    @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) { return shape(state, level, pos, true); }
    @Override public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) { return shape(state, level, pos, false); }
    public AABB renderBounds(BlockState state, BlockPos pos) {
        return rotateShapeForFacing(Block.box(0, 0, 0, 32, 64, 48), state.getValue(FACING)).bounds().move(pos);
    }
    @Override protected boolean canPlaceAtFacing(Level level, BlockPos pos, Direction facing, BlockPlaceContext context) {
        if (!super.canPlaceAtFacing(level, pos, facing, context)) return false;
        BlockState main = defaultBlockState().setValue(FACING, facing);
        for (CellOffset cell : occupiedOffsets(facing)) {
            BlockPos offset = new BlockPos(cell.dx(), cell.dy(), cell.dz()), target = pos.offset(offset);
            if (!level.hasChunkAt(target)) return false;
            if (context.getPlayer() != null && !context.getPlayer().mayUseItemAt(target, context.getClickedFace(), context.getItemInHand())) return false;
            BlockState state = offset.equals(BlockPos.ZERO) ? main : extensionState(main, offset);
            if (!level.isUnobstructed(state, target, CollisionContext.empty())) return false;
            if (cell.dy() == 0 && !level.getBlockState(target.below()).isFaceSturdy(level, target.below(), Direction.UP)) return false;
        }
        return true;
    }
    @Override public RenderShape getRenderShape(BlockState state) { return RenderShape.ENTITYBLOCK_ANIMATED; }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(PART) == Part.MAIN ? new PlazaDisplayBlockEntity(pos, state) : null;
    }
}
