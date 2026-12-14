package com.stardew.craft.npc.runtime;

import static com.stardew.craft.npc.runtime.NpcQuestDelivery.*;
import static com.stardew.craft.npc.runtime.NpcCourtshipService.*;
import static com.stardew.craft.npc.runtime.NpcInteractionService.*;
import static com.stardew.craft.npc.runtime.NpcGiftRules.*;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.stardew.craft.entity.npc.StardewNpcEntity;
import com.stardew.craft.network.payload.OpenNpcDialogueScreenPayload;
import com.stardew.craft.npc.data.NpcActivityCatalog;
import com.stardew.craft.npc.data.NpcCapabilityProfile;
import com.stardew.craft.npc.data.NpcDataRegistry;
import com.stardew.craft.npc.data.NpcDialoguePart;
import com.stardew.craft.npc.data.NpcScheduleDialogueSource;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.time.StardewTimeManager;
import com.stardew.craft.weather.WeatherManager;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * Schedule, dating and gift-reply dialogue text resolution.
 * Moved verbatim out of {@link NpcInteractionService} (docs/refactor-roadmap-2026-12.md, step 2a).
 */
final class NpcDialogueText {
    private NpcDialogueText() {
    }

    static String resolveScheduleDialogue(ServerPlayer player, ServerLevel level, StardewNpcEntity npc, String npcId) {
        NpcRuntimeState runtimeState = npc.isIslandStandIn() ? IslandStandIns.state(npc)
                : NpcRuntimeDataManager.get(level).states().get(npcId);
        if (runtimeState == null || SpousePatio.POINT.equals(runtimeState.namedPointId())) {
            return "";
        }
        var resortGuest = ResortGuest.of(npcId);
        boolean onHoliday = resortGuest != null && "island".equals(runtimeState.activeScheduleKey())
                && com.stardew.craft.gingerisland.IslandClimate.contains(level.dimension(),npc.blockPosition());
        var dialogueSheet = onHoliday ? NpcDataRegistry.dialogues().get(npcId) : null;
        var resortEntries = dialogueSheet != null && dialogueSheet.has("entries")
                ? dialogueSheet.getAsJsonObject("entries") : new JsonObject();
        String beachGreeting = resortEntries.has("Resort") ? resortEntries.get("Resort").getAsString() : "";
        if (onHoliday) {
            int minutes = com.stardew.craft.time.StardewTimeManager.get().getCurrentTime();
            if (minutes >= 1080 && resortEntries.has("Resort_Leaving")) return resortEntries.get("Resort_Leaving").getAsString();
            if (minutes < 720 || resortGuest.hasIslandAttire(level, npcId, IslandStandIns.farm(npc)) && !npc.wearsBeachAttire() && minutes < 1050)
                return resortEntries.has("Resort_Entering") ? resortEntries.get("Resort_Entering").getAsString() : beachGreeting;
        }
        String behavior = runtimeState.routeBehaviorToken();
        String prefix = "dialogue:";
        if (behavior == null) return beachGreeting;
        var event = npc.getScheduleActivityEvent();
        var activity = NpcActivityCatalog.find(npcId, behavior);
        boolean performing = activity != null && activityDialogueReady(event, activity.id(),
                runtimeState.namedPointId(), level.getGameTime());
        for (String token : behavior.split(" ")) {
            if (!token.startsWith(prefix)) continue;
            if (activity != null ? !performing : !NpcCentralMovementService.hasReachedScheduleTarget(level, npc, runtimeState))
                return beachGreeting;
            String line = resolveScheduleLine(player, token.substring(prefix.length()));
            return line.isBlank() ? beachGreeting : line;
        }
        if (com.stardew.craft.farm.FarmhouseUpgrades.ROBIN_WORK_POINT.equals(runtimeState.namedPointId())) {
            var work = com.stardew.craft.farm.FarmhouseUpgrades.activeRobinWork(level);
            if (work == null || npc.position().distanceToSqr(work.position()) > .01) return beachGreeting;
            return work.daysLeft() == 1 ? "stardewcraft.robin.construction.tomorrow"
                    : "stardewcraft.robin.construction.working";
        }
        if (performing && !activity.dialogue().isBlank()) return resolveScheduleLine(player, activity.dialogue());
        return beachGreeting;
    }


    static boolean activityDialogueReady(net.minecraft.nbt.CompoundTag event, String definition, String point, long now) {
        return definition.equals(event.getString("definition")) && point.equals(event.getString("point"))
                && !event.contains("exit") && now - event.getLong("start") >= event.getInt("enterTicks");
    }


    static String nextScheduleDialogue(ServerPlayer player, String npcId, String line) {
        if (line.isEmpty()) return line;
        var first = NpcDialoguePart.parse(line);
        String checkpoint = "";
        // The resort saves the chosen translation key with the day's activity.
        String prefix = "stardewcraft.npc." + npcId + ".";
        if (line.startsWith(prefix + "resort")) {
            var sheet = NpcDataRegistry.dialogues().get(npcId);
            if (sheet == null || !(sheet.get("interactions") instanceof JsonObject sequences)) return line;
            String key = findKeyCaseInsensitive(sequences, line.substring(prefix.length()));
            if (key == null) return line;
            first = new NpcDialoguePart(line, 0, sequences.getAsJsonObject(key).get("count").getAsInt());
            var state = IslandStandIns.runtimeState(player, npcId);
            if (state != null) checkpoint = "/" + state.scheduleCheckpoint();
        }
        if (first == null) return line;
        var runtime = IslandStandIns.runtimeState(player, npcId);
        if (runtime != null && runtime.activeScheduleKey().startsWith("marriage")) {
            // The same line can start a fresh conversation at several stops on a single outing.
            checkpoint = "/" + runtime.scheduleNodeIndex();
        }
        String route = npcId + "/schedule/" + first.translationKey() + checkpoint;
        var events = NpcDialogueEventData.get(player.server);
        String continuation = events.takeQueuedDialogue(player.getUUID(), route);
        if (!continuation.isEmpty()) return continuation;
        var next = first.next();
        if (next != null) events.queueDialogue(player.getUUID(), route, next.reference());
        return first.reference();
    }


    static String resolveScheduleLine(ServerPlayer player, String value) {
        if (!value.startsWith(NpcScheduleDialogueSource.PREFIX)) return value;
        String text = NpcScheduleDialogueSource.resolve(value, player.clientInformation().language());
        if (text.isBlank()) return "";
        String encoded = OpenNpcDialogueScreenPayload.directText(text);
        return encoded.length() <= 32767 ? encoded : "";
    }


    static String groupDatingKey(ServerPlayer player, String npcId, NpcDialogueEventData topics, boolean cold) {
        String prefix = cold ? "dumped_" : "secondChance_";
        for (String group : java.util.List.of("Girls", "Guys")) {
            String key = prefix + group;
            if (topics.activeKeys(player.getUUID(), npcId).contains(key)
                    && resolveDialogueTextByKey(dialogueSheet(player, npcId), key, currentDayKey()) != null) return key;
        }
        return null;
    }


    static boolean tryGroupDatingReaction(ServerPlayer player, StardewNpcEntity npc,
                                                  NpcFriendshipDataManager.FriendshipState state, DayContext day,
                                                  NpcDialogueEventData topics) {
        var id = player.getUUID();
        String npcId = npc.getNpcId();
        String refusal = groupDatingKey(player, npcId, topics, true);
        boolean cold = refusal != null;
        String key = cold ? refusal : groupDatingKey(player, npcId, topics, false);
        if (key == null) return false;
        if (WeatherManager.isGreenRainAt(player.serverLevel(), npc.blockPosition())) return false;
        String text = resolveDialogueTextByKey(dialogueSheet(player, npcId), key, day.dayKey());
        if (text == null) return false;
        faceForConversation(npc, player, () -> {
            if (currentDayKey() != day.dayKey() || !topics.activeKeys(id, npcId).contains(key)) return;
            if (!cold) topics.markConsumed(id, npcId, key);
            grantConversationFriendship(npcId, state, day, text, player);
            NpcFriendshipDataManager.get(player.serverLevel()).setDirty();
            NpcFriendshipRewardService.applyEligibleRewards(player, npcId, state.points());
            syncFriendshipStatus(player, npcId, state, day);
            com.stardew.craft.quest.StardewQuestEvents.fireNpcSocialized(player, npcId);
            sendDialoguePacket(player, npcId, text, state.points());
        });
        return true;
    }


    static String datingTopic(String npcId) {
        return "dating_" + Character.toUpperCase(npcId.charAt(0)) + npcId.substring(1);
    }


    static String engagementDialogue(JsonObject sheet, int variant) {
        if (sheet == null || !sheet.has("engagement") || !sheet.get("engagement").isJsonArray()) return null;
        var entries = sheet.getAsJsonArray("engagement");
        return variant < entries.size() && entries.get(variant).isJsonPrimitive() ? entries.get(variant).getAsString() : null;
    }


    // A personal dating topic may replace the bouquet continuation after today's greeting.
    static boolean tryDatingReaction(ServerPlayer player, StardewNpcEntity npc,
                                                NpcFriendshipDataManager.FriendshipState state, DayContext day,
                                                NpcDialogueEventData topics) {
        var id = player.getUUID();
        String npcId = npc.getNpcId();
        String topic = datingTopic(npcId);
        if (WeatherManager.isGreenRainAt(player.serverLevel(), npc.blockPosition())) return false;
        String queued = topics.peekQueuedDialogue(id, npcId);
        var part = NpcDialoguePart.parse(queued);
        if (!queued.isEmpty() && (part == null || !part.translationKey().startsWith("stardewcraft.bouquet.line_"))) {
            return false;
        }

        for (String key : topics.activeKeys(id, npcId)) {
            if (!key.equals(topic) && !key.equals(topic + "_memory_oneday")) continue;
            String text = resolveDialogueTextByKey(dialogueSheet(player, npcId), key, day.dayKey());
            if (text == null) continue;
            faceForConversation(npc, player, () -> {
                // A turn can be interrupted or queue two clicks before it finishes.
                if (!state.isDating() || currentDayKey() != day.dayKey() || !topics.activeKeys(id, npcId).contains(key)) return;
                topics.markConsumed(id, npcId, key);
                if (!queued.isEmpty() && queued.equals(topics.peekQueuedDialogue(id, npcId))) topics.clearQueuedDialogue(id, npcId);
                grantConversationFriendship(npcId, state, day, text, player);
                NpcFriendshipDataManager.get(player.serverLevel()).setDirty();
                NpcFriendshipRewardService.applyEligibleRewards(player, npcId, state.points());
                syncFriendshipStatus(player, npcId, state, day);
                com.stardew.craft.quest.StardewQuestEvents.fireNpcSocialized(player, npcId);
                sendDialoguePacket(player, npcId, text, state.points());
            });
            return true;
        }
        return false;
    }


    static JsonObject dialogueSheet(ServerPlayer player, String npcId) {
        var sheet = NpcDataRegistry.dialogues().get(npcId);
        if ("leo".equals(npcId) && sheet != null && sheet.has("mainland")
                && com.stardew.craft.gingerisland.LeoMainlandArrival.hasDeparted(player.serverLevel())) {
            return sheet.getAsJsonObject("mainland");
        }
        return sheet;
    }


    static String loadCurrentDialogue(ServerPlayer player,
                                              String npcId,
                                              NpcFriendshipDataManager.FriendshipState state,
                                              DayContext dayContext) {
        JsonObject dialogueRoot = dialogueSheet(player, npcId);
        if (dialogueRoot == null) {
            return "...";
        }
        int hearts = Math.max(0, Math.min(14, state.points() / POINTS_PER_HEART));
        NpcRuntimeState runtimeState = IslandStandIns.runtimeState(player, npcId);
        String locationName = runtimeState == null ? "" : runtimeState.locationName();
        int tileX = runtimeState == null ? 0 : runtimeState.tileX();
        int tileY = runtimeState == null ? 0 : runtimeState.tileY();
        String weather = dayContext.weatherLower();
        boolean greenRain = WeatherManager.isGreenRainAt(player.serverLevel(), player.blockPosition());
        boolean raining = weather.equals("rain") || weather.equals("storm");
        com.stardew.craft.util.StardewDeterministicRandom dailyRandom = vanillaDialogueRandom(
                player.serverLevel(), dayContext.dayKey(), tileX, tileY);
        // NPC.loadCurrentDialogue consumes the gossip roll before choosing engagement or rain dialogue.
        dailyRandom.nextDouble();
        if (!greenRain && state.weddingDay() > 0 && !state.isMarried()) {
            String line = engagementDialogue(dialogueRoot, dailyRandom.nextInt(2));
            if (line != null) {
                var first = NpcDialoguePart.parse(line);
                if (first != null && first.next() != null)
                    NpcDialogueEventData.get(player.server).queueDialogue(player.getUUID(), npcId, first.next().reference());
                return line;
            }
        }
        if (state.isDivorced()) {
            String line = resolveDialogueTextByKey(dialogueRoot,"divorced",dayContext.dayKey());
            if (line != null) {
                var first = NpcDialoguePart.parse(line);
                if (first != null && first.next() != null)
                    NpcDialogueEventData.get(player.server).queueDialogue(player.getUUID(),npcId,first.next().reference());
                return line;
            }
        }
        var playerData = com.stardew.craft.player.PlayerDataManager.getPlayerData(player);
        boolean useRainDialogue = raining
                && dailyRandom.nextDouble() < 0.5D
                && !(npcId.equals("krobus") && dayContext.weekdayShort().equals("Fri"))
                && !(npcId.equals("penny") && playerData.hasMailFlag("pamHouseUpgrade"))
                && !(npcId.equals("emily")
                        && dayContext.seasonLower().equals("fall")
                        && dayContext.dayInSeason() == 15);
        boolean communityCenterAccessible = com.stardew.craft.cutscene.server.EventSeenData.get(player.serverLevel())
                .hasSeen(player.getUUID(), OpenNpcDialogueScreenPayload.CC_OPEN_EVENT_ID);
        boolean isFirstMeeting = state.lastTalkDayKey() == Integer.MIN_VALUE;
        NpcDialogueEventData dialogueEvents = NpcDialogueEventData.get(player.getServer());
        // Save migration: events watched before this vanilla dialogue-event
        // ledger existed must still produce their NPC reactions exactly once.
        for (String seenEvent : com.stardew.craft.cutscene.server.EventSeenData
                .get(player.serverLevel())
                .getSeenEvents(player.getUUID())) {
            dialogueEvents.activateEventSeen(player.getUUID(), seenEvent);
        }
        NpcDialogueResolver.Context context = new NpcDialogueResolver.Context(
                npcId,
                dayContext.dayInSeason(),
                dayContext.dayKey(),
                StardewTimeManager.get().getCurrentYear(),
                dayContext.seasonLower(),
                dayContext.weekdayShort(),
                hearts,
                isFirstMeeting,
                greenRain,
                raining,
                useRainDialogue,
                locationName,
                tileX,
                tileY,
                playerData.hasMailFlag("pamHouseUpgrade"),
                communityCenterAccessible,
                dialogueEvents.activeKeys(player.getUUID(), npcId));
        NpcDialogueResolver.Selection selection = NpcDialogueResolver.select(
                dialogueRoot,
                NpcDataRegistry.dialogues().get("rainy"),
                context);
        if (selection.source() == NpcDialogueResolver.Source.ACTIVE_EVENT && !"dumped_Guys".equals(selection.key()) && !"dumped_Girls".equals(selection.key())) {
            dialogueEvents.markConsumed(player.getUUID(), npcId, selection.key());
        }
        if (selection.present() && dialogueRoot.get("interactions") instanceof JsonObject interactions
                && interactions.get(selection.key()) instanceof JsonObject sequence) {
            String line = selection.text();
            if (sequence.has("weekly_alternatives")) {
                var alternatives = sequence.getAsJsonArray("weekly_alternatives");
                int week = Math.max(1, dayContext.dayKey()) / 7;
                sequence = alternatives.get(week % alternatives.size()).getAsJsonObject();
            } else if (sequence.has("player_relationship")) {
                var branches = sequence.getAsJsonObject("player_relationship");
                boolean married = NpcFriendshipDataManager.get(player.serverLevel()).hasMarriedPartner(player.getUUID());
                sequence = branches.getAsJsonObject(married ? "married" : "unmarried");
            } else if (sequence.has("farm_mail") || sequence.has("world_mail")) {
                boolean received = sequence.has("farm_mail")
                        ? com.stardew.craft.communitycenter.state.CCStoryFlags.farmHasFlag(player, sequence.get("farm_mail").getAsString())
                        : com.stardew.craft.communitycenter.state.CCStoryFlags.anyPlayerHasFlag(sequence.get("world_mail").getAsString());
                sequence = sequence.getAsJsonObject(received ? "received" : "missing");
            } else if (sequence.has("event_seen_any")) {
                boolean seen = com.stardew.craft.cutscene.server.EventSeenData.get(player.serverLevel())
                        .hasAnyPlayerSeen(sequence.get("event_seen_any").getAsString());
                sequence = sequence.getAsJsonObject(seen ? "seen" : "unseen");
            } else if (sequence.has("married_npc")) {
                // The original "any" query includes other farmers and excludes engagements.
                boolean married = NpcFriendshipDataManager.get(player.serverLevel())
                        .isMarriedToOther(null, sequence.get("married_npc").getAsString());
                sequence = sequence.getAsJsonObject(married ? "married" : "unmarried");
            }
            if (sequence.has("text")) line = sequence.get("text").getAsString();
            int count = sequence.get("count").getAsInt();
            int index = 0;
            if (sequence.has("first_time_flag")) {
                String flag = sequence.get("first_time_flag").getAsString();
                if (playerData.hasMailFlag(flag)) {
                    index = 1;
                } else {
                    playerData.addMailFlag(flag);
                    com.stardew.craft.player.PlayerDataEventHandler.syncPlayerData(player, playerData);
                    count = 1;
                }
            }
            var part = new NpcDialoguePart(line, index, count);
            var next = part.next();
            if (next != null) dialogueEvents.queueDialogue(player.getUUID(), npcId, next.reference());
            return part.reference();
        }
        // The original $e ends this interaction. Its next line belongs to a
        // second talk with the same player that day, with no extra friendship.
        if (selection.present() && dialogueRoot.get("next_interaction") instanceof JsonObject followUps
                && followUps.get(selection.key()) instanceof com.google.gson.JsonPrimitive next && next.isString()) {
            dialogueEvents.queueDialogue(player.getUUID(), npcId, next.getAsString());
        }
        return selection.present() ? selection.text() : "...";
    }


    static com.stardew.craft.util.StardewDeterministicRandom vanillaDialogueRandom(
            ServerLevel level,
            int dayKey,
            int tileX,
            int tileY
    ) {
        long daysPlayed = Math.max(0L, dayKey - 1L);
        // Utility.CreateDaySaveRandom(DaysPlayed * 77,
        //     2 + defaultPosition.X * 77, defaultPosition.Y * 777)
        return com.stardew.craft.util.StardewDeterministicRandom.create(
                daysPlayed,
                level.getSeed() / 2L,
                daysPlayed * 77L,
                2L + (long) tileX * 77L,
                (long) tileY * 777L);
    }


    static String buildGiftResponseText(ServerPlayer player, String npcId,
                                                ItemStack held,
                                                GiftTaste taste,
                                                boolean birthday,
                                                int finalDelta) {
        JsonObject dialogueRoot = dialogueSheet(player, npcId);
        NpcCapabilityProfile profile = NpcDataRegistry.capabilities().get(npcId);
        int manners = com.stardew.craft.api.v1.npc.StardewNpcProfiles.resolve(npcId)
                .map(definition -> definition.profile().manners())
                .orElse(profile != null
                        ? profile.manners()
                        : NpcCapabilityProfile.MANNERS_NEUTRAL);

        String dialoguePrefix = birthday ? "AcceptBirthdayGift" : "AcceptGift";
        String specificDialogue = resolveGiftDialogueText(
                dialogueRoot,
                dialoguePrefix,
                qualifiedGiftId(held),
                VanillaGiftTasteResolver.contextTags(held),
                taste,
                currentDayKey());
        if (specificDialogue != null && !specificDialogue.isBlank()) {
            if (taste == GiftTaste.HATED || taste == GiftTaste.DISLIKED) return "$s" + specificDialogue;
            if (isStardropTea(held) || (birthday && (taste == GiftTaste.LOVED || taste == GiftTaste.LIKED))) {
                return "$h" + specificDialogue;
            }
            return specificDialogue;
        }

        if (birthday) {
            // Personality-branched birthday responses (vanilla NPC.cs parity)
            boolean positive = (taste == GiftTaste.LOVED || taste == GiftTaste.LIKED);
            boolean negative = (taste == GiftTaste.DISLIKED || taste == GiftTaste.HATED);

            if (positive) {
                String variant = player.getRandom().nextBoolean() ? "_alt" : "";
                String base = manners == NpcCapabilityProfile.MANNERS_RUDE ? "positive_rude" : "positive";
                return "$h" + "stardewcraft.npc.generic.birthday." + base + variant;
            }
            if (negative) {
                return manners == NpcCapabilityProfile.MANNERS_RUDE
                        ? "$sstardewcraft.npc.generic.birthday.negative_rude"
                        : "$sstardewcraft.npc.generic.birthday.negative";
            }
            // Neutral birthday
            if (manners == NpcCapabilityProfile.MANNERS_RUDE) {
                return "stardewcraft.npc.generic.birthday.neutral_rude";
            }
            return "stardewcraft.npc.generic.birthday.neutral";
        }

        // NPC-specific taste response messages from taste data (vanilla parity)
        String tasteMsg = findNpcTasteMessage(player, npcId, taste);
        if (tasteMsg != null && !tasteMsg.isBlank()) {
            String emotionPrefix = switch (taste) {
                case LOVED, LIKED -> "$h";
                case HATED, DISLIKED -> "$s";
                case NEUTRAL -> "";
            };
            return emotionPrefix + tasteMsg;
        }

        // Generic fallback with portrait emotion tags
        return switch (taste) {
            case LOVED -> "$h" + "stardewcraft.npc.generic.gift.loved";
            case LIKED -> "$h" + "stardewcraft.npc.generic.gift.liked";
            case NEUTRAL -> "stardewcraft.npc.generic.gift.neutral";
            case DISLIKED -> "$s" + "stardewcraft.npc.generic.gift.disliked";
            case HATED -> "$s" + "stardewcraft.npc.generic.gift.hated";
        };
    }


    /** Mirrors NPC.GetGiftReaction's item, taste/context-tag, tag, and taste key priority. */
    static String resolveGiftDialogueText(
            JsonObject dialogueRoot,
            String prefix,
            String qualifiedItemId,
            Set<String> contextTags,
            GiftTaste taste,
            int dayKey
    ) {
        if (dialogueRoot == null || prefix == null || prefix.isBlank()) {
            return null;
        }
        if (qualifiedItemId != null && !qualifiedItemId.isBlank()) {
            String exact = resolveDialogueTextByKey(
                    dialogueRoot, prefix + "_" + qualifiedItemId, dayKey);
            if (exact != null && !exact.isBlank()) {
                return exact;
            }
        }

        Set<String> tags = contextTags == null ? Set.of() : contextTags;
        for (String tag : tags) {
            for (String tasteLabel : giftTasteDialogueLabels(taste)) {
                String taggedTaste = resolveDialogueTextByKey(
                        dialogueRoot, prefix + "_" + tasteLabel + "_" + tag, dayKey);
                if (taggedTaste != null && !taggedTaste.isBlank()) {
                    return taggedTaste;
                }
            }
        }
        for (String tag : tags) {
            String tagged = resolveDialogueTextByKey(dialogueRoot, prefix + "_" + tag, dayKey);
            if (tagged != null && !tagged.isBlank()) {
                return tagged;
            }
        }
        for (String tasteLabel : giftTasteDialogueLabels(taste)) {
            String tasteDialogue = resolveDialogueTextByKey(
                    dialogueRoot, prefix + "_" + tasteLabel, dayKey);
            if (tasteDialogue != null && !tasteDialogue.isBlank()) {
                return tasteDialogue;
            }
        }
        return resolveDialogueTextByKey(dialogueRoot, prefix, dayKey);
    }


    static List<String> giftTasteDialogueLabels(GiftTaste taste) {
        if (taste == null) {
            return List.of("Neutral", "Positive");
        }
        return switch (taste) {
            case LOVED -> List.of("Loved", "Positive");
            case LIKED -> List.of("Liked", "Positive");
            case NEUTRAL -> List.of("Neutral", "Positive");
            case DISLIKED -> List.of("Disliked", "Negative");
            case HATED -> List.of("Hated", "Negative");
        };
    }


    /**
     * Look up NPC-specific taste response message from the taste data table.
     * Vanilla NPCGiftTastes stores per-NPC messages for each taste level.
     * Our taste JSON supports optional "loved_msg", "liked_msg", "neutral_msg", "disliked_msg", "hated_msg" fields.
     */
    static String findNpcTasteMessage(ServerPlayer player, String npcId, GiftTaste taste) {
        JsonObject npcTastes = NpcDataRegistry.tastes().get(npcId);
        if (npcTastes == null) {
            return null;
        }
        String msgKey = switch (taste) {
            case LOVED -> "loved_msg";
            case LIKED -> "liked_msg";
            case NEUTRAL -> "neutral_msg";
            case DISLIKED -> "disliked_msg";
            case HATED -> "hated_msg";
        };
        if (npcTastes.has(msgKey) && npcTastes.get(msgKey).isJsonPrimitive()) {
            String msg = npcTastes.get(msgKey).getAsString();
            if (!msg.isBlank()) {
                // Wrap in translatable with NPC-specific key
                String langKey = "stardewcraft.npc." + npcId + ".gift_taste." + taste.name().toLowerCase(Locale.ROOT);
                int count = msg.split(java.util.regex.Pattern.quote("#$e#"), -1).length;
                if (count > 1) {
                    var first = new NpcDialoguePart(langKey, 0, count);
                    NpcDialogueEventData.get(player.server).queueGiftDialogue(player.getUUID(), npcId, first.next().reference());
                    return first.reference();
                }
                return langKey;
            }
        }
        return null;
    }


    static String resolveDialogueTextByKey(JsonObject root, String key, int dayKey) {
        if (root == null || key == null || key.isBlank()) {
            return null;
        }
        JsonObject scope = dialogueScope(root);
        String actual = findKeyCaseInsensitive(scope, key);
        if (actual == null) {
            return null;
        }
        return pickTextFromEntry(scope.get(actual), dayKey);
    }


    static JsonObject dialogueScope(JsonObject root) {
        if (root != null && root.has("entries") && root.get("entries").isJsonObject()) {
            return root.getAsJsonObject("entries");
        }
        return root;
    }


    static String pickTextFromEntry(JsonElement entry, int dayKey) {
        if (entry == null) {
            return null;
        }
        if (entry.isJsonPrimitive()) {
            return entry.getAsString();
        }
        if (entry.isJsonObject()) {
            JsonObject obj = entry.getAsJsonObject();
            if (obj.has("translate") && obj.get("translate").isJsonPrimitive()) {
                return obj.get("translate").getAsString();
            }
            return null;
        }
        if (entry.isJsonArray()) {
            JsonArray arr = entry.getAsJsonArray();
            if (arr.isEmpty()) {
                return null;
            }
            JsonElement el = arr.get(Math.floorMod(dayKey, arr.size()));
            return pickTextFromEntry(el, dayKey);
        }
        return null;
    }


    public static String dialogueEntry(ServerPlayer player, String npcId, String key) {
        return resolveDialogueTextByKey(dialogueSheet(player, npcId), key, StardewTimeManager.get().getAbsoluteDay());
    }


    static String decodeDirectDialogue(String encoded) {
        if (encoded == null || encoded.isBlank()) {
            return "";
        }
        try {
            byte[] bytes = java.util.Base64.getUrlDecoder().decode(encoded);
            return new String(bytes, StandardCharsets.UTF_8);
        } catch (IllegalArgumentException ignored) {
            return "";
        }
    }


    static String findKeyCaseInsensitive(JsonObject obj, String candidate) {
        for (String key : obj.keySet()) {
            if (key.equalsIgnoreCase(candidate)) {
                return key;
            }
        }
        return null;
    }
}
