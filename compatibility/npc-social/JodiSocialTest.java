package com.stardew.craft.npc.runtime;

import com.google.gson.JsonParser;
import com.stardew.craft.cutscene.data.EventData;
import com.stardew.craft.cutscene.data.EventPrecondition;
import com.stardew.craft.npc.runtime.NpcFriendshipRecipeMailService.RecipeMailRule;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class JodiSocialTest {
    private static final RecipeMailRule CALAMARI = new RecipeMailRule(
            "jodi", 3, "fried_calamari", "friendshipRecipeJodiFriedCalamari");
    private static final RecipeMailRule ICE_CREAM = new RecipeMailRule(
            "jodi", 7, "ice_cream", "friendshipRecipeJodiIceCream");

    @Test
    void crossingThreeHeartsSchedulesOneLetterAndAnUnreadLetterBlocksTheSender() {
        var rules = List.of(CALAMARI, ICE_CREAM);
        assertTrue(NpcFriendshipRecipeMailService.selectDailyLetters(
                rules, npc -> 749, id -> false, mail -> false).isEmpty());
        assertEquals(List.of(CALAMARI), NpcFriendshipRecipeMailService.selectDailyLetters(
                rules, npc -> 750, id -> false, mail -> false));
        assertTrue(NpcFriendshipRecipeMailService.selectDailyLetters(
                rules, npc -> 1750, CALAMARI.recipeId()::equals, CALAMARI.mailId()::equals).isEmpty());
        assertEquals(List.of(ICE_CREAM), NpcFriendshipRecipeMailService.selectDailyLetters(
                rules, npc -> 1750, CALAMARI.recipeId()::equals, mail -> false));
    }

    @Test
    void oldMailSelectsTheLowestUnknownRecipeOnOpening() {
        assertEquals(CALAMARI.recipeId(), NpcFriendshipRecipeMailService.recipeOnOpening(
                ICE_CREAM.mailId(), ICE_CREAM.recipeId(), id -> false));
        assertEquals(ICE_CREAM.recipeId(), NpcFriendshipRecipeMailService.recipeOnOpening(
                CALAMARI.mailId(), CALAMARI.recipeId(), CALAMARI.recipeId()::equals));
        assertEquals("", NpcFriendshipRecipeMailService.recipeOnOpening(
                CALAMARI.mailId(), CALAMARI.recipeId(), Set.of(CALAMARI.recipeId(), ICE_CREAM.recipeId())::contains));
        assertEquals("addon_recipe", NpcFriendshipRecipeMailService.recipeOnOpening(
                CALAMARI.mailId(), "addon_recipe", id -> false));
    }

    @Test
    void invitationUsesMondayFarmArrivalAndAwardsTheQuestBeforeSkipping() throws Exception {
        String resource = "/data/stardewcraft/cutscene_events/jodi_fish_casserole_invite_wake_up.json";
        try (var reader = new InputStreamReader(Objects.requireNonNull(
                getClass().getResourceAsStream(resource)), StandardCharsets.UTF_8)) {
            EventData event = EventData.fromJson(JsonParser.parseReader(reader).getAsJsonObject());
            assertEquals(List.of("93"), event.legacyIds());
            assertEquals("stardewcraft:farm_arrival", event.trigger().type());
            assertFalse(event.skippableAtStart());
            var days = condition(event, "day_of_week").raw().getAsJsonArray("days");
            assertEquals(1, days.size());
            assertEquals("Mon", days.get(0).getAsString());
            assertEquals(600, condition(event, "time").getInt("min", -1));
            assertEquals(930, condition(event, "time").getInt("max", -1));
            assertEquals(1000, condition(event, "friendship").getInt("min", -1));
            var commands = event.rawCommands().stream().map(cmd -> cmd.get("cmd").getAsString()).toList();
            int quest = commands.indexOf("add_quest");
            assertTrue(quest >= 0 && quest < commands.indexOf("skippable"));
            assertEquals("22", event.rawCommands().get(quest).get("quest_id").getAsString());
        }
    }

    @Test
    void bothDinnerVersionsRequireTheSameDeliveryAndLeaveSettlementToTheServer() throws Exception {
        for (String id : List.of("jodi_fish_casserole_dinner", "jodi_fish_casserole_dinner_year_two")) {
            String path = "/data/stardewcraft/cutscene_events/" + id + ".json";
            try (var reader = new InputStreamReader(Objects.requireNonNull(
                    getClass().getResourceAsStream(path)), StandardCharsets.UTF_8)) {
                EventData event = EventData.fromJson(JsonParser.parseReader(reader).getAsJsonObject());
                assertTrue(event.trigger().raw().get("on_entry").getAsBoolean());
                var delivery = condition(event, "has_item");
                assertEquals("stardewcraft:largemouth_bass", delivery.getString("item"));
                assertEquals(1, delivery.getInt("count", 0));
                assertEquals(com.stardew.craft.cutscene.server.JodiDinner.PENDING,
                        delivery.getString("delivered_flag"));
                assertTrue(event.rawCommands().stream().noneMatch(cmd ->
                        Set.of("remove_item", "remove_quest").contains(cmd.get("cmd").getAsString())));
            }
        }
    }

    private static EventPrecondition condition(EventData event, String type) {
        return event.preconditions().stream().filter(c -> c.type().equals(type)).findFirst().orElseThrow();
    }
}
