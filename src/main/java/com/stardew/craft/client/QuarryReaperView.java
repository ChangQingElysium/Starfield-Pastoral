package com.stardew.craft.client;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.block.mine.QuarryReaperBlock;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.mining.QuarryReaper;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import com.stardew.craft.port.net.neoforged.neoforge.client.event.ClientTickEvent;

/** Only the local appearance changes. Also restores it after chunk reloads and use corrections. */
@EventBusSubscriber(modid = StardewCraft.MODID, value = Dist.CLIENT)
public final class QuarryReaperView {
    private QuarryReaperView() {}

    @SubscribeEvent public static void refresh(ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance();
        var level = mc.level;
        if (level == null || mc.player == null || mc.player.tickCount % 5 != 0
                || !level.dimension().equals(ModDimensions.STARDEW_VALLEY)
                || !QuarryReaper.ROOT.closerToCenterThan(mc.player.position(),96)
                || !level.hasChunkAt(QuarryReaper.ROOT)) return;
        boolean claimed = ClientPlayerDataCache.hasMailFlag(QuarryReaper.CLAIM);
        var root = level.getBlockState(QuarryReaper.ROOT);
        if (!(root.getBlock() instanceof QuarryReaperBlock)) return;
        var facing = root.getValue(QuarryReaperBlock.FACING);
        for (int i=0;i<12;i++) {
            BlockPos pos = QuarryReaper.ROOT.offset(QuarryReaperBlock.offset(facing,i));
            var state = level.getBlockState(pos);
            if (state.is(root.getBlock()) && state.getValue(QuarryReaperBlock.CLAIMED)!=claimed)
                level.setBlock(pos,state.setValue(QuarryReaperBlock.CLAIMED,claimed),Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
    }
}
