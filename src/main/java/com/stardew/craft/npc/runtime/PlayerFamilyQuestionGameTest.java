package com.stardew.craft.npc.runtime;

import com.stardew.craft.farm.SpouseResidence;
import com.stardew.craft.npc.runtime.HouseholdChildren.Stage;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.time.StardewTimeManager;
import static com.stardew.craft.npc.runtime.FamilyNightWindow.ready;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import net.minecraftforge.event.entity.player.PlayerEvent;

/** Run after Robin delivers the nursery on the generated farm, before any children are added. */
public final class PlayerFamilyQuestionGameTest {
    private PlayerFamilyQuestionGameTest() {}

    @SuppressWarnings("unchecked")
    public static void run(GameTestHelper h,ServerLevel level,SpouseResidence home) {
        var server = level.getServer();
        var family = HouseholdChildren.get(server);
        var pair = NpcFriendshipDataManager.get(level).farmers();
        var clock = StardewTimeManager.get();
        int savedDay = clock.getAbsoluteDay();
        var ownerWindows = new ArrayList<FamilyNightWindow.Window>();
        var otherWindows = new ArrayList<FamilyNightWindow.Window>();
        var owner = MarriageHouseholdGameTests.recordingPlayer(level,home.farm().getOwnerUUID(),"Builder",p -> {
            if (p instanceof FamilyNightWindow.Window w) ownerWindows.add(w);
        });
        var other = MarriageHouseholdGameTests.recordingPlayer(level,UUID.randomUUID(),"Partner",p -> {
            if (p instanceof FamilyNightWindow.Window w) otherWindows.add(w);
        });
        Map<UUID,ServerPlayer> lookup;
        List<ServerPlayer> online;
        try {
            var byId = PlayerList.class.getDeclaredField("playersByUUID");
            var all = PlayerList.class.getDeclaredField("players");
            byId.setAccessible(true);
            all.setAccessible(true);
            lookup = (Map<UUID,ServerPlayer>)byId.get(server.getPlayerList());
            online = (List<ServerPlayer>)all.get(server.getPlayerList());
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
        h.assertTrue(pair.engage(owner.getUUID(),other.getUUID(),1) && pair.finish(owner.getUUID(),1),"Married at start of nursery test");
        for (var player : List.of(owner,other)) {
            online.add(player);
            lookup.put(player.getUUID(),player);
        }
        int day = savedDay;
        try {
            for (String branch : List.of("not_now","withdraw","decline","decline_adoption","disconnect","offline_recovery","birth","adopt")) {
                boolean adopt = branch.equals("adopt") || branch.equals("decline_adoption") || branch.equals("withdraw");
                boolean male = PlayerDataManager.getPlayerData(owner).isMale();
                PlayerDataManager.getPlayerData(other).setProfile("Partner","Home",adopt == male ? 0 : 1);
                owner.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(home.position(11,1,6)));
                for (int n=0;n<500;n++) {
                    date(++day);
                    other.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(home.farm().getSpawnPoint()));
                    FamilyNight.overnight(level,day);
                    h.assertTrue(family.births.isEmpty(),"Sleeping in different locations cannot trigger tonight's question");
                    other.setPos(owner.position());
                    FamilyNight.overnight(level,day);
                    if (!family.births.isEmpty()) break;
                }
                h.assertTrue(family.births.size()==1,"Same home produced a personal overnight question");
                var birth = family.births.values().iterator().next();
                var sender = birth.farmer().equals(owner.getUUID()) ? owner : other;
                var receiver = sender==owner ? other : owner;
                var sent = sender==owner ? ownerWindows : otherWindows;
                var received = sender==owner ? otherWindows : ownerWindows;
                sent.clear();
                received.clear();
                ready(sender);
                ready(receiver);
                h.assertTrue(birth.stage()==Stage.ASK && birth.adoption()==adopt && sent.size()==1 && received.isEmpty()
                        && key(com.stardew.craft.port.PortJava.getFirst(sent)).endsWith(adopt ? "HavePlayerBabyQuestion_Adoption" : "HavePlayerBabyQuestion"),
                        "Only the first player gets the personal overnight question");
                if (branch.equals("not_now")) {
                    FamilyNight.answer(sender,birth.id(),false,"");
                    ready(receiver);
                    h.assertTrue(family.births.isEmpty() && received.isEmpty(),"Not now creates no partner invitation");
                    com.stardew.craft.StardewCraft.LOGGER.info("[FAMILY-QUESTION] not_now passed, question day {}",birth.day());
                    continue;
                }
                FamilyNight.answer(sender,birth.id(),true,"");
                ready(sender);
                ready(receiver);
                h.assertTrue(family.births.get(birth.id()).stage()==Stage.ASK_PARTNER
                        && com.stardew.craft.port.PortJava.getLast(sent).kind()==FamilyNightWindow.Kind.WAITING
                        && com.stardew.craft.port.PortJava.getLast(received).kind()==FamilyNightWindow.Kind.PARTNER_QUESTION
                        && key(com.stardew.craft.port.PortJava.getLast(received)).contains(adopt ? ".AskedToAdoptBaby_" : ".AskedToHaveBaby_"),
                        "Independent waiting screen and partner yes/no before a due date");
                FarmerProposalService.answer(sender,birth.id(),true);
                h.assertTrue(family.births.get(birth.id()).stage()==Stage.ASK_PARTNER,"A repeated yes cannot consent for the spouse");
                if (branch.equals("disconnect")) {
                    FarmerProposalService.logout(new PlayerEvent.PlayerLoggedOutEvent(receiver));
                    h.assertTrue(!family.births.containsKey(birth.id()) && com.stardew.craft.port.PortJava.getLast(sent).kind()==FamilyNightWindow.Kind.QUESTION_END,
                            "Disconnect during the live proposal releases the sender");
                } else if (branch.equals("offline_recovery")) {
                    online.remove(receiver);
                    lookup.remove(receiver.getUUID());
                    ready(sender);
                    h.assertTrue(!family.births.containsKey(birth.id()) && com.stardew.craft.port.PortJava.getLast(sent).kind()==FamilyNightWindow.Kind.QUESTION_END,
                            "An orphaned invitation closes when the other spouse is offline without a logout callback");
                    online.add(receiver);
                    lookup.put(receiver.getUUID(),receiver);
                } else if (branch.equals("withdraw")) {
                    FarmerProposalService.answer(sender,birth.id(),false);
                    FarmerProposalService.answer(receiver,birth.id(),true);
                    h.assertTrue(!family.births.containsKey(birth.id()) && key(com.stardew.craft.port.PortJava.getLast(received)).endsWith("proposal_withdrawn"),
                            "Withdrawal beats a late accept");
                } else {
                    boolean accept = !branch.startsWith("decline");
                    FarmerProposalService.answer(receiver,birth.id(),accept);
                    String result = (adopt ? "AskedToAdoptBaby_" : "AskedToHaveBaby_") + (accept ? "Accepted_" : "Rejected_")
                            + (PlayerDataManager.getPlayerData(receiver).isMale() ? "Male" : "Female");
                    h.assertTrue(com.stardew.craft.port.PortJava.getLast(sent).kind()==FamilyNightWindow.Kind.QUESTION_END && key(com.stardew.craft.port.PortJava.getLast(sent)).endsWith(result),
                            "Sender receives the partner's gendered response: "+result);
                    if (accept) {
                        var expecting = family.births.get(birth.id());
                        h.assertTrue(expecting.stage()==Stage.EXPECTING && expecting.day()==day+14,"Both parents confirmed the same due date");
                        FarmerProposalService.answer(receiver,birth.id(),false);
                        FarmerProposalService.logout(new PlayerEvent.PlayerLoggedOutEvent(receiver));
                        for (int i=1;i<=13;i++) {
                            date(++day);
                            FamilyNight.overnight(level,day);
                            h.assertTrue(family.births.get(birth.id()).equals(expecting),"No early delivery on waiting day "+i);
                        }
                        if (adopt) {
                            online.remove(receiver);
                            lookup.remove(receiver.getUUID());
                            date(++day);
                            NpcFriendshipDailyService.onNewDay(server.overworld(),day-1,day);
                            FamilyNight.overnight(level,day);
                            h.assertTrue(family.births.get(birth.id()).equals(expecting),"The due date survives an offline spouse");
                            online.add(receiver);
                            lookup.put(receiver.getUUID(),receiver);
                        }
                        date(++day);
                        NpcFriendshipDailyService.onNewDay(server.overworld(),day-1,day);
                        FamilyNight.overnight(level,day);
                        ready(other);
                        ready(owner);
                        h.assertTrue(com.stardew.craft.port.PortJava.getLast(otherWindows).kind()==FamilyNightWindow.Kind.COUPLE_ARRIVAL
                                && com.stardew.craft.port.PortJava.getLast(ownerWindows).kind()==FamilyNightWindow.Kind.NOTICE,"First child: the ring recipient names");
                        FamilyNight.readArrival(other,birth.id());
                        FamilyNight.answer(other,birth.id(),true,"River");
                        var child = family.child(birth.id());
                        h.assertTrue(child!=null && child.adopted()==adopt && child.birthday()==day
                                && child.home().equals(home.id()) && child.name().equals("River"),"Night question to named child");
                        FamilyNight.answer(owner,birth.id(),false,"");
                        if (level.getEntity(child.id()) instanceof CribInfant baby) baby.discard();
                        family.removeChildren(List.of(child));
                    } else h.assertTrue(!family.births.containsKey(birth.id()),"Refusal has no due date");
                }
                com.stardew.craft.StardewCraft.LOGGER.info("[FAMILY-QUESTION] {} passed, home {}, question day {}, final day {}",
                        branch,home.id(),birth.day(),day);
            }
            pair.divorce(owner.getUUID(),other.getUUID());
            npcQuestions(h,level,home,owner,other,ownerWindows,otherWindows,day);
        } finally {
            date(savedDay);
            for (var player : List.of(owner,other)) {
                online.remove(player);
                lookup.remove(player.getUUID());
            }
            pair.divorce(owner.getUUID(),other.getUUID());
        }
    }

    private static void npcQuestions(GameTestHelper h, ServerLevel level, SpouseResidence home, ServerPlayer owner,
                                     ServerPlayer visitor, List<FamilyNightWindow.Window> windows,
                                     List<FamilyNightWindow.Window> visitorWindows, int day) {
        var family = HouseholdChildren.get(level.getServer());
        var friends = NpcFriendshipDataManager.get(level);
        var profile = PlayerDataManager.getPlayerData(owner);
        var id = owner.getUUID();
        // The literal gender groups come from Data/Characters, independently of the production lookup.
        var husbands = List.of("alex","elliott","harvey","sam","sebastian","shane");
        var wives = List.of("abigail","emily","haley","leah","maru","penny");
        var originalProfile = profile.toNBT(level.registryAccess());
        var runtime = NpcRuntimeDataManager.get(level);
        var elliott = runtime.states().get("elliott");
        var originalElliott = elliott == null ? null : elliott.toNbt();
        try {
            for (String npc : java.util.stream.Stream.concat(husbands.stream(),wives.stream()).toList()) {
                var relationship = friends.getOrCreate(id,npc);
                relationship.addPoints(3500,3500);
                h.assertTrue(friends.engage(id,npc,day,home.farm().getInstanceId())
                        && friends.finishWedding(id,day),"Married "+npc);
                day += 7;
                for (boolean adopt : List.of(false,true)) {
                    boolean playerMale = husbands.contains(npc) == adopt;
                    profile.setProfile("Robinwood","Home",playerMale ? 0 : 1);
                    owner.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(home.position(11,1,6)));
                    visitor.setPos(owner.position());
                    for (boolean accept : List.of(false,true)) {
                        // Select a winning roll so the location and tour checks cannot pass by chance.
                        day = nextQuestionDay(level,id,day+1);
                        if (npc.equals("elliott") && !adopt && !accept) {
                            date(day-1);
                            ElliottReadingTour.depart(owner);
                            for (int n=0;n<6;n++) {
                                date(day+n);
                                FamilyNight.overnight(level,day+n);
                                h.assertTrue(family.births.isEmpty(),"Elliott away on tour night "+(n+1));
                            }
                            com.stardew.craft.StardewCraft.LOGGER.info("[NPC-TOUR] No personal question on six away days beginning {}",day);
                            day = nextQuestionDay(level,id,day+6);
                        }
                        date(day);
                        owner.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(home.farm().getSpawnPoint()));
                        FamilyNight.overnight(level,day);
                        h.assertTrue(family.births.isEmpty(),"A visitor alone in the nursery cannot trigger "+npc);
                        owner.setPos(visitor.position());
                        FamilyNight.overnight(level,day);
                        h.assertTrue(family.births.size()==1,"Overnight question for "+npc);
                        var birth = family.births.values().iterator().next();
                        windows.clear();
                        visitorWindows.clear();
                        ready(owner);
                        ready(visitor);
                        h.assertTrue(birth.npc().equals(npc) && birth.adoption()==adopt && visitorWindows.isEmpty()
                                && windows.size()==1 && com.stardew.craft.port.PortJava.getFirst(windows).kind()==FamilyNightWindow.Kind.QUESTION
                                && key(com.stardew.craft.port.PortJava.getFirst(windows)).endsWith(adopt ? ".HaveBabyQuestion_Adoption" : ".HaveBabyQuestion")
                                && ((TranslatableContents)com.stardew.craft.port.PortJava.getFirst(windows).message().getContents()).getArgs()[0]
                                    instanceof net.minecraft.network.chat.Component who && who.getString().equals("Robinwood"),
                                "Private question addressed to the farmer from "+npc);
                        FamilyNight.answer(visitor,birth.id(),true,"");
                        h.assertTrue(family.births.get(birth.id()).equals(birth),"Visitor cannot consent for "+npc);
                        FamilyNight.answer(owner,birth.id(),accept,"");
                        if (!accept) {
                            h.assertTrue(family.births.isEmpty(),"Not now leaves no due date");
                            continue;
                        }
                        var expecting = family.births.get(birth.id());
                        h.assertTrue(expecting.stage()==Stage.EXPECTING && expecting.day()==day+14,"Due date for "+npc);
                        for (int n=1;n<14;n++) {
                            date(++day);
                            if (npc.equals("elliott") && adopt && n==13) ElliottReadingTour.depart(owner);
                            FamilyNight.overnight(level,day);
                            h.assertTrue(family.births.get(birth.id()).equals(expecting),"Early delivery for "+npc);
                        }
                        date(++day);
                        if (npc.equals("elliott") && adopt)
                            h.assertTrue(runtime.getOrCreate(npc).isHiddenOnDay(day),"Adoption due during the reading tour");
                        FamilyNight.overnight(level,day);
                        ready(owner);
                        ready(visitor);
                        String intro = adopt ? "Adoption" : playerMale ? "SpouseMother" : "PlayerMother";
                        h.assertTrue(visitorWindows.isEmpty() && com.stardew.craft.port.PortJava.getLast(windows).kind()==FamilyNightWindow.Kind.NAME
                                && key(com.stardew.craft.port.PortJava.getLast(windows)).endsWith(".BirthMessage_"+intro),"Arrival text for "+npc);
                        FamilyNight.answer(owner,birth.id(),true,"River");
                        var child = family.child(birth.id());
                        h.assertTrue(child!=null && child.npc().equals(npc) && child.farmer().equals(id)
                                && child.adopted()==adopt && child.birthday()==day && child.home().equals(home.id())
                                && child.name().equals("River"),"Named child in the correct nursery for "+npc);
                        CribInfant.visit(level,home,day);
                        h.assertTrue(level.getEntity(child.id()) instanceof CribInfant,"Newborn in crib for "+npc);
                        level.getEntity(child.id()).discard();
                        family.removeChildren(List.of(child));
                        com.stardew.craft.StardewCraft.LOGGER.info("[NPC-FAMILY] {} {}: declined, asked again on {}, named on {}",
                                npc,adopt ? "adoption" : "birth",birth.day(),day);
                    }
                }
                relationship.divorce();
            }
            var roommate = friends.getOrCreate(id,"krobus");
            roommate.addPoints(3500,3500);
            h.assertTrue(friends.engage(id,"krobus",day,home.farm().getInstanceId()) && friends.finishWedding(id,day),
                    "Fixture moved Krobus into the upgraded farmhouse");
            var legacy = friends.save(new net.minecraft.nbt.CompoundTag());
            for (int i=0;i<legacy.getInt("PlayerCount");i++) {
                var playerTag = legacy.getCompound("Player_"+i);
                if (!playerTag.getUUID("UUID").equals(id)) continue;
                for (int n=0;n<playerTag.getInt("NpcCount");n++) {
                    var record = playerTag.getCompound("Npc_"+n);
                    if (record.getString("NpcId").equals("krobus")) record.remove("Roommate");
                }
            }
            var loaded = NpcFriendshipDataManager.load(legacy,level.registryAccess());
            var restored = loaded.get(id,"krobus");
            h.assertTrue(restored.isRoommate() && restored.isMarried() && !restored.isDating() && restored.weddingDay()==day
                    && restored.toNbt().getBoolean("Roommate") && restored.toNbt().getUUID("HomeFarm").equals(home.farm().getInstanceId()),
                    "Legacy Krobus household round trip restores the roommate flag and preserves date and house");
            owner.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(home.position(11,1,6)));
            day = nextQuestionDay(level,id,day+7);
            date(day);
            FamilyNight.overnight(level,day);
            h.assertTrue(family.births.isEmpty(),"Roommate never asks for a child");
            com.stardew.craft.StardewCraft.LOGGER.info("[NPC-ROOMMATE] Legacy Krobus flag restored; roommate home passed overnight roll on {}",day);
        } finally {
            friends.clearPlayer(id);
            PlayerDataManager.get().savePlayerData(id,com.stardew.craft.player.PlayerStardewData.fromNBT(originalProfile,id,level.registryAccess()));
            if (originalElliott == null) runtime.states().remove("elliott");
            else runtime.states().put("elliott",NpcRuntimeState.fromNbt(originalElliott));
            runtime.setDirty();
        }
    }

    private static int nextQuestionDay(ServerLevel level, UUID farmer, int firstDay) {
        for (int day=firstDay;day<firstDay+1000;day++) {
            var roll = com.stardew.craft.util.StardewDeterministicRandom.createFromDoubles(day,level.getSeed()/2L,
                    470124797,farmer.getLeastSignificantBits(),0);
            if (roll.nextDouble()<.05) return day;
        }
        throw new AssertionError("No eligible random roll in 1000 days");
    }

    private static String key(FamilyNightWindow.Window w) {
        return ((TranslatableContents)w.message().getContents()).getKey();
    }

    private static void date(int day) {
        var clock = StardewTimeManager.get();
        clock.setCurrentYear(1+(day-1)/112);
        clock.setCurrentSeason((day-1)/28%4);
        clock.setCurrentDay(1+(day-1)%28);
    }
}
