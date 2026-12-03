package com.stardew.craft.festival;

import com.stardew.craft.festival.client.FlowerDanceCutsceneClientState.Partner;
import com.stardew.craft.festival.client.FlowerDanceCutsceneClientState.Spectator;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

final class FlowerDancePositions {
    private record Spot(int x, int z, int facing) {
        Spectator spectator(Partner actor) { return new Spectator(actor, x, z, facing); }
    }
    private record Mark(String npc, Spot odd, Spot even) {}

    // MainEvent layers of Forest-FlowerFestival and Forest-FlowerFestival2, decoded with Data/Characters.
    private static final List<Mark> TOWN = List.of(
        new Mark("abigail", new Spot(22, 20, 2), new Spot(14, 21, 2)),
        new Mark("alex", new Spot(18, 30, 0), new Spot(5, 28, 1)),
        new Mark("caroline", new Spot(17, 30, 0), new Spot(12, 21, 2)),
        new Mark("clint", new Spot(7, 21, 2), new Spot(10, 20, 2)),
        new Mark("demetrius", new Spot(23, 25, 3), new Spot(17, 30, 0)),
        new Mark("elliott", new Spot(15, 31, 0), new Spot(9, 31, 0)),
        new Mark("emily", new Spot(9, 21, 2), new Spot(9, 21, 2)),
        new Mark("evelyn", new Spot(17, 21, 2), new Spot(5, 25, 1)),
        new Mark("george", new Spot(18, 21, 2), new Spot(4, 26, 1)),
        new Mark("gus", new Spot(5, 28, 1), new Spot(23, 26, 3)),
        new Mark("haley", new Spot(15, 21, 2), new Spot(8, 21, 2)),
        new Mark("harvey", new Spot(13, 31, 0), new Spot(8, 30, 0)),
        new Mark("jas", new Spot(8, 30, 0), new Spot(20, 21, 2)),
        new Mark("jodi", new Spot(13, 21, 2), new Spot(11, 30, 0)),
        new Mark("kent", new Spot(14, 21, 2), new Spot(10, 30, 0)),
        new Mark("leah", new Spot(10, 20, 2), new Spot(19, 20, 2)),
        new Mark("leo", new Spot(21, 30, 0), new Spot(6, 21, 2)),
        new Mark("lewis", new Spot(5, 23, 1), new Spot(17, 21, 2)),
        new Mark("linus", new Spot(20, 30, 0), new Spot(5, 22, 1)),
        new Mark("marlon", new Spot(21, 21, 2), new Spot(22, 20, 2)),
        new Mark("marnie", new Spot(5, 24, 1), new Spot(18, 21, 2)),
        new Mark("maru", new Spot(19, 21, 2), new Spot(15, 31, 2)),
        new Mark("pam", new Spot(23, 29, 3), new Spot(23, 27, 3)),
        new Mark("penny", new Spot(6, 21, 2), new Spot(23, 29, 3)),
        new Mark("pierre", new Spot(16, 30, 0), new Spot(13, 21, 2)),
        new Mark("robin", new Spot(23, 26, 3), new Spot(16, 30, 0)),
        new Mark("sam", new Spot(11, 32, 0), new Spot(20, 31, 0)),
        new Mark("sebastian", new Spot(10, 31, 0), new Spot(19, 30, 0)),
        new Mark("shane", new Spot(9, 30, 0), new Spot(21, 21, 2)),
        new Mark("vincent", new Spot(11, 30, 0), new Spot(12, 30, 0)),
        new Mark("willy", new Spot(12, 30, 0), new Spot(23, 24, 3)),
        new Mark("wizard", new Spot(16, 11, 2), new Spot(7, 11, 2))
    );

    // spring24/mainEvent warpFarmers supplies seven explicit slots, then offsets to the right.
    private static final List<Spot> FARMERS = List.of(
        new Spot(14, 30, 0), new Spot(3, 22, 1), new Spot(3, 26, 1), new Spot(7, 31, 0),
        new Spot(12, 31, 0), new Spot(18, 31, 0), new Spot(25, 29, 3)
    );

    static List<Spectator> audience(int year, boolean leoPresent, Set<String> dancingNpcs,
                                    List<UUID> farmers, Set<UUID> dancingFarmers) {
        var result = new ArrayList<Spectator>();
        for (int i = 0; i < farmers.size(); i++) {
            var farmer = farmers.get(i);
            if (dancingFarmers.contains(farmer)) continue;
            // In both maps Buildings (26,25) blocks the offset after the second fallback tile.
            Spot spot = i < FARMERS.size() ? FARMERS.get(i) : new Spot(i == FARMERS.size() ? 24 : 25, 25, 3);
            result.add(spot.spectator(Partner.player(farmer)));
        }
        for (var mark : TOWN) {
            if (dancingNpcs.contains(mark.npc()) || (mark.npc().equals("kent") && year < 2)
                || (mark.npc().equals("leo") && !leoPresent)) continue;
            var spot = year % 2 == 0 ? mark.even() : mark.odd();
            result.add(spot.spectator(Partner.npc(mark.npc())));
        }
        return List.copyOf(result);
    }

    private FlowerDancePositions() {}
}
