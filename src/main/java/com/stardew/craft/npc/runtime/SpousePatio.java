package com.stardew.craft.npc.runtime;

import com.stardew.craft.farm.SpouseResidence;
import com.stardew.craft.farm.FarmChoreTiles;
import com.stardew.craft.farm.FarmInstance;
import com.stardew.craft.npc.data.NpcDataRegistry;
import com.stardew.craft.time.StardewTimeManager;
import java.util.Locale;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;

/** Local tile offsets are Paths tile 7 within each 4x4 spousePatios map override. */
public record SpousePatio(int x, int z, int facing, String activity) {
    public static final String POINT = "spouse_patio";
    private static final Map<String, SpousePatio> PATIOS = Map.ofEntries(
            Map.entry("abigail", new SpousePatio(2, 2, 2, "abigail_flute")),
            Map.entry("alex", new SpousePatio(2, 2, 2, "alex_lift_weights")),
            Map.entry("elliott", new SpousePatio(2, 2, 2, "elliott_read")),
            Map.entry("emily", new SpousePatio(1, 3, 2, "emily_patio_meditate")),
            Map.entry("haley", new SpousePatio(1, 2, 2, "haley_photo")),
            Map.entry("harvey", new SpousePatio(2, 2, 2, "harvey_read")),
            Map.entry("leah", new SpousePatio(2, 2, 3, "leah_sculpt")),
            Map.entry("maru", new SpousePatio(1, 2, 1, "maru_tinker")),
            Map.entry("penny", new SpousePatio(2, 2, 2, "penny_read")),
            Map.entry("sam", new SpousePatio(2, 2, 2, "sam_skateboarding")),
            Map.entry("sebastian", new SpousePatio(2, 3, 2, "sebastian_patio_repair")),
            Map.entry("shane", new SpousePatio(0, 3, 2, "shane_patio_charlie")));

    static SpousePatio of(String npc) { return PATIOS.get(npc); }

    BlockPos spot(SpouseResidence home) {
        var corner = home.cabin() == null ? corner(home.farm()) : null;
        return corner == null ? null : corner.offset(x, 0, z);
    }

    // Walkable ground surveyed on the eight shipped schematics, measured from placement origin.
    static BlockPos corner(FarmInstance farm) {
        var layout = farm.getFarmLayout();
        if (layout == null || layout.schematic() == null
                || !layout.schematic().getNamespace().equals("stardewcraft")) return null;
        var corner = switch (layout.schematic().getPath()) {
            case "farm/standard.schem" -> new BlockPos(212, 25, 69);
            case "farm/forest.schem", "farm/wilderness.schem" -> new BlockPos(212, 25, 70);
            case "farm/four_corners.schem" -> new BlockPos(212, 25, 71);
            case "farm/riverland.schem" -> new BlockPos(213, 25, 74);
            case "farm/hilltop.schem" -> new BlockPos(213, 25, 75);
            case "farm/meadowlands.schem" -> new BlockPos(214, 25, 74);
            case "farm/beach.schem" -> new BlockPos(175, 25, 75);
            default -> null;
        };
        return corner == null ? null : farm.getOrigin().offset(corner);
    }

    static boolean saturday(String npc, SpouseResidence home, StardewTimeManager time, String weather) {
        var patio = of(npc);
        return time.getCurrentSeason() != 3 && (time.getCurrentDay() - 1) % 7 == 5
                && !"rain".equalsIgnoreCase(weather) && !"storm".equalsIgnoreCase(weather)
                && !"GreenRain".equalsIgnoreCase(weather) && patio != null && patio.spot(home) != null;
    }

    enum Visit { NONE, OUTSIDE, KITCHEN }

    Visit visit(ServerLevel level, String npc, SpouseResidence home, StardewTimeManager time, String weather, String outing) {
        if (outing != null || !saturday(npc, home, time, weather)) return Visit.NONE;
        var friends = NpcFriendshipDataManager.get(level);
        var state = friends.get(home.farm().getOwnerUUID(), npc);
        int day = time.getAbsoluteDay();
        if (state == null || NpcRuntimeDataManager.get(level).getOrCreate(npc).isHiddenOnDay(day)) return Visit.NONE;
        if (state.patioDay != day) {
            SpouseAffection.captureBed(level, state, day, home);
            var sheet = NpcDataRegistry.dialogues().get(npc);
            var married = sheet == null ? null : sheet.getAsJsonObject("married_home");
            var spot = spot(home);
            state.patioDay = day;
            boolean eligible = state.sleptInBed() && married != null
                    && !married.has(time.getSeasonName().toLowerCase(Locale.ROOT) + "_" + time.getCurrentDay());
            state.atPatio = eligible && time.getCurrentTime() < 780
                    && level.getBlockState(spot.below()).isFaceSturdy(level, spot.below(), Direction.UP)
                    && level.getFluidState(spot).isEmpty() && !FamilyMorning.kitchenBlocked(level, spot)
                    && (!npc.equals("sebastian") || SpousePatioMotorcycle.readyForActivity(level, home.farm()));
            state.patioKitchen = eligible && !state.atPatio;
            friends.setDirty();
        }
        boolean missingMotorcycle = npc.equals("sebastian") && home.farm().patioMotorcycle() == null;
        if (state.atPatio && (missingMotorcycle || time.getCurrentTime() >= 780
                && level.players().stream().noneMatch(player -> outdoors(level, home, player.blockPosition())))) {
            state.atPatio = false;
            state.patioKitchen = true;
            friends.setDirty();
        }
        if (state.atPatio) return Visit.OUTSIDE;
        return state.patioKitchen && time.getCurrentTime() < 1320 ? Visit.KITCHEN : Visit.NONE;
    }

    static boolean outdoors(ServerLevel level, SpouseResidence home, BlockPos pos) {
        return FarmChoreTiles.outdoors(level, home.farm(), pos);
    }
}
