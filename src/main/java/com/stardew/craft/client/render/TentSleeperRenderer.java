package com.stardew.craft.client.render;

import com.stardew.craft.block.ModBlocks;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;

/** The original hides a farmer only after they choose to sleep in the tent. */
@EventBusSubscriber(modid = "stardewcraft", value = Dist.CLIENT)
public final class TentSleeperRenderer {
    private TentSleeperRenderer() {}

    @SubscribeEvent
    public static void insideTent(RenderPlayerEvent.Pre event) {
        var player = event.getEntity();
        if (player.getSleepingPos().filter(pos -> player.level().getBlockState(pos).is(ModBlocks.TENT_KIT.get())).isPresent()) {
            event.setCanceled(true);
        }
    }
}
