package com.stardew.craft.block.utility;

import com.stardew.craft.block.shape.ModelVoxelShapeCache;
import com.stardew.craft.blockentity.EnricherBlockEntity;
import com.stardew.craft.manager.SprinklerManager;
import com.stardew.craft.core.ModMiningDimensions;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.sound.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import com.stardew.craft.port.net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.PickaxeItem;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.core.particles.ParticleTypes;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import net.minecraft.world.InteractionResult;
import com.stardew.craft.port.PortBlockInteraction;

public class SprinklerBlock extends Block implements net.minecraft.world.level.block.EntityBlock, PortBlockInteraction {
    private static final VoxelShape SHAPE_BASIC = ModelVoxelShapeCache.shape("stardewcraft:block/utility/sprinkler");
    private static final VoxelShape SHAPE_QUALITY = ModelVoxelShapeCache.shape("stardewcraft:block/utility/quality_sprinkler");
    private static final VoxelShape SHAPE_IRIDIUM = ModelVoxelShapeCache.shape("stardewcraft:block/utility/iridium_sprinkler");

    public static final BooleanProperty ENRICHER = BooleanProperty.create("enricher");
    public static final BooleanProperty PRESSURE_NOZZLE = BooleanProperty.create("pressure_nozzle");

    private final SprinklerTier tier;
    private final VoxelShape fittedShape;
    private final VoxelShape hopperShape;

    public SprinklerBlock(SprinklerTier tier, @SuppressWarnings("null") Properties properties) {
        super(Objects.requireNonNull(properties, "properties"));
        this.tier = tier;
        double y = tier == SprinklerTier.BASIC ? 8.25 : 9.25;
        this.fittedShape = Shapes.or(getTierShape(),
                Block.box(4.5, y - 3.5, -1, 11.5, y + 3.5, 2),
                Block.box(4.5, y - 3.5, 14, 11.5, y + 3.5, 17),
                Block.box(-1, y - 3.5, 4.5, 2, y + 3.5, 11.5),
                Block.box(14, y - 3.5, 4.5, 17, y + 3.5, 11.5));
        this.hopperShape = Shapes.or(getTierShape(), Block.box(4, y, 6, 12, y + 4, 10),
                Block.box(5, y + 4, 5, 11, y + 8, 11));
        registerDefaultState(stateDefinition.any().setValue(PRESSURE_NOZZLE, false).setValue(ENRICHER, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(PRESSURE_NOZZLE, ENRICHER);
    }

    // PORT(1.20.1): replay the 1.21 useItemOn/useWithoutItem dispatch.
    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        return PortBlockInteraction.dispatch(this, state, level, pos, player, hand, hit);
    }

    @Override
    public ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                               Player player, InteractionHand hand, BlockHitResult hit) {
        boolean hopper = stack.is(ModItems.ENRICHER.get());
        if (!hopper && !stack.is(ModItems.PRESSURE_NOZZLE.get())) {
            if (state.getValue(ENRICHER)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
            return PortBlockInteraction.super.useItemOn(stack, state, level, pos, player, hand, hit);
        }
        if (state.getValue(PRESSURE_NOZZLE) || state.getValue(ENRICHER) || !player.mayBuild()) return ItemInteractionResult.FAIL;
        if (level.dimension() == ModMiningDimensions.STARDEW_MINING
                || hopper && level instanceof ServerLevel server
                && level.dimension() == com.stardew.craft.core.ModDimensions.STARDEW_VALLEY
                && com.stardew.craft.gingerisland.VolcanoPassages.room(server, pos)) {
            if (!level.isClientSide) player.displayClientMessage(Component.translatable("stardewcraft.sprinkler.unsuitable_location"), true);
            return ItemInteractionResult.FAIL;
        }
        if (!level.isClientSide && level.setBlockAndUpdate(pos, state.setValue(hopper ? ENRICHER : PRESSURE_NOZZLE, true))) {
            com.stardew.craft.port.PortItemStacks.consume(stack, 1, player);
            level.playSound(null, pos, ModSounds.AXCHOP.get(), SoundSource.BLOCKS, 1F, 1F);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public net.minecraft.world.level.block.entity.BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(ENRICHER) ? new EnricherBlockEntity(pos, state) : null;
    }

    @Override
    public net.minecraft.world.InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                                                    Player player, BlockHitResult hit) {
        if (!state.getValue(ENRICHER)) return PortBlockInteraction.super.useWithoutItem(state, level, pos, player, hit);
        if (player instanceof net.minecraft.server.level.ServerPlayer visitor
                && level.getBlockEntity(pos) instanceof EnricherBlockEntity hopper && !hopper.inUse()) {
            visitor.openMenu(hopper);
        }
        return net.minecraft.world.InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public boolean onDestroyedByPlayer(BlockState state, Level level, BlockPos pos, Player player,
                                       boolean willHarvest, FluidState fluid) {
        if ((state.getValue(PRESSURE_NOZZLE) || state.getValue(ENRICHER)) && (player.getMainHandItem().getItem() instanceof PickaxeItem
                || player.getMainHandItem().getItem() instanceof AxeItem)) {
            if (!level.isClientSide && level.setBlockAndUpdate(pos, state.setValue(state.getValue(ENRICHER) ? ENRICHER : PRESSURE_NOZZLE, false))) {
                if (!player.isCreative()) popResource(level, pos, new ItemStack(state.getValue(ENRICHER) ? ModItems.ENRICHER.get() : ModItems.PRESSURE_NOZZLE.get()));
                level.playSound(null, pos, ModSounds.HAMMER.get(), SoundSource.BLOCKS, 1F, 1F);
            }
            return false;
        }
        return super.onDestroyedByPlayer(state, level, pos, player, willHarvest, fluid);
    }

    @Override
    public BlockState getStateForPlacement(net.minecraft.world.item.context.BlockPlaceContext context) {
        return com.stardew.craft.block.terrain.TerrainSoils.sandy(
                context.getLevel().getBlockState(context.getClickedPos().below()))
                ? null : super.getStateForPlacement(context);
    }

    public SprinklerTier getTier() {
        return tier;
    }

    @Override
    @SuppressWarnings("null")
    public void onPlace(@SuppressWarnings("null") BlockState state, @SuppressWarnings("null") Level level,
                           @SuppressWarnings("null") BlockPos pos, @SuppressWarnings("null") BlockState oldState, boolean isMoving) {
        if (!state.is(oldState.getBlock())) {
            if (level instanceof ServerLevel serverLevel) {
                SprinklerManager.get(serverLevel).addSprinkler(serverLevel, pos);
            }
        }
        super.onPlace(state, level, pos, oldState, isMoving);
    }

    @Override
    @SuppressWarnings("null")
    public void onRemove(@SuppressWarnings("null") BlockState state, @SuppressWarnings("null") Level level,
                            @SuppressWarnings("null") BlockPos pos, @SuppressWarnings("null") BlockState newState, boolean isMoving) {
        if (state.getValue(ENRICHER) && (!newState.is(this) || !newState.getValue(ENRICHER))
                && level instanceof ServerLevel server && level.getBlockEntity(pos) instanceof EnricherBlockEntity hopper) {
            hopper.emptyIntoWorld(server);
            level.removeBlockEntity(pos);
        }
        if (!state.is(newState.getBlock())) {
            if (level instanceof ServerLevel serverLevel) {
                SprinklerManager.get(serverLevel).removeSprinkler(serverLevel, pos);
            }
        }
        super.onRemove(state, level, pos, newState, isMoving);
    }

    @SuppressWarnings("null")
    @Override
    public List<ItemStack> getDrops(@SuppressWarnings("null") BlockState state,
                                       @SuppressWarnings("null") LootParams.Builder params) {
        if (state.getValue(ENRICHER)) return List.of(new ItemStack(this), new ItemStack(ModItems.ENRICHER.get()));
        return state.getValue(PRESSURE_NOZZLE)
                ? List.of(new ItemStack(this), new ItemStack(ModItems.PRESSURE_NOZZLE.get()))
                : List.of(new ItemStack(this));
    }

    @Override
    public VoxelShape getShape(@SuppressWarnings("null") BlockState state, @SuppressWarnings("null") BlockGetter level,
                               @SuppressWarnings("null") BlockPos pos, @SuppressWarnings("null") CollisionContext context) {
        return state.getValue(ENRICHER) ? hopperShape : state.getValue(PRESSURE_NOZZLE) ? fittedShape : getTierShape();
    }

    @Override
    public VoxelShape getCollisionShape(@SuppressWarnings("null") BlockState state, @SuppressWarnings("null") BlockGetter level,
                                        @SuppressWarnings("null") BlockPos pos, @SuppressWarnings("null") CollisionContext context) {
        return state.getValue(ENRICHER) ? hopperShape : state.getValue(PRESSURE_NOZZLE) ? fittedShape : getTierShape();
    }

    private VoxelShape getTierShape() {
        return switch (tier) {
            case BASIC -> SHAPE_BASIC;
            case QUALITY -> SHAPE_QUALITY;
            case IRIDIUM -> SHAPE_IRIDIUM;
        };
    }

    public static List<BlockPos> getWateredPositions(BlockPos center, SprinklerTier tier) {
        return getWateredPositions(center, tier, false);
    }

    public static List<BlockPos> getWateredPositions(BlockPos center, SprinklerTier tier, boolean nozzle) {
        BlockPos base = center.below();
        List<BlockPos> positions = new ArrayList<>();
        int radius = switch (tier) {
            case BASIC -> 0;
            case QUALITY -> 1;
            case IRIDIUM -> 2;
        };
        if (nozzle) radius++;
        if (radius == 0) {
            positions.add(base.north());
            positions.add(base.south());
            positions.add(base.west());
            positions.add(base.east());
        } else {
            addSquare(base, radius, positions);
        }
        return positions;
    }

    private static void addSquare(BlockPos center, int radius, List<BlockPos> positions) {
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                if (dx == 0 && dz == 0) {
                    continue;
                }
                positions.add(center.offset(dx, 0, dz));
            }
        }
    }

    @SuppressWarnings("null")
    public static void waterNow(ServerLevel level, BlockPos sprinklerPos, SprinklerTier tier) {
        waterNow(level, sprinklerPos, tier, true);
    }

    /**
     * 浇水。withEffects=false 时跳过粒子和音效（用于日结算，无人可见）。
     */
    @SuppressWarnings("null")
    public static void waterNow(ServerLevel level, BlockPos sprinklerPos, SprinklerTier tier, boolean withEffects) {
        boolean islandField = com.stardew.craft.gingerisland.IslandFarmField.soil(level, sprinklerPos.below());
        boolean nozzle = level.getBlockState(sprinklerPos).getOptionalValue(PRESSURE_NOZZLE).orElse(false);
        // A square spray also reaches the soil directly under its stand.
        if ((tier != SprinklerTier.BASIC || nozzle)
                && !com.stardew.craft.block.terrain.TerrainSoils.blocksSprinklers(level.getBlockState(sprinklerPos.below()))) {
            waterTile(level, sprinklerPos.below());
        }
        for (BlockPos target : getWateredPositions(sprinklerPos, tier, nozzle)) {
            if (islandField && !com.stardew.craft.gingerisland.IslandFarmField.soil(level, target)) continue;
            if (com.stardew.craft.block.terrain.TerrainSoils.blocksSprinklers(level.getBlockState(target))) continue;
            waterTile(level, target);
            if (withEffects) {
                spawnWaterParticles(level, target);
            }
        }
        if (withEffects) {
            level.playSound(null, sprinklerPos, net.minecraft.sounds.SoundEvents.GENERIC_SPLASH,
                    net.minecraft.sounds.SoundSource.PLAYERS, 0.5f, 1.5f);
        }
    }

    @SuppressWarnings("null")
    private static void waterTile(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof FarmBlock)) {
            return;
        }
        int moisture = state.getValue(FarmBlock.MOISTURE);
        if (moisture < 7) {
            level.setBlock(pos, state.setValue(FarmBlock.MOISTURE, 7), 3);
        }
    }

    @SuppressWarnings("null")
    private static void spawnWaterParticles(ServerLevel level, BlockPos pos) {
        double x = pos.getX() + 0.5;
        double y = pos.getY() + 0.8;
        double z = pos.getZ() + 0.5;
        level.sendParticles(ParticleTypes.SPLASH, x, y, z, 5, 0.25, 0.1, 0.25, 0.01);
        level.sendParticles(ParticleTypes.FALLING_WATER, x, y + 0.1, z, 3, 0.2, 0.05, 0.2, 0.01);
    }
}
