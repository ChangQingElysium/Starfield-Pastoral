package com.stardew.craft.block.decor;

import com.stardew.craft.blockentity.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class FestoonPostBlock extends MapDecorStaticBlock implements EntityBlock, SimpleWaterloggedBlock {
    public static final int MAX_SPAN = 9;
    public static final IntegerProperty SECTION = IntegerProperty.create("section", 0, 6);
    private static final int WIRE_HEIGHT = 5;
    private static final VoxelShape SHAFT = Block.box(5, 0, 5, 11, 16, 11);
    private static final VoxelShape HEAD = Block.box(5, 0, 5, 11, 4, 11);

    public FestoonPostBlock(Properties properties) {
        super(properties, "stardewcraft:block/festoon_post/shaft", 5, 0, 5, 11, 100, 11);
        registerDefaultState(defaultBlockState().setValue(SECTION, 0).setValue(BlockStateProperties.WATERLOGGED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(SECTION, BlockStateProperties.WATERLOGGED);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = super.getStateForPlacement(context);
        if (state == null) return null;
        return withWater(state, context.getLevel(), context.getClickedPos());
    }

    private static BlockState withWater(BlockState state, Level level, BlockPos pos) {
        return state.setValue(BlockStateProperties.WATERLOGGED, level.getFluidState(pos).getType() == Fluids.WATER);
    }

    @Override
    protected BlockState extensionStateAt(Level level, BlockPos pos, BlockState main, BlockPos offset) {
        return withWater(super.extensionState(main, offset).setValue(SECTION, offset.getY()), level, pos);
    }

    @Override
    protected CellOffset findOffsetForExtension(BlockGetter level, BlockPos pos, BlockState state) {
        int height = state.getValue(SECTION);
        if (height == 0) return null;
        BlockState root = level.getBlockState(pos.below(height));
        return root.is(this) && root.getValue(PART) == Part.MAIN ? new CellOffset(0, height, 0) : null;
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        if (state.getValue(PART) == Part.EXTENSION) return super.canSurvive(state, level, pos);
        return level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP);
    }

    @Override
    protected FluidState getFluidState(BlockState state) {
        return state.getValue(BlockStateProperties.WATERLOGGED) ? Fluids.WATER.getSource(false) : super.getFluidState(state);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction side, BlockState neighbor, LevelAccessor level,
                                     BlockPos pos, BlockPos neighborPos) {
        if (state.getValue(BlockStateProperties.WATERLOGGED)) level.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
        return state.canSurvive(level, pos) ? state : state.getFluidState().createLegacyBlock();
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(SECTION) == 6 ? HEAD : SHAFT;
    }

    /** Read only loaded blocks. The sagging cord and globes never occupy a world cell. */
    public static int span(Level level, BlockPos origin, Direction direction) {
        for (int distance = 1; distance <= MAX_SPAN; distance++) {
            BlockPos candidate = origin.relative(direction, distance);
            if (!level.hasChunkAt(candidate)) break;
            BlockState state = level.getBlockState(candidate);
            if (state.getBlock() instanceof FestoonPostBlock && state.getValue(PART) == Part.MAIN) {
                for (int cell = 1; cell < distance; cell++) {
                    // Same tie height and parabolic sag as the native cord mesh.
                    double width = 16 * distance - 6;
                    double t = (16 * cell - 3) / width;
                    int wireY = 88 - (int) Math.round(width * .073 * 4 * t * (1 - t));
                    BlockPos wire = origin.relative(direction, cell).above(wireY / 16);
                    if (level.getBlockState(wire).isCollisionShapeFullBlock(level, wire)) return 0;
                }
                return distance;
            }
        }
        return 0;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(PART) == Part.MAIN ? new Anchor(pos, state) : null;
    }

    @Override
    public boolean hasDynamicLightEmission(BlockState state) {
        return state.getValue(SECTION) == WIRE_HEIGHT;
    }

    @Override
    public int getLightEmission(BlockState state, BlockGetter level, BlockPos pos) {
        if (state.getValue(SECTION) != WIRE_HEIGHT) return 0;
        var lights = level.getAuxLightManager(pos);
        return lights == null ? 0 : lights.getLightAt(pos);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState replacement, boolean moving) {
        if (state.getValue(SECTION) == WIRE_HEIGHT
                && (!replacement.is(this) || replacement.getValue(SECTION) != WIRE_HEIGHT)) {
            var lights = level.getAuxLightManager(pos);
            if (lights != null) lights.removeLightAt(pos);
        }
        super.onRemove(state, level, pos, replacement, moving);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide || type != ModBlockEntities.DESERT_FESTOON_POST.get()) return null;
        return (world, pos, root, entity) -> {
            if ((world.getGameTime() + pos.asLong()) % 20 != 0) return;
            BlockPos tie = pos.above(WIRE_HEIGHT);
            BlockState section = world.getBlockState(tie);
            if (!section.is(this) || section.getValue(SECTION) != WIRE_HEIGHT) return;
            boolean connected = false;
            for (Direction direction : Direction.Plane.HORIZONTAL) {
                if (span(world, pos, direction) != 0) {
                    connected = true;
                    break;
                }
            }
            var lights = world.getAuxLightManager(tie);
            int emission = connected ? 15 : 0;
            if (lights != null && lights.getLightAt(tie) != emission) lights.setLightAt(tie, emission);
        };
    }

    public static final class Anchor extends BlockEntity {
        public Anchor(BlockPos pos, BlockState state) {
            super(ModBlockEntities.DESERT_FESTOON_POST.get(), pos, state);
        }
    }
}
