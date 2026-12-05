package com.stardew.craft.block.decor;

import com.stardew.craft.sound.ModSounds;
import com.stardew.craft.weather.ModParticles;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.InteractionHand;
import com.stardew.craft.port.PortBlockInteraction;

import static com.stardew.craft.block.utility.UpholsteredChairBlock.UPHOLSTERY;

public final class CatalogueCauldronBlock extends CauldronShellBlock implements PaintedFurniture, PortBlockInteraction {
    public static final BooleanProperty BUBBLING = BooleanProperty.create("bubbling");

    public CatalogueCauldronBlock(Properties properties) {
        super(properties, "stardewcraft:block/catalogue_cauldron/original_0");
        registerDefaultState(defaultBlockState().setValue(UPHOLSTERY, 0).setValue(BUBBLING, false));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(UPHOLSTERY, BUBBLING);
    }

    @Override protected CellOffset findOffsetForExtension(BlockGetter level, BlockPos pos, BlockState state) {
        int i = state.getValue(CELL);
        if (i == 0) return null;
        Direction facing = state.getValue(FACING);
        var offset = new CellOffset(i % 2, i / 4, i / 2 % 2).rotateY(facing);
        var root = level.getBlockState(pos.offset(-offset.dx(), -offset.dy(), -offset.dz()));
        return root.is(this) && root.getValue(PART) == Part.MAIN && root.getValue(FACING) == facing ? offset : null;
    }

    private static boolean supported(LevelReader level, BlockPos pos) {
        var floor = pos.below();
        return level.getBlockState(floor).isFaceSturdy(level, floor, Direction.UP);
    }

    @Override protected boolean canPlaceAtFacing(Level level, BlockPos pos, Direction facing, BlockPlaceContext context) {
        if (!super.canPlaceAtFacing(level, pos, facing, context)) return false;
        for (var cell : placementPositions(pos, facing)) {
            if (!level.getFluidState(cell).isEmpty() || (cell.getY() == pos.getY() && !supported(level, cell))) return false;
        }
        return true;
    }

    @Override public boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return super.canSurvive(state, level, pos) && (state.getValue(CELL) >= 4 || supported(level, pos));
    }

    // PORT(1.20.1): replay the 1.21 useItemOn/useWithoutItem dispatch.
    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        return PortBlockInteraction.dispatch(this, state, level, pos, player, hand, hit);
    }

    @Override public InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                                         Player player, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        var root = findMainPos(level, pos, state);
        if (!(player instanceof ServerPlayer sp) || root == null || !canPaintFurniture(sp, root)) return InteractionResult.FAIL;
        Direction facing = state.getValue(FACING);
        boolean on = !state.getValue(BUBBLING);
        for (var cell : placementPositions(root, facing)) {
            level.setBlock(cell, level.getBlockState(cell).setValue(BUBBLING, on), Block.UPDATE_CLIENTS);
        }
        if (on) {
            level.playSound(null, root, ModSounds.FIREBALL.get(), SoundSource.BLOCKS, 1, 1);
            level.playSound(null, root, ModSounds.BUBBLES.get(), SoundSource.BLOCKS, 1, 1);
            for (int i = 0; i <= 12; i++) bubble(sp.serverLevel(), root, facing, 0.5 + i * 0.2);
            level.scheduleTick(root, this, 10);
        }
        return InteractionResult.CONSUME;
    }

    @Override public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (state.getValue(PART) != Part.MAIN || !state.getValue(BUBBLING)) return;
        bubble(level, pos, state.getValue(FACING), 0.5);
        level.scheduleTick(pos, this, 10);
    }

    private void bubble(ServerLevel level, BlockPos root, Direction facing, double speed) {
        var diagonal = root.relative(facing.getClockWise()).relative(facing.getOpposite());
        double x = (root.getX() + diagonal.getX() + 1) * 0.5 + level.random.nextDouble() * 0.5 - 0.25;
        double z = (root.getZ() + diagonal.getZ() + 1) * 0.5 + level.random.nextDouble() * 0.5 - 0.25;
        level.sendParticles(ModParticles.CATALOGUE_CAULDRON_BUBBLE.get(), x, root.getY() + 0.96, z, 0, 0, speed, 0, 1);
    }

    @Override public ItemStack getCloneItemStack(BlockGetter level, BlockPos pos, BlockState state) { return packed(state); }

    @Override public List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        return state.getValue(PART) == Part.MAIN ? List.of(packed(state)) : List.of();
    }

    @Override protected ItemStack extensionRemovalDrop(Level level, BlockPos root) { return packed(level.getBlockState(root)); }
}
