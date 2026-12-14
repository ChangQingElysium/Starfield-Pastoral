package com.stardew.craft.block.decor;

import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.shape.StateShapeCache;
import com.stardew.craft.core.ModDimensions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import com.stardew.craft.blockentity.ParkedVehicleBlockEntity;
import com.stardew.craft.desert.BusLayout;
import com.stardew.craft.desert.DesertBusService;
import com.stardew.craft.desert.DesertConstants;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.BlockHitResult;
import java.util.LinkedHashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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

/** One placed vehicle, explicit owner cells, and broad collision boxes. */
public final class ParkedVehicleBlock extends MapDecorStaticBlock implements EntityBlock {
    public static final IntegerProperty CELL = IntegerProperty.create("cell", 0, 283);
    public static final int CENTER = 16;
    private final boolean bus;
    private final String assetId;
    private final boolean jojaTruck;
    private final boolean longWheelbase;
    private final StateShapeCache<Integer, VoxelShape> shapes = new StateShapeCache<>();
    private VoxelShape collision;

    public ParkedVehicleBlock(Properties properties, boolean bus) {
        this(properties, bus ? "bus" : "mayor_pickup");
    }
    public ParkedVehicleBlock(Properties properties, String assetId) {
        super(properties, "stardewcraft:block/vehicles/" + assetId + "/empty");
        if (!Set.of("bus", "mayor_pickup", "joja_truck", "cinema_sedan").contains(assetId)) throw new IllegalArgumentException(assetId);
        this.assetId = assetId;
        this.bus = assetId.equals("bus");
        this.jojaTruck = assetId.equals("joja_truck");
        this.longWheelbase = jojaTruck || assetId.equals("cinema_sedan");
        registerDefaultState(defaultBlockState().setValue(CELL, CENTER));
    }
    public boolean isBus() { return bus; }
    public boolean isMayorPickup() { return assetId.equals("mayor_pickup"); }
    public boolean isJojaTruck() { return jojaTruck; }
    public String assetId() { return assetId; }
    public int longitudinalOrigin() { return bus ? BusLayout.ORIGIN : 48; }
    public int widthCenter() { return bus ? BusLayout.WIDTH_CENTER : 24; }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder); builder.add(CELL);
    }
    public static BlockPos localOffset(int cell) {
        // Preserve 0..199 in existing saves. Append the tail, roof and raised vent.
        if (cell >= 280) return new BlockPos((cell - 280) % 2, 5, 3 + (cell - 280) / 2);
        if (cell >= 232) return new BlockPos((cell - 232) % 4 - 1, 4, (cell - 232) / 4 - 5);
        if (cell >= 200) return new BlockPos((cell - 200) % 4 - 1, (cell - 200) / 8, 5 + (cell - 200) / 4 % 2);
        if (cell >= 120) return new BlockPos((cell - 120) % 2 == 0 ? -2 : 2,
                (cell - 120) / 20, (cell - 120) / 2 % 10 - 5);
        return new BlockPos(cell % 3 - 1, cell / 30, cell / 3 % 10 - 5);
    }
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
        cells.add(new CellOffset(0, 0, 0));
        if (bus) {
            for (int cell = 0; cell <= 283; cell++) {
                var p = localOffset(cell);
                if (p.getX() >= -1) cells.add(new CellOffset(p.getX(), p.getY(), p.getZ()));
            }
            return cells;
        }
        for (int y = 0; y < (jojaTruck || isMayorPickup() ? 4 : 3); y++)
            for (int z = -3; z <= 4; z++)
                for (int x = -2; x <= (isMayorPickup() ? 1 : 2); x++) cells.add(new CellOffset(x, y, z));
        return cells;
    }
    @Override protected BlockState extensionState(BlockState main, BlockPos offset) {
        Direction inverse = switch (main.getValue(FACING)) {
            case EAST -> Direction.WEST; case WEST -> Direction.EAST; default -> main.getValue(FACING);
        };
        BlockPos p = rotateOffset(offset, inverse);
        int cell;
        if (p.getY() == 5) cell = 280 + (p.getZ() - 3) * 2 + p.getX();
        else if (p.getY() == 4) cell = 232 + (p.getZ() + 5) * 4 + p.getX() + 1;
        else if (p.getZ() >= 5) cell = 200 + p.getY() * 8 + (p.getZ() - 5) * 4 + p.getX() + 1;
        else cell = Math.abs(p.getX()) == 2
                ? 120 + (p.getX() == -2 ? 0 : 1) + 2 * (p.getZ() + 5) + 20 * p.getY()
                : p.getX() + 1 + 3 * (p.getZ() + 5) + 30 * p.getY();
        return main.setValue(PART, Part.EXTENSION).setValue(CELL, cell);
    }
    @Override protected CellOffset findOffsetForExtension(BlockGetter level, BlockPos pos, BlockState state) {
        BlockPos offset = rotateOffset(localOffset(state.getValue(CELL)), state.getValue(FACING));
        if (offset.equals(BlockPos.ZERO)) return null;
        BlockState main = level.getBlockState(pos.subtract(offset));
        return main.is(this) && main.getValue(PART) == Part.MAIN && main.getValue(CELL) == CENTER
                && main.getValue(FACING) == state.getValue(FACING)
                ? new CellOffset(offset.getX(), offset.getY(), offset.getZ()) : null;
    }
    @Override protected boolean matchesSavedExtension(BlockState main, CellOffset offset, BlockState candidate) {
        return super.matchesSavedExtension(main, offset, candidate)
                && candidate.equals(extensionState(main, new BlockPos(offset.dx(), offset.dy(), offset.dz())));
    }

    /** Only the original two stops had dashed paint under the new rear overhang. */
    public static boolean coveredStripe(BlockPos root, BlockPos pos, BlockState state) {
        int dx = pos.getX() - root.getX();
        return (root.equals(BusLayout.TOWN) || root.equals(BusLayout.DESERT)) && dx >= 4 && dx <= 6
                && pos.getZ() == root.getZ() && pos.getY() == root.getY() && state.is(ModBlocks.ROAD_DASH.get())
                && state.getValue(FACING) == (root.equals(BusLayout.TOWN) ? Direction.NORTH : Direction.SOUTH);
    }

    /** Preflight the entire legacy assembly before growing into free space. */
    @Override protected void tick(BlockState main, ServerLevel level, BlockPos root, RandomSource random) {
        if ((!bus && !isMayorPickup()) || main.getValue(PART) != Part.MAIN) return;
        Direction facing = main.getValue(FACING);
        var additions = new java.util.LinkedHashMap<BlockPos, BlockState>();
        for (var offset : occupiedOffsets(facing)) {
            if (offset.dx() == 0 && offset.dy() == 0 && offset.dz() == 0) continue;
            var delta = new BlockPos(offset.dx(), offset.dy(), offset.dz());
            var pos = root.offset(delta);
            if (!level.hasChunkAt(pos)) {
                level.scheduleTick(root, this, 40);
                return;
            }
            var expected = extensionState(main, delta);
            var state = level.getBlockState(pos);
            if (state.equals(expected)) continue;
            var local = localOffset(expected.getValue(CELL));
            boolean legacy = bus
                    ? local.getY() < 4 && local.getZ() <= 3 && local.getX() <= 1
                    : local.getY() < 3 && local.getZ() >= -2 && local.getZ() <= 3 && Math.abs(local.getX()) <= 1;
            if (legacy) return;
            boolean stripe = bus && level.dimension() == ModDimensions.STARDEW_VALLEY && facing == Direction.WEST
                    && coveredStripe(root, pos, state);
            if ((!state.isAir() && !stripe) || level.getBlockEntity(pos) != null
                    || level.isOutsideBuildHeight(pos) || !level.getWorldBorder().isWithinBounds(pos)) return;
            additions.put(pos, state);
        }
        if (additions.isEmpty()) return;
        int flags = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;
        additions.keySet().forEach(pos -> level.setBlock(pos, extensionState(main, pos.subtract(root)), flags));
    }

    private VoxelShape rawBox(double x, double y, double z, double X, double Y, double Z) {
        return Block.box(8 + widthCenter() - Z, y, x - longitudinalOrigin(),
                8 + widthCenter() - z, Y, X - longitudinalOrigin());
    }
    @Override protected VoxelShape canonicalShape() {
        if (collision != null) return collision;
        VoxelShape shape;
        if (bus) {
            shape = Shapes.or(rawBox(0, 12, 1, 192, 67, 63), rawBox(3, 67, 3, 189, 75, 61),
                    rawBox(10, 8, 5, 185, 12, 59), rawBox(131, 75, 20, 165, 80, 44),
                    rawBox(137, 80, 24, 159, 81, 41));
            for (int x : new int[]{60, 156}) for (int z : new int[]{1, 55})
                shape = Shapes.or(shape, rawBox(x - 11, 5, z, x + 11, 17, z + 8),
                        rawBox(x - 8, 0, z, x + 8, 5, z + 8));
        } else if (longWheelbase) {
            shape = Shapes.or(rawBox(0, 10, 2, 26, 32, 46), rawBox(24, 8, 1, 46, 43, 47),
                    rawBox(4, 8, 6, 110, 16, 42));
            shape = jojaTruck ? Shapes.or(shape, rawBox(46, 16, 0, 112, 60, 48))
                    : Shapes.or(shape, rawBox(46, 11, 2, 102, 43, 46), rawBox(102, 12, 2, 112, 28, 46));
            for (int x : new int[]{16, 94}) for (int z : new int[]{0, 43})
                shape = Shapes.or(shape, rawBox(x - 8, 0, z, x + 8, 16, z + 5));
        } else {
            shape = Shapes.or(rawBox(0, 8, 6, 44, 25, 58), rawBox(5, 25, 15, 44, 28, 49),
                    rawBox(43, 11, 10, 75, 53, 54), rawBox(40, 8, 5, 84, 11, 59),
                    rawBox(74, 12, 11, 124, 31, 53), rawBox(124, 9, 10, 127, 13, 54));
            for (int x : new int[]{24, 100}) for (int z : new int[]{6, 51})
                shape = Shapes.or(shape, rawBox(x - 9, 0, z, x + 9, 20, z + 7),
                        rawBox(x - 15, 11, z, x + 15, 26, z + 7));
        }
        return collision = shape.optimize();
    }
    @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        int cell = state.getValue(CELL); Direction facing = state.getValue(FACING);
        return shapes.get(cell * 4 + facing.get2DDataValue(), ignored -> {
            BlockPos p = localOffset(cell);
            VoxelShape clipped = Shapes.join(canonicalShape().move(-p.getX(), -p.getY(), -p.getZ()), Shapes.block(), BooleanOp.AND);
            return rotateShapeForFacing(clipped, facing);
        });
    }
    public AABB renderBounds(BlockState state, BlockPos pos) {
        VoxelShape envelope = rawBox(0, 0, longWheelbase ? -3 : 0,
                bus ? 192 : longWheelbase ? 116 : 128, bus ? 81 : jojaTruck ? 61 : longWheelbase ? 43 : 55,
                longWheelbase ? 51 : bus ? 76 : 64);
        return rotateShapeForFacing(envelope, state.getValue(FACING)).bounds().move(pos);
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
        }
        // Require support beneath all four wheel columns.
        for (int x : bus ? new int[]{60, 156} : longWheelbase ? new int[]{16, 94} : new int[]{24, 100}) for (int side : new int[]{isMayorPickup() ? -2 : -1, bus ? 2 : 1}) {
            BlockPos wheel = new BlockPos(side, -1, Math.floorDiv(x - longitudinalOrigin(), 16));
            BlockPos floor = pos.offset(rotateOffset(wheel, facing));
            if (!level.getBlockState(floor).isFaceSturdy(level, floor, Direction.UP)) return false;
        }
        return true;
    }
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                                Player player, BlockHitResult hit) {
        BlockPos main = findMainPos(level, pos, state);
        if (!bus || main == null || !DesertConstants.isInDesertRegion(level.dimension(), main)) {
            return InteractionResult.PASS;
        }
        if (player instanceof ServerPlayer serverPlayer) DesertBusService.beginReturnRide(serverPlayer);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override public RenderShape getRenderShape(BlockState state) { return RenderShape.ENTITYBLOCK_ANIMATED; }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(PART) == Part.MAIN ? new ParkedVehicleBlockEntity(pos, state) : null;
    }
}
