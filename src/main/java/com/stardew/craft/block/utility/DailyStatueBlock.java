package com.stardew.craft.block.utility;

import com.stardew.craft.port.PortItemData;
import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.blockentity.DailyStatueBlockEntity;
import com.stardew.craft.blockentity.ModBlockEntities;
import com.stardew.craft.blockentity.UtilityDropHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import com.stardew.craft.port.net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.VoxelShape;
import javax.annotation.Nullable;

/** The daily reward statues each have a single producer at the base and a selectable head above. */
@SuppressWarnings("null")
public final class DailyStatueBlock extends MapDecorStaticBlock implements EntityBlock {
    private final DailyStatueBlockEntity.Kind kind;

    public DailyStatueBlock(DailyStatueBlockEntity.Kind kind, String model, Properties properties) {
        super(properties, model);
        this.kind = kind;
    }

    public DailyStatueBlockEntity.Kind kind() {
        return kind;
    }

    @Override
    protected VoxelShape shapeForPart(Direction facing, CellOffset offset) {
        return clippedPartShape(facing, offset);
    }

    @Override
    @Nullable
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(PART) == Part.MAIN ? new DailyStatueBlockEntity(pos, state) : null;
    }

    @Override
    @Nullable
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide || state.getValue(PART) != Part.MAIN || type != ModBlockEntities.DAILY_STATUE.get()) return null;
        return (world, pos, current, entity) -> DailyStatueBlockEntity.serverTick(world, pos, current, (DailyStatueBlockEntity) entity);
    }

    @Override
    public BlockState updateShape(BlockState state, Direction side, BlockState neighbor, LevelAccessor level,
                                     BlockPos pos, BlockPos neighborPos) {
        if (!level.isClientSide() && state.getValue(PART) == Part.MAIN && side == Direction.UP && neighbor.isAir()) {
            level.scheduleTick(pos, this, 1);
        }
        return super.updateShape(state, side, neighbor, level, pos, neighborPos);
    }

    /** Old single-cell saves retain their producer. Only free air may receive the missing head. */
    @Override
    public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (state.getValue(PART) == Part.MAIN && level.isEmptyBlock(pos.above())
                && !level.isOutsideBuildHeight(pos.above())
                && !com.stardew.craft.building.runtime.BuildingProtection.deniesReplacement(level, pos.above(), state)) {
            placeExtensions(level, pos, state);
        }
    }

    @Override public void setPlacedBy(Level level, BlockPos pos, BlockState state,
                                      net.minecraft.world.entity.LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (kind == DailyStatueBlockEntity.Kind.PERFECTION && level.getBlockEntity(pos) instanceof DailyStatueBlockEntity statue)
            statue.setRewardOrigin(stack);
    }

    @Override
    public ItemInteractionResult useItemOn(ItemStack held, BlockState state, Level level,
            BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (state.getValue(PART) == Part.EXTENSION) return super.useItemOn(held, state, level, pos, player, hand, hit);
        return level.isClientSide || harvest(level, pos, player)
                ? ItemInteractionResult.sidedSuccess(level.isClientSide)
                : ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    public InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (state.getValue(PART) == Part.EXTENSION) return super.useWithoutItem(state, level, pos, player, hit);
        return level.isClientSide || harvest(level, pos, player) ? InteractionResult.SUCCESS : InteractionResult.PASS;
    }

    private static boolean harvest(Level level, BlockPos pos, Player player) {
        if (!(level.getBlockEntity(pos) instanceof DailyStatueBlockEntity statue)) {
            return false;
        }
        return UtilityDropHelper.tryHarvest(
                level, pos, player, statue::isReady, statue::harvestOne, 0);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
        if (!level.isClientSide && !state.is(next.getBlock()) && !moving && state.getValue(PART) == Part.MAIN) {
            UtilityDropHelper.dropAutomationContents(level, pos);
        }
        super.onRemove(state, level, pos, next, moving);
    }

    private ItemStack statueDrop(@Nullable BlockEntity producer) {
        var drop = new ItemStack(this);
        if (kind == DailyStatueBlockEntity.Kind.PERFECTION && producer instanceof DailyStatueBlockEntity statue)
            statue.copyRewardOrigin(drop);
        return drop;
    }

    @Override
    public java.util.List<ItemStack> getDrops(BlockState state, net.minecraft.world.level.storage.loot.LootParams.Builder params) {
        if (state.getValue(PART) == Part.EXTENSION) return java.util.List.of();
        var producer = params.getOptionalParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.BLOCK_ENTITY);
        return java.util.List.of(statueDrop(producer));
    }

    @Override
    protected ItemStack extensionRemovalDrop(Level level, BlockPos main) {
        return statueDrop(level.getBlockEntity(main));
    }

    @Override
    protected ItemStack extensionRemovalDrop(Level level, BlockPos main, Player player) {
        return player.hasCorrectToolForDrops(level.getBlockState(main)) ? extensionRemovalDrop(level, main) : ItemStack.EMPTY;
    }
}
