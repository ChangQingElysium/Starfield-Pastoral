package com.stardew.craft.item.crop;

import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.item.crop.summer.TomatoSeedItem;
import com.stardew.craft.manager.CropGrowthManager;
import com.stardew.craft.specialorder.QiChallengeBeans;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

public class QiBeanItem extends TomatoSeedItem {
    public QiBeanItem(Properties properties) { super(properties); }

    @Override
    protected Block getCropBlock() { return ModBlocks.QI_FRUIT_CROP.get(); }

    @Override
    protected boolean isPlantingAllowed(Level level, BlockPos pos, int season) { return true; }

    @Override
    public int getSellPrice(ItemStack stack) { return 1; }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        if (!context.getLevel().getBlockState(context.getClickedPos().above(2)).isAir()) return InteractionResult.PASS;
        var mark = QiChallengeBeans.stampOf(context.getItemInHand());
        if (context.getLevel() instanceof ServerLevel level && QiChallengeBeans.expired(level.getServer(), mark)) {
            context.getItemInHand().setCount(0);
            return InteractionResult.FAIL;
        }
        var result = super.useOn(context);
        if (result.consumesAction() && mark != null && context.getLevel() instanceof ServerLevel level) {
            var crops = CropGrowthManager.get(level);
            var growth = crops.getOrCreateState(level, context.getClickedPos().above());
            growth.qiFarm = mark.getUUID("Farm");
            growth.qiOrderDay = mark.getInt("Day");
            crops.setDirty();
        }
        return result;
    }
}
