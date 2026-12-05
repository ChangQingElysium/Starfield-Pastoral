package com.stardew.craft.block.utility;

import com.stardew.craft.blockentity.DecorBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.storage.loot.LootParams;

import javax.annotation.Nullable;
import java.util.List;

@SuppressWarnings("null")
public class FlooringBlock extends Block implements EntityBlock {
    // 0–64 are the public decoration styles. Fixed scene finishes use the same block.
    public static final int CINEMA_COMMUNITY = 65;
    public static final int CINEMA_JOJA = 66;
    // 67–68 are alternate runner squares, 69–70 its threshold and rounded end.
    public static final int COMMUNITY_RUG = 71;
    public static final int JOJA_RUG = 78;
    private static final int LAST_SCENE_STYLE = JOJA_RUG + 6;
    public static final IntegerProperty STYLE = IntegerProperty.create("style", 0, LAST_SCENE_STYLE);
    public static final IntegerProperty PART = IntegerProperty.create("part", 0, 3);

    public FlooringBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(STYLE, 0).setValue(PART, 0));
    }

    public static boolean isSceneFloor(BlockState state) {
        return state.getBlock() instanceof FlooringBlock && state.getValue(STYLE) >= CINEMA_COMMUNITY;
    }

    public static boolean isDecoratable(BlockState state) {
        return state.getBlock() instanceof FlooringBlock && !isSceneFloor(state);
    }

    @Override
    public ItemStack getCloneItemStack(BlockGetter level, BlockPos pos, BlockState state) {
        return isSceneFloor(state) ? ItemStack.EMPTY : super.getCloneItemStack(level, pos, state);
    }

    @Override
    public float getDestroyProgress(BlockState state, Player player, BlockGetter level, BlockPos pos) {
        return isSceneFloor(state) ? 0 : super.getDestroyProgress(state, player, level, pos);
    }

    @Override
    public List<ItemStack> getDrops(@SuppressWarnings("null") BlockState state, @SuppressWarnings("null") LootParams.Builder params) {
        return isSceneFloor(state) ? List.of() : List.of(new ItemStack(this));
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(@SuppressWarnings("null") BlockPos pos, @SuppressWarnings("null") BlockState state) {
        return isSceneFloor(state) ? null : new DecorBlockEntity(pos, state);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(STYLE, PART);
    }
}
