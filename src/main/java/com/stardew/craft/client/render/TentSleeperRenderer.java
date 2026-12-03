package com.stardew.craft.client.render;

import com.stardew.craft.block.ModBlocks;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.RenderPlayerEvent;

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
