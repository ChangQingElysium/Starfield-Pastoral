package com.stardew.craft.cutscene.server;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.stardew.craft.cutscene.data.EventData;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Objects;

import static org.junit.jupiter.api.Assertions.*;

class KentPopcornTest {
    @Test
    void eachAnswerAppliesItsOwnFriendshipOnceAndRetainsTheCommonAnswerId() throws Exception {
        try (var reader = new InputStreamReader(Objects.requireNonNull(getClass().getResourceAsStream(
                "/data/stardewcraft/cutscene_events/kent_popcorn.json")), StandardCharsets.UTF_8)) {
            var event = EventData.fromJson(JsonParser.parseReader(reader).getAsJsonObject());
            var manifest = CutsceneActionManifest.from(event);
            JsonObject question = event.rawCommands().stream()
                    .filter(c -> "question".equals(c.get("cmd").getAsString())).findFirst().orElseThrow();
            assertFalse(question.get("skip_default_branch").getAsBoolean());
            var choices = question.getAsJsonArray("choices");
            var values = List.of(-25, 50, -50);
            assertEquals(values.size(), choices.size());
            int token = event.rawCommands().indexOf(question);
            for (int i = 0; i < choices.size(); i++) {
                var commands = choices.get(i).getAsJsonObject().getAsJsonArray("commands");
                assertEquals(values.get(i).intValue(), commands.get(0).getAsJsonObject().get("points").getAsInt());
                assertEquals("stardewcraft.npc.kent.event_popcorn" + (i + 1), commands.get(2).getAsJsonObject().get("text").getAsString());
                var session = manifest.newState();
                assertTrue(manifest.authorize(session, token, "add_friendship", "kent:" + values.get(i)));
                assertTrue(manifest.authorize(session, token, "record_dialogue_answer", "215"));
                for (int value : values) assertFalse(manifest.authorize(session, token, "add_friendship", "kent:" + value));
                assertFalse(manifest.authorize(session, token, "record_dialogue_answer", "215"));
            }
        }
    }
}
