package com.stardew.craft.gingerisland;

import com.google.gson.JsonParser;
import com.stardew.craft.npc.data.NpcActivityCatalog;
import com.stardew.craft.util.StardewDeterministicRandom;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class ResortPerformanceTest {
    @Test
    void aDuetCanPlayAtEachTowelWithTheRegisteredPerformanceClips() throws Exception {
        var path = "/data/stardewcraft/npc/events/resort_npc_activities.json";
        try (var reader = new InputStreamReader(getClass().getResourceAsStream(path), StandardCharsets.UTF_8)) {
            var catalog = NpcActivityCatalog.compile(Map.of("resort:npc_activities", JsonParser.parseReader(reader).getAsJsonObject()));
            var towels = new HashSet<String>();
            for (int seed = 0; seed < 128; seed++) {
                var slots = ResortActivities.plan(StardewDeterministicRandom.create(seed, 1, 0), List.of("sam", "emily"));
                for (String time : List.of("1200", "1400", "1600")) {
                    var slot = slots.getCompound(time);
                    var emily = slot.getCompound("emily");
                    if (!emily.getString("animation").equals("emily_beach_dance")) continue;
                    var sam = slot.getCompound("sam");
                    assertEquals("sam_beach_towel", sam.getString("animation"));
                    assertTrue(catalog.get("resort:sam_towel").aliases().contains(sam.getString("animation")));
                    assertTrue(catalog.get("resort:emily_dance").aliases().contains(emily.getString("animation")));
                    assertEquals(sam.getInt("x") + 1, emily.getInt("x"));
                    assertEquals(sam.getInt("y") + 1, emily.getInt("y"));
                    towels.add(sam.getInt("x") + "," + sam.getInt("y"));
                }
            }
            assertEquals(Set.of("14,27", "17,28", "20,27", "23,28"), towels);
        }
    }
}
