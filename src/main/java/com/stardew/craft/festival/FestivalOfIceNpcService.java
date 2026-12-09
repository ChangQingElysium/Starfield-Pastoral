package com.stardew.craft.festival;

import com.stardew.craft.gingerisland.LeoMainlandArrival;
import com.stardew.craft.time.StardewTimeManager;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.AABB;

import java.util.LinkedHashMap;

import static com.stardew.craft.npc.NpcIds.canonical;

public final class FestivalOfIceNpcService {
    private static final String OVERLAY_ID = "Forest-IceFestival";
    private static final String MOVEMENT_OWNER = "festival_of_ice";
    private static final String FISHING_MOVEMENT_OWNER = "festival_of_ice_fishing";
    private static final String ACTOR_TAG = "stardewcraft_festival_of_ice_actor";
    private static final String FISHING_ACTOR_TAG = "stardewcraft_festival_of_ice_fishing_actor";
    private static final int STATIC_VERIFY_TICKS = 100;
    private static final int SPAWN_RETRY_TICKS = 100;
    private static final AABB VENUE_BOUNDS = new AABB(-192.0D, 63.0D, -2.0D, -31.0D, 97.0D, 98.0D);

    private static int year;
    private static boolean running;
    private static boolean leoPresent;
    private static FestivalNpcActorRuntime gathering = createRuntime(false);
    private static FestivalNpcActorRuntime fishing = createRuntime(true);

    private static FestivalNpcActorRuntime createRuntime(boolean contest) {
        var forest = IceFestivalForest.current();
        var actors = new LinkedHashMap<>(contest ? (running ? forest.competition : forest.audience) : forest.gathering);
        if (!leoPresent) actors.remove("leo");
        if (year <= 1) actors.remove("kent");
        return new FestivalNpcActorRuntime(new FestivalNpcActorRuntime.Config(
            contest ? "Festival of Ice Fishing" : "Festival of Ice",
            contest ? FISHING_MOVEMENT_OWNER : MOVEMENT_OWNER,
            contest ? FISHING_ACTOR_TAG : ACTOR_TAG,
            contest ? "festival_of_ice_fishing_" : "festival_of_ice_",
            VENUE_BOUNDS, STATIC_VERIFY_TICKS, SPAWN_RETRY_TICKS,
            FestivalNpcActorRuntime.DEFAULT_ROTATE_TICKS, false,
            actors
        ), new FestivalNpcActorRuntime.Hooks() {
            @Override public void onActorBound(ServerLevel level, FestivalNpcActorRuntime.ActorDefinition def,
                    com.stardew.craft.entity.npc.StardewNpcEntity npc, FestivalNpcActorRuntime.ActorRuntime state) {
                if (!contest && "robin".equals(def.npcId())) {
                    if (!"animation.robin.construction_low".equals(npc.getStagedAnimation().getString("clip")))
                        npc.setStagedAnimation("robin_construction", "animation.robin.construction_low", level.getGameTime());
                } else if (contest && running && IceFishingAngler.fromNpc(def.npcId()) != null
                        && !"ice_fishing".equals(npc.getStagedAnimation().getString("asset"))) {
                    npc.setStagedAnimation("ice_fishing", def.npcId(), level.getGameTime() - FestivalOfIceService.elapsedFishingTicks());
                }
            }
            @Override public void onRestoreNpc(ServerLevel level, String id, com.stardew.craft.entity.npc.StardewNpcEntity npc) {
                if ("ice_fishing".equals(npc.getStagedAnimation().getString("asset"))) npc.clearStagedAnimation(id);
                if ("robin".equals(id)) npc.clearStagedAnimation("animation.robin.construction_low");
                FestivalNpcActorRuntime.Hooks.super.onRestoreNpc(level, id, npc);
            }
        });
    }

    static void catchSounds(ServerLevel level, int elapsed) {
        for (var angler : IceFishingAngler.values()) {
            if (angler.ticksAfterCatch(elapsed) != 0) continue;
            var npc = fishing.findActorEntity(level, angler.npc);
            if (npc != null) level.playSound(null, npc.blockPosition(), com.stardew.craft.sound.ModSounds.DWOP.get(),
                    net.minecraft.sounds.SoundSource.NEUTRAL, .7F, 1F);
        }
    }

    private static void selectRoster(ServerLevel level) {
        if (level == null) {
            return;
        }
        int currentYear = StardewTimeManager.get().getCurrentYear();
        boolean racing = FestivalOfIceService.fishingNow();
        boolean moved = LeoMainlandArrival.hasMovedIn(level);
        if (currentYear != year || moved != leoPresent || running != racing) {
            restore(level);
            year = currentYear;
            running = racing;
            leoPresent = moved;
            gathering = createRuntime(false);
            fishing = createRuntime(true);
        }
    }

    static {
        // Same state a fresh server process starts with; memory only, the world is already gone.
        com.stardew.craft.server.ServerScopedState.onStop("FestivalOfIceNpcService.actorRuntime", () -> {
            gathering.clearRuntime();
            fishing.clearRuntime();
        });
    }

    private FestivalOfIceNpcService() {
    }

    public static void tick(ServerLevel level, boolean activeRequested) {
        tick(level, activeRequested, false);
    }

    public static void tick(ServerLevel level, boolean activeRequested, boolean fishingStage) {
        if (activeRequested) {
            selectRoster(level);
        }
        if (fishingStage) {
            gathering.restore(level);
            fishing.tick(level, activeRequested,false);
        } else {
            fishing.restore(level);
            gathering.tick(level, activeRequested);
        }
    }

    public static void requestDebugStart(ServerLevel level) {
        selectRoster(level);
        gathering.requestDebugStart(level);
        if (level != null && FestivalMapOverlayManager.isApplied(level, OVERLAY_ID)) {
            tick(level, true);
        }
    }

    public static void restore(ServerLevel level) {
        gathering.restore(level);
        fishing.restore(level);
    }

    public static boolean controlsNpc(String npcId) {
        return gathering.controlsNpc(npcId) || fishing.controlsNpc(npcId);
    }

    public static String resolveDialogueKey(ServerPlayer player, String npcId) {
        if (player == null || npcId == null || npcId.isBlank()) {
            return null;
        }
        if (!gathering.isActorsActive() && !fishing.isActorsActive() && !FestivalOfIceService.isParticipant(player)) {
            return null;
        }
        String canonicalId = canonical(npcId);
        if (!gathering.actorIds().contains(canonicalId) && !fishing.actorIds().contains(canonicalId)) {
            return null;
        }
        return FestivalDialogueService.resolveDialogueKey(FestivalOfIceService.FESTIVAL_ID, canonicalId);
    }

    public static String debugStatus(ServerLevel level) {
        return gathering.debugStatus(level) + " | " + fishing.debugStatus(level);
    }

}
