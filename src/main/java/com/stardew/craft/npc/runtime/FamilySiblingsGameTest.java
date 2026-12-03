package com.stardew.craft.npc.runtime;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.building.runtime.BuildingWorldData;
import com.stardew.craft.building.runtime.BuildingMoveLift;
import com.stardew.craft.building.runtime.BuildingTransfer;
import com.stardew.craft.building.runtime.PrefabDefinitions;
import com.stardew.craft.building.runtime.UtilityBuildings;
import com.stardew.craft.farm.FarmInstanceRegistry;
import com.stardew.craft.farm.FarmType;
import com.stardew.craft.farm.SpouseResidence;
import com.stardew.craft.time.StardewTimeManager;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import static com.stardew.craft.npc.runtime.FamilySettlementGameTest.date;
import static com.stardew.craft.npc.runtime.HouseholdChildren.Stage;

/** Two consecutive births in each marriage, including a change of address while expecting. */
final class FamilySiblingsGameTest {
    @SuppressWarnings("unchecked")
    static void run(GameTestHelper h, ServerLevel level, SpouseResidence main) {
        var server = level.getServer();
        var farms = FarmInstanceRegistry.get(server);
        var buildings = BuildingWorldData.get(server);
        var friends = NpcFriendshipDataManager.get(level);
        var family = HouseholdChildren.get(server);
        var oldFarm = farms.createFarm(UUID.randomUUID(),"Former","Earlier address",FarmType.STANDARD);
        var clock = StardewTimeManager.get();
        int originalDay = clock.getAbsoluteDay();
        var packets = new ArrayList<FamilyNightWindow.Window>();
        var parent = MarriageHouseholdGameTests.recordingPlayer(level,UUID.randomUUID(),"Resident",p -> {});
        var owner = MarriageHouseholdGameTests.recordingPlayer(level,main.farm().getOwnerUUID(),"Proposer",p -> {});
        var spouse = MarriageHouseholdGameTests.recordingPlayer(level,UUID.randomUUID(),"Recipient",p -> {});
        var cabins = new ArrayList<UUID>();
        try {
            var list = PlayerList.class.getDeclaredField("players");
            var index = PlayerList.class.getDeclaredField("playersByUUID");
            list.setAccessible(true); index.setAccessible(true);
            var online = (List<ServerPlayer>)list.get(server.getPlayerList());
            var lookup = (Map<UUID,ServerPlayer>)index.get(server.getPlayerList());
            try {
                FamilySettlementGameTest.prepareNursery(h,level,main,owner);
                var anchor = main.position(0,0,80);
                var reservation = PrefabDefinitions.transform(PrefabDefinitions.get(UtilityBuildings.CABIN).reservation(),
                        anchor,PrefabDefinitions.rotation(net.minecraft.core.Direction.SOUTH));
                var old = MarriageHouseholdGameTests.deliveryCabin(h,level,oldFarm,parent.getUUID(),anchor,0,reservation);
                cabins.add(old);
                int day = clock.getAbsoluteDay();
                var id = parent.getUUID();
                friends.getOrCreate(id,"harvey").addPoints(3500,3500);
                h.assertTrue(friends.engage(id,"harvey",day,oldFarm.getInstanceId()) && friends.finishWedding(id,day),"NPC marriage");
                online.add(parent); lookup.put(id,parent);
                parent.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(buildings.cabinRoom(old).door()));
                var first = ask(h,level,parent,null,day+7);
                changeGender(parent);
                int due = first.day();
                var former = buildings.cabinFor(oldFarm.getInstanceId(),id);
                var snapshot = BuildingTransfer.move(level,former,former.anchor());
                var document = UUID.randomUUID();
                h.assertTrue(buildings.beginMoveLift(new BuildingMoveLift(id,document,snapshot,
                        new net.minecraft.nbt.CompoundTag())) == BuildingWorldData.Result.SUCCESS,"Start moving the existing house");
                h.assertTrue(friends.marriageFarm(level,id,"harvey")==oldFarm && SpouseResidence.of(level,"harvey")==null,
                        "Move preview suspends entry without losing the marriage home");
                buildings.finishMoveLift(old,id,document);
                h.assertTrue(SpouseResidence.of(level,"harvey").id().equals(old),"Restoring the house reopens the same residence");
                snapshot.extras().putBoolean("KeepCabinDoor",true);
                h.assertTrue(buildings.beginMoveLift(new BuildingMoveLift(id,document,snapshot,new net.minecraft.nbt.CompoundTag()))
                        ==BuildingWorldData.Result.SUCCESS && SpouseResidence.of(level,"harvey").id().equals(old),
                        "An inhabited cabin with a functioning door remains the spouse residence throughout preview");
                buildings.finishMoveLift(old,id,document);
                buildings.demolish(old);
                h.assertTrue(oldFarm.isFarmer(id) && friends.marriageFarm(level,id,"harvey")==null,
                        "A farm member without a house can recover their marriage address");
                night(level,due);
                h.assertTrue(family.births.get(first.id()).equals(first),"Unresolved residence postpones birth");
                h.assertTrue(farms.removeMember(oldFarm.getOwnerUUID(),id),"Leave the old farm before joining the new one");
                var cabin = MarriageHouseholdGameTests.deliveryCabin(h,level,main.farm(),id,main.position(0,0,48),0);
                cabins.add(cabin);
                server.getCommands().performPrefixedCommand(parent.createCommandSourceStack(),"stardew home harvey "+main.id());
                h.assertTrue(friends.marriageFarm(level,id,"harvey")==main.farm(),"Select new marriage farm through the resident command");
                StardewCraft.LOGGER.info("[MARRIAGE-HOME] Move preview retained the address; demolition retained membership; resident selected replacement via /stardew home");
                var home = SpouseResidence.of(level,"harvey");
                night(level,due+1);
                h.assertTrue(family.births.get(first.id()).home().equals(cabin),"Delivery follows the chosen house");
                online.remove(parent);
                parent = MarriageHouseholdGameTests.recordingPlayer(level,id,"Resident",p -> {
                    if (p instanceof FamilyNightWindow.Window w) packets.add(w);
                });
                online.add(parent); lookup.put(id,parent);
                date(due+3);
                FamilyNightWindow.ready(parent);
                h.assertTrue(packets.size()==1 && com.stardew.craft.port.PortJava.getFirst(packets).id().equals(first.id()) && com.stardew.craft.port.PortJava.getFirst(packets).kind()==FamilyNightWindow.Kind.NAME,
                        "New connection receives the same NPC birth");
                h.assertTrue(farms.removeMember(main.farm().getOwnerUUID(),id),"House changes while naming is open");
                FamilyNight.answer(parent,first.id(),true,"Aster");
                h.assertTrue(family.child(first.id())==null && family.births.get(first.id()).stage()==Stage.EXPECTING
                        && com.stardew.craft.port.PortJava.getLast(packets).kind()==FamilyNightWindow.Kind.CLOSED,"Release naming until the home is usable");
                h.assertTrue(farms.addMember(main.farm().getOwnerUUID(),id),"Restore resident");
                night(level,due+4);
                packets.clear();
                FamilyNightWindow.ready(parent);
                h.assertTrue(packets.size()==1 && com.stardew.craft.port.PortJava.getFirst(packets).kind()==FamilyNightWindow.Kind.NAME,"Reopen naming for the same connection");
                FamilyNight.answer(parent,first.id(),true,"Aster");
                var elder = family.child(first.id());
                h.assertTrue(elder.home().equals(cabin) && elder.birthday()==due+4 && elder.adopted()!=first.adoption() && family.children(old).isEmpty(),"Delayed NPC naming at new address");
                parent.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(home.position(11,1,6)));
                second(h,level,home,parent,null,elder);
                online.remove(parent); lookup.remove(id);

                day = clock.getAbsoluteDay();
                var pair = friends.farmers();
                h.assertTrue(pair.engage(owner.getUUID(),spouse.getUUID(),day) && pair.finish(owner.getUUID(),day),"Player marriage");
                online.add(owner); lookup.put(owner.getUUID(),owner);
                online.add(spouse); lookup.put(spouse.getUUID(),spouse);
                owner.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(main.position(11,1,6)));
                spouse.setPos(owner.position());
                first = ask(h,level,owner,spouse,day+1);
                changeGender(spouse);
                due = first.day();
                online.remove(spouse); lookup.remove(spouse.getUUID());
                night(level,due);
                h.assertTrue(family.births.get(first.id()).equals(first),"Wait for offline spouse on due date");
                online.add(spouse); lookup.put(spouse.getUUID(),spouse);
                night(level,due+1);
                FamilyNight.readArrival(spouse,first.id());
                h.assertTrue(family.child(first.id())!=null && family.births.get(first.id()).stage()==Stage.CHOOSING_NAME,"Recipient reads arrival");
                online.remove(spouse); packets.clear();
                spouse = MarriageHouseholdGameTests.recordingPlayer(level,spouse.getUUID(),"Recipient",p -> {
                    if (p instanceof FamilyNightWindow.Window w) packets.add(w);
                });
                online.add(spouse); lookup.put(spouse.getUUID(),spouse);
                date(due+3);
                FamilyNightWindow.ready(spouse);
                h.assertTrue(packets.size()==1 && com.stardew.craft.port.PortJava.getFirst(packets).kind()==FamilyNightWindow.Kind.NAME_ENTRY,"Reconnected recipient resumes naming");
                FamilyNight.answer(spouse,first.id(),true,"Brook");
                elder = family.child(first.id());
                h.assertTrue(elder.birthday()==due+1 && elder.home().equals(main.id()) && elder.adopted()!=first.adoption(),"Player child ages from arrival");
                FamilyNight.answer(owner,first.id(),false,"");
                spouse.setPos(owner.position());
                second(h,level,main,owner,spouse,elder);
                h.assertTrue(family.children(cabin).size()==2 && family.children(main.id()).size()==2
                        && family.children(old).isEmpty(),"Both sibling pairs belong to their own household");
                StardewCraft.LOGGER.info("[FAMILY-SIBLINGS] Two families complete; former residence 0, new cabin 2, main farmhouse 2");
            } finally {
                for (var player : List.of(parent,owner,spouse)) {
                    online.remove(player); lookup.remove(player.getUUID());
                }
                friends.clearPlayer(parent.getUUID());
                friends.farmers().divorce(owner.getUUID(),spouse.getUUID());
            }
        } catch (ReflectiveOperationException ex) {
            throw new AssertionError(ex);
        } finally {
            for (var cabin : cabins) {
                family.removeChildren(family.children(cabin));
                buildings.demolish(cabin);
            }
            family.removeChildren(family.children(main.id()));
            farms.deleteFarm(oldFarm.getOwnerUUID());
            farms.deleteFarm(main.farm().getOwnerUUID());
            date(originalDay);
        }
    }

    private static HouseholdChildren.Birth ask(GameTestHelper h, ServerLevel level, ServerPlayer a, ServerPlayer b, int from) {
        var family = HouseholdChildren.get(level.getServer());
        for (int day=from;day<from+1000;day++) {
            night(level,day);
            var question = family.births.values().stream().filter(v -> v.stage()==Stage.ASK && v.parent(a.getUUID())).findFirst();
            if (question.isEmpty()) continue;
            var birth = question.get();
            var sender = birth.farmer().equals(a.getUUID()) ? a : b;
            FamilyNight.answer(sender,birth.id(),true,"");
            if (b!=null) FarmerProposalService.answer(sender==a ? b : a,birth.id(),true);
            var accepted = family.births.get(birth.id());
            h.assertTrue(accepted.stage()==Stage.EXPECTING && accepted.day()==day+14,"Agreed due date");
            return accepted;
        }
        throw new AssertionError("No question for "+a.getGameProfile().getName()+" from day "+from);
    }

    private static void second(GameTestHelper h, ServerLevel level, SpouseResidence home, ServerPlayer a, ServerPlayer b,
                               HouseholdChildren.Child elder) {
        var family = HouseholdChildren.get(level.getServer());
        for (int day=elder.birthday()+1;day<elder.birthday()+55;day++) {
            night(level,day);
            h.assertTrue(family.births.isEmpty() && !family.space(home.id(),day),"Crib still occupied on day "+day);
        }
        var next = ask(h,level,a,b,elder.birthday()+55);
        night(level,next.day());
        var birth = family.births.get(next.id());
        h.assertTrue(birth.home().equals(home.id()) && birth.namingParent().equals(a.getUUID())
                && birth.boy()!=elder.boy(),"Second child's home, sex and naming parent");
        if (b!=null) {
            FamilyNight.answer(b,birth.id(),true,"Wrong");
            h.assertTrue(family.child(birth.id())==null,"Other parent cannot submit");
            FamilyNight.readArrival(a,birth.id());
        }
        FamilyNight.answer(a,birth.id(),true,"Wren");
        var kids = family.children(home.id());
        h.assertTrue(kids.size()==2 && com.stardew.craft.port.PortJava.getFirst(kids).equals(elder) && com.stardew.craft.port.PortJava.getLast(kids).name().equals("Wren"),"Both siblings kept");
        for (int day=next.day()+55;day<next.day()+111;day++) {
            night(level,day);
            h.assertTrue(family.births.isEmpty() && !family.space(home.id(),day),"No third child after both have grown");
        }
        StardewCraft.LOGGER.info("[FAMILY-SIBLINGS] {}: first child day {}, second question {}, second birth {}, third child excluded",
                b==null ? "NPC marriage" : "player marriage",elder.birthday(),next.day()-14,next.day());
    }

    private static void changeGender(ServerPlayer player) {
        var profile = com.stardew.craft.player.PlayerDataManager.getPlayerData(player);
        profile.setProfile(player.getGameProfile().getName(),"Home",profile.isMale() ? 1 : 0);
    }

    private static void night(ServerLevel level,int day) {
        date(day);
        FamilyNight.overnight(level,day,false,java.util.Set.of());
    }
}
