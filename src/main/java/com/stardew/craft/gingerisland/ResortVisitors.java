package com.stardew.craft.gingerisland;

import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.festival.FestivalService;
import com.stardew.craft.npc.data.NpcDataRegistry;
import com.stardew.craft.npc.runtime.NpcDialogueEventData;
import com.stardew.craft.npc.runtime.NpcRuntimeDataManager;
import com.stardew.craft.npc.runtime.NpcSpawnManager;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.time.StardewTimeManager;
import com.stardew.craft.util.StardewDeterministicRandom;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import com.stardew.craft.farm.FarmInstance;
import net.minecraft.server.level.ServerLevel;

/** IslandSouth.SetupIslandSchedules. The roster is chosen once per island morning, before individual routes execute. */
public final class ResortVisitors {
    public static final String LEWIS_SHORTS_DIALOGUE = "lucky_pants_lewis";
    private static final List<String> CANDIDATES = List.of("abigail","caroline","clint","demetrius","elliott",
            "emily","gus","haley","harvey","jas","jodi","alex","kent","leah","lewis","marnie","maru","pam",
            "penny","pierre","robin","sam","sebastian","shane","vincent","leo");
    static final Set<String> CHILDREN = Set.of("jas","vincent","leo");
    private static final List<List<String>> GROUPS = List.of(
            List.of("sebastian","sam","abigail"), List.of("jodi","kent","vincent","sam"),
            List.of("jodi","vincent","sam"), List.of("pierre","caroline","abigail"),
            List.of("robin","demetrius","maru","sebastian"), List.of("lewis","marnie"),
            List.of("marnie","shane","jas"), List.of("penny","jas","vincent"), List.of("pam","penny"),
            List.of("caroline","marnie","robin","jodi"), List.of("haley","penny","leah","emily","maru","abigail"),
            List.of("alex","sam","sebastian","elliott","shane","harvey"));

    private ResortVisitors() {}

    static List<String> select(long seed, int day, List<String> eligible) {
        return select(dailyRandom(seed,day),eligible);
    }

    private static StardewDeterministicRandom dailyRandom(long seed, int day) {
        return StardewDeterministicRandom.createFromDoubles(seed * 1.21, day * 2.5, 0, 0, 0);
    }

    private static List<String> select(StardewDeterministicRandom random, List<String> eligible) {
        var remaining = new ArrayList<>(eligible);
        var visitors = new ArrayList<String>();
        if (random.nextDouble() < .4) {
            for (int i = 0; i < 5; i++) drawAdult(random, remaining, visitors);
        } else {
            var group = GROUPS.get(random.nextInt(GROUPS.size()));
            if (remaining.containsAll(group)) {
                visitors.addAll(group);
                remaining.removeAll(group);
            }
            // The source re-evaluates 5 - visitors.Count after every selection.
            for (int i = 0; i < 5 - visitors.size(); i++) drawAdult(random, remaining, visitors);
        }
        return visitors;
    }

    private static void drawAdult(StardewDeterministicRandom random, List<String> remaining, List<String> visitors) {
        if (remaining.isEmpty()) return;
        int i = random.nextInt(remaining.size());
        if (!CHILDREN.contains(remaining.get(i))) visitors.add(remaining.remove(i));
    }

    private static boolean eligible(ServerLevel level, String id, StardewTimeManager time) {
        int day = time.getCurrentDay();
        int weekday = (day - 1) % 7; // Monday = 0.
        boolean available = switch (id) {
            case "clint" -> weekday == 4;
            case "robin" -> weekday == 1;
            case "marnie" -> weekday <= 1;
            case "harvey", "maru" -> weekday != 1 && weekday != 3;
            case "jas", "vincent", "penny" -> weekday != 1 && weekday != 2 && weekday != 4;
            case "emily", "pam" -> time.getCurrentSeason() != 2 || day != 15;
            case "kent" -> time.getCurrentYear() >= 2;
            case "leo" -> HutFirstParrot.leoLivesOnIsland(level);
            default -> true;
        };
        if (!available) return false;
        var state = NpcRuntimeDataManager.get(level).states().get(id);
        if (state != null && (state.isHiddenOnDay(time.getAbsoluteDay()) || "farm".equalsIgnoreCase(state.locationName()))) return false;
        var actor = NpcSpawnManager.getTrackedNpc(level,id);
        if (actor != null && actor.isInvisible()) return false;
        var schedules = NpcDataRegistry.schedules().get(id);
        var special = schedules == null ? null : schedules.get(time.getSeasonName().toLowerCase(java.util.Locale.ROOT) + "_" + day);
        return special == null || !special.toString().toLowerCase(java.util.Locale.ROOT).contains("hospital");
    }

    public static boolean visitingToday(ServerLevel level, String villager) {
        return visitingToday(level, villager, true);
    }

    public static boolean visitingToday(ServerLevel level, String villager, boolean savePlan) {
        return today(level, null, savePlan).getList("visitors",Tag.TAG_STRING).contains(StringTag.valueOf(villager))
                && !away(level,villager);
    }

    /** {@code host} null is the valley's island copy; otherwise that farm's own island copy. */
    public static boolean visitingToday(ServerLevel level, FarmInstance host, String villager) {
        return today(level, host, true).getList("visitors",Tag.TAG_STRING).contains(StringTag.valueOf(villager))
                && !away(level,villager);
    }

    public static List<String> roster(ServerLevel level) {
        return roster(level, null);
    }

    public static List<String> roster(ServerLevel level, FarmInstance host) {
        return today(level, host, true).getList("visitors", Tag.TAG_STRING).stream().map(Tag::getAsString)
                .filter(id -> !away(level,id)).toList();
    }

    // A roster already saved by an older server can still list an absent villager.
    private static boolean away(ServerLevel level,String villager) {
        var state = NpcRuntimeDataManager.get(level).states().get(villager);
        return state != null && state.isHiddenOnDay(StardewTimeManager.get().getAbsoluteDay());
    }

    public static CompoundTag activity(ServerLevel level, String villager, int slot) {
        return activity(level, null, villager, slot);
    }

    public static CompoundTag activity(ServerLevel level, FarmInstance host, String villager, int slot) {
        return today(level, host, true).getCompound("activities").getCompound(Integer.toString(slot)).getCompound(villager);
    }

    public static boolean lewisHasIslandAttire(ServerLevel level) {
        return lewisHasIslandAttire(level, null);
    }

    public static boolean lewisHasIslandAttire(ServerLevel level, FarmInstance host) {
        return today(level, host, true).getBoolean("lewis_attire");
    }

    static void prepareToday(ServerLevel level) { today(level); }

    private static CompoundTag today(ServerLevel level) {
        return today(level, null, true);
    }

    private static CompoundTag today(ServerLevel requested, FarmInstance site, boolean savePlan) {
        // An island instance keeps its own roster; the plan is stored with the valley's.
        final ServerLevel level = site == null ? requested : requested.getServer().getLevel(ModDimensions.STARDEW_VALLEY);
        if (site != null && (level == null || !IslandParrotWorks.RESORT.completed(site))) return new CompoundTag();
        if (level.dimension() != ModDimensions.STARDEW_VALLEY) return new CompoundTag();
        var farm = site != null ? java.util.Optional.of(site) : IslandParrotWorks.RESORT.farm(level);
        if (farm.isEmpty()) return new CompoundTag();
        var host = farm.get();
        var time = StardewTimeManager.get();
        int day = time.getAbsoluteDay();
        var owner = PlayerDataManager.getPlayerData(host.getOwnerUUID());
        // An upgrade finished today is visible now. Its first visitor schedule is tomorrow's.
        if (!ResortHours.openToday(level,host,day) || owner.wasMailFlagQueuedOn("Island_Resort",day)
                || FestivalService.isFestivalDay() || !FestivalService.getActivePassiveFestivalsToday().isEmpty()
                || IslandWeather.forecast(level,host.getInstanceId()).rain()) return new CompoundTag();

        var storage = level.getServer().getCommandStorage();
        var key = ResourceLocation.fromNamespaceAndPath("stardewcraft","resort_visitors/" + host.getInstanceId());
        var saved = storage.get(key);
        boolean newDay = !saved.contains("day") || saved.getInt("day") != day;
        if (newDay || savePlan && !saved.contains("activities")) {
            var random = dailyRandom(level.getSeed(),day);
            var eligible = CANDIDATES.stream().filter(id -> eligible(level,id,time)).toList();
            List<String> roster;
            if (newDay) {
                roster = select(random,eligible);
                var names = new ListTag();
                roster.forEach(id -> names.add(StringTag.valueOf(id)));
                saved = new CompoundTag();
                saved.putInt("day",day);
                saved.put("visitors",names);
                if (roster.contains("lewis")) {
                    var topics = NpcDialogueEventData.get(level.getServer());
                    saved.putBoolean("lewis_attire", topics.isActive(host.getOwnerUUID(), LEWIS_SHORTS_DIALOGUE)
                            || host.getMembers().stream().anyMatch(member -> topics.isActive(member, LEWIS_SHORTS_DIALOGUE)));
                }
            } else {
                roster = saved.getList("visitors",Tag.TAG_STRING).stream().map(Tag::getAsString).toList();
                select(random,eligible);
            }
            if (savePlan) {
                saved.put("activities",ResortActivities.plan(random,roster));
                storage.set(key,saved);
            }
        }
        return saved;
    }
}
