package com.stardew.craft.npc.runtime;

import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.farm.FarmInstance;
import com.stardew.craft.farm.FarmInstanceRegistry;
import com.stardew.craft.farm.FarmhouseInterior;
import com.stardew.craft.farm.SpouseResidence;
import com.stardew.craft.time.StardewTimeManager;
import com.stardew.craft.npc.runtime.SpousePatioPots.Layout;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.event.level.ChunkWatchEvent;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.LevelTickEvent;

/** Updates loaded household scenery independently of the spouse's Saturday animation. */
@EventBusSubscriber(modid = "stardewcraft")
public final class SpousePatioScenery {
    static boolean hasLayout(String npc) {
        return "sebastian".equals(npc) || Layout.of(npc) != Layout.NONE;
    }

    @SubscribeEvent public static void tick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != ModDimensions.STARDEW_VALLEY
                || level.getGameTime() % 40 != 0) return;
        for (var farm : FarmInstanceRegistry.get(level.getServer()).getAllFarms())
            reconcile(level, farm, false);
    }

    @SubscribeEvent public static void watch(ChunkWatchEvent.Watch event) {
        var level = event.getLevel();
        if (level.dimension() != ModDimensions.STARDEW_VALLEY) return;
        var farm = FarmhouseInterior.farmAt(level, event.getPos().getWorldPosition());
        if (farm == null) return;
        var corner = SpousePatio.corner(farm);
        if (corner == null) return;
        var first = new ChunkPos(corner);
        var last = new ChunkPos(corner.offset(3, 0, 3));
        var watched = event.getPos();
        if (watched.x >= first.x && watched.x <= last.x && watched.z >= first.z && watched.z <= last.z)
            refresh(level, farm);
    }

    static void refresh(ServerLevel level, FarmInstance farm) {
        reconcile(level, farm, true);
    }

    private static void reconcile(ServerLevel level, FarmInstance farm, boolean checkOrphans) {
        var npc = NpcFriendshipDataManager.get(level).marriedPartnerKey(farm.getOwnerUUID());
        var home = hasLayout(npc) ? SpouseResidence.of(level, npc) : null;
        boolean host = home != null && home.cabin() == null && home.farm() == farm;
        boolean bike = host && "sebastian".equals(npc);
        int season = StardewTimeManager.get().getCurrentSeason();
        Layout pots = host ? Layout.of(npc) : Layout.NONE;
        // Before installing the new layout clear stale pieces that share the same row.
        if (pots == Layout.NONE && (checkOrphans || farm.patioPots() != null))
            SpousePatioPots.refresh(level, farm, pots, season);
        if (checkOrphans || bike || farm.patioMotorcycle() != null)
            SpousePatioMotorcycle.reconcile(level, farm, bike);
        if (pots != Layout.NONE) SpousePatioPots.refresh(level, farm, pots, season);
    }

    public static void removeFarm(ServerLevel level, FarmInstance farm) {
        if (level == null) return;
        SpousePatioPots.removeFarm(level, farm);
        SpousePatioMotorcycle.removeFarm(level, farm);
    }

    private SpousePatioScenery() {}
}
