package com.stardew.craft.communitycenter;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.communitycenter.cutscene.AreaRestoreCutscene;
import com.stardew.craft.communitycenter.cutscene.GoodbyeDanceCutscene;
import com.stardew.craft.communitycenter.data.BundleDataManager;
import com.stardew.craft.communitycenter.junimo.JunimoSpawner;
import com.stardew.craft.communitycenter.state.CCStoryFlags;
import com.stardew.craft.interior.InteriorSubspaceManager;
import com.stardew.craft.interior.PlayerInteriorAllocator;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.event.AddReloadListenerEvent;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.PlayerTickEvent;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

@EventBusSubscriber(modid = StardewCraft.MODID)
public final class CommunityCenterSystem {

    private CommunityCenterSystem() {}

    /** Track players currently inside CC to detect enter/leave */
    private static final Set<UUID> playersInsideCC = new HashSet<>();
    private static final java.util.Map<UUID, UUID> lastFarm = new java.util.HashMap<>();

    @SubscribeEvent
    public static void onAddReloadListeners(AddReloadListenerEvent event) {
        event.addListener(new BundleDataManager.ReloadListener());
    }

    @SubscribeEvent
    public static void onServerStarted(net.minecraftforge.event.server.ServerStartedEvent event) {
        // Resolve old owner keys against the saved registry before any farm can be transferred.
        com.stardew.craft.communitycenter.state.CommunityCenterSavedData.get(event.getServer().overworld());
    }

    @SubscribeEvent
    public static void protectHallTank(net.minecraftforge.event.level.BlockEvent.BreakEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level)
                || !(event.getState().getBlock() instanceof com.stardew.craft.communitycenter.block.CommunityFishTankBlock tank)) return;
        var main = tank.findMainPos(level, event.getPos(), event.getState());
        if (main != null && com.stardew.craft.communitycenter.block.CommunityFishTankBlock.fixedTank(level, main))
            event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        AreaRestoreCutscene.tick();
        GoodbyeDanceCutscene.tick();
    }

    // Restore farm flags before PlayerDataEventHandler sends the first player
    // and bundle snapshots. A first login has no previous farm to trigger a resend.
    @SubscribeEvent(priority = net.minecraftforge.eventbus.api.EventPriority.HIGH)
    public static void onPlayerLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            PacketDistributor.sendToPlayer(player,
                    com.stardew.craft.communitycenter.cutscene.CutscenePayload.clearScreen());
            com.stardew.craft.communitycenter.state.CommunityCenterMigration.onLogin(player);
            syncFarm(player);
            if (player.serverLevel().dimension().equals(com.stardew.craft.core.ModDimensions.STARDEW_VALLEY)) {
                PlayerInteriorAllocator.get(player.serverLevel()).finishWarehouseOnLogin(player.serverLevel(),
                        player.getUUID(), player.blockPosition());
            }
        }
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        AreaRestoreCutscene.reset();
        GoodbyeDanceCutscene.reset();
        playersInsideCC.clear();
        lastFarm.clear();
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        UUID player = event.getEntity().getUUID();
        lastFarm.remove(player);
        playersInsideCC.remove(player);
    }

    private static void syncFarm(ServerPlayer player) {
        UUID id = player.getUUID();
        UUID farm = com.stardew.craft.communitycenter.state.CommunityCenterOwnership.progressKey(id);
        UUID previous = lastFarm.put(id, farm);
        if (farm.equals(previous)) return;
        playersInsideCC.remove(id);
        com.stardew.craft.communitycenter.state.FarmCinema.syncMail(id);
        if (previous != null) {
            var seen = com.stardew.craft.cutscene.server.EventSeenData.get(player.serverLevel()).getSeenEvents(id);
            com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(player,
                    new com.stardew.craft.cutscene.network.SyncEventSeenPayload(new java.util.ArrayList<>(seen)));
            com.stardew.craft.player.PlayerDataEventHandler.syncPlayerData(player,
                    com.stardew.craft.player.PlayerDataManager.getPlayerData(player));
            com.stardew.craft.communitycenter.network.BundleSyncPayload.sendFullSync(player);
        }
    }

    /**
     * SDV parity: CommunityCenter.resetSharedState() spawns idle Junimos.
     * We detect when a player enters the CC interior and spawn idle Junimos.
     */
    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer sp)) return;
        if (!(sp.level() instanceof ServerLevel serverLevel)) return;

        // Only check every 20 ticks (1 second) for performance
        if (sp.tickCount % 20 != 0) return;
        syncFarm(sp);

        com.stardew.craft.communitycenter.reward.MissedRewardsService.ensureForPlayer(sp);


        // 检查玩家是否在自己的 CC 内（通过 PlayerInteriorAllocator）
        PlayerInteriorAllocator alloc = PlayerInteriorAllocator.get(serverLevel);
        UUID owner = serverLevel.dimension().equals(com.stardew.craft.core.ModDimensions.STARDEW_VALLEY)
                ? alloc.findCCOwner(sp.blockPosition()) : null;
        boolean insideNow = owner != null;
        if (insideNow && CCStoryFlags.farmHasFlag(sp, CCStoryFlags.JOJA_MEMBER)
                && com.stardew.craft.communitycenter.state.CommunityCenterOwnership.shares(sp.getUUID(), owner)) {
            com.stardew.craft.event.InteriorPortalInteractionEvents.handleCCEntryForCutscene(sp);
            playersInsideCC.remove(sp.getUUID());
            return;
        }
        boolean wasInside = playersInsideCC.contains(sp.getUUID());

        if (insideNow && !wasInside) {
            // Player just entered CC — spawn idle Junimos (SDV resetSharedState parity)
            playersInsideCC.add(sp.getUUID());
            net.minecraft.core.BlockPos ccOrigin = alloc.getCCOrigin(sp.getUUID());
            // Also runs when a save is loaded while the player is already inside the CC. Register
            // and restore the exit before any story-specific early return can run.
            InteriorSubspaceManager.ensureCommunityCenterExitPortal(serverLevel, ccOrigin);
            // SDV parity (CommunityCenter.cs:540): Joja 会员进入 CC 不再生成 Junimo / JunimoNote —
            // 仓库外观、Junimo 已撤走的语义。
            if (CCStoryFlags.isJojaMember(sp)) {
                return;
            }
            if (com.stardew.craft.communitycenter.state.CommunityCenterOwnership.shares(sp.getUUID(), owner)) {
                com.stardew.craft.communitycenter.state.RoomRestoration.resume(serverLevel, owner, ccOrigin);
                GoodbyeDanceCutscene.resumeIfInterrupted(serverLevel, owner, ccOrigin);
            }
            // resetSharedState runs for the first visitor. A second farmer must not reset fleeing or friendly actors.
            boolean occupied = serverLevel.players().stream().anyMatch(other -> other != sp
                    && playersInsideCC.contains(other.getUUID()) && owner.equals(alloc.findCCOwner(other.blockPosition())));
            if (!occupied) JunimoSpawner.spawnIdleJunimos(serverLevel, owner, ccOrigin);
            // Also ensure JunimoNotes are placed for this player's CC
            JunimoNotePlacer.ensureJunimoNotes(serverLevel, sp.getUUID(), ccOrigin);
        } else if (!insideNow && wasInside) {
            // Player left CC
            playersInsideCC.remove(sp.getUUID());
        }
    }
}
