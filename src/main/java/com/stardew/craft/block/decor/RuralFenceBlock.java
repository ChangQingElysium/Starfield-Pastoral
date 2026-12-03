package com.stardew.craft.block.decor;

import java.util.Map;
import java.util.List;
import com.stardew.craft.farm.FarmFences;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import com.stardew.craft.port.net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Two occupied cells, one shared post, and optional rails at each horizontal boundary. */
public final class RuralFenceBlock extends MapDecorStaticBlock {
    public enum Material {
        DECORATIVE(0, 0, 0), WOOD(28, -5, 5), HARDWOOD(280, -20, 20), STONE(60, -5, 6), IRON(125, -5, 7), GATE(100, 0, 0);

        public final int health;
        public final int minRepairAdjustment;
        public final int maxRepairAdjustment;

        Material(int health, int minRepairAdjustment, int maxRepairAdjustment) {
            this.health = health;
            this.minRepairAdjustment = minRepairAdjustment;
            this.maxRepairAdjustment = maxRepairAdjustment;
        }
    }
    public static final int FRESH = 0, WORN = 1, BROKEN = 2;
    public static final IntegerProperty CONDITION = IntegerProperty.create("condition", FRESH, BROKEN);
    public static final IntegerProperty VARIANT = IntegerProperty.create("variant", 0, 2);
    public static final Map<Direction, BooleanProperty> CONNECTIONS = Map.of(
            Direction.NORTH, BlockStateProperties.NORTH, Direction.EAST, BlockStateProperties.EAST,
            Direction.SOUTH, BlockStateProperties.SOUTH, Direction.WEST, BlockStateProperties.WEST);
    private static final VoxelShape POST = Shapes.or(
            Block.box(6, 0, 5, 10, 29, 11), Block.box(5, 0, 6, 6, 29, 10),
            Block.box(10, 0, 6, 11, 29, 10), Block.box(6, 29, 6, 10, 31, 10)).optimize();
    private static final VoxelShape[] SHAPES = makeShapes();
    private static final VoxelShape[] STONE_SHAPES = stoneShapes(0);
    private static final VoxelShape[] STONE_COLLISIONS = stoneShapes(24);
    private static final VoxelShape BROKEN_STONE = Block.box(4, 0, 4, 12, 7, 12);
    private final Material material;

    public RuralFenceBlock(Properties properties) {
        this(properties, "stardewcraft:block/decor/rural_fence", Material.DECORATIVE);
    }

    public RuralFenceBlock(Properties properties, String modelId, Material material) {
        super(properties, modelId);
        this.material = material;
        BlockState state = defaultBlockState().setValue(VARIANT, 0).setValue(CONDITION, FRESH);
        for (BooleanProperty connection : CONNECTIONS.values()) state = state.setValue(connection, false);
        registerDefaultState(state);
    }

    public Material material() { return material; }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(CONDITION, VARIANT, BlockStateProperties.NORTH, BlockStateProperties.EAST,
                BlockStateProperties.SOUTH, BlockStateProperties.WEST);
    }

    @Override
    protected VoxelShape canonicalShape() {
        // The footprint is always the same two cells, even when there are no rails.
        return material == Material.IRON ? Block.box(6,0,6,10,26,10) : material == Material.STONE ? STONE_SHAPES[0] : POST;
    }

    @Override
    public boolean isPathfindable(BlockState state, BlockGetter level, BlockPos pos, PathComputationType type) {
        return false;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = super.getStateForPlacement(context);
        return state == null ? null : withConnections(state.setValue(FACING, Direction.NORTH)
                .setValue(VARIANT, context.getLevel().random.nextInt(3)), context.getLevel(), context.getClickedPos());
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level,pos,state,placer,stack);
        if (placer instanceof ServerPlayer && level instanceof ServerLevel server && level.getBlockState(pos).is(this))
            FarmFences.placed(server,pos,state);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
        if (!next.is(this) && state.getValue(PART) == Part.MAIN && level instanceof ServerLevel server && server.getServer().isSameThread())
            FarmFences.removed(server,pos);
        super.onRemove(state,level,pos,next,moving);
    }

    public void setCondition(ServerLevel level, BlockPos pos, BlockState state, int condition) {
        if (state.getValue(CONDITION) != condition)
            level.setBlockAndUpdate(pos,withConnections(state.setValue(CONDITION,condition),level,pos));
    }

    @Override
    public List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        return state.getValue(CONDITION) == FRESH ? super.getDrops(state,params) : List.of();
    }

    @Override
    protected ItemStack extensionRemovalDrop(Level level, BlockPos main) {
        return level.getBlockState(main).getValue(CONDITION) == FRESH ? new ItemStack(this) : ItemStack.EMPTY;
    }

    @Override
    protected ItemStack extensionRemovalDrop(Level level, BlockPos main, Player player) {
        if ((material == Material.STONE || material == Material.IRON) && !player.hasCorrectToolForDrops(level.getBlockState(main))) return ItemStack.EMPTY;
        return extensionRemovalDrop(level, main);
    }

    @Override
    public ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        if (state.getValue(PART) == Part.MAIN && stack.is(com.stardew.craft.item.ModItems.FARM_GATE.get())) {
            BlockState gate = com.stardew.craft.block.ModBlocks.FARM_GATE.get().mounted(level,pos);
            if (gate.getValue(FarmFenceGateBlock.MOUNT) != FarmFenceGateBlock.Mount.FREE) {
                if (!level.isClientSide && player instanceof ServerPlayer farmer) {
                    if (!com.stardew.craft.event.FarmAreaProtectionEvents.canModifyAt(farmer,pos)) return ItemInteractionResult.FAIL;
                    if (!FarmFences.convertToGate(farmer.serverLevel(), pos, gate)) return ItemInteractionResult.FAIL;
                    com.stardew.craft.port.PortItemStacks.consume(stack, 1,player);
                }
                return ItemInteractionResult.sidedSuccess(level.isClientSide);
            }
        }
        if (state.getValue(PART) == Part.MAIN && state.getValue(CONDITION) == BROKEN && stack.is(asItem())) {
            if (level.isClientSide) return ItemInteractionResult.SUCCESS;
            if (player instanceof ServerPlayer farmer && com.stardew.craft.event.FarmAreaProtectionEvents.canModifyAt(farmer,pos)
                    && FarmFences.manualRepair(farmer.serverLevel(),pos)) {
                com.stardew.craft.port.PortItemStacks.consume(stack, 1,player);
                SoundEvent sound = switch (material) {
                    case STONE -> com.stardew.craft.sound.ModSounds.STONE_STEP.get();
                    case IRON -> com.stardew.craft.sound.ModSounds.HAMMER.get();
                    default -> com.stardew.craft.sound.ModSounds.AXE.get();
                };
                level.playSound(null, pos, sound, net.minecraft.sounds.SoundSource.BLOCKS, 1, 1);
                return ItemInteractionResult.CONSUME;
            }
        }
        return super.useItemOn(stack,state,level,pos,player,hand,hit);
    }

    private BlockState withConnections(BlockState state, LevelReader level, BlockPos pos) {
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            state = state.setValue(CONNECTIONS.get(direction), state.getValue(CONDITION) != BROKEN && connects(level, pos, direction));
        }
        return state;
    }

    private boolean connects(LevelReader level, BlockPos pos, Direction direction) {
        BlockPos neighborPos = pos.relative(direction);
        BlockState neighbor = level.getBlockState(neighborPos);
        if (neighbor.getBlock() instanceof RuralFenceBlock fence) return neighbor.getValue(PART) == Part.MAIN
                && neighbor.getValue(CONDITION) != BROKEN && (fence.material == material || (material != Material.STONE && material != Material.IRON
                && fence.material != Material.STONE && fence.material != Material.IRON));
        if (neighbor.getBlock() instanceof FarmFenceGateBlock) {
            return neighbor.getValue(CONDITION) != BROKEN && FarmFenceGateBlock.hasHinge(neighbor, direction.getOpposite());
        }
        BlockState upper = level.getBlockState(neighborPos.above());
        return !isExceptionForConnection(neighbor) && !isExceptionForConnection(upper)
                && neighbor.isFaceSturdy(level, neighborPos, direction.getOpposite())
                && upper.isFaceSturdy(level, neighborPos.above(), direction.getOpposite());
    }

    @Override
    public BlockState updateShape(BlockState state, Direction direction, BlockState neighborState,
                                     LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        BlockState result = super.updateShape(state, direction, neighborState, level, pos, neighborPos);
        if (!result.is(this)) return result;
        if (state.getValue(PART) == Part.MAIN) {
            return direction.getAxis().isHorizontal() ? withConnections(result, level, pos) : result;
        }
        if (direction == Direction.DOWN && neighborState.is(this) && neighborState.getValue(PART) == Part.MAIN) {
            return neighborState.setValue(PART, Part.EXTENSION);
        }
        if (direction.getAxis().isHorizontal()) {
            // A wall's upper cell is adjacent to our extension, not the base.
            level.scheduleTick(pos.below(), this, 1);
        }
        return result;
    }

    @Override
    public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (state.getValue(PART) == Part.MAIN) {
            BlockState updated = withConnections(state, level, pos);
            if (updated != state) level.setBlock(pos, updated, UPDATE_ALL);
        }
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return fenceShape(state, level, pos, false);
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return material == Material.STONE || material == Material.IRON ? fenceShape(state, level, pos, true) : super.getCollisionShape(state, level, pos, context);
    }

    private VoxelShape fenceShape(BlockState state, BlockGetter level, BlockPos pos, boolean collision) {
        BlockPos mainPos = findMainPos(level, pos, state);
        if (mainPos == null) return Shapes.empty();
        BlockState main = state.getValue(PART) == Part.MAIN ? state : level.getBlockState(mainPos);
        int mask = 0;
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            if (main.getValue(CONNECTIONS.get(direction))) mask |= 1 << direction.get2DDataValue();
        }
        VoxelShape shape = SHAPES[mask];
        if (material == Material.IRON) {
            boolean broken = main.getValue(CONDITION) == BROKEN;
            shape = Block.box(6, 0, 6, 10, broken ? 14 : 26, 10);
            for (Direction direction : Direction.Plane.HORIZONTAL) {
                if (!broken && main.getValue(CONNECTIONS.get(direction)))
                    shape = Shapes.or(shape, rotateShapeForFacing(Block.box(7,collision?0:4.5,0,9,collision?24:21.25,8), direction));
            }
        }
        if (material == Material.STONE) {
            shape = main.getValue(CONDITION) == BROKEN ? BROKEN_STONE
                    : (collision ? STONE_COLLISIONS : STONE_SHAPES)[mask];
        }
        if (state.getValue(PART) == Part.EXTENSION && shape.max(Direction.Axis.Y) <= 1) return Shapes.empty();
        return shape.move(0, mainPos.getY() - pos.getY(), 0);
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        BlockState result = super.rotate(state, rotation);
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            result = result.setValue(CONNECTIONS.get(rotation.rotate(direction)), state.getValue(CONNECTIONS.get(direction)));
        }
        return result;
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        BlockState result = state.setValue(FACING, mirror.mirror(state.getValue(FACING)));
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            result = result.setValue(CONNECTIONS.get(mirror.mirror(direction)), state.getValue(CONNECTIONS.get(direction)));
        }
        return result;
    }

    private static VoxelShape[] makeShapes() {
        VoxelShape[] shapes = new VoxelShape[16];
        for (int mask = 0; mask < shapes.length; mask++) {
            VoxelShape shape = POST;
            for (Direction direction : Direction.Plane.HORIZONTAL) {
                if ((mask & (1 << direction.get2DDataValue())) == 0) continue;
                for (int y : new int[]{9, 21}) {
                    VoxelShape rail = switch (direction) {
                        case NORTH -> Block.box(6, y, 0, 10, y + 4, 5);
                        case SOUTH -> Block.box(6, y, 11, 10, y + 4, 16);
                        case WEST -> Block.box(0, y, 6, 5, y + 4, 10);
                        case EAST -> Block.box(11, y, 6, 16, y + 4, 10);
                        default -> Shapes.empty();
                    };
                    shape = Shapes.or(shape, rail);
                }
            }
            shapes[mask] = shape.optimize();
        }
        return shapes;
    }

    // Top piece and half-wall lengths match the six authored stone connection models.
    private static VoxelShape[] stoneShapes(int collisionHeight) {
        var shapes = new VoxelShape[16];
        int wallHeight = Math.max(12, collisionHeight);
        int postHeight = Math.max(14, collisionHeight);
        for (int mask = 0; mask < shapes.length; mask++) {
            boolean straight = mask == 5 || mask == 10;
            var body = straight ? Shapes.empty() : Block.box(4, 0, 4, 12, postHeight, 12);
            var cap = straight ? Shapes.empty() : Block.box(3, 14, 3, 13, Math.max(18, collisionHeight), 13);
            if (straight) {
                body = mask == 5 ? Block.box(5, 0, 0, 11, wallHeight, 16) : Block.box(0, 0, 5, 16, wallHeight, 11);
                cap = mask == 5 ? Block.box(4, 12, 0, 12, Math.max(16, collisionHeight), 16)
                        : Block.box(0, 12, 4, 16, Math.max(16, collisionHeight), 12);
            } else {
                for (Direction direction : Direction.Plane.HORIZONTAL) {
                    if ((mask & (1 << direction.get2DDataValue())) == 0) continue;
                    body = Shapes.or(body, rotateShapeForFacing(Block.box(5, 0, 0, 11, wallHeight, 4), direction));
                    cap = Shapes.or(cap, rotateShapeForFacing(Block.box(4, 12, 0, 12, Math.max(16, collisionHeight), 4), direction));
                }
            }
            shapes[mask] = Shapes.or(body, cap).optimize();
        }
        return shapes;
    }
}
