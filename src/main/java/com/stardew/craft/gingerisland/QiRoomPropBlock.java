package com.stardew.craft.gingerisland;

import com.stardew.craft.block.shape.StateShapeCache;
import com.stardew.craft.block.decor.MapDecorStaticBlock;
import java.util.LinkedHashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Revised placement is opt-in by re-placing the item; old scenery never expands into player builds. */
public final class QiRoomPropBlock extends MapDecorStaticBlock {
    public static final BooleanProperty FITTED = BooleanProperty.create("fitted");
    private final VoxelShape legacyShape;
    private final boolean computer;
    private final Set<CellOffset> legacyOffsets;
    private record Cell(boolean fitted, Direction facing, BlockPos offset) {}
    private final StateShapeCache<Cell, VoxelShape> collisions = new StateShapeCache<>();

    public QiRoomPropBlock(Properties properties, String model, boolean computer) {
        super(properties, model);
        this.computer = computer;
        legacyShape = computer ? Block.box(0, 0, .7018, 64, 50, 16)
                : Block.box(-.25, 0, -1.9651, 32.25, 48, 16);
        var bounds = legacyShape.bounds();
        var cells = new LinkedHashSet<CellOffset>();
        for (int x=(int)Math.floor(bounds.minX); x<Math.ceil(bounds.maxX); x++)
            for (int y=0; y<Math.ceil(bounds.maxY); y++)
                for (int z=(int)Math.floor(bounds.minZ); z<Math.ceil(bounds.maxZ); z++)
                    cells.add(new CellOffset(x,y,z));
        legacyOffsets = Set.copyOf(cells);
        registerDefaultState(defaultBlockState().setValue(FITTED, false));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(FITTED);
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        var state = super.getStateForPlacement(context);
        if (state == null) return null;
        for (var cell : placementPositions(context.getClickedPos(), state.getValue(FACING)))
            if (!context.getLevel().getFluidState(cell).isEmpty()) return null;
        return state.setValue(FITTED, true);
    }

    private Set<CellOffset> offsets(BlockState state) {
        if (state.getValue(FITTED)) return occupiedOffsets(state.getValue(FACING));
        var result = new LinkedHashSet<CellOffset>();
        for (var cell : legacyOffsets) result.add(cell.rotateY(state.getValue(FACING)));
        return result;
    }

    @Override public boolean placeExtensions(Level level, BlockPos pos, BlockState state) {
        return state.getValue(FITTED) && super.placeExtensions(level, pos, state);
    }

    @Override protected CellOffset findOffsetForExtension(BlockGetter level, BlockPos pos, BlockState state) {
        for (var offset : offsets(state)) {
            if (offset.dx()==0 && offset.dy()==0 && offset.dz()==0) continue;
            var candidate = level.getBlockState(pos.offset(-offset.dx(),-offset.dy(),-offset.dz()));
            if (candidate.is(this) && candidate.getValue(PART)==Part.MAIN
                    && candidate.getValue(FITTED)==state.getValue(FITTED)
                    && candidate.getValue(FACING)==state.getValue(FACING)) return offset;
        }
        return null;
    }

    @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (state.getValue(FITTED)) return super.getShape(state, level, pos, context);
        var shape = rotateShapeForFacing(legacyShape, state.getValue(FACING));
        if (state.getValue(PART)==Part.MAIN) return shape;
        var offset = findOffsetForExtension(level,pos,state);
        return offset==null ? Shapes.empty() : shape.move(-offset.dx(),-offset.dy(),-offset.dz());
    }

    @Override public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        var main = findMainPos(level,pos,state);
        if (main==null) return Shapes.empty();
        return collisions.get(new Cell(state.getValue(FITTED),state.getValue(FACING),pos.subtract(main)),
                ignored -> Shapes.joinUnoptimized(getShape(state,level,pos,context),Shapes.block(),BooleanOp.AND).optimize());
    }

    @Override protected net.minecraft.world.InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
            Player player, net.minecraft.world.phys.BlockHitResult hit) {
        // Island instances hold shifted copies of the authored room.
        var offset = IslandInstanceSlots.translation(level, pos);
        var root = findMainPos(level, pos, state);
        var authored = root == null ? null : root.subtract(offset);
        if (computer
                && QiWalnutRoom.COMPUTER.equals(authored)
                && QiWalnutRoom.island(level)) {
            boolean shopSide = pos.getX() - offset.getX() == QiWalnutRoom.COMPUTER.getX();
            boolean hasDedicatedFixture = shopSide
                    ? level.getBlockState(QiRoomFixtures.SHOP.offset(offset)).is(com.stardew.craft.block.ModBlocks.QI_GEM_SHOP.get())
                    : level.getBlockState(QiRoomFixtures.CAT.offset(offset)).getBlock() instanceof PerfectionTrackerBlock;
            if (hasDedicatedFixture) return super.useWithoutItem(state, level, pos, player, hit);
            if (player instanceof net.minecraft.server.level.ServerPlayer server) {
                if (shopSide) {
                    PerfectionTracker.cancel(server);
                    QiGemShop.open(server);
                } else {
                    PerfectionTracker.read(server, pos);
                }
            }
            return net.minecraft.world.InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (!computer && QiWalnutRoom.CHALLENGE_BOARD.equals(authored)
                && QiWalnutRoom.island(level)) {
            if (player instanceof net.minecraft.server.level.ServerPlayer server) {
                PerfectionTracker.cancel(server);
                com.stardew.craft.specialorder.QiChallengeOrders.openBoard(server);
            }
            return net.minecraft.world.InteractionResult.sidedSuccess(level.isClientSide);
        }
        return super.useWithoutItem(state, level, pos, player, hit);
    }

    @Override public void onRemove(BlockState state, Level level, BlockPos pos, BlockState replacement, boolean moving) {
        if (state.is(replacement.getBlock())) return;
        var main = findMainPos(level,pos,state);
        if (main==null) return;
        if (state.getValue(PART)==Part.EXTENSION) {
            if (!dropsSuppressed() && !level.isClientSide) popResource(level,main,extensionRemovalDrop(level,main));
            level.removeBlock(main,false);
        }
        // Do not call the base cleanup: its new footprint must never clear an old neighbour.
        for (var offset : offsets(state)) {
            var cell = main.offset(offset.dx(),offset.dy(),offset.dz());
            if (cell.equals(pos) || cell.equals(main)) continue;
            var other = level.getBlockState(cell);
            if (other.is(this) && other.getValue(PART)==Part.EXTENSION
                    && other.getValue(FITTED)==state.getValue(FITTED)
                    && other.getValue(FACING)==state.getValue(FACING)) level.removeBlock(cell,false);
        }
    }

    @Override public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (state.getValue(PART)!=Part.EXTENSION) return super.playerWillDestroy(level,pos,state,player);
        if (!level.isClientSide) {
            var main = findMainPos(level,pos,state);
            if (main!=null) {
                if (!player.isCreative()) popResource(level,main,extensionRemovalDrop(level,main));
                runWithDropsSuppressed(() -> level.removeBlock(main,false));
            }
        }
        return state;
    }
}
