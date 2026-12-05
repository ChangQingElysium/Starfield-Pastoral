package com.stardew.craft.block.decor;

import com.stardew.craft.port.PortItemData;
import com.stardew.craft.block.utility.WoodenChestColorPalette;
import net.minecraft.core.BlockPos;
import com.stardew.craft.port.net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import com.stardew.craft.port.net.minecraft.world.item.component.BlockItemStateProperties;
import net.minecraft.world.level.storage.loot.LootParams;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import java.util.Optional;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import javax.annotation.Nonnull;
import java.util.LinkedHashSet;
import java.util.Set;

/** Two-cell Stardew bed with authored default fabric and optional palette dyeing. */
public class BedDecorBlock extends MapDecorStaticBlock {
    public static final BooleanProperty DYED = BooleanProperty.create("dyed");
    public static final IntegerProperty COLOR = IntegerProperty.create(
        "color",
        0,
        WoodenChestColorPalette.size() - 1
    );

    /** Vanilla places a sleeper two pixels above the visual mattress surface. */
    public static final double SLEEP_Y_OFFSET = 10.0D / 16.0D;

    private static final VoxelShape BED_SURFACE = Block.box(0.0D, 0.0D, 0.0D, 16.0D, 8.0D, 16.0D);
    private static final VoxelShape SINGLE_HEAD = Shapes.or(
        BED_SURFACE,
        Block.box(1.0D, 8.0D, 5.5D, 15.0D, 10.0D, 13.5D),
        Block.box(0.0D, 8.0D, 13.0D, 16.0D, 14.0D, 16.0D)
    ).optimize();
    private static final VoxelShape DOUBLE_HEAD = Shapes.or(
        BED_SURFACE,
        Block.box(2.5D, 8.0D, 5.3D, 16.0D, 10.0D, 13.3D),
        Block.box(0.0D, 8.0D, 13.0D, 16.0D, 14.0D, 16.0D)
    ).optimize();

    private record BedCell(Direction facing, CellOffset offset) {}
    private final Map<BedCell, VoxelShape> cellShapes = new ConcurrentHashMap<>();
    private final boolean doubleBed;
    private final boolean modelCollision;

    public BedDecorBlock(Properties properties, String modelId, boolean doubleBed) {
        this(properties, modelId, doubleBed, false);
    }

    public BedDecorBlock(Properties properties, String modelId, boolean doubleBed, boolean modelCollision) {
        super(properties, modelId);
        this.doubleBed = doubleBed;
        this.modelCollision = modelCollision;
        registerDefaultState(defaultBlockState()
            .setValue(DYED, false)
            .setValue(COLOR, WoodenChestColorPalette.defaultColorIndex()));
    }

    @Override
    protected void createBlockStateDefinition(@Nonnull StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(DYED, COLOR);
    }

    @Override
    protected Set<CellOffset> localOccupiedOffsets() {
        if (usesAuthoredShape()) return super.localOccupiedOffsets();
        Set<CellOffset> cells = new LinkedHashSet<>();
        cells.add(CellOffset.ZERO);
        cells.add(new CellOffset(0, 0, 1));
        if (doubleBed) {
            cells.add(new CellOffset(-1, 0, 0));
            cells.add(new CellOffset(-1, 0, 1));
        }
        return cells;
    }

    @Override
    public VoxelShape getShape(@Nonnull BlockState state,
                               @Nonnull BlockGetter level,
                               @Nonnull BlockPos pos,
                               @Nonnull CollisionContext context) {
        return stagedShape(state, level, pos);
    }

    @Override
    public VoxelShape getCollisionShape(@Nonnull BlockState state,
                                        @Nonnull BlockGetter level,
                                        @Nonnull BlockPos pos,
                                        @Nonnull CollisionContext context) {
        return stagedShape(state, level, pos);
    }

    private VoxelShape stagedShape(BlockState state, BlockGetter level, BlockPos pos) {
        if (usesAuthoredShape()) return super.getShape(state, level, pos, CollisionContext.empty());
        Direction facing = state.getValue(FACING);
        CellOffset localOffset = CellOffset.ZERO;
        if (state.getValue(PART) == Part.EXTENSION) {
            CellOffset worldOffset = findOffsetForExtension(level, pos, state);
            if (worldOffset == null) {
                return Shapes.empty();
            }
            localOffset = worldOffset.unrotateY(facing);
        }

        VoxelShape localShape = localOffset.dz() == 1
            ? (doubleBed ? DOUBLE_HEAD : SINGLE_HEAD)
            : BED_SURFACE;
        return rotateShapeForFacing(localShape, facing);
    }

    public BlockPos resolveMainPos(BlockGetter level, BlockPos pos, BlockState state) {
        BlockPos mainPos = findMainPos(level, pos, state);
        return mainPos == null ? pos : mainPos;
    }

    protected boolean usesAuthoredShape() { return modelCollision; }

    @Override
    protected VoxelShape shapeForPart(Direction facing, CellOffset offset) {
        return cellShapes.computeIfAbsent(new BedCell(facing, offset), cell ->
                Shapes.join(super.shapeForPart(cell.facing(), cell.offset()), Shapes.block(), BooleanOp.AND));
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moved) {
        super.onPlace(state,level,pos,old,moved);
        if (doubleBed && level instanceof net.minecraft.server.level.ServerLevel server
                && server.dimension() == com.stardew.craft.core.ModDimensions.STARDEW_VALLEY
                && mainBedCell(state) && !mainBedCell(old))
            com.stardew.craft.farm.FarmhouseBedLocations.forDoubleBeds(server).placed(pos);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moved) {
        if (doubleBed && level instanceof net.minecraft.server.level.ServerLevel server
                && server.dimension() == com.stardew.craft.core.ModDimensions.STARDEW_VALLEY
                && mainBedCell(state) && !mainBedCell(next))
            com.stardew.craft.farm.FarmhouseBedLocations.forDoubleBeds(server).removed(pos);
        super.onRemove(state,level,pos,next,moved);
    }

    private boolean mainBedCell(BlockState state) {
        return state.is(this) && state.getValue(PART) == Part.MAIN;
    }

    public boolean isDoubleBed() { return doubleBed; }

    public static boolean isPlayerBed(BlockState state) {
        return state.getBlock() instanceof net.minecraft.world.level.block.BedBlock
                || state.getBlock() instanceof BedDecorBlock;
    }

    @Override
    public boolean isBed(BlockState state, BlockGetter level, BlockPos pos, net.minecraft.world.entity.Entity sleeper) {
        return isPlayerBed(state);
    }

    @Override
    public Direction getBedDirection(BlockState state, LevelReader level, BlockPos pos) {
        return state.getValue(FACING).getOpposite();
    }

    @Override
    public void setBedOccupied(BlockState state, Level level, BlockPos pos, LivingEntity sleeper, boolean occupied) {
        // Each sleeper already stores its chosen pillow. Two people can use opposite pillows.
    }

    @Override
    public Optional<net.minecraft.world.phys.Vec3> getRespawnPosition(BlockState state, EntityType<?> type,
            LevelReader level, BlockPos pos, float yaw, LivingEntity sleeper) {
        if (!isPlayerBed(state) || !level.dimensionType().bedWorks()) return Optional.empty();
        return BedBlock.findStandUpPosition(type, level, pos, getBedDirection(state, level, pos), yaw);
    }

    @Override
    public InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        // The valley uses farm permissions, the overnight vote and the Stardew calendar.
        if (level.dimension() != Level.OVERWORLD || !isPlayerBed(state)) {
            return super.useWithoutItem(state, level, pos, player, hit);
        }
        if (level.isClientSide) return InteractionResult.SUCCESS;
        BlockPos pillow = sleepAnchor(level, pos, state, hit.getLocation());
        if (pillowInUse(level, pillow)) {
            player.displayClientMessage(Component.translatable("block.minecraft.bed.occupied"), true);
        } else {
            player.startSleepInBed(pillow).ifLeft(problem -> {
                if (problem.getMessage() != null) player.displayClientMessage(problem.getMessage(), true);
            });
        }
        return InteractionResult.CONSUME;
    }

    public static boolean hasSleepingPlayer(Level level, BlockPos pillow) {
        return !level.getEntitiesOfClass(Player.class, new AABB(pillow).inflate(2),
                player -> player.getSleepingPos().filter(pillow::equals).isPresent()).isEmpty();
    }

    public boolean pillowInUse(Level level, BlockPos pillow) {
        if (hasSleepingPlayer(level, pillow)) return true;
        var nearby = new AABB(pillow).inflate(2);
        return this instanceof ChildBedBlock && !level.getEntitiesOfClass(
                com.stardew.craft.npc.runtime.CribInfant.class, nearby, child -> child.reservesChildBed(pillow)).isEmpty();
    }

    public double sleepYOffset() { return SLEEP_Y_OFFSET; }

    public net.minecraft.world.phys.Vec3 sleepPosition(BlockPos pos, BlockState state) {
        return net.minecraft.world.phys.Vec3.atBottomCenterOf(pos).add(0, sleepYOffset(), 0);
    }

    /** World-aware placement for headrests whose visual centers fall between grid cells. */
    public Vec3 sleepPosition(BlockGetter level, BlockPos pillow, BlockState state) {
        return sleepPosition(pillow, state);
    }

    protected int pillowRow() { return 1; }
    protected int secondPillowColumn() { return doubleBed ? -1 : 0; }

    /** Shared by player clicks and the spouse sleep action. Coordinates rotate with the placed bed. */
    public BlockPos pillowCell(BlockPos main, Direction facing, boolean second) {
        var offset = new CellOffset(second ? secondPillowColumn() : 0, 0, pillowRow()).rotateY(facing);
        return main.offset(offset.dx(), 0, offset.dz());
    }

    public BlockPos sleepAnchor(BlockGetter level, BlockPos pos, BlockState state) {
        return sleepAnchor(level, pos, state, pos.getCenter());
    }

    public BlockPos sleepAnchor(BlockGetter level, BlockPos pos, BlockState state, Vec3 hit) {
        var main = resolveMainPos(level, pos, state);
        var facing = state.getValue(FACING);
        var across = facing.getClockWise();
        int column = secondPillowColumn();
        double lateral = (hit.x - main.getX() - 0.5) * across.getStepX()
                + (hit.z - main.getZ() - 0.5) * across.getStepZ();
        // Two outer pillows can share the middle block. At the exact seam keep the first lane.
        boolean second = lateral * Integer.signum(column) > Math.abs(column) * 0.5;
        var target = pillowCell(main,facing,second);
        var head = level.getBlockState(target);
        return head.is(this) && head.getValue(FACING)==facing && main.equals(findMainPos(level,target,head)) ? target : main;
    }

    private ItemStack packed(BlockState state) {
        ItemStack item = new ItemStack(this);
        if (state.getValue(DYED)) {
            PortItemData.set(item, DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY.with(DYED, state).with(COLOR, state));
        }
        return item;
    }

    public static int itemColorIndex(ItemStack stack) {
        var properties = PortItemData.getOrDefault(stack, DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY);
        if (!Boolean.TRUE.equals(properties.get(DYED))) return -1;
        Integer color = properties.get(COLOR);
        return color == null ? WoodenChestColorPalette.defaultColorIndex() : color;
    }

    @Override
    public ItemStack getCloneItemStack(BlockGetter level, BlockPos pos, BlockState state) {
        return packed(level.getBlockState(resolveMainPos(level, pos, state)));
    }

    @Override
    public List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        return state.getValue(PART) == Part.MAIN ? List.of(packed(state)) : List.of();
    }

    @Override
    protected ItemStack extensionRemovalDrop(Level level, BlockPos root) {
        return packed(level.getBlockState(root));
    }

    public int currentColor(BlockGetter level, BlockPos pos, BlockState state) {
        BlockPos mainPos = resolveMainPos(level, pos, state);
        BlockState mainState = level.getBlockState(mainPos);
        if (mainState.is(this) && mainState.hasProperty(COLOR)) {
            return mainState.getValue(COLOR);
        }
        return WoodenChestColorPalette.defaultColorIndex();
    }

    public void applyColor(ServerPlayer painter, BlockPos pos, BlockState state, int colorIndex) {
        var level = painter.serverLevel();
        BlockPos mainPos = findMainPos(level, pos, state);
        if (mainPos == null || !canPaintFurniture(painter, mainPos)) return;
        BlockState mainState = level.getBlockState(mainPos);

        int color = WoodenChestColorPalette.clampIndex(colorIndex);
        if (color < 0) {
            color = WoodenChestColorPalette.defaultColorIndex();
        }
        Direction facing = mainState.getValue(FACING);
        for (CellOffset offset : occupiedOffsets(facing)) {
            BlockPos targetPos = mainPos.offset(offset.dx(), offset.dy(), offset.dz());
            BlockState targetState = level.getBlockState(targetPos);
            if (!targetState.is(this)) {
                continue;
            }
            BlockState updated = targetState.setValue(DYED, colorIndex >= 0).setValue(COLOR, color);
            if (updated != targetState) {
                level.setBlock(targetPos, updated, Block.UPDATE_ALL);
            }
        }
    }
}
