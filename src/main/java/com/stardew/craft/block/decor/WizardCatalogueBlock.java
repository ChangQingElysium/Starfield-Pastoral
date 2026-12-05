package com.stardew.craft.block.decor;

import com.stardew.craft.core.ModTags;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.BlockHitResult;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.storage.loot.LootParams;

import static com.stardew.craft.block.utility.UpholsteredChairBlock.UPHOLSTERY;

/** The lectern takes paint. The bound catalogue keeps its original colours. */
public final class WizardCatalogueBlock extends FurnitureCatalogueBlock implements PaintedFurniture {
    public WizardCatalogueBlock(Properties properties) {
        super(properties, "stardewcraft:block/wizard_catalogue", ModTags.Items.WIZARD_CATALOGUE);
        registerDefaultState(defaultBlockState().setValue(UPHOLSTERY, 0));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(UPHOLSTERY);
    }

    // Older saves have only the tabletop book. Never replace anything above it.
    private void restoreUpperCell(Level level, BlockPos pos, BlockState state, Player player) {
        if (player instanceof ServerPlayer sp && state.getValue(PART) == Part.MAIN
                && level.isEmptyBlock(pos.above()) && sp.mayBuild()
                && com.stardew.craft.event.FarmAreaProtectionEvents.canModifyDecorationAt(sp, sp.serverLevel(), pos)
                && com.stardew.craft.event.FarmAreaProtectionEvents.canModifyDecorationAt(sp, sp.serverLevel(), pos.above())) {
            placeExtensions(level, pos, state);
        }
    }

    @Override public InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                                        Player player, BlockHitResult hit) {
        restoreUpperCell(level, pos, state, player);
        return super.useWithoutItem(state, level, pos, player, hit);
    }

    @Override public InteractionResult openPalette(Level level, BlockPos pos, BlockState state, Player player) {
        restoreUpperCell(level, pos, state, player);
        return PaintedFurniture.super.openPalette(level, pos, state, player);
    }

    @Override public ItemStack getCloneItemStack(net.minecraft.world.level.BlockGetter level, BlockPos pos, BlockState state) {
        return packed(state);
    }

    @Override public List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        return state.getValue(PART) == Part.MAIN ? List.of(packed(state)) : List.of();
    }

    @Override protected ItemStack extensionRemovalDrop(Level level, BlockPos mainPos) {
        return packed(level.getBlockState(mainPos));
    }
}
