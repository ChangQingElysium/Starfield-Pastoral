package com.stardew.craft.npc.runtime;

import com.stardew.craft.farm.SpouseResidence;
import com.stardew.craft.farm.HouseholdFurniture;
import com.stardew.craft.farm.FarmhouseInterior;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import com.stardew.craft.npc.data.HouseholdDialogueLine;
import com.stardew.craft.npc.data.NpcDataRegistry;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.player.PlayerDisplayName;
import com.stardew.craft.time.StardewTimeManager;
import com.stardew.craft.util.StardewDeterministicRandom;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.AABB;

/** The morning duty is chosen once for the residence and shared by movement and conversation. */
record FamilyMorning(int day, int line, boolean keepDefault, String topic, int childCount, BlockPos furnitureSpot, Direction localFacing) {
    static final String FURNITURE = "farmhouse_morning_furniture";

    private FamilyMorning(int day, int line, boolean keepDefault, String topic, int childCount) {
        this(day, line, keepDefault, topic, childCount, null, Direction.EAST);
    }
    private static final int SKIP = -1;
    private static final int DELIVERY = 0;

    private FamilyMorning(int day, int line, boolean keepDefault) {
        this(day,line,keepDefault,"",0);
    }

    private static HouseholdChildren.Birth birthAt(HouseholdChildren family, String npc, SpouseResidence home, java.util.UUID owner) {
        return family.births.values().stream().filter(b -> npc.equals(b.npc()) && owner.equals(b.farmer())
                && home.id().equals(b.home()) && (b.stage() == HouseholdChildren.Stage.EXPECTING
                || b.stage() == HouseholdChildren.Stage.NAMING)).findFirst().orElse(null);
    }

    static boolean expectingSoon(ServerLevel level, String npc, SpouseResidence home, java.util.UUID owner, int day) {
        var birth = birthAt(HouseholdChildren.get(level.getServer()), npc, home, owner);
        return birth != null && birth.day()-day <= 7;
    }

    static FamilyMorning resolve(ServerLevel level, String npc, SpouseResidence home, String outing,
                                          String weather, StardewTimeManager time) {
        return resolve(level, npc, home, outing, weather, time, true);
    }

    static FamilyMorning resolve(ServerLevel level, String npc, SpouseResidence home, String outing,
                                 String weather, StardewTimeManager time, boolean planIfMissing) {
        var family = HouseholdChildren.get(level.getServer());
        var children = family.children(home.id());
        int count = children.size();
        var friends = NpcFriendshipDataManager.get(level);
        var owner = friends.spouseOwner(npc);
        if (owner == null) return null;
        var birth = birthAt(family, npc, home, owner);
        int day = time.getAbsoluteDay();
        boolean expecting = birth != null && birth.day()-day <= 7;
        var youngest = count == 0 ? null : com.stardew.craft.port.PortJava.getLast(children);
        int age = youngest == null ? -1 : youngest.daysWithParents(owner,npc,day);
        if (expecting && birth.day() <= day || age == 0)
            return new FamilyMorning(day,DELIVERY,false);
        var state = friends.get(owner,npc);
        var saved = state.familyMorning;
        if (saved != null && saved.day == day && (saved.childCount == count || state.decorationDay == day)
                && (expecting || saved.line < 4439 || saved.line > 4448))
            return saved.line == SKIP ? null : saved;
        if (!planIfMissing) return null;
        var kitchen = home.position(4,1,3);
        if (!level.hasChunkAt(kitchen)) return null;
        var random = StardewDeterministicRandom.createFromDoubles(day,level.getSeed()/2,owner.getLeastSignificantBits(),0,0);
        int defaultLine = random.nextInt(5); // marriageDefaultDialogue precedes all morning duties.
        boolean recovering = age >= 1 && age <= 6;
        if (recovering) {
            state.familyMorning = childDuty(day,count,true,kitchenBlocked(level,kitchen),random);
            friends.setDirty();
            return state.familyMorning;
        }
        SpouseAffection.captureBed(level,state,day,home);
        String season = time.getSeasonName().toLowerCase(Locale.ROOT);
        var dialogue = NpcDataRegistry.dialogues().get(npc);
        var sheet = dialogue == null ? null : dialogue.getAsJsonObject("married_home");
        boolean patio = SpousePatio.saturday(npc,home,time,weather);
        if (!state.sleptInBed() || outing != null || patio || sheet == null || sheet.has(season+"_"+time.getCurrentDay())) return null;
        FamilyMorning morning;
        if (unhappy(state, day, random)) {
            var spot = HouseholdFurniture.pickStandingSpot(level, home, random);
            int line = spot == null ? 4406 : unhappyLine(random, FamilyNight.npcMale(npc));
            morning = new FamilyMorning(day, line, false, "", count, spot, Direction.EAST);
        } else if (expecting && random.nextDouble() < .5) {
            var pregnancy = select(day,birth.adoption(),FamilyNight.npcMale(npc),kitchenBlocked(level,kitchen),random);
            morning = new FamilyMorning(day,pregnancy.line,pregnancy.keepDefault,"",count);
        } else if (random.nextDouble() < .07 && (count == 1 || count == 2)) {
            morning = childDuty(day,count,false,kitchenBlocked(level,kitchen),random);
        } else {
            boolean rain = "Rain".equalsIgnoreCase(weather) || "Storm".equalsIgnoreCase(weather);
            String defaultKey = (rain ? "Rainy_Day_" : "Indoor_Day_") + defaultLine;
            var greeting = sheet.getAsJsonObject(defaultKey);
            boolean gift = greeting != null && greeting.has("gifts") && greeting.getAsJsonObject("gifts").has("0");
            boolean roommate = state.isRoommate();
            if (gift) {
                morning = kitchenBlocked(level,kitchen) ? new FamilyMorning(day,4455,false,"",count)
                        : new FamilyMorning(day,1,false,defaultKey,count);
            } else if ("GreenRain".equalsIgnoreCase(weather) || (!rain || roommate) && random.nextDouble() < .4
                    && rain == roommate && SpousePorch.clear(level,home)) {
                morning = new FamilyMorning(day,SKIP,false,"",count);
            } else if (day > state.weddingDay() && random.nextDouble() < .045 && state.decorationDay != day) {
                state.decorationDay = day;
                var result = HouseholdFurniture.redecorate(level,home,random);
                int line = result.line();
                if (line == 4490 && !kitchenBlocked(level,kitchen)) line = 0;
                if (line == 4486) line = level.random.nextBoolean() ? 4488 : 4489;
                var facing = line == 4488 || line == 4489 ? Direction.EAST : Direction.NORTH;
                morning = new FamilyMorning(day,line == 0 ? 1 : line,line == 4488 || line == 4489 || line == 4497,
                        line == 0 ? defaultKey : "",count,result.localSpot(),facing);
            } else if (rain && random.nextDouble() < .08 && !roommate
                    && state.points() / 250 < 11 && day - state.weddingDay() > 7) {
                var window = HouseholdFurniture.rainWindow(level, home);
                morning = window == null ? new FamilyMorning(day,4499,false,"",count)
                        : new FamilyMorning(day,4498,false,"",count,window.local(),window.localFacing());
            } else {
                String name = Character.toUpperCase(npc.charAt(0)) + npc.substring(1);
                String topic = defaultKey;
                var facing = Direction.NORTH;
                if (random.nextDouble() < .45) {
                    topic = "spouseRoom_" + name;
                    if ("sebastian".equals(npc) && home.hasRescuedFrogHabitat(level)) facing = Direction.SOUTH;
                } else if (random.nextDouble() < .2 && !(roommate && (time.getCurrentDay() - 1) % 7 == 4)) {
                    String mood = MarriedHomeDialogue.indoorMood(day, level.getSeed() / 2, 600, state.points() / 250, season, name);
                    if (mood != null) topic = mood;
                }
                morning = new FamilyMorning(day,1,false,topic,count,null,facing);
            }
        }
        state.familyMorning = morning;
        friends.setDirty();
        return morning.line == SKIP ? null : morning;
    }

    static boolean unhappy(NpcFriendshipDataManager.FriendshipState state, int day, StardewDeterministicRandom random) {
        int threshold = 12 - (state.lastGiftDayKey() >= day - 1 ? 1 : 0) - (state.kissed(day - 1) ? 1 : 0);
        return day - state.weddingDay() > 7 && random.nextDouble() < 1f - (float)Math.max(1, state.points() / 250) / threshold;
    }

    static int unhappyLine(StardewDeterministicRandom random, boolean male) {
        int choice = random.nextInt(10);
        if (choice < 7) return 4420 + choice;
        if (choice == 7) return male ? 4431 : random.nextInt(2) == 0 ? 4427 : 4429;
        return choice == 8 ? 4432 : 4433;
    }

    static Vec3 targetAt(ServerLevel level, SpouseResidence home, String npc, String point) {
        if (!FURNITURE.equals(point)) return FarmhouseInterior.targetAt(level, home, point);
        var friends = NpcFriendshipDataManager.get(level);
        var owner = friends.spouseOwner(npc);
        var state = owner == null ? null : friends.get(owner, npc);
        var duty = state == null ? null : state.familyMorning;
        if (duty == null || duty.day != StardewTimeManager.get().getAbsoluteDay() || duty.furnitureSpot == null) return null;
        var p = duty.furnitureSpot;
        return net.minecraft.world.phys.Vec3.atBottomCenterOf(home.position(p.getX(), p.getY(), p.getZ()));
    }

    private static FamilyMorning childDuty(int day,int count,boolean recovering,boolean blocked,StardewDeterministicRandom random) {
        if (blocked) return new FamilyMorning(day,recovering ? 4406 : count == 1 ? 4449 : 4452,false,"",count);
        return new FamilyMorning(day,1,false,(count == 1 ? "OneKid_" : "TwoKids_") + random.nextInt(4),count);
    }

    static boolean kitchenBlocked(ServerLevel level, BlockPos pos) {
        // Low rugs and floor dividers are passable; other occupants with block collision can displace the spouse.
        var standing = new AABB(pos.getX()+.2,pos.getY()+2.0/16+.001,pos.getZ()+.2,
                pos.getX()+.8,pos.getY()+1.8,pos.getZ()+.8);
        return level.getBlockCollisions(null,standing).iterator().hasNext();
    }

    static FamilyMorning select(int day, boolean adoption, boolean male, boolean blocked, StardewDeterministicRandom random) {
        int obstacle = adoption ? 4439 : male ? 4446 : random.nextDouble() < .5 ? 4442 : 4443;
        if (blocked) return new FamilyMorning(day,obstacle,false);
        boolean keep = random.nextDouble() >= .5;
        int first = adoption ? 4440 : male ? 4447 : 4444;
        return new FamilyMorning(day,first + (random.nextDouble() < .5 ? 0 : 1),keep);
    }

    boolean bedside() { return line == 4455 || line == 4490 || line == 4499 || line == 4406 || line == 4449 || line == 4452 || line == 4439 || line == 4442 || line == 4443 || line == 4446; }
    boolean due() { return line == DELIVERY; }

    String reference(ServerPlayer player,int points,String npc) {
        if (line == 4488 || line == 4489) {
            String term = points >= 2250 && !"krobus".equals(npc) ? "stardewcraft.married.endearment." +
                    endearment(player.getRandom(),PlayerDataManager.getPlayerData(player).isMale()) : "";
            return new HouseholdDialogueLine(HouseholdDialogueLine.MOOD + "4486", List.of(PlayerDisplayName.get(player),term)).reference();
        }
        if (line == 4455) return new HouseholdDialogueLine(HouseholdDialogueLine.MOOD + line, List.of(), FamilyNight.npcMale(npc)).reference();
        if (line == 4490 || line == 4499) return HouseholdDialogueLine.MOOD + line;
        if (furnitureSpot != null) {
            String key = HouseholdDialogueLine.MOOD + line;
            if (line == 4431) return key + ".0";
            return line == 4422 || line == 4498 ? new HouseholdDialogueLine(key, List.of(), FamilyNight.npcMale(npc)).reference() : key;
        }
        if (line == 4406) return "stardewcraft.married.children.obstacle.4406";
        if (line == 4449 || line == 4452)
            return "stardewcraft.married.children.obstacle." + line + (FamilyNight.npcMale(npc) ? ".male" : ".female");
        String key = HouseholdDialogueLine.EXPECTING + line;
        boolean petName = line == 4441 || line == 4445 || line == 4448;
        if (!petName && line != 4440 && line != 4444 && line != 4447) return key;
        String term = petName && points >= 2250 ? "stardewcraft.married.endearment." +
                endearment(player.getRandom(),PlayerDataManager.getPlayerData(player).isMale()) : "";
        return new HouseholdDialogueLine(key,List.of(PlayerDisplayName.get(player),term)).reference();
    }

    private static int endearment(RandomSource random,boolean male) {
        if (random.nextDouble() < .08) return switch (random.nextInt(8)) {
            case 0 -> 4507; case 1 -> 4508; case 2 -> 4509; case 3 -> 4510;
            case 4 -> male ? 4511 : 4512; case 5 -> 4513; case 6 -> 4514; default -> male ? 4515 : 4516;
        };
        return switch (random.nextInt(5)) {
            case 0 -> 4519; case 1 -> 4518; case 2 -> 4517; case 3 -> 4522; default -> 4523;
        };
    }

    CompoundTag save() {
        var tag = new CompoundTag();
        tag.putInt("Day",day); tag.putInt("Line",line); tag.putBoolean("KeepDefault",keepDefault);
        if (!topic.isEmpty()) tag.putString("Topic",topic);
        tag.putInt("Children",childCount);
        if (furnitureSpot != null) tag.putLong("FurnitureSpot", furnitureSpot.asLong());
        if (furnitureSpot != null || localFacing != Direction.EAST) tag.putString("FurnitureFacing", localFacing.getName());
        return tag;
    }

    static FamilyMorning load(CompoundTag tag) {
        return new FamilyMorning(tag.getInt("Day"),tag.getInt("Line"),tag.getBoolean("KeepDefault"),tag.getString("Topic"),tag.getInt("Children"),
                tag.contains("FurnitureSpot") ? BlockPos.of(tag.getLong("FurnitureSpot")) : null,
                java.util.Objects.requireNonNullElse(Direction.byName(tag.getString("FurnitureFacing")), Direction.EAST));
    }
}
