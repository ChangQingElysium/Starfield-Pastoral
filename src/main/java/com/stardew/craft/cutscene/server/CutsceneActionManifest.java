package com.stardew.craft.cutscene.server;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.stardew.craft.cutscene.data.EventData;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Server-derived allowlist of state actions embedded in a cutscene definition. */
final class CutsceneActionManifest {
    private final Map<Integer, List<ExpectedAction>> byCommandToken;

    private CutsceneActionManifest(Map<Integer, List<ExpectedAction>> byCommandToken) {
        this.byCommandToken = byCommandToken;
    }

    static CutsceneActionManifest from(EventData event, java.util.function.Predicate<String> receivedMail) {
        Map<Integer, List<ExpectedAction>> result = new HashMap<>();
        for (int token = 0; token < event.rawCommands().size(); token++) {
            var command = event.rawCommands().get(token);
            if (EventData.matchesMailBranch(command, receivedMail)) collect(command, token, -1, result);
        }
        result.replaceAll((ignored, actions) -> List.copyOf(actions));
        return new CutsceneActionManifest(Map.copyOf(result));
    }

    AuthorizationState newState() {
        return new AuthorizationState();
    }

    boolean authorize(
            AuthorizationState state,
            int commandToken,
            String action,
            String value
    ) {
        List<ExpectedAction> expected = byCommandToken.get(commandToken);
        if (expected == null) {
            return false;
        }
        Set<Integer> eligible = state.possibleBranches.get(commandToken);
        Map<Integer, ActionKey> matches = new HashMap<>();
        for (int i = 0; i < expected.size(); i++) {
            ExpectedAction candidate = expected.get(i);
            ActionKey key = new ActionKey(commandToken, i);
            if (state.consumed.contains(key) || !candidate.matchesAction(action) || !candidate.value.equals(value)) {
                continue;
            }
            if (candidate.branch < 0) {
                state.consumed.add(key);
                return true;
            }
            if (eligible == null || eligible.contains(candidate.branch)) {
                matches.putIfAbsent(candidate.branch, key);
            }
        }
        if (matches.isEmpty()) return false;
        // An original response ID can occur in several choices. Keep each viable choice
        // until a later effect distinguishes it, consuming one occurrence in every match.
        state.possibleBranches.put(commandToken, Set.copyOf(matches.keySet()));
        state.consumed.addAll(matches.values());
        return true;
    }

    private static void collect(
            JsonObject command,
            int token,
            int branch,
            Map<Integer, List<ExpectedAction>> result
    ) {
        String type = string(command, "cmd", "");
        if ("concert_performance".equals(type)) {
            var cues = command.getAsJsonArray("cues");
            if (cues != null) for (var cue : cues) {
                var row = cue.getAsJsonObject();
                if ("music".equals(string(row, "cmd", ""))) collect(row, token, branch, result);
            }
            return;
        }
        if ("simultaneous".equals(type)) {
            collectArray(command.getAsJsonArray("commands"), token, branch, result);
            return;
        }
        if ("question".equals(type) || "solarion_finale".equals(type)) {
            // Number complete answer paths: the same inner choice index can occur under
            // different parents, and shared effects must remain eligible on every matching path.
            int path = 0;
            for (var choice : command.getAsJsonArray("choices")) {
                for (var route : answerPaths(choice.getAsJsonObject().getAsJsonArray("commands"))) {
                    for (var step : route) collect(step, token, path, result);
                    path++;
                }
            }
            return;
        }
        ExpectedAction action = expectedAction(type, command, branch);
        if (action != null) {
            result.computeIfAbsent(token, ignored -> new ArrayList<>()).add(action);
        }
    }

    private static List<List<JsonObject>> answerPaths(JsonArray commands) {
        List<List<JsonObject>> paths = new ArrayList<>();
        paths.add(new ArrayList<>());
        if (commands == null) return paths;
        for (var element : commands) {
            var step = element.getAsJsonObject();
            if (!"question".equals(string(step, "cmd", ""))) {
                for (var path : paths) path.add(step);
                continue;
            }
            List<List<JsonObject>> expanded = new ArrayList<>();
            for (var choice : step.getAsJsonArray("choices")) {
                var suffixes = answerPaths(choice.getAsJsonObject().getAsJsonArray("commands"));
                for (var prefix : paths) {
                    for (var suffix : suffixes) {
                        var complete = new ArrayList<>(prefix);
                        complete.addAll(suffix);
                        expanded.add(complete);
                    }
                }
            }
            paths = expanded;
        }
        return paths;
    }

    private static void collectArray(
            JsonArray commands,
            int token,
            int branch,
            Map<Integer, List<ExpectedAction>> result
    ) {
        if (commands == null) {
            return;
        }
        for (var element : commands) {
            collect(element.getAsJsonObject(), token, branch, result);
        }
    }

    private static ExpectedAction expectedAction(String type, JsonObject command, int branch) {
        return switch (type) {
            case "music" -> {
                String track = string(command, "track", "");
                yield com.stardew.craft.sound.JukeboxTrackRegistry.recordsCutsceneTrack(track) ? action("heard_song", track, branch) : null;
            }
            case "eat_item" -> bool(command, "served", false)
                    ? action("consume_served_item", string(command, "item", ""), branch) : null;
            case "choose_marnie_portrait", "choose_penny_bedroom" -> action(type, string(command, "style", ""), branch);
            case "first_painting_prize", "stardew_hero_prize", "joja_soda_prize" -> action(type, "", branch);
            case "record_dialogue_answer" -> action(type, string(command, "id", ""), branch);
            case "add_conversation_topic" -> action(type,
                    integer(command, "days", 4) + ":" + string(command, "id", ""), branch);
            case "queue_npc_dialogue" -> action(type,
                    string(command, "npc", "") + ":" + string(command, "text", ""), branch);
            case "add_quest" -> action("add_quest", string(command, "quest_id", ""), branch);
            case "remove_quest" -> action("remove_quest", string(command, "quest_id", ""), branch);
            case "set_flag", "add_mail" -> action(
                    "set_flag",
                    string(command, "set_flag".equals(type) ? "flag" : "id", ""),
                    branch);
            case "grant_rusty_key" -> action("grant_rusty_key", "", branch);
            case "grant_magnifying_glass" -> action("grant_magnifying_glass", "", branch);
            case "fund_alex_project", "deliver_cave_carrot" -> action(type, "", branch);
            case "forest_pylon_prize", "grant_emily_clothes" -> action(type, "", branch);
            case "light_grandpa_candles" -> action("light_grandpa_candles", "", branch);
            case "grant_bear_knowledge" -> action("grant_bear_knowledge", "", branch);
            case "learn_fishing_basics" -> action(type, "", branch);
            case "mark_opened_sewer" -> action("mark_opened_sewer", "", branch);
            case "add_recipe" -> action("add_recipe", string(command, "recipe", ""), branch);
            case "add_mail_now" -> action("add_mail_now", string(command, "id", ""), branch);
            case "add_mail_for_tomorrow", "host_mail_for_tomorrow" -> action(
                    type, string(command, "id", ""), branch);
            case "apply_unlock_source" -> action(
                    "apply_unlock_source", string(command, "source", ""), branch);
            case "set_cave_choice" -> action(
                    "set_cave_choice", string(command, "choice", ""), branch);
            case "add_friendship" -> action(
                    "add_friendship",
                    string(command, "npc", "") + ":" + integer(command, "points", 250),
                    branch);
            case "add_item", "add_item_if_missing", "remove_item" -> new ExpectedAction(
                    type,
                    string(command, "item", "") + ":" + integer(command, "count", 1),
                    branch, "add_item".equals(type) && bool(command, "if_missing_on_skip", false));
            case "door" -> action(
                    "door",
                    integer(command, "x", 0) + "," + integer(command, "y", 0) + ","
                            + integer(command, "z", 0) + ":" + bool(command, "open", true),
                    branch);
            case "teleport_cc" -> action("teleport_cc", "", branch);
            case "scene_farm_spawn", "scene_spouse_porch", "scene_sam_show" -> action(type, "", branch);
            case "scene_location" -> action(type, decimal(command,"x",0) + "," + decimal(command,"y",0)
                    + "," + decimal(command,"z",0), branch);
            case "place_player" -> action(
                    "place_player",
                    decimal(command, "x", 0.0) + "," + decimal(command, "y", 0.0) + ","
                            + decimal(command, "z", 0.0) + "," + decimal(command, "yaw", 0.0) + ","
                            + decimal(command, "pitch", 0.0),
                    branch);
            case "wait_for_other_players" -> action("festival_ready", string(command, "gate", ""), branch);
            case "egg_festival_stage" -> action(
                    "egg_festival_blackout", string(command, "stage", "main"), branch);
            case "luau_main_event" -> action("luau_taste", "", branch);
            case "egg_hunt_prize", "ice_fishing_prize", "emily_outfit", "sam_boombox_prize" -> action(type, "", branch);
            case "egg_festival_finish" -> action("egg_festival_award_complete", "", branch);
            case "flower_dance_stage" -> action(
                    "flower_dance_stage", string(command, "stage", "main"), branch);
            case "moonlight_jellies_stage" -> action(
                    "moonlight_jellies_stage", string(command, "stage", "release"), branch);
            case "winter_star_stage" -> "receive_gift".equals(string(command, "action", ""))
                    ? action("winter_star_open_gift", "", branch)
                    : null;
            default -> null;
        };
    }

    private static ExpectedAction action(String action, String value, int branch) {
        return new ExpectedAction(action, value, branch, false);
    }

    private static String string(JsonObject object, String key, String fallback) {
        return object.has(key) ? object.get(key).getAsString() : fallback;
    }

    private static int integer(JsonObject object, String key, int fallback) {
        return object.has(key) ? object.get(key).getAsInt() : fallback;
    }

    private static double decimal(JsonObject object, String key, double fallback) {
        return object.has(key) ? object.get(key).getAsDouble() : fallback;
    }

    private static boolean bool(JsonObject object, String key, boolean fallback) {
        return object.has(key) ? object.get(key).getAsBoolean() : fallback;
    }

    static final class AuthorizationState {
        private final Set<ActionKey> consumed = new HashSet<>();
        private final Map<Integer, Set<Integer>> possibleBranches = new HashMap<>();
    }

    private record ExpectedAction(String action, String value, int branch, boolean ifMissingOnSkip) {
        boolean matchesAction(String requested) {
            return action.equals(requested) || (ifMissingOnSkip && "add_item_if_missing".equals(requested));
        }
    }

    private record ActionKey(int token, int occurrence) {
    }
}
