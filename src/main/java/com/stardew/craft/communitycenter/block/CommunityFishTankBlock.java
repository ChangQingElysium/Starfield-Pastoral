package com.stardew.craft.communitycenter.block;

import com.stardew.craft.port.PortItemData;
import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.blockentity.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;
import javax.annotation.Nullable;
import java.util.LinkedHashSet;
import java.util.Set;

/** One repaired/ruined tank; twenty-four reserved cells share one owner and one drop. */
public final class CommunityFishTankBlock extends MapDecorStaticBlock implements EntityBlock {
    public static final IntegerProperty CELL = IntegerProperty.create("cell", 0, 23);
    public static final BooleanProperty REPAIRED = BooleanProperty.create("repaired");

    public CommunityFishTankBlock(Properties properties) {
        super(properties, "stardewcraft:block/community_center/fish_tank_repaired_particle", 0, 0, 0, 96, 32, 32);
        registerDefaultState(defaultBlockState().setValue(CELL, 0).setValue(REPAIRED, true));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(CELL, REPAIRED);
    }

    public static BlockPos localOffset(int cell) { return new BlockPos(cell % 6, cell / 12, (cell / 6) % 2); }

    public static BlockPos rotateOffset(BlockPos offset, Direction facing) {
        return switch (facing) {
            case EAST -> new BlockPos(-offset.getZ(), offset.getY(), offset.getX());
            case SOUTH -> new BlockPos(-offset.getX(), offset.getY(), -offset.getZ());
            case WEST -> new BlockPos(offset.getZ(), offset.getY(), -offset.getX());
            default -> offset;
        };
    }

    @Override protected Set<CellOffset> localOccupiedOffsets() {
        Set<CellOffset> cells = new LinkedHashSet<>();
        for (int i = 0; i < 24; i++) cells.add(new CellOffset(i % 6, i / 12, (i / 6) % 2));
        return cells;
    }

    @Override protected BlockState extensionState(BlockState main, BlockPos offset) {
        Direction facing = main.getValue(FACING);
        Direction inverse = facing == Direction.EAST ? Direction.WEST : facing == Direction.WEST ? Direction.EAST : facing;
        BlockPos local = rotateOffset(offset, inverse);
        return main.setValue(PART, Part.EXTENSION).setValue(CELL, local.getX() + 6 * local.getZ() + 12 * local.getY());
    }

    @Override protected @Nullable CellOffset findOffsetForExtension(BlockGetter level, BlockPos pos, BlockState state) {
        if (state.getValue(CELL) == 0) return null;
        BlockPos offset = rotateOffset(localOffset(state.getValue(CELL)), state.getValue(FACING));
        BlockState main = level.getBlockState(pos.subtract(offset));
        return main.is(this) && main.getValue(PART) == Part.MAIN && main.getValue(CELL) == 0
                && main.getValue(FACING) == state.getValue(FACING)
                ? new CellOffset(offset.getX(), offset.getY(), offset.getZ()) : null;
    }

    @Override public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        BlockPos local = localOffset(state.getValue(CELL));
        VoxelShape cell = Shapes.join(canonicalShape().move(-local.getX(), -local.getY(), -local.getZ()), Shapes.block(), BooleanOp.AND);
        return rotateShapeForFacing(cell, state.getValue(FACING));
    }

    @Override protected boolean canPlaceAtFacing(Level level, BlockPos pos, Direction facing, BlockPlaceContext context) {
        for (BlockPos target : placementPositions(pos, facing)) if (!level.hasChunkAt(target)) return false;
        if (!super.canPlaceAtFacing(level, pos, facing, context)) return false;
        BlockState main = defaultBlockState().setValue(FACING, facing);
        for (int i = 0; i < 24; i++) {
            BlockPos offset = rotateOffset(localOffset(i), facing), target = pos.offset(offset);
            if (!level.hasChunkAt(target) || !level.getFluidState(target).isEmpty()
                    || level.getBlockEntity(target) != null) return false;
            if (context.getPlayer() != null && !context.getPlayer().mayUseItemAt(target, context.getClickedFace(), context.getItemInHand())) return false;
            BlockState cell = i == 0 ? main : extensionState(main, offset);
            if (!level.isUnobstructed(cell, target, CollisionContext.empty())) return false;
        }
        return supported(level, pos, facing);
    }

    private static boolean supported(LevelReader level, BlockPos pos, Direction facing) {
        for (int x = 0; x < 6; x++) for (int z = 0; z < 2; z++) {
            BlockPos floor = pos.offset(rotateOffset(new BlockPos(x, 0, z), facing)).below();
            if (!level.getBlockState(floor).isFaceSturdy(level, floor, Direction.UP)) return false;
        }
        return true;
    }

    @Override public boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        BlockPos main = findMainPos(level, pos, state);
        return main != null && supported(level, main, state.getValue(FACING));
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = super.getStateForPlacement(context);
        return state == null ? null : state.setValue(REPAIRED, !(context.getLevel() instanceof net.minecraft.server.level.ServerLevel server)
                || repairedAt(server, context.getClickedPos()));
    }
    public static boolean repairedAt(net.minecraft.server.level.ServerLevel level, BlockPos pos) {
        var owner = CommunityBulletinBoardBlock.owner(level, pos);
        return repairedForOwner(level, owner) && (owner == null ||
                !com.stardew.craft.communitycenter.cutscene.AreaRestoreCutscene.waitingToRestoreArea(level, owner, 2));
    }
    public static boolean repairedForOwner(net.minecraft.server.level.ServerLevel level, @Nullable java.util.UUID owner) {
        return owner == null || com.stardew.craft.communitycenter.state.CommunityCenterSavedData.get(level).isAreaComplete(owner, 2);
    }
    public static boolean fixedTank(net.minecraft.server.level.ServerLevel level, BlockPos main) {
        var owner = CommunityBulletinBoardBlock.owner(level, main);
        return owner != null && com.stardew.craft.interior.PlayerInteriorAllocator.get(level)
                .getCCOrigin(owner).offset(43, 1, 9).equals(main);
    }

    public void refresh(Level level, BlockPos pos, BlockState main) {
        if (!(level instanceof net.minecraft.server.level.ServerLevel server)) return;
        boolean repaired = repairedAt(server, pos);
        if (main.getValue(REPAIRED) != repaired) {
            for (BlockPos cell : placementPositions(pos, main.getValue(FACING))) {
                BlockState state = level.getBlockState(cell);
                if (state.is(this) && pos.equals(findMainPos(level, cell, state)))
                    level.setBlock(cell, state.setValue(REPAIRED, repaired), 3);
            }
        }
        if (repaired && level.getBlockEntity(pos) instanceof CommunityFishTankBlockEntity tank
                && !tank.stocked() && fixedTank(server, pos)) tank.stockOnce();
    }
    @Override public com.stardew.craft.port.net.minecraft.world.ItemInteractionResult useItemOn(net.minecraft.world.item.ItemStack held, BlockState state, Level level, BlockPos pos,
            Player player, net.minecraft.world.InteractionHand hand, BlockHitResult hit) {
        if (hand != net.minecraft.world.InteractionHand.MAIN_HAND) return com.stardew.craft.port.net.minecraft.world.ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        interact(held, state, level, pos, player);
        return com.stardew.craft.port.net.minecraft.world.ItemInteractionResult.sidedSuccess(level.isClientSide);
    }
    @Override public InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        interact(net.minecraft.world.item.ItemStack.EMPTY, state, level, pos, player);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
    private void interact(net.minecraft.world.item.ItemStack held, BlockState state, Level level, BlockPos pos, Player player) {
        if (level.isClientSide || !player.mayBuild()) return;
        BlockPos main = findMainPos(level, pos, state);
        if (main == null || !(level.getBlockEntity(main) instanceof CommunityFishTankBlockEntity tank)) return;
        var owner = CommunityBulletinBoardBlock.owner((net.minecraft.server.level.ServerLevel) level, main);
        if (owner != null && !com.stardew.craft.communitycenter.state.CommunityCenterOwnership.shares(player.getUUID(), owner)) return;
        refresh(level, main, level.getBlockState(main));
        if (!tank.getBlockState().getValue(REPAIRED)) {
            player.displayClientMessage(net.minecraft.network.chat.Component.translatable("stardewcraft.aquarium.ruined"), true);
            player.openMenu(tank);
        } else if (!player.isShiftKeyDown() && com.stardew.craft.aquarium.AquariumRules.kind(held) != com.stardew.craft.aquarium.AquariumRules.Kind.INVALID) {
            if (tank.insert(held) >= 0) {
                com.stardew.craft.port.PortItemStacks.consume(held, 1, player);
                level.playSound(null, main, com.stardew.craft.sound.ModSounds.DROP_ITEM_IN_WATER.get(), SoundSource.BLOCKS, .65f, 1);
            } else player.displayClientMessage(net.minecraft.network.chat.Component.translatable("stardewcraft.aquarium.full"), true);
        } else player.openMenu(tank);
    }
    @Override public java.util.List<net.minecraft.world.item.ItemStack> getDrops(BlockState state, net.minecraft.world.level.storage.loot.LootParams.Builder params) { return java.util.List.of(); }
    @Override protected net.minecraft.world.item.ItemStack extensionRemovalDrop(Level level, BlockPos mainPos) { return net.minecraft.world.item.ItemStack.EMPTY; }
    @Override public void playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        BlockPos main = findMainPos(level, pos, state);
        if (main != null && level.getBlockEntity(main) instanceof CommunityFishTankBlockEntity tank) tank.discardEmptyOnRemoval = player.isCreative();
        super.playerWillDestroy(level, pos, state, player);
    }
    @Override public void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
        if (!state.is(next.getBlock()) && !level.isClientSide && !dropsSuppressed()
                && level.getBlockEntity(pos) instanceof CommunityFishTankBlockEntity tank) {
            if (!tank.discardEmptyOnRemoval || !tank.isEmpty()) {
                var stack = new net.minecraft.world.item.ItemStack(this);
                var data = tank.saveWithoutMetadata();
                data.putString("id", "stardewcraft:community_fish_tank");
                PortItemData.set(stack, com.stardew.craft.port.net.minecraft.core.component.DataComponents.BLOCK_ENTITY_DATA, com.stardew.craft.port.net.minecraft.world.item.component.CustomData.of(data));
                Block.popResource(level, pos, stack);
            }
        }
        super.onRemove(state, level, pos, next, moving);
    }
    @Override public RenderShape getRenderShape(BlockState state) { return RenderShape.ENTITYBLOCK_ANIMATED; }
    @Override public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(PART) == Part.MAIN ? new CommunityFishTankBlockEntity(pos, state) : null;
    }
    @Override public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide || type != ModBlockEntities.COMMUNITY_FISH_TANK.get() ? null : (world, pos, blockState, entity) -> {
            if (world.getGameTime() % 20 == 0) refresh(world, pos, blockState);
        };
    }
}
