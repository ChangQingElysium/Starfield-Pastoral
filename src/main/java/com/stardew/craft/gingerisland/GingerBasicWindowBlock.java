package com.stardew.craft.gingerisland;

import com.stardew.craft.port.PortItemData;
import com.stardew.craft.block.decor.DaylightWindow;
import com.stardew.craft.block.decor.PaintedFurniture;
import com.stardew.craft.farm.HouseholdFurniture;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import com.stardew.craft.port.net.minecraft.world.item.component.BlockItemStateProperties;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.storage.loot.LootParams;

import static com.stardew.craft.block.utility.UpholsteredChairBlock.UPHOLSTERY;

/** The same basic window is used both in island structure templates and as player furniture. */
final class GingerBasicWindowBlock extends GingerIslandStateDecorBlock implements PaintedFurniture {
    // Legacy windows and structure installs retain their authored support arrangements.
    private static final BooleanProperty WALL_MOUNTED = BooleanProperty.create("wall_mounted");

    GingerBasicWindowBlock(Properties properties, GingerIslandAssets.BlockAsset asset) {
        super(properties, asset);
        registerDefaultState(defaultBlockState().setValue(NIGHT, false).setValue(WALL_MOUNTED, false).setValue(UPHOLSTERY, 0));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(NIGHT, WALL_MOUNTED, UPHOLSTERY);
    }

    @Override public BlockItemStateProperties itemState(ItemStack stack) {
        var finish = PortItemData.getOrDefault(stack, com.stardew.craft.port.net.minecraft.core.component.DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY).get(UPHOLSTERY);
        return finish == null ? BlockItemStateProperties.EMPTY : BlockItemStateProperties.EMPTY.with(UPHOLSTERY, finish);
    }

    @Override @Nullable public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction face = context.getClickedFace();
        if (!face.getAxis().isHorizontal()) return null;
        var level = context.getLevel();
        var pos = context.getClickedPos();
        if (!canPlaceAtFacing(level, pos, face, context) || !hasBacking(level, pos, face)) return null;
        for (var cell : placementPositions(pos, face)) {
            if (!level.getFluidState(cell).isEmpty()) return null;
        }
        var state = defaultBlockState().setValue(FACING, face).setValue(WALL_MOUNTED, true);
        if (level instanceof ServerLevel server) state = state.setValue(NIGHT, DaylightWindow.dark(server, pos));
        return itemState(context.getItemInHand()).apply(state);
    }

    private boolean hasBacking(LevelReader level, BlockPos root, Direction facing) {
        for (var cell : placementPositions(root, facing)) {
            var back = cell.relative(facing.getOpposite());
            if (!level.getBlockState(back).isFaceSturdy(level, back, facing)) return false;
        }
        return true;
    }

    @Override public boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        if (!super.canSurvive(state, level, pos)) return false;
        if (!state.getValue(WALL_MOUNTED)) return true;
        var root = state.getValue(PART) == Part.MAIN ? pos : findMainPos(level, pos, state);
        return root != null && hasBacking(level, root, state.getValue(FACING));
    }

    @Override public void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moved) {
        super.onPlace(state, level, pos, old, moved);
        if (!old.is(this) && level instanceof ServerLevel server) {
            level.scheduleTick(pos, this, 1);
            if (state.getValue(PART) == Part.MAIN && state.getValue(WALL_MOUNTED)) HouseholdFurniture.windowPlaced(server, pos);
        }
    }

    @Override public void onRemove(BlockState state, Level level, BlockPos pos, BlockState after, boolean moved) {
        if (!after.is(this) && state.getValue(PART) == Part.MAIN && state.getValue(WALL_MOUNTED) && level instanceof ServerLevel server)
            HouseholdFurniture.windowRemoved(server, pos);
        super.onRemove(state, level, pos, after, moved);
    }

    @Override public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        DaylightWindow.refresh(level, pos, state);
    }

    @Override public ItemStack getCloneItemStack(net.minecraft.world.level.BlockGetter level, BlockPos pos, BlockState state) { return packed(state); }

    @Override public List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        return state.getValue(PART) == Part.MAIN ? List.of(packed(state)) : List.of();
    }
}
