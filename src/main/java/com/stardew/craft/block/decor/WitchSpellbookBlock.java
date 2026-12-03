package com.stardew.craft.block.decor;

import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.network.ObjectDialogueService;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.BlockHitResult;

public final class WitchSpellbookBlock extends MapDecorStaticBlock {
    private static final BlockPos SITE = new BlockPos(45, 40, -247);

    public WitchSpellbookBlock(Properties properties) {
        super(properties, "stardewcraft:block/witch_hut/spellbook/book", 3, 0, 1, 14, 4, 15);
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player.isSpectator()) return InteractionResult.PASS;
        if (player instanceof ServerPlayer reader) ObjectDialogueService.show(reader, "stardewcraft.witch_hut.spellbook");
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) { return List.of(); }

    public void installAtHut(ServerLevel level) {
        if (!level.hasChunkAt(SITE)) return;
        var old = level.getBlockState(SITE);
        if (old.is(ModBlocks.BOOK_STACK_2.get()) && old.getValue(PART) == Part.MAIN
                && old.getValue(FACING) == Direction.SOUTH && level.getBlockState(SITE.below()).is(Blocks.SPRUCE_PLANKS)) {
            level.setBlockAndUpdate(SITE, defaultBlockState().setValue(FACING, Direction.SOUTH));
        }
    }
}
