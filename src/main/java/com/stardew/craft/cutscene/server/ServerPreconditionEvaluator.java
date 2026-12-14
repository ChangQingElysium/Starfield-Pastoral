package com.stardew.craft.cutscene.server;

import com.stardew.craft.cutscene.data.EventData;
import com.stardew.craft.cutscene.data.EventPrecondition;
import com.stardew.craft.cutscene.data.EventRegistry;
import com.stardew.craft.api.v1.condition.StardewConditionContext;
import com.stardew.craft.api.v1.condition.StardewConditions;
import com.stardew.craft.npc.runtime.NpcFriendshipDataManager;
import com.stardew.craft.npc.runtime.NpcSpawnManager;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.player.PlayerStardewData;
import com.stardew.craft.player.SkillType;
import com.stardew.craft.time.StardewTimeManager;
import com.stardew.craft.weather.WeatherManager;
import com.stardew.craft.weather.WeatherTypeNormalizer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Items;

import java.util.List;
import java.util.Locale;

/**
 * Server-side precondition evaluator for interact_npc events.
 * Used by NpcInteractionService to check if a heart event should trigger
 * before opening normal dialogue.
 */
public final class ServerPreconditionEvaluator {

    private ServerPreconditionEvaluator() {}

    /**
     * Find the first untriggered interact_npc event for this NPC whose preconditions pass.
     * @return event ID, or null if none
     */
    public static String findPendingNpcEvent(ServerPlayer player, String npcId) {
        List<EventData> events = EventRegistry.getByNpc(npcId);
        if (events.isEmpty()) return null;

        ServerLevel level = (ServerLevel) player.level();
        EventSeenData seenData = EventSeenData.get(level);

        for (EventData event : events) {
            if (seenData.hasSeen(player.getUUID(), event.id())) continue;
            if (evaluate(player, level, event.preconditions())) {
                return event.id();
            }
        }
        return null;
    }

    /**
     * @return true if ALL preconditions pass on the server side.
     */
    public static boolean evaluate(ServerPlayer player, ServerLevel level,
                                   List<EventPrecondition> preconditions) {
        for (EventPrecondition p : preconditions) {
            if (!evaluateSingle(player, level, p)) return false;
        }
        return true;
    }

    private static boolean evaluateSingle(ServerPlayer player, ServerLevel level, EventPrecondition p) {
        return switch (p.type()) {
            case "in_upgraded_house" -> {
                if (level.dimension() != com.stardew.craft.core.ModDimensions.STARDEW_VALLEY) yield false;
                var feet = player.blockPosition();
                var room = com.stardew.craft.building.runtime.BuildingWorldData.get(level.getServer()).cabinRoomAt(feet);
                if (room != null) yield room.tier() >= p.getInt("min",2);
                var farm = com.stardew.craft.farm.FarmhouseInterior.farmAt(level,feet);
                yield farm != null && com.stardew.craft.farm.FarmhouseInterior.contains(farm,feet) &&
                        com.stardew.craft.farm.FarmhouseUpgrades.get(level.getServer()).tier(farm.getInstanceId()) >= p.getInt("min",2);
            }
            case "friendship" -> checkFriendship(player, level, p);
            case "spouse", "not_spouse" -> {
                var partner = NpcFriendshipDataManager.get(level).get(player.getUUID(), p.getString("npc"));
                boolean committed = partner != null && partner.weddingDay() > 0;
                yield p.type().equals("spouse") == committed;
            }
            case "not_has_item" -> !checkHasItem(player, p);
            case "wedding_due" -> com.stardew.craft.npc.runtime.NpcMarriage.weddingDue(player);
            case "dating", "not_dating" -> {
                var relationship = NpcFriendshipDataManager.get(level).get(player.getUUID(), p.getString("npc"));
                boolean dating = relationship != null && relationship.isDating();
                yield p.type().equals("dating") ? dating : !dating;
            }
            case "npc_visible" -> com.stardew.craft.npc.runtime.NpcSpawnManager.isVisibleInWorld(level, p.getString("npc"));
            case "arrival_tile" -> p.isArrivalTile(player);
            case "npc_present" -> checkNpcPresent(level, p);
            case "saw_event" -> {
                EventSeenData seen = EventSeenData.get(level);
                yield seen.hasSeen(player.getUUID(), p.getString("id"));
            }
            case "not_saw_event" -> {
                EventSeenData seen = EventSeenData.get(level);
                yield !seen.hasSeen(player.getUUID(), p.getString("id"));
            }
            case "time" -> checkTime(level, p);
            case "season" -> checkSeason(level, p);
            case "not_season" -> p.getString("season") != null && !checkSeason(level, p);
            case "weather" -> checkWeather(level, p);
            case "not_passive_festival_day" -> p.getString("id") != null
                    && !com.stardew.craft.festival.FestivalService.isPassiveFestivalDay(p.getString("id"));
            case "spouse_on_farm" -> {
                String npc = p.getString("npc");
                var home = com.stardew.craft.farm.SpouseResidence.of(level, npc);
                var actor = NpcSpawnManager.getTrackedNpc(level, npc);
                yield home != null && actor != null && actor.isAlive() && !actor.isInvisible()
                        && NpcSpawnManager.isVisibleInWorld(level, npc) && home.farm().contains(actor.blockPosition())
                        && com.stardew.craft.farm.SpouseResidence.interiorAt(level, home.farm(), actor.blockPosition()) == null;
            }
            case "no_upcoming_festival" -> {
                int day = StardewTimeManager.get().getAbsoluteDay() - 1;
                boolean clear = true;
                for (int i = 0; i < p.getInt("days", 0); i++) {
                    if (com.stardew.craft.festival.FestivalService.isFestivalDay((day+i)%28 + 1, (day+i)/28%4)) { clear = false; break; }
                }
                yield clear;
            }
            case "not_festival_day" -> !com.stardew.craft.festival.FestivalService.isFestivalDay();
            case "day_of_week" -> checkDayOfWeek(level, p);
            case "not_season_days" -> !p.includesSeasonDay(StardewTimeManager.get());
            case "day_of_month" -> checkDayOfMonth(level, p);
            case "finished_joja_route" -> com.stardew.craft.communitycenter.state.CCStoryFlags
                    .finishedJojaRoute(PlayerDataManager.getPlayerData(player));
            case "farm_community_center_or_warehouse_done" -> farmCommunityCenterOrWarehouseDone(player, level);
            case "farm_community_center_or_warehouse_incomplete" -> !farmCommunityCenterOrWarehouseDone(player, level);
            case "days_played" -> checkDaysPlayed(p);
            case "grandpa_candles_due" -> com.stardew.craft.farm.GrandpaEvaluation.candlesDue(player);
            case "year" -> checkYear(p);
            case "player_farm_age_days" -> checkPlayerFarmAgeDays(player, p);
            case "has_item" -> checkHasItem(player, p)
                    || (p.getString("delivered_flag") != null
                        && PlayerDataManager.getPlayerData(player).hasMailFlag(p.getString("delivered_flag")));
            case "has_secret_note" -> PlayerDataManager.getPlayerData(player)
                    .hasSeenSecretNote(p.getString("id"));
            case "has_museum_donation" -> checkHasMuseumDonation(player, level);
            case "museum_empty" -> com.stardew.craft.museum.MuseumDonationData.get(level)
                    .getDonatedItems(player.getUUID()).isEmpty();
            case "farm_cave_unselected" -> com.stardew.craft.farm.FarmCaveAPI.getCaveChoice(player)
                    == com.stardew.craft.farm.FarmCaveChoice.NONE;
            case "earned_money" -> PlayerDataManager.getPlayerData(player).getTotalMoneyEarned() >= p.getInt("min", 0);
            case "money" -> com.stardew.craft.player.PlayerStardewDataAPI.getMoney(player) >= p.getInt("min", 0);
            case "skill" -> checkSkill(player, p);
            case "mail", "flag" -> {
                PlayerStardewData data = PlayerDataManager.getPlayerData(player);
                yield data.hasMailFlag(p.getString("id"));
            }
            case "farm_owner_or_local_mail" -> PlayerDataManager.getPlayerData(player).hasMailFlag(p.getString("id"))
                    || checkFarmOwnerFlag(player, p);
            case "mountain_stream_open" -> com.stardew.craft.mining.MountainBoulder.cleared(player);
            case "raccoon_family_gathered" -> com.stardew.craft.forest.ForestRaccoon.readyForFinale(player);
            case "slime_hutch_built" -> com.stardew.craft.farm.MarlonSlimeVisit.eligible(player);
            case "farm_owner_flag" -> checkFarmOwnerFlag(player, p);
            case "not_mail", "not_flag" -> {
                PlayerStardewData data = PlayerDataManager.getPlayerData(player);
                yield !data.hasMailFlag(p.getString("id"));
            }
            case "not_active_dialogue_event" -> !com.stardew.craft.npc.runtime.NpcDialogueEventData
                    .get(player.getServer()).isActive(player.getUUID(), p.getString("id"));
            case "pam_house_installed" -> com.stardew.craft.interior.PamHouse.installed(level);
            case "is_host" -> isStoryHost(player);
            default -> StardewConditions.decodeLegacy(p.type(), p.raw())
                    .flatMap(condition -> StardewConditions.test(
                            condition,
                            new StardewConditionContext(level, player)))
                    .result()
                    .orElse(false);
        };
    }

    public static boolean isStoryHost(ServerPlayer player) {
        java.util.UUID ownerUuid = com.stardew.craft.farm.FarmInstanceRegistry.get().getOwnerForPlayer(player.getUUID());
        return ownerUuid == null || ownerUuid.equals(player.getUUID());
    }

    /** Preconditions.CommunityCenterOrWarehouseDone reads the main farmer's ceremonies and six room letters. */
    private static boolean farmCommunityCenterOrWarehouseDone(ServerPlayer player, ServerLevel level) {
        var owner = com.stardew.craft.farm.FarmInstanceRegistry.get(player.server).getOwnerForPlayer(player.getUUID());
        if (owner == null) owner = player.getUUID();
        var seen = EventSeenData.get(level);
        if (seen.hasSeen(owner, "191393") || seen.hasSeen(owner, "502261")) return true;
        return com.stardew.craft.communitycenter.state.CCStoryFlags.finishedCommunityCenter(
                PlayerDataManager.getPlayerData(owner));
    }

    private static boolean checkFarmOwnerFlag(ServerPlayer player, EventPrecondition p) {
        String flag = p.getString("id");
        if (flag == null || flag.isBlank()) return false;
        java.util.UUID ownerUuid = com.stardew.craft.farm.FarmInstanceRegistry.get()
                .getOwnerForPlayer(player.getUUID());
        if (ownerUuid == null) ownerUuid = player.getUUID();
        return PlayerDataManager.getPlayerData(ownerUuid).hasMailFlag(flag);
    }

    private static boolean checkFriendship(ServerPlayer player, ServerLevel level, EventPrecondition p) {
        String npcId = p.getString("npc");
        int minPoints = p.getInt("min", 0);
        if (npcId == null) return false;
        // Read-only lookup: avoid getOrCreate here since precondition checks run on every
        // NPC interaction and would otherwise create empty entries that bloat the save.
        NpcFriendshipDataManager fm = NpcFriendshipDataManager.get(level);
        return fm.getPointsForNpc(player.getUUID(), npcId.toLowerCase(Locale.ROOT)) >= minPoints;
    }

    private static boolean checkNpcPresent(ServerLevel level, EventPrecondition p) {
        String npcId = p.getString("npc");
        if (npcId == null) return false;
        var npc = NpcSpawnManager.getTrackedNpc(level, npcId);
        if (npc == null || !npc.isAlive() || npc.isInvisible()) return false;
        if (!p.raw().has("area_min") || !p.raw().has("area_max")) return true;
        var min = p.raw().getAsJsonArray("area_min");
        var max = p.raw().getAsJsonArray("area_max");
        return npc.getX() >= min.get(0).getAsDouble() && npc.getX() <= max.get(0).getAsDouble() + 1.0
                && npc.getY() >= min.get(1).getAsDouble() && npc.getY() <= max.get(1).getAsDouble() + 1.0
                && npc.getZ() >= min.get(2).getAsDouble() && npc.getZ() <= max.get(2).getAsDouble() + 1.0;
    }

    private static boolean checkTime(ServerLevel level, EventPrecondition p) {
        StardewTimeManager tm = StardewTimeManager.get();
        int current = tm.getCurrentTime();
        // JSON 用星露谷 HHMM 格式（600=6:00, 1300=13:00, 2600=次日2:00），
        // 这里转成模组内部的“自午夜起累计分钟数”再比较。
        int min = hhmmToMinutes(p.getInt("min", 0));
        int max = hhmmToMinutes(p.getInt("max", 2600));
        return current >= min && current <= max;
    }

    private static int hhmmToMinutes(int hhmm) {
        return (hhmm / 100) * 60 + (hhmm % 100);
    }

    private static final String[] SEASON_NAMES = {"spring", "summer", "fall", "winter"};

    private static boolean checkSeason(ServerLevel level, EventPrecondition p) {
        String expected = p.getString("season");
        if (expected == null) return true;
        int idx = StardewTimeManager.get().getCurrentSeason();
        String current = (idx >= 0 && idx < SEASON_NAMES.length) ? SEASON_NAMES[idx] : "";
        return expected.equalsIgnoreCase(current);
    }

    private static boolean checkWeather(ServerLevel level, EventPrecondition p) {
        String expected = p.getString("weather");
        if (expected == null) return true;
        return WeatherTypeNormalizer.matchesEventWeather(expected, WeatherManager.getCurrentWeather(level));
    }

    private static boolean checkDayOfWeek(ServerLevel level, EventPrecondition p) {
        int dayOfMonth = StardewTimeManager.get().getCurrentDay();
        int dayOfWeek = ((dayOfMonth - 1) % 7);
        String[] DAYS = {"Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"};
        String today = DAYS[dayOfWeek];
        var raw = p.raw();
        if (!raw.has("days")) return true;
        var arr = raw.getAsJsonArray("days");
        for (var e : arr) {
            if (today.equalsIgnoreCase(e.getAsString())) return true;
        }
        return false;
    }

    private static boolean checkDayOfMonth(ServerLevel level, EventPrecondition p) {
        return StardewTimeManager.get().getCurrentDay() == p.getInt("day", -1);
    }

    private static boolean checkDaysPlayed(EventPrecondition p) {
        // SDV parity: Game1.stats.DaysPlayed counts from day 1.
        StardewTimeManager tm = StardewTimeManager.get();
        int total = (tm.getCurrentYear() - 1) * (28 * 4)
                + tm.getCurrentSeason() * 28
                + tm.getCurrentDay();
        int min = p.getInt("min", 0);
        int max = p.getInt("max", Integer.MAX_VALUE);
        return total >= min && total <= max;
    }

    private static boolean checkYear(EventPrecondition p) {
        int current = StardewTimeManager.get().getCurrentYear();
        int exact = p.getInt("year", -1);
        if (exact > 0) {
            return current == exact;
        }
        int min = p.getInt("min", 1);
        int max = p.getInt("max", Integer.MAX_VALUE);
        return current >= min && current <= max;
    }

    private static boolean checkPlayerFarmAgeDays(ServerPlayer player, EventPrecondition p) {
        PlayerStardewData data = PlayerDataManager.getPlayerData(player);
        int firstJoinDay = data.getFirstJoinDay();
        if (firstJoinDay < 0) {
            return false;
        }
        int age = StardewTimeManager.get().getAbsoluteDay() - firstJoinDay;
        int min = p.getInt("min", 0);
        int max = p.getInt("max", Integer.MAX_VALUE);
        return age >= min && age <= max;
    }

    private static boolean checkSkill(ServerPlayer player, EventPrecondition p) {
        String skillName = p.getString("skill");
        int minLevel = p.getInt("min", 0);
        if (skillName == null) return true;
        try {
            SkillType skill = SkillType.valueOf(skillName.toUpperCase(Locale.ROOT));
            PlayerStardewData data = PlayerDataManager.getPlayerData(player);
            int level = data.getRawSkillLevel(skill);
            return level >= minLevel && level <= p.getInt("max", Integer.MAX_VALUE);
        } catch (IllegalArgumentException e) {
            return true;
        }
    }

    private static boolean checkHasItem(ServerPlayer player, EventPrecondition p) {
        String itemId = p.getString("item");
        int count = p.getInt("count", 1);
        if (itemId == null || itemId.isBlank() || count <= 0) return false;
        try {
            var item = net.minecraft.core.registries.BuiltInRegistries.ITEM.get(ResourceLocation.parse(itemId));
            return item != Items.AIR && player.getInventory().countItem(item) >= count;
        } catch (Exception ignored) {
            return false;
        }
    }

    private static boolean checkHasMuseumDonation(ServerPlayer player, ServerLevel level) {
        var data = com.stardew.craft.museum.MuseumDonationData.get(level);
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            var stack = player.getInventory().getItem(slot);
            if (!com.stardew.craft.museum.MuseumDonationItems.isDonatable(stack)) continue;
            String itemId = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
            if (!data.isDonated(player.getUUID(), itemId)) return true;
        }
        return false;
    }
}
