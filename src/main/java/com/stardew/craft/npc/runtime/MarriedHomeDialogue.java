package com.stardew.craft.npc.runtime;

import com.google.gson.JsonObject;
import com.stardew.craft.entity.npc.StardewNpcEntity;
import com.stardew.craft.farm.SpouseResidence;
import com.stardew.craft.festival.desert.DesertFestivalService;
import com.stardew.craft.fishpond.service.FishPondQualifiedItemService;
import com.stardew.craft.npc.data.NpcDataRegistry;
import com.stardew.craft.time.StardewTimeManager;
import com.stardew.craft.util.StardewDeterministicRandom;
import com.stardew.craft.weather.WeatherManager;
import java.util.List;
import java.util.Locale;
import com.stardew.craft.npc.data.HouseholdDialogueLine;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;

final class MarriedHomeDialogue {
    private record Greeting(int period, String key, FamilyMorning duty) {
        Greeting(int period,String key) { this(period,key,null); }
    }
    private MarriedHomeDialogue() {}

    /** Null outside this relationship's household, empty after the current conversation is exhausted. */
    static String next(ServerPlayer player, StardewNpcEntity actor, String npc,
                       NpcFriendshipDataManager.FriendshipState state, JsonObject dialogue) {
        return select(player, actor, npc, state, dialogue, true);
    }

    /** Mirrors next's null and empty results. A nonempty value announces an available line. */
    static String peek(ServerPlayer player, StardewNpcEntity actor, String npc,
                       NpcFriendshipDataManager.FriendshipState state, JsonObject dialogue) {
        return select(player, actor, npc, state, dialogue, false);
    }

    private static String select(ServerPlayer player, StardewNpcEntity actor, String npc,
                                 NpcFriendshipDataManager.FriendshipState state, JsonObject dialogue, boolean advance) {
        if (!state.isMarried() || dialogue == null || !(dialogue.get("married_home") instanceof JsonObject sheet)) return null;
        var level = player.serverLevel();
        var house = SpouseResidence.of(level,npc,advance);
        if (house == null) return null;
        int day = StardewTimeManager.get().getAbsoluteDay();
        boolean wedding = state.celebratingOn(day);
        boolean onPorch = (wedding || state.porchDecisionDay == day && state.porchLine >= 0)
                && actor.blockPosition().equals(house.porchStandingSpot())
                && player.distanceToSqr(actor) <= 36;
        var patio = SpousePatio.of(npc);
        boolean onPatio = state.atPatio && state.patioDay == StardewTimeManager.get().getAbsoluteDay() && patio != null
                && actor.blockPosition().equals(patio.spot(house)) && player.distanceToSqr(actor) <= 36;
        if (!onPatio && !onPorch && (!house.contains(actor.blockPosition()) || !house.contains(player.blockPosition()))) return null;
        var time = StardewTimeManager.get();
        int minutes = time.getCurrentTime();
        if (minutes < 360 || minutes >= 1320 && !onPatio) return "";
        var weather = WeatherManager.getCurrentWeather(level);
        if (wedding && minutes < 660) {
            if (!onPorch) return "";
            var key = "stardewcraft.marriage.after_wedding";
            int stamp = day * 4;
            int index = state.nextHomePart(stamp,key);
            if (index < 0 || index >= 2) return "";
            if (advance) readPart(player, state, stamp, key, index + 1);
            return new com.stardew.craft.npc.data.NpcDialoguePart(key,index,2).reference();
        }
        if (advance) SpouseAffection.captureBed(level,state,day,house);
        var children = HouseholdChildren.get(level.getServer()).children(house.id());
        if (!children.isEmpty()) {
            var youngest = com.stardew.craft.port.PortJava.getLast(children);
            if (youngest.daysWithParents(player.getUUID(),npc,day) == 0
                    && !state.hasGreetedChild(youngest.id(),day)) {
                String arrival = children.size() == 2 ? "NewChild_SecondChild" + (advance ? 1 + player.getRandom().nextInt(2) : 1)
                        : youngest.adopted() ? "NewChild_Adoption" : "NewChild_FirstChild";
                if (sheet.get(arrival) instanceof JsonObject row) {
                    String key = row.get("text").getAsString() + ".0";
                    if (!advance) return key;
                    state.greetedChild = youngest.id();
                    NpcFriendshipDataManager.get(level).setDirty();
                    return new HouseholdDialogueLine(key,children.stream().map(HouseholdChildren.Child::name).toList(),
                            FamilyNight.npcMale(npc)).reference();
                }
            }
        }
        if ("GreenRain".equalsIgnoreCase(weather)) return null;
        boolean porchToday = state.porchDecisionDay == day && state.porchLine >= 0;
        var greeting = choose(player,npc,state,house,sheet,weather,time,wedding || porchToday && (onPorch || minutes >= 780),onPatio,advance);
        var morning = greeting.duty;
        if (morning != null && morning.due()) return "";
        int stamp = day * 4 + greeting.period;
        String conversation = morning == null ? greeting.key : "expecting_" + morning.line();
        int cursor = state.nextHomePart(stamp,conversation);
        if (cursor < 0) return "";
        boolean outdoorMorning = greeting.period == 0 && porchToday && greeting.key.startsWith("Outdoor_");
        int porchPages = outdoorMorning ? SpouseChores.pages(state) : 0;
        if (cursor < porchPages) {
            if (advance) readPart(player, state, stamp, conversation, cursor + 1);
            return SpouseChores.line(level, house.farm(), npc, state, cursor);
        }
        if (outdoorMorning && state.chore == SpouseChores.Result.ALREADY_WET) return "";
        var row = sheet.getAsJsonObject(greeting.key);
        int ordinaryParts = row == null || morning != null && !morning.keepDefault() ? 0 : row.get("parts").getAsInt();
        if (morning != null && cursor == ordinaryParts) {
            if (!advance) return conversation;
            readPart(player, state, stamp, conversation, cursor + 1);
            return morning.reference(player,state.points(),npc);
        }
        if (morning != null && (morning.line() == 4488 || morning.line() == 4489) && cursor == ordinaryParts + 1) {
            if (advance) readPart(player, state, stamp, conversation, cursor + 1);
            String key = HouseholdDialogueLine.MOOD + morning.line();
            return morning.line() == 4488 ? new HouseholdDialogueLine(key,List.of(),FamilyNight.npcMale(npc)).reference() : key;
        }
        if (morning != null && morning.line() == 4431 && cursor == ordinaryParts + 1) {
            if (advance) readPart(player, state, stamp, conversation, cursor + 1);
            return HouseholdDialogueLine.MOOD + "4431.1";
        }
        if (row == null) return morning == null ? null : "";
        if (cursor - porchPages >= ordinaryParts) {
            if (porchToday && greeting.period == 0 && greeting.key.startsWith("Rainy_Day_")) {
                var outside = sheet.getAsJsonObject("Outdoor_"+state.porchLine);
                if (outside != null && cursor-ordinaryParts < outside.get("parts").getAsInt()) {
                    if (advance) readPart(player, state, stamp, conversation, cursor + 1);
                    return outside.get("text").getAsString()+"."+(cursor-ordinaryParts);
                }
            }
            return "";
        }
        int index = cursor - porchPages;
        if (!advance) return row.get("text").getAsString() + "." + index;
        final int start = index;
        if (row.has("choices") && row.getAsJsonArray("choices").asList().stream().anyMatch(n -> n.getAsInt() == start)) {
            if (player.getRandom().nextBoolean()) index++;
            cursor += 2;
        } else cursor++;
        readPart(player, state, stamp, conversation, cursor);
        if (row.has("gifts")) {
            var ids = row.getAsJsonObject("gifts").getAsJsonArray(Integer.toString(index));
            if (ids != null) {
                var id = ids.get(player.getRandom().nextInt(ids.size())).getAsString();
                var gift = FishPondQualifiedItemService.createItemStack("(O)" + id,1);
                if (!gift.isEmpty()) NpcGiftReturns.deliver(player,BuiltInRegistries.ITEM.getKey(gift.getItem()));
            }
        }
        String key = row.get("text").getAsString() + "." + index;
        if (greeting.key.startsWith("OneKid_") || greeting.key.startsWith("TwoKids_")) {
            return new HouseholdDialogueLine(key, children.stream().map(HouseholdChildren.Child::name).toList()).reference();
        }
        return key;
    }

    private static void readPart(ServerPlayer player, NpcFriendshipDataManager.FriendshipState state,
                                 int period, String conversation, int next) {
        state.readHomePart(period, conversation, next);
        NpcFriendshipDataManager.get(player.serverLevel()).setDirty();
    }

    private static Greeting choose(ServerPlayer player, String npc,
                                   NpcFriendshipDataManager.FriendshipState state, SpouseResidence house,
                                   JsonObject sheet, String weather, StardewTimeManager time, boolean porch, boolean patio,
                                   boolean advance) {
        var level = player.serverLevel();
        int minutes = time.getCurrentTime(), clock = minutes / 60 * 100 + minutes % 60;
        int day = time.getAbsoluteDay();
        long seed = level.getSeed() / 2, farmer = player.getUUID().getLeastSignificantBits();
        String name = Character.toUpperCase(npc.charAt(0)) + npc.substring(1);
        String season = time.getSeasonName().toLowerCase(Locale.ROOT);
        boolean rain = "rain".equalsIgnoreCase(weather) || "storm".equalsIgnoreCase(weather);
        boolean silentFriday = "krobus".equals(npc) && (time.getCurrentDay()-1) % 7 == 4;
        if (patio || porch && clock < 1800) {
            if (!silentFriday && clock >= 1100) {
                var afternoon = StardewDeterministicRandom.createFromDoubles(day,seed,1100,0,0);
                return new Greeting(1,afternoon.nextDouble() < .2 ? "Outdoor_" + name : "Outdoor_"+afternoon.nextInt(5));
            }
            if (patio) return new Greeting(0,"patio_" + name);
            var morning = StardewDeterministicRandom.createFromDoubles(day,seed,farmer,0,0);
            return new Greeting(0,state.isRoommate() ? "Rainy_Day_"+morning.nextInt(5) : "Outdoor_"+state.porchLine);
        }
        var plan = NpcScheduleRuntimeService.marriedDay(level,npc,NpcDataRegistry.schedules().get(npc),time,
                weather,DesertFestivalService.isFestivalDay(),advance);
        String outing = plan.key();
        if (state.celebratingOn(day)) outing = null;
        String activity = "marriageJob".equals(outing) ? "job"
                : outing != null && outing.matches("marriage_(Mon|Tue|Wed|Thu|Fri|Sat|Sun)") ? "fun" : null;
        if (activity != null && clock > 1300) {
            var returnTime = plan.nodes().stream().filter(n -> "farmhouse".equals(n.location()))
                    .mapToInt(n -> n.time()).max().orElse(Integer.MAX_VALUE);
            if (returnTime <= clock && (returnTime >= 1800 || clock < 1800))
                return new Greeting(2,activity + "Return_" + name);
        }
        if (!silentFriday && clock >= 1800) {
            var random = StardewDeterministicRandom.createFromDoubles(day,seed,1800,farmer,0);
            int suffix = random.nextInt(rain ? 7 : 6) - 1;
            return new Greeting(3,(rain ? "Rainy" : "Indoor") + "_Night_" + (suffix < 0 ? name : suffix));
        }
        if (!silentFriday && clock >= 1100) {
            String topic = indoorMood(day, seed, 1100, state.points() / 250, season, name);
            if (topic != null) return new Greeting(1, topic);
        }
        var random = StardewDeterministicRandom.createFromDoubles(day,seed,farmer,0,0);
        int defaultLine = random.nextInt(5);
        var duty = FamilyMorning.resolve(level,npc,house,outing,weather,time,advance);
        if (duty != null) {
            if (!duty.topic().isEmpty()) return new Greeting(0,duty.topic());
            return new Greeting(0,(rain ? "Rainy_Day_" : "Indoor_Day_") + defaultLine,duty);
        }
        if (!state.sleptInBed()) {
            return new Greeting(0,"NoBed_" + random.nextInt(4));
        }
        String date = season + "_" + time.getCurrentDay();
        if (sheet.has(date)) return new Greeting(0,date);
        if (activity != null) return new Greeting(0,activity + "Leave_" + name);
        return new Greeting(0,(rain ? "Rainy_Day_" : "Indoor_Day_") + defaultLine);
    }

    static String indoorMood(int day, long seed, int at, int hearts, String season, String name) {
        var random = StardewDeterministicRandom.createFromDoubles(day, seed, at, 0, 0);
        if (random.nextDouble() >= .5) return null;
        String prefix;
        if (hearts < 9) prefix = random.nextDouble() < hearts / 11.0F ? "Neutral_" : "Bad_";
        else if (random.nextDouble() < .05) return season + "_" + name;
        else if (hearts >= 10 && random.nextDouble() < .5 || hearts >= 11 && random.nextDouble() < .75
                || hearts >= 12 && random.nextDouble() < .95) prefix = "Good_";
        else prefix = "Neutral_";
        return prefix + random.nextInt(10);
    }
}
