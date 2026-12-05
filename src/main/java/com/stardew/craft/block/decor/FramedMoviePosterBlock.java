package com.stardew.craft.block.decor;

import com.stardew.craft.port.PortItemData;
import net.minecraft.core.BlockPos;
import com.stardew.craft.port.net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import com.stardew.craft.port.net.minecraft.world.item.component.BlockItemStateProperties;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.storage.loot.LootParams;

import javax.annotation.Nullable;
import java.util.List;

public final class FramedMoviePosterBlock extends DesertPrizeFurniture {
    public static final int FILMS = 8;
    public static final IntegerProperty FILM = IntegerProperty.create("film", 0, FILMS - 1);

    public FramedMoviePosterBlock() {
        super(Properties.of().noOcclusion().strength(.6F).sound(SoundType.WOOD),
                "stardewcraft:block/cinema/framed_movie_poster/frame_0", 1, 2, 1,
                Mount.WALL, 0, 4, 13, 16, 26, 16);
        registerDefaultState(defaultBlockState().setValue(FILM, 0));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(FILM);
    }

    public static int film(ItemStack stack) {
        Integer film = PortItemData.getOrDefault(stack, DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY).get(FILM);
        return film == null ? 0 : film;
    }

    public ItemStack poster(int film) {
        ItemStack stack = new ItemStack(this);
        if (film != 0) {
            var state = defaultBlockState().setValue(FILM, film);
            PortItemData.set(stack, DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY.with(FILM, state));
        }
        return stack;
    }

    @Override public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        var state = super.getStateForPlacement(context);
        return state == null ? null : state.setValue(FILM, film(context.getItemInHand()));
    }

    @Override public List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        return state.getValue(PART) == Part.MAIN ? List.of(poster(state.getValue(FILM))) : List.of();
    }

    @Override protected ItemStack extensionRemovalDrop(Level level, BlockPos root) {
        return poster(level.getBlockState(root).getValue(FILM));
    }

    @Override public ItemStack getCloneItemStack(net.minecraft.world.level.BlockGetter level, BlockPos pos, BlockState state) {
        return poster(state.getValue(FILM));
    }
}
