package com.stardew.craft.block.decor;

import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BlockItemStateProperties;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.BlockHitResult;

public final class JojaFacadeVentBlock extends FacadePlaqueBlock {
    public static final BooleanProperty DAMAGED = BooleanProperty.create("damaged");

    public JojaFacadeVentBlock() {
        super(Properties.of().mapColor(MapColor.METAL).strength(2.5F).sound(SoundType.METAL).noOcclusion()
                        .pushReaction(PushReaction.BLOCK),
                "stardewcraft:block/facade/joja_facade_vent/body", -8, 0, 11, 24, 16);
        registerDefaultState(defaultBlockState().setValue(DAMAGED, false));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(DAMAGED);
    }

    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!player.isShiftKeyDown() || !player.getMainHandItem().isEmpty() || !player.mayBuild()) return InteractionResult.PASS;
        BlockPos root = findMainPos(level, pos, state);
        if (root == null) return InteractionResult.PASS;
        var cells = placementPositions(root, state.getValue(FACING));
        for (var cell : cells) {
            var existing = level.getBlockState(cell);
            if (!existing.is(this) || !root.equals(findMainPos(level, cell, existing))
                    || !player.mayUseItemAt(cell, hit.getDirection(), ItemStack.EMPTY)) return InteractionResult.FAIL;
        }
        if (!level.isClientSide) {
            boolean damaged = !level.getBlockState(root).getValue(DAMAGED);
            for (var cell : cells) level.setBlock(cell, level.getBlockState(cell).setValue(DAMAGED, damaged), Block.UPDATE_CLIENTS);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    private ItemStack packed(BlockState state) {
        var stack = new ItemStack(this);
        if (state.getValue(DAMAGED)) stack.set(DataComponents.BLOCK_STATE, new BlockItemStateProperties(Map.of("damaged", "true")));
        return stack;
    }
    @Override public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        return packed(state);
    }
    @Override protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        return state.getValue(PART) == Part.MAIN ? List.of(packed(state)) : List.of();
    }
    @Override protected ItemStack extensionRemovalDrop(Level level, BlockPos mainPos) {
        return packed(level.getBlockState(mainPos));
    }
    @Override protected ItemStack extensionRemovalDrop(Level level, BlockPos mainPos, Player player) {
        return extensionRemovalDrop(level, mainPos);
    }
}
