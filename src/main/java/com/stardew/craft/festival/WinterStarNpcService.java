package com.stardew.craft.festival;

import com.stardew.craft.npc.NpcIds;
import com.stardew.craft.gingerisland.LeoMainlandArrival;
import com.stardew.craft.time.StardewTimeManager;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static com.stardew.craft.festival.FestivalNpcActorRuntime.actor;
import static com.stardew.craft.festival.FestivalNpcActorRuntime.actorMap;
import static com.stardew.craft.festival.FestivalNpcActorRuntime.point;

public final class WinterStarNpcService {
    private static final String OVERLAY_ID = "Town-Christmas";
    private static final String MOVEMENT_OWNER = "winter_star";
    private static final String ACTOR_TAG = "stardewcraft_winter_star_actor";
    private static final int STATIC_VERIFY_TICKS = 100;
    private static final int SPAWN_RETRY_TICKS = 100;
    private static final AABB VENUE_BOUNDS = new AABB(-45, 62, -34, 60, 82, 54);

    private static int layoutYear = 1;
    private static boolean leoPresent;
    private static FestivalNpcActorRuntime actors = createRuntime();

    private static FestivalNpcActorRuntime createRuntime() {
        return new FestivalNpcActorRuntime(new FestivalNpcActorRuntime.Config(
            "Feast of the Winter Star", MOVEMENT_OWNER, ACTOR_TAG, "winter_star_", VENUE_BOUNDS,
            STATIC_VERIFY_TICKS, SPAWN_RETRY_TICKS, FestivalNpcActorRuntime.DEFAULT_ROTATE_TICKS,
            false, createActors()
        ));
    }

    private static void selectRoster(ServerLevel level) {
        if (level == null) {
            return;
        }
        int year = StardewTimeManager.get().getCurrentYear();
        boolean moved = LeoMainlandArrival.hasMovedIn(level);
        if (year != layoutYear || moved != leoPresent) {
            actors.restore(level);
            layoutYear = year;
            leoPresent = moved;
            actors = createRuntime();
        }
    }

    static {
        // Same state a fresh server process starts with; memory only, the world is already gone.
        com.stardew.craft.server.ServerScopedState.onStop("WinterStarNpcService.actorRuntime", () -> {
            actors.clearRuntime();
        });
    }

    private WinterStarNpcService() {
    }

    public static void tick(ServerLevel level, boolean activeRequested) {
        if (activeRequested) {
            selectRoster(level);
        }
        actors.tick(level, activeRequested);
    }

    public static void requestDebugStart(ServerLevel level) {
        selectRoster(level);
        actors.requestDebugStart(level);
        if (level != null && FestivalMapOverlayManager.isApplied(level, OVERLAY_ID)) {
            tick(level, true);
        }
    }

    public static void restore(ServerLevel level) {
        actors.restore(level);
    }

    public static boolean controlsNpc(String npcId) {
        return actors.controlsNpc(npcId);
    }

    public static boolean containsActor(String npcId) {
        return actors.actorIds().contains(NpcIds.canonical(npcId));
    }

    public static boolean isActorsActive() {
        return actors.isActorsActive();
    }

    public static boolean isDebugRequested() {
        return actors.isDebugRequested();
    }

    public static String debugStatus(ServerLevel level) {
        return actors.debugStatus(level);
    }

    private record Position(int x, int y, int z, char facing) {}
    private record Town(Map<String,Position> actors, int[] counter) {
        static Town load(String name) {
            String file = "/data/stardewcraft/winter_star/" + name + ".json";
            try (var stream = java.util.Objects.requireNonNull(WinterStarNpcService.class.getResourceAsStream(file));
                 var reader = new java.io.InputStreamReader(stream, java.nio.charset.StandardCharsets.UTF_8)) {
                return new com.google.gson.Gson().fromJson(reader, Town.class);
            } catch (java.io.IOException e) {
                throw new IllegalStateException("Cannot read Winter Star town " + file, e);
            }
        }
        private static final Town ODD = load("odd"), EVEN = load("even");
        static Town forYear(int year) { return year % 2 == 0 ? EVEN : ODD; }
    }

    static AABB counter(int year) {
        int[] p = Town.forYear(year).counter();
        return new AABB(p[0], p[1] - .5, p[2] + 1, p[0] + 4, p[1] + 2.5, p[2] + 3);
    }

    private static Map<String, FestivalNpcActorRuntime.ActorDefinition> createActors() {
        List<FestivalNpcActorRuntime.ActorDefinition> definitions = new ArrayList<>();
        Town.forYear(layoutYear).actors().forEach((id, pos) -> {
            if (("leo".equals(id) && !leoPresent) || ("kent".equals(id) && layoutYear < 2)) return;
            definitions.add(actor(id, point(pos.x(), pos.y(), pos.z(), pos.facing())));
        });
        return actorMap(definitions);
    }
}
