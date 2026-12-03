package com.stardew.craft.festival.fair;

import com.stardew.craft.block.festival.FestivalPartsPropBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;

/** The festival overlay owns the six model sections of each barbecue. */
public final class FairBarbecueBlock extends FestivalPartsPropBlock {
    public FairBarbecueBlock() {
        super(Properties.of().strength(-1, 3600000).noOcclusion().noLootTable()
                .sound(SoundType.METAL).pushReaction(PushReaction.BLOCK), new double[][][]{
                section(.5, 0, 1, 16, 16, 16), section(0, 0, 1, 15.5, 16, 16),
                section(.5, 0, 0, 16, 16, 14), section(0, 0, 0, 15.5, 16, 14),
                section(.5, 0, 1, 16, 13, 8), section(0, 0, 1, 15.5, 13, 8)});
    }

    private static double[][] section(double... bounds) {
        return new double[][]{bounds, bounds};
    }

    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer guest) FairGrillMeal.serve(guest);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                                        Player player, InteractionHand hand, BlockHitResult hit) {
        if (player instanceof ServerPlayer guest) FairGrillMeal.serve(guest);
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override public String getDescriptionId() {
        return "block.stardewcraft.fair_grill";
    }
}
