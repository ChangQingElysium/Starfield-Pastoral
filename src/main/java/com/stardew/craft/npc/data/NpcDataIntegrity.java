package com.stardew.craft.npc.data;

import com.stardew.craft.StardewCraft;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.fml.loading.FMLLoader;
import net.minecraftforge.event.server.ServerStoppingEvent;

/**
 * Registry JSON is shared with every reader and must never be modified. Development servers
 * check that on shutdown; benchmarks and GameTests assert it through {@link #assertIntact()}.
 */
@EventBusSubscriber(modid = StardewCraft.MODID)
public final class NpcDataIntegrity {
    private NpcDataIntegrity() {}

    public static void assertIntact() {
        var modified = NpcDataRegistry.modifiedDocuments();
        if (!modified.isEmpty()) {
            throw new IllegalStateException("Shared NPC data was modified by a reader: " + modified);
        }
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        if (FMLLoader.isProduction()) return;
        var modified = NpcDataRegistry.modifiedDocuments();
        if (!modified.isEmpty()) {
            StardewCraft.LOGGER.error("Shared NPC data was modified by a reader: {}", modified);
        }
    }
}
