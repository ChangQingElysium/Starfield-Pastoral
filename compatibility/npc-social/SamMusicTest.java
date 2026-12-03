package com.stardew.craft.cutscene.server;

import com.google.gson.JsonParser;
import com.stardew.craft.cutscene.data.EventData;
import com.stardew.craft.player.PlayerStardewData;
import com.stardew.craft.sound.JukeboxTrackRegistry;
import com.stardew.craft.sound.SamMusic;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class SamMusicTest {
    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void eachOriginalAnswerUnlocksOnlyItsCueForTheListeningFarmer() {
        for (var answer : List.of("", "76", "77", "78", "79")) {
            var player = new PlayerStardewData(UUID.randomUUID());
            var expected = switch (answer) {
                case "77" -> "heavy";
                case "78" -> "shimmeringbastion";
                case "79" -> "honkytonky";
                default -> "poppy";
            };
            String cue = SamMusic.forCommand("samBand", List.of(answer)).cue;
            assertEquals(expected, cue);
            player.recordHeardSong("sampractice");
            player.recordHeardSong(cue);
            player.recordHeardSong(cue);
            var restored = PlayerStardewData.fromNBT(player.toNBT(), UUID.randomUUID());
            assertEquals(Set.of("sampractice", expected), restored.getSongsHeard());
            var available = JukeboxTrackRegistry.availableIds(restored.getSongsHeard());
            for (var song : SamMusic.values()) assertEquals(restored.getSongsHeard().contains(song.cue), available.contains(song.cue));
            assertFalse(JukeboxTrackRegistry.availableIds(Set.of()).contains(cue));
        }
        assertEquals(SamMusic.ELECTRONIC, SamMusic.forCommand("samBand", Set.of("77", "78", "79")));
    }

    @Test
    void onlyPlaybackCommandsInTheActualEventCanRecordMusic() throws Exception {
        for (var id : List.of("sam_house_two_hearts", "sam_concert")) {
            var path = "/data/stardewcraft/cutscene_events/" + id + ".json";
            try (var reader = new InputStreamReader(getClass().getResourceAsStream(path), StandardCharsets.UTF_8)) {
                var event = EventData.fromJson(JsonParser.parseReader(reader).getAsJsonObject());
                var manifest = CutsceneActionManifest.from(event);
                int count = 0;
                for (int i = 0; i < event.rawCommands().size(); i++) {
                    var state = manifest.newState();
                    var command = event.rawCommands().get(i);
                    String type = command.get("cmd").getAsString();
                    boolean practice = type.equals("music") && "MUSIC_SAM_PRACTICE".equals(command.get("track").getAsString());
                    boolean concert = type.equals("concert_performance");
                    String track = id.equals("sam_concert") ? "samBand" : "MUSIC_SAM_PRACTICE";
                    assertEquals(practice || concert, manifest.authorize(state, i, "heard_song", track));
                    assertFalse(manifest.authorize(state, i, "heard_song", track));
                    assertFalse(manifest.authorize(state, i, "heard_song", "heavy"));
                    if (practice || concert) count++;
                }
                assertEquals(id.equals("sam_concert") ? 4 : 1, count);
            }
        }
    }
}
