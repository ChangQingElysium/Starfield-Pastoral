package com.stardew.craft.festival;

import com.stardew.craft.gingerisland.LeoMainlandArrival;
import com.stardew.craft.time.StardewTimeManager;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static com.stardew.craft.festival.FestivalNpcActorRuntime.actorMap;
import static com.stardew.craft.npc.NpcIds.canonical;
import static com.stardew.craft.festival.FestivalNpcActorRuntime.point;

public final class FlowerDanceNpcService {
    private static final String OVERLAY_ID = "Forest-FlowerFestival";
    private static final String MOVEMENT_OWNER = "flower_dance";
    private static final String ACTOR_TAG = "stardewcraft_flower_dance_actor";
    private static final int STATIC_VERIFY_TICKS = 100;
    private static final int SPAWN_RETRY_TICKS = 100;
    private static final int ROTATE_TICKS = 10;

    private static boolean evenYear;
    private static FestivalNpcActorRuntime actors = createRuntime(false, false, false);

    private static FestivalNpcActorRuntime createRuntime(boolean includeLeo, boolean includeKent, boolean evenYear) {
        return new FestivalNpcActorRuntime(new FestivalNpcActorRuntime.Config(
            "Flower Dance", MOVEMENT_OWNER, ACTOR_TAG, "flower_dance_", null,
            STATIC_VERIFY_TICKS, SPAWN_RETRY_TICKS, ROTATE_TICKS, false, createActors(includeLeo, includeKent, evenYear)
        ));
    }

    private static void selectRoster(ServerLevel level) {
        boolean includeLeo = level != null && LeoMainlandArrival.hasMovedIn(level);
        int year = StardewTimeManager.get().getCurrentYear();
        boolean includeKent = year > 1;
        boolean nextEvenYear = year % 2 == 0;
        if (includeLeo != actors.actorIds().contains("leo") || includeKent != actors.actorIds().contains("kent")
                || nextEvenYear != evenYear) {
            actors.restore(level);
            evenYear = nextEvenYear;
            actors = createRuntime(includeLeo, includeKent, evenYear);
        }
    }

    static {
        // Same state a fresh server process starts with; memory only, the world is already gone.
        com.stardew.craft.server.ServerScopedState.onStop("FlowerDanceNpcService.actorRuntime", () -> {
            actors.clearRuntime();
        });
    }

    private FlowerDanceNpcService() {
    }

    public static void tick(ServerLevel level, boolean activeRequested) {
        if (level == null) {
            return;
        }
        boolean debugActive = actors.isDebugRequested() && FestivalMapOverlayManager.isApplied(level, OVERLAY_ID);
        if ((activeRequested || debugActive) && !actors.isActorsActive()) {
            selectRoster(level);
        }
        actors.tick(level, activeRequested || debugActive,!FlowerDanceService.isMainEventCutsceneActive());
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

    public static String resolveDialogueKey(ServerPlayer player, String npcId) {
        if (player == null || npcId == null || npcId.isBlank()) {
            return null;
        }
        if (!actors.isActorsActive() && !FlowerDanceService.isParticipant(player)) {
            return null;
        }
        String canonicalId = canonical(npcId);
        if (!actors.actorIds().contains(canonicalId)) {
            return null;
        }
        return FestivalDialogueService.resolveDialogueKey(FlowerDanceService.FESTIVAL_ID, canonicalId);
    }

    public static String debugStatus(ServerLevel level) {
        return actors.debugStatus(level);
    }

    /** Forest-FlowerFestival Set-Up converted with the venue's mapping (本地资料/节日研究/春24花舞节); a seat that a prop
     *  or fence took moved to the nearest free cell. Kent appears from year 2, Leo once he has moved in. */
    // A holder, so the tables exist before the static runtime above asks for them.
    private static final class Setup {
        static final List<Seat> ODD = List.of(
            seat("wizard", -243, 65, 100, 'S'),
            seat("alex", -236, 60, 109, 'S'),
            seat("lewis", -245, 60, 111, 'S'),
            seat("marlon", -228, 60, 111, 'S'),
            seat("marnie", -227, 60, 112, 'W'),
            seat("haley", -237, 60, 113, 'S'),
            seat("leo", -226, 60, 116, 'S'),
            seat("george", -247, 60, 117, 'E'),
            seat("linus", -225, 60, 117, 'W'),
            seat("harvey", -228, 60, 118, 'S'),
            seat("evelyn", -245, 60, 120, 'W'),
            seat("penny", -229, 60, 120, 'E'),
            seat("maru", -227, 60, 120, 'W'),
            seat("jas", -238, 60, 121, 'E'),
            seat("vincent", -237, 60, 122, 'W'),
            seat("clint", -226, 60, 126, 'S'),
            seat("robin", -236, 60, 127, 'S'),
            seat("abigail", -246, 60, 128, 'E'),
            seat("demetrius", -237, 60, 128, 'E'),
            seat("caroline", -234, 60, 128, 'W'),
            seat("sebastian", -248, 60, 128, 'S'),
            seat("shane", -240, 60, 129, 'W'),
            seat("jodi", -236, 60, 129, 'N'),
            seat("kent", -235, 60, 129, 'N'),
            seat("emily", -225, 60, 128, 'W'),
            seat("pierre", -221, 60, 129, 'S'),
            seat("sam", -248, 60, 131, 'E'),
            seat("gus", -248, 60, 134, 'S'),
            seat("pam", -247, 60, 134, 'S'),
            seat("willy", -243, 60, 134, 'S'),
            seat("leah", -233, 60, 134, 'S'),
            seat("elliott", -232, 60, 134, 'S')
        );
        /** Forest-FlowerFestival2 Set-Up, same conversion, with its positionOffset nudges (pixels / 64). */
        static final List<Seat> EVEN = List.of(
            seat("wizard", -234, 67, 100, 'S'),
            seat("abigail", -241, 60, 109, 'S'),
            seat("sebastian", -239 - 6 / 64.0, 60, 109 - 20 / 64.0, 'S'),
            seat("lewis", -233, 60, 109, 'S'),
            seat("marnie", -232, 60, 109, 'S'),
            seat("shane", -229 + 12 / 64.0, 60, 109 - 12 / 64.0, 'S'),
            seat("leah", -245 - 24 / 64.0, 60, 111 + 10 / 64.0, 'S'),
            seat("leo", -226, 60, 111, 'S'),
            seat("jas", -232, 60, 112, 'W'),
            seat("linus", -225, 60, 112, 'W'),
            seat("elliott", -245, 60, 113, 'N'),
            seat("vincent", -230, 60, 113, 'S'),
            seat("penny", -226 - 20 / 64.0, 60, 116 - 9 / 64.0, 'W'),
            seat("clint", -247 - 12 / 64.0, 60, 117 + 24 / 64.0, 'E'),
            seat("emily", -240, 60, 117, 'S'),
            seat("sam", -226 + 6 / 64.0, 60, 117 + 12 / 64.0, 'W'),
            seat("haley", -235, 60, 118, 'S'),
            seat("george", -226, 60, 121, 'W'),
            seat("evelyn", -225, 60, 121, 'W'),
            seat("alex", -234, 60, 123, 'N'),
            seat("robin", -246 - 6 / 64.0, 60, 127 + 12 / 64.0, 'S'),
            seat("caroline", -247 - 12 / 64.0, 60, 128 + 12 / 64.0, 'E'),
            seat("jodi", -245 + 16 / 64.0, 60, 128 + 6 / 64.0, 'W'),
            seat("pam", -239, 60, 128, 'E'),
            seat("harvey", -232, 60, 129, 'E'),
            seat("maru", -230, 60, 129, 'W'),
            seat("pierre", -222, 60, 129, 'S'),
            seat("kent", -243 - 12 / 64.0, 60, 131 + 24 / 64.0, 'E'),
            seat("demetrius", -241, 60, 131, 'W'),
            seat("gus", -235, 60, 131, 'N'),
            seat("marlon", -248 - 16 / 64.0, 60, 134, 'S'),
            seat("willy", -232, 60, 134, 'S')
        );
        /** Set-Up advancedMove, tile for tile from each seat: walks, then pauses (ms / 50) facing a direction. */
        static final Map<String, List<FestivalNpcActorRuntime.Waypoint>> ODD_ROUTES = Map.ofEntries(
            Map.entry("vincent", List.of(point(-243, 60, 122, 'W').pauseFor(0), point(-243, 60, 121, 'N').pauseFor(0), point(-237, 60, 121, 'E').pauseFor(0), point(-237, 60, 122, 'S').pauseFor(0))),
            Map.entry("jas", List.of(point(-237, 60, 121, 'E').pauseFor(0), point(-237, 60, 122, 'S').pauseFor(0), point(-243, 60, 122, 'W').pauseFor(0), point(-243, 60, 121, 'N').pauseFor(0), point(-238, 60, 121, 'E').pauseFor(0))),
            Map.entry("pam", List.of(point(-247, 60, 134, 'S').pauseFor(500), point(-247, 60, 131, 'N').pauseFor(0), point(-243, 60, 131, 'E').pauseFor(0), point(-243, 60, 131, 'N').pauseFor(500), point(-247, 60, 131, 'W').pauseFor(0), point(-247, 60, 134, 'S').pauseFor(0))),
            Map.entry("haley", List.of(point(-237, 60, 114, 'S').pauseFor(0), point(-237, 60, 114, 'S').pauseFor(60), point(-235, 60, 114, 'E').pauseFor(0), point(-235, 60, 113, 'N').pauseFor(0), point(-237, 60, 113, 'W').pauseFor(0), point(-237, 60, 113, 'W').pauseFor(10), point(-237, 60, 113, 'N').pauseFor(10), point(-237, 60, 113, 'E').pauseFor(10), point(-237, 60, 113, 'S').pauseFor(10), point(-235, 60, 113, 'E').pauseFor(0), point(-235, 60, 113, 'E').pauseFor(10), point(-235, 60, 113, 'S').pauseFor(10), point(-235, 60, 113, 'W').pauseFor(10), point(-235, 60, 113, 'N').pauseFor(10), point(-235, 60, 115, 'S').pauseFor(0), point(-235, 60, 113, 'N').pauseFor(0), point(-237, 60, 113, 'W').pauseFor(0))),
            Map.entry("caroline", List.of(point(-227, 60, 128, 'E').pauseFor(0), point(-227, 60, 129, 'S').pauseFor(0), point(-227, 60, 129, 'E').pauseFor(360), point(-227, 60, 128, 'N').pauseFor(0), point(-234, 60, 128, 'W').pauseFor(0), point(-234, 60, 128, 'W').pauseFor(360))),
            Map.entry("willy", List.of(point(-243, 60, 134, 'S').pauseFor(500), point(-243, 60, 134, 'E').pauseFor(10), point(-236, 60, 134, 'E').pauseFor(0), point(-236, 60, 134, 'E').pauseFor(10), point(-236, 60, 134, 'S').pauseFor(250), point(-236, 60, 134, 'W').pauseFor(10), point(-243, 60, 134, 'W').pauseFor(0), point(-243, 60, 134, 'W').pauseFor(10), point(-243, 60, 134, 'S').pauseFor(20)))
        );
        static final Map<String, List<FestivalNpcActorRuntime.Waypoint>> EVEN_ROUTES = Map.ofEntries(
            Map.entry("jas", List.of(point(-232, 60, 112, 'W').pauseFor(12), point(-232, 60, 112, 'N').pauseFor(12), point(-232, 60, 112, 'E').pauseFor(12), point(-232, 60, 112, 'S').pauseFor(12))),
            Map.entry("vincent", List.of(point(-230, 60, 117, 'S').pauseFor(0), point(-228, 60, 117, 'E').pauseFor(0), point(-228, 60, 113, 'N').pauseFor(0), point(-230, 60, 113, 'W').pauseFor(0))),
            Map.entry("haley", List.of(point(-235, 60, 119, 'S').pauseFor(0), point(-235, 60, 119, 'S').pauseFor(60), point(-233, 60, 119, 'E').pauseFor(0), point(-233, 60, 118, 'N').pauseFor(0), point(-235, 60, 118, 'W').pauseFor(0), point(-235, 60, 118, 'W').pauseFor(10), point(-235, 60, 118, 'N').pauseFor(10), point(-235, 60, 118, 'E').pauseFor(10), point(-235, 60, 118, 'S').pauseFor(10), point(-233, 60, 118, 'E').pauseFor(0), point(-233, 60, 118, 'E').pauseFor(10), point(-233, 60, 118, 'S').pauseFor(10), point(-233, 60, 118, 'W').pauseFor(10), point(-233, 60, 118, 'N').pauseFor(10), point(-233, 60, 120, 'S').pauseFor(0), point(-233, 60, 118, 'N').pauseFor(0), point(-235, 60, 118, 'W').pauseFor(0))),
            Map.entry("alex", List.of(point(-234, 60, 123, 'N').pauseFor(250), point(-234, 60, 123, 'E').pauseFor(40))),
            Map.entry("gus", List.of(point(-235, 60, 131, 'N').pauseFor(160), point(-237, 60, 131, 'W').pauseFor(0), point(-237, 60, 131, 'W').pauseFor(8), point(-237, 60, 131, 'N').pauseFor(120), point(-235, 60, 131, 'E').pauseFor(0), point(-235, 60, 131, 'N').pauseFor(20))),
            Map.entry("elliott", List.of(point(-245, 60, 113, 'N').pauseFor(290), point(-245, 60, 113, 'E').pauseFor(47))),
            Map.entry("emily", List.of(point(-240, 60, 117, 'S').pauseFor(40), point(-240, 60, 117, 'E').pauseFor(24), point(-239, 60, 117, 'E').pauseFor(0), point(-239, 60, 117, 'W').pauseFor(35), point(-239, 60, 117, 'N').pauseFor(13), point(-239, 60, 117, 'W').pauseFor(12), point(-239, 60, 117, 'S').pauseFor(10), point(-239, 60, 117, 'E').pauseFor(13), point(-239, 60, 117, 'N').pauseFor(20), point(-239, 60, 116, 'N').pauseFor(0), point(-239, 60, 116, 'N').pauseFor(25), point(-239, 60, 116, 'W').pauseFor(12), point(-239, 60, 116, 'S').pauseFor(12), point(-239, 60, 116, 'E').pauseFor(12), point(-239, 60, 116, 'N').pauseFor(12), point(-239, 60, 116, 'W').pauseFor(20), point(-240, 60, 116, 'W').pauseFor(0), point(-240, 60, 116, 'W').pauseFor(20), point(-240, 60, 116, 'S').pauseFor(16), point(-240, 60, 116, 'E').pauseFor(16), point(-240, 60, 116, 'N').pauseFor(16), point(-240, 60, 116, 'W').pauseFor(16), point(-240, 60, 116, 'S').pauseFor(40), point(-240, 60, 117, 'S').pauseFor(0), point(-240, 60, 117, 'S').pauseFor(40), point(-240, 60, 117, 'E').pauseFor(10), point(-240, 60, 117, 'S').pauseFor(10), point(-240, 60, 117, 'W').pauseFor(10), point(-240, 60, 117, 'N').pauseFor(10), point(-240, 60, 117, 'E').pauseFor(10), point(-240, 60, 117, 'S').pauseFor(10)))
        );
    }

    private record Seat(String npc, double x, int y, double z, char facing) {}

    private static Seat seat(String npc, double x, int y, double z, char facing) {
        return new Seat(npc, x, y, z, facing);
    }

    private static Map<String, FestivalNpcActorRuntime.ActorDefinition> createActors(boolean includeLeo, boolean includeKent, boolean evenYear) {
        List<FestivalNpcActorRuntime.ActorDefinition> definitions = new ArrayList<>();
        var routes = evenYear ? Setup.EVEN_ROUTES : Setup.ODD_ROUTES;
        for (var s : evenYear ? Setup.EVEN : Setup.ODD) {
            if (s.npc().equals("leo") && !includeLeo || s.npc().equals("kent") && !includeKent) continue;
            var points = new ArrayList<FestivalNpcActorRuntime.Waypoint>();
            points.add(point(s.x(), s.y(), s.z(), s.facing()));
            points.addAll(routes.getOrDefault(s.npc(), List.of()));
            definitions.add(FestivalNpcActorRuntime.ActorDefinition.create(s.npc(), points, true, 0));
        }
        return actorMap(definitions);
    }
}
