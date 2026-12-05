package com.stardew.craft.block.decor;

import com.stardew.craft.port.PortItemData;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import com.stardew.craft.port.net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import com.stardew.craft.port.net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import com.stardew.craft.port.net.minecraft.world.item.component.BlockItemStateProperties;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.phys.BlockHitResult;
import com.stardew.craft.item.ModItems;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.storage.loot.LootParams;

/** A single-cell tabletop toy. Style order follows furniture IDs 1760 through 1763. */
public final class SmallJunimoPlushBlock extends MapDecorStaticBlock {
    public static final int STYLES = 4;
    public static final IntegerProperty STYLE = IntegerProperty.create("style", 0, STYLES - 1);

    public SmallJunimoPlushBlock() {
        super(Properties.of().mapColor(MapColor.WOOL).sound(SoundType.WOOL).noOcclusion().strength(.3f, .5f),
                "stardewcraft:block/cinema/small_junimo_plush/shape");
        registerDefaultState(defaultBlockState().setValue(STYLE, 0));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(STYLE);
    }

    @Override
    public ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        if (!stack.is(ModItems.PAINTBRUSH.get())) return super.useItemOn(stack, state, level, pos, player, hand, hit);
        if (player instanceof ServerPlayer painter) {
            if (!canPaintFurniture(painter, pos)) return ItemInteractionResult.FAIL;
            level.setBlock(pos, state.cycle(STYLE), Block.UPDATE_CLIENTS);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    public static int style(ItemStack stack) {
        Integer style = PortItemData.getOrDefault(stack, DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY).get(STYLE);
        return style == null ? 0 : style;
    }

    public ItemStack toy(int style) {
        var stack = new ItemStack(this);
        if (style != 0) {
            PortItemData.set(stack, DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY.with(STYLE, defaultBlockState().setValue(STYLE, style)));
        }
        return stack;
    }

    @Override public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        var state = super.getStateForPlacement(context);
        return state == null ? null : state.setValue(STYLE, style(context.getItemInHand()));
    }

    @Override public List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        return state.getValue(PART) == Part.MAIN ? List.of(toy(state.getValue(STYLE))) : List.of();
    }

    @Override public ItemStack getCloneItemStack(net.minecraft.world.level.BlockGetter level, BlockPos pos, BlockState state) {
        return toy(state.getValue(STYLE));
    }
}
