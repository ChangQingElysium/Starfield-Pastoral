package com.stardew.craft.network;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.api.v1.internal.content.StardewContentRegistry;
import com.stardew.craft.server.performance.PerformanceCounter;
import com.stardew.craft.server.performance.PerformanceTiming;
import com.stardew.craft.server.performance.ServerPerformanceRecorder;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.event.OnDatapackSyncEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;
import java.util.Objects;

/** Sends the client-safe datapack snapshot on both login and {@code /reload}. */
@EventBusSubscriber(modid = StardewCraft.MODID)
public final class ClientContentSyncService {
    private static final ClientContentSnapshotCache<MinecraftServer, SharedSnapshot> SHARED_CONTENT =
            new ClientContentSnapshotCache<>();

    private ClientContentSyncService() {
    }

    @SubscribeEvent
    public static void onDatapackSync(OnDatapackSyncEvent event) {
        long startedAt = ServerPerformanceRecorder.startTiming();
        try {
            sync(event);
        } finally {
            ServerPerformanceRecorder.finishTiming(PerformanceTiming.CONTENT_SYNC, startedAt);
        }
    }

    private static void sync(OnDatapackSyncEvent event) {
        MinecraftServer server = event.getPlayerList().getServer();
        boolean cacheHit = event.getPlayer() != null && SHARED_CONTENT.contains(server);
        ClientContentSnapshotCache.Entry<SharedSnapshot> cached = event.getPlayer() == null
                ? SHARED_CONTENT.rebuild(server, generation -> buildSharedSnapshot(server, generation))
                : SHARED_CONTENT.getOrBuild(server, generation -> buildSharedSnapshot(server, generation));
        ServerPerformanceRecorder.increment(cacheHit
                ? PerformanceCounter.CONTENT_CACHE_HITS
                : PerformanceCounter.CONTENT_CACHE_REBUILDS, 1L);

        SharedSnapshot shared = cached.value();
        if (event.getPlayer() == null) {
            StardewContentRegistry.validateAndLog();
        }
        FestivalAvailabilitySyncPayload festivalSnapshot = FestivalAvailabilitySyncPayload.current();
        List<ServerPlayer> recipients = event.getPlayer() == null ? event.getPlayerList().getPlayers() : List.of(event.getPlayer());
        ServerPerformanceRecorder.increment(PerformanceCounter.CONTENT_SYNC_RECIPIENTS, recipients.size());

        for (ServerPlayer player : recipients) {
            PacketDistributor.sendToPlayer(player, shared.registry());
            ServerPerformanceRecorder.increment(PerformanceCounter.CONTENT_SYNC_PACKETS, 1L);
            PacketDistributor.sendToPlayer(player, shared.mail());
            ServerPerformanceRecorder.increment(PerformanceCounter.CONTENT_SYNC_PACKETS, 1L);
            PacketDistributor.sendToPlayer(player, festivalSnapshot);
            ServerPerformanceRecorder.increment(PerformanceCounter.CONTENT_SYNC_PACKETS, 1L);
            long jeiStartedAt = ServerPerformanceRecorder.startTiming();
            JeiCatalogSyncPayload jeiSnapshot;
            try {
                jeiSnapshot = JeiCatalogSyncPayload.current(player, shared.jeiCatalog());
            } finally {
                ServerPerformanceRecorder.finishTiming(PerformanceTiming.JEI_CATALOG_BUILD, jeiStartedAt);
            }
            ServerPerformanceRecorder.increment(PerformanceCounter.JEI_CATALOG_ENTRIES,
                    (long) jeiSnapshot.shops().size()
                            + jeiSnapshot.geodes().size()
                            + jeiSnapshot.fishPonds().size());
            PacketDistributor.sendToPlayer(player, jeiSnapshot);
            ServerPerformanceRecorder.increment(PerformanceCounter.CONTENT_SYNC_PACKETS, 1L);
            PacketDistributor.sendToPlayer(player, shared.archive());
            ServerPerformanceRecorder.increment(PerformanceCounter.CONTENT_SYNC_PACKETS, 1L);
        }

        StardewCraft.LOGGER.info("[DATA-SYNC] Sent client content snapshot to {} player(s) ({} mail entries)",
                recipients.size(), shared.mail().entries().size());
    }

    private static SharedSnapshot buildSharedSnapshot(net.minecraft.server.MinecraftServer server, long generation) {
        long startedAt = ServerPerformanceRecorder.startTiming();
        try {
            long archiveStartedAt = System.nanoTime();
            ArchiveCatalogSyncPayload archive = ArchiveCatalogSyncPayload.current(server.overworld());
            StardewCraft.LOGGER.info("[DATA-SYNC] Archive catalog: {} crops, {} NPCs, {} items with tastes in {} ms",
                    archive.cropSeasonMasks().size(), archive.npcs().size(), archive.tastes().size(),
                    (System.nanoTime() - archiveStartedAt) / 1_000_000L);
            return new SharedSnapshot(
                    DataRegistrySyncPayload.current(),
                    MailIndexSyncPayload.current(),
                    JeiCatalogSyncPayload.currentSharedCatalog(),
                    archive);
        } finally {
            ServerPerformanceRecorder.finishTiming(PerformanceTiming.CONTENT_SNAPSHOT_BUILD, startedAt);
        }
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        SHARED_CONTENT.clear(event.getServer());
    }

    private record SharedSnapshot(
            DataRegistrySyncPayload registry,
            MailIndexSyncPayload mail,
            JeiCatalogSyncPayload.SharedCatalog jeiCatalog,
            ArchiveCatalogSyncPayload archive
    ) {
        private SharedSnapshot {
            Objects.requireNonNull(registry, "registry");
            Objects.requireNonNull(mail, "mail");
            Objects.requireNonNull(jeiCatalog, "jeiCatalog");
            Objects.requireNonNull(archive, "archive");
        }
    }
}
