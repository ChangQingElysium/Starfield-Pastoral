package com.stardew.craft.block.mine;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BlockItemStateProperties;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A one-pixel stone layer; the underlying soil remains a separate block. */
@SuppressWarnings("null")
public final class MineMasonryBlock extends Block {
    public static final MapCodec<MineMasonryBlock> CODEC = simpleCodec(MineMasonryBlock::new);
    public static final IntegerProperty CONNECTIONS = IntegerProperty.create("connections", 0, 255);
    public static final IntegerProperty VARIANT = IntegerProperty.create("variant", 0, 1);
    public static final BooleanProperty SLATE = BooleanProperty.create("slate");
    private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 1, 16);
    private static final int[][] NEIGHBORS = {{0,-1},{1,0},{0,1},{-1,0},{1,-1},{1,1},{-1,1},{-1,-1}};

    public MineMasonryBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(CONNECTIONS, 0).setValue(VARIANT, 0)
                .setValue(MineBuildingTheme.PROPERTY, MineBuildingTheme.EARTH).setValue(SLATE, false));
    }

    @Override
    public MapCodec<MineMasonryBlock> codec() { return CODEC; }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(CONNECTIONS, VARIANT, MineBuildingTheme.PROPERTY, SLATE);
    }

    /** Diagonal corners matter only when both bordering cardinal neighbors exist. */
    public static int canonicalMask(int mask) {
        for (int corner = 0; corner < 4; corner++) {
            if ((mask & (1 << corner)) == 0 || (mask & (1 << ((corner + 1) % 4))) == 0) {
                mask &= ~(16 << corner);
            }
        }
        return mask;
    }

    public int connections(BlockGetter level, BlockPos pos) {
        BlockState here = level.getBlockState(pos);
        return connections(level, pos, here.is(this) ? here : defaultBlockState());
    }

    private int connections(BlockGetter level, BlockPos pos, BlockState state) {
        int mask = 0;
        for (int i = 0; i < NEIGHBORS.length; i++) {
            BlockState neighbor = level.getBlockState(pos.offset(NEIGHBORS[i][0], 0, NEIGHBORS[i][1]));
            if (neighbor.is(this) && sameMaterial(state, neighbor)) mask |= 1 << i;
        }
        return canonicalMask(mask);
    }

    private static boolean sameMaterial(BlockState state, BlockState other) {
        var theme = state.getValue(MineBuildingTheme.PROPERTY);
        return other.getValue(MineBuildingTheme.PROPERTY) == theme
                && (theme != MineBuildingTheme.EARTH_DARK || state.getValue(SLATE).equals(other.getValue(SLATE)));
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        var properties = context.getItemInHand().getOrDefault(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY);
        Integer fixed = properties.get(VARIANT);
        int variant = fixed != null ? fixed : (!context.getLevel().isClientSide && context.getLevel().getRandom().nextInt(4) == 0 ? 1 : 0);
        var floor = context.getLevel().getBlockState(context.getClickedPos().below());
        boolean slate = Boolean.TRUE.equals(properties.get(SLATE)) || (properties.get(SLATE) == null
                && properties.get(MineBuildingTheme.PROPERTY) == null && MineGroundMaterial.DANGEROUS_SHALE.rank(floor) >= 1);
        var theme = slate ? MineBuildingTheme.EARTH_DARK : MineBuildingTheme.forPlacement(context);
        var state = defaultBlockState().setValue(VARIANT, variant).setValue(MineBuildingTheme.PROPERTY, theme).setValue(SLATE, slate);
        return state.setValue(CONNECTIONS, connections(context.getLevel(), context.getClickedPos(), state));
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        ItemStack stack = new ItemStack(this);
        var properties = BlockItemStateProperties.EMPTY.with(VARIANT, state).with(MineBuildingTheme.PROPERTY, state);
        stack.set(DataComponents.BLOCK_STATE, state.getValue(SLATE) ? properties.with(SLATE, state) : properties);
        return stack;
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbor,
                                     LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        return canSurvive(state, level, pos) ? state.setValue(CONNECTIONS, connections(level, pos)) : Blocks.AIR.defaultBlockState();
    }

    // Vanilla's six-axis neighbor update does not reach diagonal tiles.
    private void refreshAround(Level level, BlockPos pos) {
        if (level.isClientSide) return;
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
            BlockPos target = pos.offset(x, 0, z);
            BlockState current = level.getBlockState(target);
            if (!current.is(this)) continue;
            BlockState connected = current.setValue(CONNECTIONS, connections(level, target));
            if (current != connected) level.setBlock(target, connected, 2);
        }
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean moving) {
        super.onPlace(state, level, pos, oldState, moving);
        if (!oldState.is(this) || !sameMaterial(state, oldState)) refreshAround(level, pos);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moving) {
        super.onRemove(state, level, pos, newState, moving);
        if (!newState.is(this)) refreshAround(level, pos);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) { return SHAPE; }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) { return SHAPE; }
}
