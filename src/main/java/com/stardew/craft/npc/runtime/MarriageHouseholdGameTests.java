package com.stardew.craft.npc.runtime;

import com.stardew.craft.port.PortItemData;
import com.mojang.authlib.GameProfile;
import com.stardew.craft.building.runtime.BuildingBounds;
import com.stardew.craft.building.runtime.BuildingRecord;
import com.stardew.craft.building.runtime.BuildingWorldData;
import com.stardew.craft.building.runtime.UtilityBuildings;
import com.stardew.craft.farm.CabinRoom;
import com.stardew.craft.farm.FarmInstance;
import com.stardew.craft.farm.FarmhouseRenovation;
import com.stardew.craft.farm.FarmhouseUpgrades;
import com.stardew.craft.farm.RenovationSite;
import com.stardew.craft.network.payload.OpenRobinMenuPayload;
import com.stardew.craft.network.payload.RenovationViewPayload;
import com.stardew.craft.shop.RobinService;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import com.stardew.craft.farm.FarmInstanceRegistry;
import com.stardew.craft.farm.FarmType;
import com.stardew.craft.farm.FarmhouseInterior;
import com.stardew.craft.fishpond.service.FishPondQualifiedItemService;
import com.stardew.craft.npc.data.NpcDataRegistry;
import com.stardew.craft.network.payload.FarmSelectionSubmitPayload;
import com.stardew.craft.network.payload.FarmJoinRequestPayload;
import com.stardew.craft.network.payload.PlayerProfileSubmitPayload;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.time.StardewTimeManager;
import java.util.TreeSet;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import com.stardew.craft.port.PortBlockInteraction;

@GameTestHolder("stardewcraft_married_household")
@PrefixGameTestTemplate(false)
public class MarriageHouseholdGameTests {
    @GameTest(templateNamespace="stardewcraft_married_household",template="empty")
    public static void renovationCribQuoteAndResidencePreview(GameTestHelper h) {
        var server=h.getLevel().getServer();
        var valley=server.getLevel(com.stardew.craft.core.ModDimensions.STARDEW_VALLEY);
        var counter=new BlockPos(30,52,-119);
        var chunks=java.util.Set.of(new net.minecraft.world.level.ChunkPos(counter));
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(FarmhouseRenovation.prepareSite(valley,chunks),"Load the counter entities"))
                .thenExecute(() -> exerciseRenovationQuote(h,valley,counter))
                .thenSucceed();
    }

    private static void exerciseRenovationQuote(GameTestHelper h,net.minecraft.server.level.ServerLevel valley,BlockPos counter) {
        var server=valley.getServer();
        var farms=FarmInstanceRegistry.get(server);
        var farm=farms.createFarm(UUID.randomUUID(),"Host","Renovation test",FarmType.STANDARD);
        farm.markInitialized();
        var resident=UUID.randomUUID();
        var home=deliveryCabin(h,valley,farm,resident,farm.getOrigin().offset(70,-24,70),0);
        var buildings=BuildingWorldData.get(server);
        var family=HouseholdChildren.get(server);
        var birth=UUID.randomUUID();
        var packets=new java.util.ArrayList<com.stardew.craft.port.net.minecraft.network.protocol.common.custom.CustomPacketPayload>();
        var player=recordingPlayer(valley,resident,"Renovator",packets::add);
        var robin=new com.stardew.craft.entity.npc.StardewNpcEntity(com.stardew.craft.entity.ModEntities.STARDEW_NPC.get(),valley);
        robin.setNpcId("robin");
        robin.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(counter.north(2)));
        h.assertTrue(valley.addFreshEntity(robin),"Place Robin at the loaded counter");
        player.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(counter));
        var homes=FarmhouseUpgrades.get(server);
        int today=StardewTimeManager.get().getAbsoluteDay();
        int crib=RobinService.SELECT_RENOVATION+FarmhouseRenovation.CRIB.ordinal();
        try {
            h.assertTrue(homes.canRenovate(player,farm),"The resident is registered for renovation");
            h.assertTrue(RobinService.isPlayerAtCounter(player),"The customer is in the service area");
            RobinService.handleMenuChoice(player,RobinService.ASK_RENOVATE);
            h.assertTrue(!packets.isEmpty() && com.stardew.craft.port.PortJava.getLast(packets) instanceof OpenRobinMenuPayload free && free.cabin() && !free.cribInUse(),
                    "The cabin initially offers the crib renovation");
            family.put(new HouseholdChildren.Birth(birth,resident,null,"alex",home,resident,today+14,
                    HouseholdChildren.Stage.EXPECTING,true,false));
            RobinService.handleMenuChoice(player,crib);
            h.assertTrue(com.stardew.craft.port.PortJava.getLast(packets) instanceof OpenRobinMenuPayload locked && locked.cabin() && locked.cribInUse(),
                    "A stale crib choice refreshes the menu when the family is expecting");
            h.assertTrue(homes.canModifyCrib(server,farm.getInstanceId())
                    && homes.renovate(player,home,0,FarmhouseRenovation.CRIB)==FarmhouseUpgrades.PurchaseResult.SITE_CHANGED,
                    "Only the cabin is locked and a stale confirmation cannot remove the crib");
            family.remove(birth);
            var child=socialChild(family,resident,null,home,today-54,"Rowan");
            try {
                RobinService.handleMenuChoice(player,RobinService.ASK_RENOVATE);
                h.assertTrue(com.stardew.craft.port.PortJava.getLast(packets) instanceof OpenRobinMenuPayload menu && menu.cribInUse(),"An infant hides the crib quote");
                family.removeChildren(java.util.List.of(family.child(child)));
                socialChild(family,resident,null,home,today-55,"Rowan");
                RobinService.handleMenuChoice(player,RobinService.ASK_RENOVATE);
                h.assertTrue(com.stardew.craft.port.PortJava.getLast(packets) instanceof OpenRobinMenuPayload menu && !menu.cribInUse(),"A toddler frees the crib");
            } finally {
                family.removeChildren(family.children(home));
            }
            int flags=FarmhouseRenovation.DINING.bit() | FarmhouseRenovation.CORNER.bit()
                    | FarmhouseRenovation.EXTENDED.bit() | FarmhouseRenovation.ATTIC.bit();
            for (boolean isCabin : new boolean[]{false,true}) {
                var room=isCabin ? buildings.cabinRoom(home) : null;
                var site=RenovationSite.forHome(farm,room,FarmhouseRenovation.CRIB,3,flags);
                var center=new net.minecraft.world.level.ChunkPos(BlockPos.containing(site.watchCenter()));
                var first=new net.minecraft.world.level.ChunkPos(site.preview().min());
                var last=new net.minecraft.world.level.ChunkPos(site.preview().maxInclusive());
                for (int x=first.x;x<=last.x;x++) for (int z=first.z;z<=last.z;z++)
                    h.assertTrue(net.minecraft.server.level.ChunkMap.isChunkInRange(x,z,center.x,center.z,site.watchDistance()),"The client's watch covers every residential column");
                var packet=new RenovationViewPayload(UUID.randomUUID(),RenovationViewPayload.Status.OPEN,
                        FarmhouseRenovation.CRIB,flags,0,site);
                var buffer=new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
                try {
                    RenovationViewPayload.CODEC.encode(buffer,packet);
                    h.assertTrue(packet.equals(RenovationViewPayload.CODEC.decode(buffer)),"The client receives the exact bounds");
                } finally {
                    buffer.release();
                }
            }
        } finally {
            family.remove(birth);
            family.removeChildren(family.children(home));
            RobinService.handleMenuChoice(player,RobinService.DECLINE_RENOVATION);
            robin.discard();
            buildings.demolish(home);
            farms.deleteFarm(farm.getOwnerUUID());
        }
        com.stardew.craft.StardewCraft.LOGGER.info("[RENOVATION-CLOSEOUT] Passed stale and live crib quotes and both residential views");
    }

    @GameTest(templateNamespace="stardewcraft_married_household",template="empty",batch="married_festival")
    public static void spousesFollowMarriedFestivalSchedules(GameTestHelper h) {
        var level = h.getLevel();
        var time = StardewTimeManager.get();
        int year = time.getCurrentYear(), season = time.getCurrentSeason(), day = time.getCurrentDay(), minutes = time.getCurrentTime();
        var registry = FarmInstanceRegistry.get(level.getServer());
        var farm = registry.createFarm(UUID.randomUUID(), "Host", "Festival home", FarmType.STANDARD);
        var resident = UUID.randomUUID();
        var cabin = deliveryCabin(h, farm, resident, h.absolutePos(new BlockPos(2,2,2)), 0);
        var friends = NpcFriendshipDataManager.get(level);
        var candidates = java.util.List.of("abigail","alex","elliott","emily","haley","harvey","leah","maru","penny","sam","sebastian","shane");
        try {
            time.setCurrentYear(2);
            time.setCurrentSeason(3);
            time.setCurrentTime(18 * 60);
            int observed = 0;
            for (int date = 15; date <= 17; date++) {
                time.setCurrentDay(date);
                for (String npc : candidates) {
                    var visit = com.stardew.craft.festival.nightmarket.NightMarketNpcVisitService.currentVisit(npc, 1800);
                    if (visit == null) continue;
                    friends.getOrCreate(resident,npc).forgetDivorce();
                    friends.getOrCreate(resident,npc).addPoints(2500,2500);
                    h.assertTrue(friends.engage(resident,npc,1,farm.getInstanceId()) && friends.finishWedding(resident,1), "Marriage to "+npc);
                    NpcScheduleRuntimeService.invalidateCache();
                    NpcScheduleRuntimeService.tick(level);
                    var state = NpcRuntimeDataManager.get(level).getOrCreate(npc);
                    h.assertTrue(!visit.pointId().equals(state.namedPointId()), "Married "+npc+" must use the married schedule on winter "+date);
                    friends.get(resident,npc).divorce();
                    NpcScheduleRuntimeService.invalidateCache();
                    NpcScheduleRuntimeService.tick(level);
                    h.assertTrue(visit.pointId().equals(state.namedPointId()), "Unmarried "+npc+" should attend on winter "+date);
                    observed++;
                }
            }
            h.assertTrue(observed >= 8, "Covered the three night market rosters");
            time.setCurrentSeason(0);
            PlayerDataManager.get().getOrCreateData(resident).addMailFlag(com.stardew.craft.communitycenter.state.CCStoryFlags.CC_VAULT);
            boolean checkedVendor = false;
            for (int festivalYear = 2; festivalYear < 15 && !checkedVendor; festivalYear++) {
                time.setCurrentYear(festivalYear);
                for (int date = 15; date <= 17 && !checkedVendor; date++) {
                    time.setCurrentDay(date);
                    for (String npc : com.stardew.craft.festival.desert.DesertFestivalVendorService.selectedVendorNpcIds()) {
                        if (!candidates.contains(npc)) continue;
                        friends.getOrCreate(resident,npc).forgetDivorce();
                        friends.getOrCreate(resident,npc).addPoints(2500,2500);
                        h.assertTrue(friends.engage(resident,npc,1,farm.getInstanceId()) && friends.finishWedding(resident,1), "Marriage to vendor "+npc);
                        for (int hour : new int[]{12,24}) {
                            time.setCurrentTime(hour * 60);
                            NpcScheduleRuntimeService.invalidateCache();
                            NpcScheduleRuntimeService.tick(level);
                            var state = NpcRuntimeDataManager.get(level).getOrCreate(npc);
                            String point = hour == 12 ? com.stardew.craft.festival.desert.DesertFestivalVendorService.stallPointForSlot(
                                    com.stardew.craft.festival.desert.DesertFestivalVendorService.vendorSlotFor(npc)) : FarmhouseInterior.BED;
                            h.assertTrue(point.equals(state.namedPointId()), npc+" at "+hour+" expected "+point+" got "+state.namedPointId());
                        }
                        checkedVendor = true;
                        break;
                    }
                }
            }
            h.assertTrue(checkedVendor,"A married vendor went from their assigned counter to the married bed");
            com.stardew.craft.StardewCraft.LOGGER.info("[MARRIED-FESTIVAL] Passed {} night market visits and a desert vendor's closing shift with an offline spouse", observed);
        } finally {
            for (String npc : candidates) if (friends.get(resident,npc) != null) friends.get(resident,npc).divorce();
            BuildingWorldData.get(level.getServer()).demolish(cabin);
            registry.deleteFarm(farm.getOwnerUUID());
            PlayerDataManager.get().removePlayerData(resident);
            time.setCurrentYear(year); time.setCurrentSeason(season); time.setCurrentDay(day); time.setCurrentTime(minutes);
            NpcScheduleRuntimeService.invalidateCache();
        }
        h.succeed();
    }

    // Name allocation reads live farm, pet and NPC registries. Exercise it with a server.
    @GameTest(templateNamespace="stardewcraft_married_household",template="empty",batch="family_restart")
    public static void namingAndBirthGreetingsSurviveRestart(GameTestHelper h) {
        var server = h.getLevel().getServer();
        var registries = h.getLevel().registryAccess();
        long seed = h.getLevel().getSeed();
        var family = new HouseholdChildren(server);
        UUID parent = UUID.randomUUID(), partner = UUID.randomUUID(), first = UUID.randomUUID();
        UUID east = UUID.randomUUID(), west = UUID.randomUUID();
        family.put(new HouseholdChildren.Birth(first,parent,partner,"",east,partner,114,
                HouseholdChildren.Stage.EXPECTING,true,false));
        h.assertTrue(family.cribInUse(east,113) && !family.cribInUse(west,113)
                && family.name(first,partner,"早了一天")==null,"Pregnancy reserves only its residence");
        family = HouseholdChildren.load(server,family.save(new net.minecraft.nbt.CompoundTag()),registries,seed);
        family.put(family.births.get(first).delivery(east,partner,114,true,true));
        h.assertTrue(!family.beginCoupleNaming(first,parent) && family.beginCoupleNaming(first,partner),"Designated parent opens naming");
        h.assertTrue(family.name(first,parent,"错误的家长")==null && family.name(first,partner," ")==null,"Reject wrong parent or blank name");
        var baby = family.name(first,partner,"星星");
        h.assertTrue(baby!=null && family.name(first,partner,"重复")==null,"Name one child once");
        family = HouseholdChildren.load(server,family.save(new net.minecraft.nbt.CompoundTag()),registries,seed);
        h.assertTrue(family.children(east).equals(java.util.List.of(baby)) && family.children(west).isEmpty(),"Reload preserves child and home");
        h.assertTrue(baby.age(126)==0 && baby.age(127)==1 && baby.age(141)==2 && baby.age(169)==3,"Original age thresholds");
        h.assertTrue(!family.space(east,168) && family.cribInUse(east,168)
                && family.space(east,169) && !family.cribInUse(east,169),"Second child eligible once the oldest leaves the crib");
        UUID sibling=UUID.randomUUID();
        family.put(new HouseholdChildren.Birth(sibling,parent,partner,"",east,parent,184,HouseholdChildren.Stage.NAMING,true,false));
        h.assertTrue(family.beginCoupleNaming(sibling,parent) && family.name(sibling,parent,"月月")!=null && !family.space(east,400),"Two children fill this house");

        String olderName="Zoë #$b# | %farm", youngerName="{kid1}雪";
        UUID oldest=UUID.randomUUID(), youngest=UUID.randomUUID();
        family.put(new HouseholdChildren.Birth(oldest,parent,null,"leah",west,parent,50,HouseholdChildren.Stage.NAMING,true,false));
        family.name(oldest,parent,olderName);
        family=HouseholdChildren.load(server,family.save(new net.minecraft.nbt.CompoundTag()),registries,seed);
        var older=com.stardew.craft.port.PortJava.getFirst(family.children(west));
        for(int day=50;day<=57;day++) h.assertTrue(older.daysWithParents(parent,"leah",day)==day-50,"Morning after birth "+day);
        h.assertTrue(older.daysWithParents(partner,"leah",52)==-1 && older.daysWithParents(parent,"krobus",52)==-1,"Only the child's parents share birth greetings");
        family.put(new HouseholdChildren.Birth(youngest,parent,null,"leah",west,parent,140,HouseholdChildren.Stage.NAMING,false,true));
        family.name(youngest,parent,youngerName);
        var kids=family.children(west);
        h.assertTrue(kids.size()==2 && com.stardew.craft.port.PortJava.getLast(kids).id().equals(youngest),"Select siblings by age within this home");
        var line=new com.stardew.craft.npc.data.HouseholdDialogueLine("stardewcraft.married.children.common.twokids_0.0",
                kids.stream().map(HouseholdChildren.Child::name).toList());
        h.assertTrue((youngerName+" + "+olderName).equals(com.stardew.craft.npc.data.HouseholdDialogueLine.parse(line.reference()).display("{kid2} + {kid1}")),
                "Custom names stay literal through dialogue serialization");
        com.stardew.craft.StardewCraft.LOGGER.info("[FAMILY-RESTART] Passed both family types, naming ownership, siblings, four age stages and loaded dialogue");
        h.succeed();
    }

    @GameTest(templateNamespace="stardewcraft_married_household",template="empty",batch="child_names")
    public static void sameNamesStaySeparateAcrossFamilyAndReload(GameTestHelper h) {
        var level = h.getLevel();
        var server = level.getServer();
        var data = new HouseholdChildren(server);
        var farms = FarmInstanceRegistry.get(server);
        var owner = UUID.randomUUID();
        var helper = UUID.randomUUID();
        var farm = farms.createFarm(owner,"Host","Names",FarmType.STANDARD);
        var main = farm.getInstanceId();
        var cabin = deliveryCabin(h,farm,helper,h.absolutePos(new BlockPos(1,2,1)),0);
        var pet = new com.stardew.craft.pet.PetRecord(UUID.randomUUID(),main,com.stardew.craft.pet.PetVariant.CAT0,"小雨",1);
        var pets = com.stardew.craft.pet.PetWorldData.get(server);
        pets.put(pet);
        try {
            var first = socialChild(data,owner,null,main,1,"Robin");
            var second = socialChild(data,helper,null,cabin,60,"Robin");
            var stranger = socialChild(data,UUID.randomUUID(),null,UUID.randomUUID(),60,"Robin");
            h.assertTrue(data.child(first).internalName().equals("Robin ") && data.child(second).internalName().equals("Robin  ")
                    && data.child(stranger).internalName().equals("Robin "),"Siblings in one save share a namespace across cabins; other farms are independent");
            h.assertTrue(data.socialRows(server,owner).stream().filter(row -> row.name().equals("Robin")).count()==2,
                    "Same visible name on two distinct social entries");
            var lower = socialChild(data,owner,null,main,62,"robin");
            var adoption = socialChild(data,helper,owner,cabin,63,"小雨");
            h.assertTrue(data.child(lower).internalName().equals("robin") && data.child(adoption).internalName().equals("小雨 "),
                    "Names are case sensitive and an unloaded farm pet reserves its literal name");
            var inactive = socialChild(data,owner,null,main,64,"???");
            var pair = socialChild(data,helper,owner,cabin,65,"Grandpa");
            h.assertTrue(data.child(inactive).internalName().equals("??? ") && data.child(pair).internalName().equals("Grandpa"),
                    "NPC births check all character data while a player couple does not reserve absent cutscene characters");
            var provisional = socialChild(data,owner,helper,main,66,"Baby");
            h.assertTrue(data.child(provisional).internalName().equals("Baby "),"The player's own live provisional Baby counts");
            data.finishPlay(second,helper,67);
            var save = data.save(new net.minecraft.nbt.CompoundTag());
            var kids = save.getList("Children",net.minecraft.nbt.Tag.TAG_COMPOUND);
            for (var item : kids) {
                var row = (net.minecraft.nbt.CompoundTag)item;
                if (java.util.Set.of(first,second,provisional).contains(row.getUUID("Id"))) row.remove("InternalName");
            }
            var loaded = HouseholdChildren.load(server,save,level.registryAccess(),level.getSeed());
            h.assertTrue(loaded.child(first).internalName().equals("Robin ") && loaded.child(second).internalName().equals("Robin  ")
                    && loaded.child(provisional).internalName().equals("Baby ")
                    && loaded.child(second).name().equals("Robin") && loaded.childFriendship(second,helper).points()==270
                    && loaded.childFriendship(first,helper)==null && loaded.isDirty(),"Repair old duplicate names in birthday order without moving friendship");
            var again = HouseholdChildren.load(server,loaded.save(new net.minecraft.nbt.CompoundTag()),
                    level.registryAccess(),level.getSeed());
            h.assertTrue(again.child(second).equals(loaded.child(second)) && !again.isDirty(),"A modern save keeps its exact assigned key on every load");
            h.succeed();
        } finally {
            pets.remove(pet.id);
            BuildingWorldData.get(server).demolish(cabin);
            farms.deleteFarm(owner);
        }
    }

    @GameTest(templateNamespace="stardewcraft_married_household",template="empty")
    public static void birthBlackoutFollowsEachViewer(GameTestHelper h) {
        var id = UUID.randomUUID();
        var naming = new FamilyBirthPresentation(id,FamilyNightWindow.Kind.COUPLE_ARRIVAL,100);
        var notice = new FamilyBirthPresentation(id,FamilyNightWindow.Kind.NOTICE,500);
        h.assertTrue(!naming.revealDialogue(1600) && naming.opacity(1600)==255 && naming.revealDialogue(1601)
                && !notice.revealDialogue(1601),"Each intro independently waits more than 1500 ms in black");
        naming.readDialogue(2000);
        h.assertTrue(naming.phase()==FamilyBirthPresentation.Phase.WAIT_FOR_NAME
                && !naming.reply(UUID.randomUUID(),FamilyNightWindow.Kind.NAME_ENTRY,2500)
                && naming.opacity(45000)==255,"Latency and another family's reply cannot expose the room");
        h.assertTrue(notice.revealDialogue(2200),"Partner can now read both pages");
        notice.readDialogue(2900);
        h.assertTrue(notice.phase()==FamilyBirthPresentation.Phase.PARTNER_NOTICE && notice.opacity(3599)==255,
                "The separate spouse-naming message opens against black after the arrival dialogue closes");
        notice.readDialogue(3600);
        h.assertTrue(notice.phase()==FamilyBirthPresentation.Phase.RETURN && notice.opacity(3600)==255
                && notice.opacity(4017)==127 && notice.opacity(4433)==5 && notice.opacity(4434)==0 && naming.opacity(45000)==255,
                "The other parent fades back over 50 source updates while the naming parent stays in black");
        h.assertTrue(naming.reply(id,FamilyNightWindow.Kind.NAME_ENTRY,45000)
                && !naming.reply(id,FamilyNightWindow.Kind.NAME_ENTRY,45001),"One matching reply opens the naming field");
        naming.submitted();
        h.assertTrue(naming.opacity(60000)==255 && naming.reply(id,FamilyNightWindow.Kind.CLOSED,60001)
                && naming.opacity(60835)==0,"Release after the server confirms the name");
        var returning = new FamilyBirthPresentation(id,FamilyNightWindow.Kind.NAME_ENTRY,80000);
        h.assertTrue(returning.phase()==FamilyBirthPresentation.Phase.NAME && returning.opacity(80000)==255,
                "Reconnecting at the name field skips the intro but keeps its backdrop");
        var npc = new FamilyBirthPresentation(id,FamilyNightWindow.Kind.NAME,90000);
        h.assertTrue(npc.revealDialogue(91501),"NPC family shares the arrival timing");
        npc.readDialogue(92000);
        h.assertTrue(npc.phase()==FamilyBirthPresentation.Phase.NAME && npc.opacity(92000)==255,
                "NPC birth opens the naming field after the introduction without a player-spouse reply");
        npc.submitted();
        h.assertTrue(npc.reply(id,FamilyNightWindow.Kind.CLOSED,93000),"NPC naming also waits for its own save");
        var removed = new FamilyBirthPresentation(id,FamilyNightWindow.Kind.COUPLE_ARRIVAL,0);
        removed.revealDialogue(2000);
        removed.readDialogue(3000);
        h.assertTrue(removed.reply(id,FamilyNightWindow.Kind.CLOSED,4000) && removed.opacity(4834)==0,
                "A withdrawn birth during the handoff also releases its screen");
        h.succeed();
    }

    @GameTest(templateNamespace="stardewcraft_married_household",template="empty")
    public static void legacyFamilyProfilePacketsStillDecode(GameTestHelper h) {
        var buffer = new com.stardew.craft.port.net.minecraft.network.RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(),h.getLevel().registryAccess());
        try {
            var create = new FarmSelectionSubmitPayload("standard","Home",false,"Farmer","Summer",true,
                    java.util.Map.of(),"","","(S)1000","(P)0",14);
            FarmSelectionSubmitPayload.STREAM_CODEC.encode(buffer,create);
            h.assertTrue(create.equals(FarmSelectionSubmitPayload.STREAM_CODEC.decode(buffer)) && !buffer.isReadable(),
                    "Legacy farm creation remains decodable with clothing");
            var join = new FarmJoinRequestPayload(UUID.randomUUID(),"(S)1000","(P)0",8);
            FarmJoinRequestPayload.STREAM_CODEC.encode(buffer,join);
            h.assertTrue(join.equals(FarmJoinRequestPayload.STREAM_CODEC.decode(buffer)) && !buffer.isReadable(),
                    "Legacy join packet remains decodable");
            var setup = new PlayerProfileSubmitPayload("Farmer","Rain",false,5);
            PlayerProfileSubmitPayload.STREAM_CODEC.encode(buffer,setup);
            h.assertTrue(setup.equals(PlayerProfileSubmitPayload.STREAM_CODEC.decode(buffer)) && !buffer.isReadable(),
                    "Legacy profile packet remains decodable");
            buffer.writeUtf("Farmer"); buffer.writeUtf("Rain"); buffer.writeBoolean(false);
            h.assertTrue(PlayerProfileSubmitPayload.STREAM_CODEC.decode(buffer).skinTone()==0,
                    "Old profile submissions keep the original default");
            buffer.writeUUID(join.targetOwner()); buffer.writeUtf(join.shirtId()); buffer.writeUtf(join.pantsId());
            h.assertTrue(FarmJoinRequestPayload.STREAM_CODEC.decode(buffer).skinTone()==-1,
                    "A legacy join does not overwrite existing profile data");
        } finally {
            buffer.release();
        }
        h.succeed();
    }

    @GameTest(templateNamespace="stardewcraft_married_household",template="empty")
    public static void birthAppearanceSurvivesNamingAndMigration(GameTestHelper h) {
        var level = h.getLevel();
        var farmer = FakePlayerFactory.get(level,new GameProfile(UUID.randomUUID(),"Parent"));
        var registry = FarmInstanceRegistry.get(level.getServer());
        var farm = registry.createFarm(UUID.randomUUID(),"Owner","Appearance",FarmType.STANDARD);
        var cabin = deliveryCabin(h,farm,farmer.getUUID(),h.absolutePos(new BlockPos(2,2,2)),0);
        try {
            var friends = NpcFriendshipDataManager.get(level);
            for (String npc : java.util.List.of("maru","elliott")) {
                h.assertTrue(friends.engage(farmer.getUUID(),npc,7,farm.getInstanceId()) && friends.finishWedding(farmer.getUUID(),7),"Married parent in the registered nursery");
                for (boolean adoption : new boolean[]{false,true}) {
                    var family = new HouseholdChildren(level.getServer());
                    com.stardew.craft.player.PlayerDataManager.getPlayerData(farmer).setProfile("Parent","Home",
                            adoption == FamilyNight.npcMale(npc) ? 0 : 1);
                    int day = 31;
                    var birth = new HouseholdChildren.Birth(UUID.randomUUID(),farmer.getUUID(),null,npc,cabin,
                            farmer.getUUID(),day,HouseholdChildren.Stage.EXPECTING,adoption,false);
                    FamilyNight.deliver(level,family,birth,day,farmer,null);
                    var saved = family.save(new net.minecraft.nbt.CompoundTag());
                    var loaded = HouseholdChildren.load(level.getServer(),saved,level.registryAccess(),level.getSeed());
                    var child = loaded.name(birth.id(),farmer.getUUID(),"Robin",day+3);
                    h.assertTrue(child != null && child.adopted()==adoption && !child.dark() && !com.stardew.craft.port.PortJava.getFirst(loaded.socialRows(level.getServer(),farmer.getUUID())).dark(),
                            "New child uses the light appearance for both delivery types with "+npc);
                    var oldSave = loaded.save(new net.minecraft.nbt.CompoundTag());
                    oldSave.getList("Children",net.minecraft.nbt.Tag.TAG_COMPOUND).getCompound(0).putBoolean("Dark",true);
                    var existing = HouseholdChildren.load(level.getServer(),oldSave,level.registryAccess(),level.getSeed());
                    h.assertTrue(existing.child(child.id()).dark(),"An existing child's saved appearance survives reload");
                }
                friends.clearPlayer(farmer.getUUID());
            }
        } finally {
            NpcFriendshipDataManager.get(level).clearPlayer(farmer.getUUID());
            BuildingWorldData.get(level.getServer()).demolish(cabin);
            registry.deleteFarm(farm.getOwnerUUID());
        }
        h.succeed();
    }

    @GameTest(templateNamespace="stardewcraft_married_household",template="empty")
    public static void socialChildrenFollowTheFarmAndTheViewer(GameTestHelper h) {
        var server = h.getLevel().getServer();
        var farms = FarmInstanceRegistry.get(server);
        var owner = UUID.randomUUID();
        var helper = UUID.randomUUID();
        var visitor = UUID.randomUUID();
        var farm = farms.createFarm(owner,"Owner","Family",FarmType.STANDARD);
        farm.addMember(helper,4);
        var other = farms.createFarm(visitor,"Visitor","Other",FarmType.STANDARD);
        var pos = h.absolutePos(new net.minecraft.core.BlockPos(2,2,2));
        var cabin = com.stardew.craft.building.runtime.BuildingRecord.waiting(farm.getInstanceId(),farm.getSlotIndex(),
                com.stardew.craft.building.runtime.UtilityBuildings.CABIN,com.stardew.craft.building.runtime.BuildingRecord.Mode.PREFAB,
                h.getLevel().dimension().location(),pos,pos,net.minecraft.core.Direction.SOUTH,
                new com.stardew.craft.building.runtime.BuildingBounds(pos,pos.offset(2,2,2)));
        var buildings = com.stardew.craft.building.runtime.BuildingWorldData.get(server);
        h.assertTrue(buildings.register(cabin) == com.stardew.craft.building.runtime.BuildingWorldData.Result.SUCCESS,"Existing cabin fixture");
        var data = new HouseholdChildren(h.getLevel().getServer());
        int day = com.stardew.craft.time.StardewTimeManager.get().getAbsoluteDay();
        var older = socialChild(data,owner,helper,farm.getInstanceId(),day-55,"June");
        var youngest = socialChild(data,helper,null,cabin.id(),day-13,"April");
        var neighbor = socialChild(data,visitor,null,other.getInstanceId(),day-27,"April");
        h.assertTrue(data.child(youngest).announcesTo(server,owner) && data.child(youngest).announcesTo(server,helper)
                && !data.child(youngest).announcesTo(server,visitor) && !data.child(older).announcesTo(server,owner),
                "NPC birth news reaches its own farm, and player couples receive their individual notices instead");
        data.finishPlay(youngest,helper,day);
        data = HouseholdChildren.load(h.getLevel().getServer(),data.save(new net.minecraft.nbt.CompoundTag()),h.getLevel().registryAccess(),h.getLevel().getSeed());
        var hostRows = data.socialRows(server,owner);
        var cabinRows = data.socialRows(server,helper);
        h.assertTrue(hostRows.size()==2 && com.stardew.craft.port.PortJava.getFirst(hostRows).id().equals(youngest) && com.stardew.craft.port.PortJava.getLast(hostRows).id().equals(older),
                "Main house sees both households, sorted by display name");
        h.assertTrue(com.stardew.craft.port.PortJava.getFirst(hostRows).stage()==1 && com.stardew.craft.port.PortJava.getLast(hostRows).stage()==3 && com.stardew.craft.port.PortJava.getFirst(hostRows).points()==0,
                "Age selects the mugshot; seeing a child in the list gives no friendship");
        h.assertTrue(cabinRows.size()==2 && com.stardew.craft.port.PortJava.getFirst(cabinRows).points()==270,"Cabin resident sees personal play history after reload");
        h.assertTrue(data.socialRows(server,visitor).stream().map(ChildSocialOverview.Row::id).toList().equals(java.util.List.of(neighbor)),
                "An unrelated farm with a same-name child sees its own record");
        data.removeChildren(data.children(cabin.id()));
        h.assertTrue(data.socialRows(server,helper).size()==1 && com.stardew.craft.port.PortJava.getFirst(data.socialRows(server,owner)).id().equals(older),
                "Removing one household's child updates both residents without removing the other child");
        buildings.demolish(cabin.id());
        farms.deleteFarm(owner); farms.deleteFarm(visitor);
        h.succeed();
    }

    static UUID socialChild(HouseholdChildren data,UUID parent,UUID partner,UUID home,int birthday,String name) {
        var id = UUID.randomUUID();
        data.put(new HouseholdChildren.Birth(id,parent,partner,partner == null ? "leah" : "",home,parent,birthday,
                HouseholdChildren.Stage.NAMING,false,true));
        if (partner != null) data.beginCoupleNaming(id,parent);
        data.name(id,parent,name);
        return id;
    }

    @GameTest(templateNamespace="stardewcraft_married_household",template="empty")
    public static void playerParentsChooseAHomeAtDelivery(GameTestHelper h) {
        var level = h.getLevel();
        var registry = FarmInstanceRegistry.get(level.getServer());
        var owner = UUID.randomUUID();
        var farm = registry.createFarm(owner,"Owner","Delivery",FarmType.STANDARD);
        var buildings = BuildingWorldData.get(level.getServer());
        var pairs = NpcFriendshipDataManager.get(level).farmers();
        var a = FakePlayerFactory.get(level,new GameProfile(UUID.randomUUID(),"Proposer"));
        var b = FakePlayerFactory.get(level,new GameProfile(UUID.randomUUID(),"Recipient"));
        var family = new HouseholdChildren(h.getLevel().getServer());
        var origin = FarmhouseInterior.origin(farm);
        var one = deliveryCabin(h,farm,a.getUUID(),origin.offset(70,0,0),0);
        var two = deliveryCabin(h,farm,b.getUUID(),origin.offset(120,0,0),FarmhouseRenovation.CRIB.bit());
        try {
            pairs.engage(a.getUUID(),b.getUUID(),1);
            pairs.finish(a.getUUID(),1);
            var birth = new HouseholdChildren.Birth(UUID.randomUUID(),a.getUUID(),b.getUUID(),"",one,a.getUUID(),35,
                    HouseholdChildren.Stage.EXPECTING,true,false);
            family.put(birth);
            a.setPos(origin.getCenter());
            b.setPos(buildings.cabinRoom(two).door().getCenter());
            FamilyNight.deliver(level,family,birth,35,a,null);
            h.assertTrue(family.births.get(birth.id()).stage()==HouseholdChildren.Stage.EXPECTING,"Offline partner postpones delivery");
            FamilyNight.deliver(level,family,birth,36,a,b);
            var first = family.births.get(birth.id());
            h.assertTrue(first.home().equals(two) && first.namingParent().equals(b.getUUID()) && first.day()==36,
                    "Choose occupied residence even with removed crib; first child is named by the recipient");
            h.assertTrue(family.name(first.id(),a.getUUID(),"Wrong")==null,"Only the designated parent can submit");
            h.assertTrue(family.child(first.id())==null && family.name(first.id(),b.getUUID(),"Too early")==null
                    && !family.beginCoupleNaming(first.id(),a.getUUID()),"Only reading the naming parent's arrival can place the baby");
            h.assertTrue(family.beginCoupleNaming(first.id(),b.getUUID()) && !family.beginCoupleNaming(first.id(),b.getUUID()),
                    "Reading the arrival twice places the child once");
            family.meetChild(first.id(),a.getUUID());
            family = HouseholdChildren.load(h.getLevel().getServer(),family.save(new net.minecraft.nbt.CompoundTag()),
                    level.registryAccess(),level.getSeed());
            h.assertTrue(family.births.get(first.id()).stage()==HouseholdChildren.Stage.CHOOSING_NAME
                    && family.children(two).size()==1 && family.child(first.id()).name().equals("Baby"),
                    "On reconnect both the living infant and the unfinished naming menu survive");
            var child = family.name(first.id(),b.getUUID(),"First",first.day()+4);
            h.assertTrue(child.birthday()==first.day() && family.childFriendship(child.id(),a.getUUID()).points()==250,
                    "Delayed naming preserves the arrival date and the other parent's existing bond");
            h.assertTrue(!child.dark(),"An adopted child of two players uses the light appearance");
            var originalSave = family.save(new net.minecraft.nbt.CompoundTag());
            family = HouseholdChildren.load(h.getLevel().getServer(),originalSave,level.registryAccess(),level.getSeed());
            h.assertTrue(family.noticesFor(a.getUUID()).size()==1 && family.noticesFor(b.getUUID()).isEmpty()
                    && !family.readNotice(first.id(),b.getUUID()) && family.readNotice(first.id(),a.getUUID())
                    && !family.readNotice(first.id(),a.getUUID()),
                    "The other parent can finish the birth dialogue after naming and a restart, exactly once");
            var second = new HouseholdChildren.Birth(UUID.randomUUID(),a.getUUID(),b.getUUID(),"",one,a.getUUID(),50,
                    HouseholdChildren.Stage.EXPECTING,true,false);
            family.put(second);
            FamilyNight.deliver(level,family,second,50,a,b);
            var next = family.births.get(second.id());
            h.assertTrue(next.home().equals(two) && next.namingParent().equals(a.getUUID()) && next.boy()!=child.boy(),
                    "Arrival at the second residence does not reapply the toddler requirement; sex and naming turn alternate there");
            var legacy = family.save(new net.minecraft.nbt.CompoundTag());
            legacy.remove("ArrivalNotices");
            var migrated = HouseholdChildren.load(h.getLevel().getServer(),legacy,level.registryAccess(),level.getSeed());
            h.assertTrue(com.stardew.craft.port.PortJava.getFirst(migrated.noticesFor(b.getUUID())).id().equals(next.id()),"Older pending naming saves recover the notice");
            h.assertTrue(family.readNotice(next.id(),b.getUUID()),"The other parent can finish the notice before naming");
            family.beginCoupleNaming(next.id(),a.getUUID());
            h.assertTrue(!family.name(next.id(),a.getUUID(),"Second").dark(),"The second child also uses the light appearance");
            h.assertTrue(family.noticesFor(b.getUUID()).isEmpty(),"Naming cannot rearm an acknowledged notice");
            var third = new HouseholdChildren.Birth(UUID.randomUUID(),a.getUUID(),b.getUUID(),"",one,a.getUUID(),64,
                    HouseholdChildren.Stage.EXPECTING,true,false);
            family.put(third);
            FamilyNight.deliver(level,family,third,64,a,b);
            h.assertTrue(!family.births.get(third.id()).dark(),
                    "The default is independent of the naming parent");
            h.assertTrue(family.births.get(third.id()).home().equals(one),"A full cabin yields to the other suitable residence");
            family.beginCoupleNaming(third.id(),b.getUUID());
            family.name(third.id(),b.getUUID(),"June");
            socialChild(family,a.getUUID(),b.getUUID(),one,20,"April");
            var last = new HouseholdChildren.Birth(UUID.randomUUID(),a.getUUID(),b.getUUID(),"",one,a.getUUID(),80,
                    HouseholdChildren.Stage.EXPECTING,true,false);
            family.put(last);
            var outsider = UUID.randomUUID();
            var neighbor = registry.createFarm(outsider,"Neighbor","Independent",FarmType.STANDARD);
            try {
                a.setPos(FarmhouseInterior.position(neighbor,10,1,6).getCenter());
                FamilyNight.deliver(level,family,last,80,a,b);
                h.assertTrue(family.births.get(last.id()).stage()==HouseholdChildren.Stage.EXPECTING,
                        "Being a visitor in an unrelated farm cannot place the baby there");
                a.setPos(FarmhouseInterior.position(farm,10,1,6).getCenter());
                FamilyNight.deliver(level,family,last,81,a,b);
                h.assertTrue(family.births.get(last.id()).home().equals(farm.getInstanceId()),
                        "When neither owned cabin qualifies, fall back to the current farmhouse within the same farm");
            } finally {
                registry.deleteFarm(outsider);
            }
        } finally {
            pairs.divorce(a.getUUID(),b.getUUID());
            buildings.demolish(one); buildings.demolish(two);
            registry.deleteFarm(owner);
        }
        h.succeed();
    }

    @GameTest(templateNamespace="stardewcraft_married_household",template="empty")
    public static void allTwelveExpectingSpousesUseTheirOwnNursery(GameTestHelper h) {
        var level = h.getLevel();
        var clock = com.stardew.craft.time.StardewTimeManager.get();
        int month = clock.getCurrentSeason(), oldDay = clock.getCurrentDay(), oldTime = clock.getCurrentTime();
        var registry = FarmInstanceRegistry.get(level.getServer());
        var farm = registry.createFarm(UUID.randomUUID(),"Owner","Family conversations",FarmType.STANDARD);
        var viewer = FakePlayerFactory.get(level,new GameProfile(UUID.randomUUID(),"NurseryParent"));
        var id = viewer.getUUID();
        var kitchen = h.absolutePos(new BlockPos(2,3,2));
        var cabin = deliveryCabin(h,farm,id,kitchen.offset(-4,-1,-3),0);
        var friends = NpcFriendshipDataManager.get(level);
        var family = HouseholdChildren.get(level.getServer());
        var token = UUID.randomUUID();
        var actor = com.stardew.craft.entity.ModEntities.STARDEW_NPC.get().create(level);
        var weather = com.stardew.craft.weather.WeatherManager.getCurrentWeather(level);
        var candidates = java.util.List.of("alex","abigail","elliott","emily","haley","harvey","leah","maru","penny","sam","sebastian","shane");
        viewer.setPos(kitchen.getCenter()); actor.setPos(kitchen.south().getCenter());
        var foot = kitchen.offset(16,0,-1);
        var bed = com.stardew.craft.block.ModBlocks.BED_2.get().defaultBlockState()
                .setValue(com.stardew.craft.block.decor.MapDecorStaticBlock.FACING,Direction.SOUTH);
        var frame=(com.stardew.craft.block.decor.BedDecorBlock)bed.getBlock();
        var footprint=frame.placementPositions(foot,Direction.SOUTH);
        for (var cell : footprint) level.setBlockAndUpdate(cell,Blocks.AIR.defaultBlockState());
        level.setBlockAndUpdate(foot,bed);
        h.assertTrue(frame.placeExtensions(level,foot,bed),"Complete double bed with both pillows and body");
        var left=frame.pillowCell(foot,Direction.SOUTH,false);
        var right=frame.pillowCell(foot,Direction.SOUTH,true);
        var bedside=right.south().relative(Direction.getNearest(right.getX()-left.getX(),0,right.getZ()-left.getZ()));
        try {
            clock.setCurrentTime(420);
            for (int index=0;index<candidates.size();index++) {
                String npc = candidates.get(index);
                var state = friends.getOrCreate(id,npc);
                state.addPoints(3500,3500);
                h.assertTrue(friends.engage(id,npc,1,farm.getInstanceId()) && friends.finishWedding(id,1),"Spouse fixture "+npc);
                actor.setNpcId(npc);
                var home = com.stardew.craft.farm.SpouseResidence.of(level,npc);
                h.assertTrue(home != null && home.id().equals(cabin),"Correct cabin for "+npc);
                boolean adoption = index%3==0, blocked = index%2==0;
                level.setBlockAndUpdate(kitchen.below(),Blocks.OAK_PLANKS.defaultBlockState());
                level.setBlockAndUpdate(kitchen,blocked ? Blocks.OAK_PLANKS.defaultBlockState() : Blocks.RED_CARPET.defaultBlockState());
                level.setBlockAndUpdate(kitchen.above(),Blocks.AIR.defaultBlockState());
                boolean seen = false;
                for (int date=0;date<84 && !seen;date++) {
                    clock.setCurrentSeason(date/28); clock.setCurrentDay(1+date%28);
                    if (com.stardew.craft.festival.desert.DesertFestivalService.isFestivalDay()) continue;
                    int day = clock.getAbsoluteDay();
                    SpouseAffection.captureBed(level,state,day,home);
                    h.assertTrue(state.hasBedRecord(day) && state.sleptInBed(),"Actual double bed present for "+npc);
                    var birth = new HouseholdChildren.Birth(token,id,null,npc,cabin,id,day+7,
                            HouseholdChildren.Stage.EXPECTING,adoption,false);
                    family.put(birth);
                    String outing = NpcScheduleRuntimeService.marriedDay(level,npc,NpcDataRegistry.schedules().get(npc),clock,weather,false).key();
                    var morning = FamilyMorning.resolve(level,npc,home,outing,weather,clock);
                    if (morning==null || morning.line()<4439 || morning.line()>4448) continue;
                    h.assertTrue(blocked==morning.bedside(),"Occupied kitchen chooses bedside only: "+npc);
                    int number = morning.line();
                    boolean male = FamilyNight.npcMale(npc);
                    boolean correct = adoption ? (blocked ? number==4439 : number==4440 || number==4441)
                            : male ? (blocked ? number==4446 : number==4447 || number==4448)
                            : (blocked ? number==4442 || number==4443 : number==4444 || number==4445);
                    h.assertTrue(correct,"Adoption/expectant parent selects the original line for "+npc);
                    var reloaded = NpcFriendshipDataManager.load(friends.save(new net.minecraft.nbt.CompoundTag()),level.registryAccess());
                    h.assertTrue(morning.equals(reloaded.get(id,npc).familyMorning),"Daily decision survives reload");
                    level.setBlockAndUpdate(kitchen,blocked ? Blocks.AIR.defaultBlockState() : Blocks.OAK_PLANKS.defaultBlockState());
                    NpcScheduleRuntimeService.invalidateCache();
                    NpcScheduleRuntimeService.tick(level);
                    var movement = NpcRuntimeDataManager.get(level).getOrCreate(npc);
                    h.assertTrue((blocked ? FarmhouseInterior.BEDSIDE : FarmhouseInterior.KITCHEN).equals(movement.namedPointId()),
                            "Daily schedule uses the chosen position for "+npc+" got "+movement.namedPointId());
                    BlockPos expected = blocked ? bedside : kitchen;
                    h.assertTrue(net.minecraft.core.BlockPos.containing(FarmhouseInterior.targetAt(level,home,movement.namedPointId())).equals(expected)
                            && (!blocked || movement.facing()==1 && movement.routeBehaviorToken().isEmpty()),
                            "Return to the right-hand bedside without playing the night sleep animation: "+npc);
                    int ordinaryPages = 0;
                    String prefix = com.stardew.craft.npc.data.HouseholdDialogueLine.EXPECTING+number;
                    for (int page=0;page<12;page++) {
                        String line = MarriedHomeDialogue.next(viewer,actor,npc,state,NpcDataRegistry.dialogues().get(npc));
                        if (line==null || line.isEmpty()) break;
                        if (line.equals(prefix) || line.startsWith(prefix+":")) {
                            seen = true;
                            break;
                        }
                        ordinaryPages++;
                    }
                    h.assertTrue(seen && (ordinaryPages>0)==morning.keepDefault(),"Normal greeting precedes the family line only when retained: "+npc);
                    h.assertTrue("".equals(MarriedHomeDialogue.next(viewer,actor,npc,state,NpcDataRegistry.dialogues().get(npc))),
                            "Conversation is exhausted for "+npc);
                    family.put(birth.advance(HouseholdChildren.Stage.EXPECTING,day+8));
                    var early = FamilyMorning.resolve(level,npc,home,null,weather,clock);
                    h.assertTrue(early==null || early.line()<4439 || early.line()>4448,"Eight days is too early for pregnancy dialogue");
                    family.put(birth.advance(HouseholdChildren.Stage.NAMING,day));
                    h.assertTrue(FamilyMorning.resolve(level,npc,home,null,weather,clock).due(),"Due day clears the ordinary morning line");
                }
                h.assertTrue(seen,"No eligible day for "+npc);
                state.divorce(); family.remove(token);
            }
        } finally {
            for (var npc : candidates) if (friends.get(id,npc)!=null) friends.get(id,npc).divorce();
            family.remove(token);
            for (var cell : footprint) level.setBlockAndUpdate(cell,Blocks.AIR.defaultBlockState());
            BuildingWorldData.get(level.getServer()).demolish(cabin); registry.deleteFarm(farm.getOwnerUUID());
            clock.setCurrentDay(oldDay); clock.setCurrentSeason(month); clock.setCurrentTime(oldTime);
            NpcScheduleRuntimeService.invalidateCache();
        }
        com.stardew.craft.StardewCraft.LOGGER.info("[FAMILY-MORNING] Passed 12 expecting spouses, obstacle, due date and eight-day boundary");
        h.succeed();
    }

    @GameTest(templateNamespace="stardewcraft_married_household",template="empty")
    public static void namingAndSixMorningsWithChildren(GameTestHelper h) {
        var level = h.getLevel();
        var clock = com.stardew.craft.time.StardewTimeManager.get();
        int year = clock.getCurrentYear(), season = clock.getCurrentSeason(), date = clock.getCurrentDay(), minutes = clock.getCurrentTime();
        var farms = FarmInstanceRegistry.get(level.getServer());
        var farm = farms.createFarm(UUID.randomUUID(),"Owner","Children at home",FarmType.STANDARD);
        var parent = FakePlayerFactory.get(level,new GameProfile(UUID.randomUUID(),"NamingParent"));
        var id = parent.getUUID();
        var family = HouseholdChildren.get(level.getServer());
        var friends = NpcFriendshipDataManager.get(level);
        var kitchen = h.absolutePos(new BlockPos(2,3,2));
        var cabin = deliveryCabin(h,farm,id,kitchen.offset(-4,-1,-3),0);
        var actor = com.stardew.craft.entity.ModEntities.STARDEW_NPC.get().create(level);
        parent.setPos(kitchen.getCenter()); actor.setPos(kitchen.south().getCenter());
        try {
            for (int count=1;count<=2;count++) {
                String npc = count==1 ? "leah" : "elliott";
                var state = friends.getOrCreate(id,npc);
                state.addPoints(3500,3500);
                h.assertTrue(friends.engage(id,npc,1,farm.getInstanceId()) && friends.finishWedding(id,1),"Set up marriage");
                actor.setNpcId(npc);
                var home = com.stardew.craft.farm.SpouseResidence.of(level,npc);
                var sheet = NpcDataRegistry.dialogues().get(npc);
                clock.setCurrentYear(year); clock.setCurrentSeason(0); clock.setCurrentDay(9); clock.setCurrentTime(1140);
                int day = clock.getAbsoluteDay();
                if (count==2) socialChild(family,id,UUID.randomUUID(),cabin,day-70,"June");
                var token = UUID.randomUUID();
                family.put(new HouseholdChildren.Birth(token,id,null,npc,cabin,id,day-1,HouseholdChildren.Stage.NAMING,count==1,false));
                var evening = MarriedHomeDialogue.next(parent,actor,npc,state,sheet);
                h.assertTrue(evening!=null && !evening.isBlank(),"Already talked before late naming");
                var baby = family.name(token,id,"River",day);
                h.assertTrue(baby.birthday()==day,"Delayed naming creates a newborn today");
                var line = MarriedHomeDialogue.next(parent,actor,npc,state,sheet);
                h.assertTrue(line.startsWith("stardewcraft.married.children.common.newchild_"+(count==1 ? "adoption." : "secondchild"))
                        && line.contains("River"),"Birth greeting leads even after an evening conversation");
                var persisted = NpcFriendshipDataManager.load(friends.save(new net.minecraft.nbt.CompoundTag()),level.registryAccess());
                String following = MarriedHomeDialogue.next(parent,actor,npc,persisted.get(id,npc),sheet);
                h.assertTrue(following!=null && !following.contains("newchild_"),"No repeat greeting on reconnect");
                clock.setCurrentTime(410);
                level.setBlockAndUpdate(kitchen.below(),Blocks.OAK_PLANKS.defaultBlockState());
                level.setBlockAndUpdate(kitchen.above(),Blocks.AIR.defaultBlockState());
                for (int elapsed=1;elapsed<=6;elapsed++) {
                    clock.setCurrentDay(9+elapsed);
                    boolean blocked = elapsed%2==1;
                    level.setBlockAndUpdate(kitchen,blocked ? Blocks.OAK_PLANKS.defaultBlockState() : Blocks.RED_CARPET.defaultBlockState());
                    var duty = FamilyMorning.resolve(level,npc,home,"marriageJob","sun",clock);
                    h.assertTrue(duty!=null && duty.bedside()==blocked,"Day "+elapsed+" after naming, "+npc+", blocked="+blocked+", actual duty="+duty+", home="+home.id()+", birth="+baby.birthday()+", today="+clock.getAbsoluteDay());
                    line = MarriedHomeDialogue.next(parent,actor,npc,state,sheet);
                    h.assertTrue(blocked ? line.equals("stardewcraft.married.children.obstacle.4406")
                            : line.contains(count==1 ? ".onekid_" : ".twokids_"),"Kitchen occupancy determines the spoken line");
                    if (blocked) h.assertTrue(!BlockPos.containing(FarmhouseInterior.targetAt(level,home,FarmhouseInterior.BEDSIDE)).equals(kitchen),
                            "No double bed still yields a reachable spouse room target");
                }
                clock.setCurrentDay(16);
                h.assertTrue(FamilyMorning.resolve(level,npc,home,"marriageJob","sun",clock)==null,
                        "Regular job precedence resumes on day seven");
                // On older-child days the negative mood draw comes before the 7% roll.
                level.setBlockAndUpdate(kitchen,Blocks.OAK_PLANKS.defaultBlockState());
                boolean found = false;
                for (int offset=16;offset<1120 && !found;offset++) {
                    clock.setCurrentYear(year+offset/112); clock.setCurrentSeason(offset/28%4); clock.setCurrentDay(1+offset%28);
                    int today = clock.getAbsoluteDay();
                    state.recordBed(today,true);
                    String outing = NpcScheduleRuntimeService.marriedDay(level,npc,NpcDataRegistry.schedules().get(npc),clock,"sun",false).key();
                    if (outing!=null || sheet.getAsJsonObject("married_home").has(clock.getSeasonName().toLowerCase(java.util.Locale.ROOT)+"_"+clock.getCurrentDay()))
                        continue;
                    var random = com.stardew.craft.util.StardewDeterministicRandom.createFromDoubles(today,level.getSeed()/2,id.getLeastSignificantBits(),0,0);
                    random.nextInt(5); random.nextDouble();
                    boolean selected = random.nextDouble()<.07;
                    var duty = FamilyMorning.resolve(level,npc,home,null,"sun",clock);
                    h.assertTrue((duty!=null && (duty.line()==4449 || duty.line()==4452))==selected,"Exactly the original 7% blocked parenting draw");
                    if (!selected) continue;
                    int source = count==1 ? 4449 : 4452;
                    h.assertTrue(duty.bedside() && duty.reference(parent,state.points(),npc).equals(
                            "stardewcraft.married.children.obstacle."+source+(count==1 ? ".female" : ".male")),"Ordinary blocked parenting line");
                    found = true;
                }
                h.assertTrue(found,"Sampled ordinary parenting day for "+npc);
                state.divorce();
                family.removeChildren(family.children(cabin));
            }
        } finally {
            for (String npc : java.util.List.of("leah","elliott")) if (friends.get(id,npc)!=null) friends.get(id,npc).divorce();
            family.removeChildren(family.children(cabin));
            BuildingWorldData.get(level.getServer()).demolish(cabin); farms.deleteFarm(farm.getOwnerUUID());
            clock.setCurrentYear(year); clock.setCurrentSeason(season); clock.setCurrentDay(date); clock.setCurrentTime(minutes);
            NpcScheduleRuntimeService.invalidateCache();
        }
        com.stardew.craft.StardewCraft.LOGGER.info("[FAMILY-MORNING] Passed naming, six mornings and ordinary 7% child dialogue");
        h.succeed();
    }

    @GameTest(templateNamespace="stardewcraft_married_household",template="empty")
    public static void robinSellsTheChildBedAccordingToTheBuyersOwnHome(GameTestHelper h) {
        var level = h.getLevel();
        var farms = FarmInstanceRegistry.get(level.getServer());
        var host = FakePlayerFactory.get(level,new GameProfile(UUID.randomUUID(),"Host"));
        var helper = FakePlayerFactory.get(level,new GameProfile(UUID.randomUUID(),"Helper"));
        var farm = farms.createFarm(host.getUUID(),"Host","Family",FarmType.STANDARD);
        var cabin = deliveryCabin(h,farm,helper.getUUID(),h.absolutePos(new BlockPos(2,2,2)),0);
        try {
            var shop = com.stardew.craft.shop.ShopRegistry.get("CarpenterShop");
            var bed = shop.items().stream().filter(row -> "stardewcraft:child_bed".equals(row.itemId())).findFirst().orElseThrow();
            h.assertTrue(bed.price()==2000 && com.stardew.craft.shop.ShopEntryAvailabilityService.evaluate(helper,"CarpenterShop",bed).satisfied(),
                    "Tier-two cabin resident sees Robin's 2000g bed");
            h.assertTrue(!com.stardew.craft.shop.ShopEntryAvailabilityService.evaluate(host,"CarpenterShop",bed).satisfied(),
                    "The host in a starter house does not inherit the helper's shop unlock");
            h.succeed();
        } finally {
            BuildingWorldData.get(level.getServer()).demolish(cabin);
            farms.deleteFarm(host.getUUID());
        }
    }

    @GameTest(templateNamespace="stardewcraft_married_household",template="empty")
    public static void roommatePorchRotatesWithCabin(GameTestHelper h) {
        var anchor = h.absolutePos(new BlockPos(3,2,3));
        var interior = new CabinRoom(0,anchor.above(20),2,0,0);
        var dimension = h.getLevel().dimension().location();
        for (var facing : Direction.Plane.HORIZONTAL) {
            var record = BuildingRecord.waiting(UUID.randomUUID(),0,UtilityBuildings.CABIN,BuildingRecord.Mode.PREFAB,
                    dimension,anchor,anchor,facing,new BuildingBounds(anchor,anchor.offset(5,4,5)));
            var home = new com.stardew.craft.farm.SpouseResidence(null,record,interior);
            var rotation = com.stardew.craft.building.runtime.PrefabDefinitions.rotation(facing);
            var expected = com.stardew.craft.building.runtime.PrefabDefinitions.world(new BlockPos(1,1,2),BlockPos.ZERO,anchor,rotation);
            h.assertTrue(home.porchStandingSpot().equals(expected) && home.porchFacing()==facing,
                    "Roommate stands on the side of the cabin porch facing "+facing);
            h.assertTrue(home.porch().equals(CabinRoom.outside(record).relative(facing))
                    && !expected.equals(home.porch()),"The path to the cabin door stays clear");
        }
        h.succeed();
    }

    @GameTest(templateNamespace="stardewcraft_married_household",template="empty",batch="nursery_beds")
    public static void siblingsKeepFurnitureOrderAfterMovingABed(GameTestHelper h) {
        var level = h.getLevel();
        var foot = h.absolutePos(new BlockPos(2,3,3));
        var origin = foot.offset(-34,-4,8);
        var record = BuildingRecord.waiting(UUID.randomUUID(),0,UtilityBuildings.CABIN,BuildingRecord.Mode.PREFAB,
                level.dimension().location(),origin,origin,Direction.SOUTH,new BuildingBounds(origin,origin.offset(3,2,3)));
        var home = new com.stardew.craft.farm.SpouseResidence(null,record,new CabinRoom(0,origin,2,0,0));
        var family = HouseholdChildren.get(level.getServer());
        var owner = UUID.randomUUID();
        var partner = UUID.randomUUID();
        var second = foot.east(3);
        awaitNursery(h,java.util.List.of(foot,foot.north(),second,second.south()),release -> {
            try {
                var younger = family.child(socialChild(family,owner,partner,record.id(),10,"Robin"));
                var older = family.child(socialChild(family,owner,partner,record.id(),0,"Robin"));
                placeChildBed(level,second,Direction.NORTH);
                placeChildBed(level,foot,Direction.SOUTH);
                h.assertTrue(second.south().equals(family.childBed(level,home,older)), "Oldest uses first placed bed irrespective of name or coordinate");
                h.assertTrue(foot.north().equals(family.childBed(level,home,younger)), "Younger sibling gets second pillow");
                level.destroyBlock(second.south(),false);
                h.assertTrue(foot.north().equals(family.childBed(level,home,older)) && family.childBed(level,home,younger)==null,
                        "Removing the extension releases one slot; an adult bed cannot substitute");
                placeChildBed(level,second,Direction.WEST);
                h.assertTrue(second.east().equals(family.childBed(level,home,younger)), "Moving a bed appends it with its new pillow direction");
                h.assertTrue(com.stardew.craft.block.decor.BedDecorBlock.isPlayerBed(level.getBlockState(second)), "An empty child bed also accepts a player");
                h.succeed();
            } finally {
                level.destroyBlock(foot,false);
                level.destroyBlock(second,false);
                family.removeChildren(family.children(home.id()));
                release.run();
            }
        });
    }

    private static net.minecraft.server.level.ServerPlayer arrivalPlayer(net.minecraft.server.level.ServerLevel level,
            UUID id, String name, java.util.List<FamilyNightWindow.Window> windows) {
        return recordingPlayer(level,id,name,payload -> {
            if (payload instanceof FamilyNightWindow.Window window) windows.add(window);
        });
    }

    /** GameTest sequences stop executing their queued steps on failure or timeout. */
    static void restoreAfterFailure(GameTestHelper helper, Runnable restore) {
        try {
            var field = java.util.Arrays.stream(GameTestHelper.class.getDeclaredFields())
                    .filter(f -> f.getType() == net.minecraft.gametest.framework.GameTestInfo.class)
                    .findFirst().orElseThrow();
            field.setAccessible(true);
            var test = (net.minecraft.gametest.framework.GameTestInfo)field.get(helper);
            test.addListener(new net.minecraft.gametest.framework.GameTestListener() {
                @Override public void testStructureLoaded(net.minecraft.gametest.framework.GameTestInfo info) {}
                @Override public void testPassed(net.minecraft.gametest.framework.GameTestInfo info) {}
                @Override public void testFailed(net.minecraft.gametest.framework.GameTestInfo info) { restore.run(); }
            });
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Could not register the GameTest cleanup", e);
        }
    }

    static net.minecraft.server.level.ServerPlayer recordingPlayer(net.minecraft.server.level.ServerLevel level,
            UUID id, String name, java.util.function.Consumer<com.stardew.craft.port.net.minecraft.network.protocol.common.custom.CustomPacketPayload> receiver) {
        return packetPlayer(level,id,name,packet -> {
            if (com.stardew.craft.port.net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket.unwrap(packet) instanceof com.stardew.craft.port.net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket msg) receiver.accept(msg.payload());
        });
    }

    static net.minecraft.server.level.ServerPlayer packetPlayer(net.minecraft.server.level.ServerLevel level,
            UUID id, String name, java.util.function.Consumer<net.minecraft.network.protocol.Packet<?>> receiver) {
        var player = new net.minecraft.server.level.ServerPlayer(level.getServer(),level,new GameProfile(id,name));
        player.connection = new net.minecraft.server.network.ServerGamePacketListenerImpl(level.getServer(),
                new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND),player) {
            @Override public void send(net.minecraft.network.protocol.Packet<?> packet) { receiver.accept(packet); }
        };
        return player;
    }

    @SuppressWarnings("unchecked")
    public static void checkRoommateArrival(GameTestHelper h, net.minecraft.server.level.ServerLevel level,
                                           com.stardew.craft.farm.SpouseResidence home, Runnable finish) {
        var server = level.getServer();
        var clock = com.stardew.craft.time.StardewTimeManager.get();
        int previousDay = clock.getCurrentDay(), previousSeason = clock.getCurrentSeason(), previousYear = clock.getCurrentYear();
        int previousTime = clock.getCurrentTime();
        var messages = new java.util.ArrayList<com.stardew.craft.port.net.minecraft.network.protocol.common.custom.CustomPacketPayload>();
        var owner = recordingPlayer(level,home.farm().getOwnerUUID(),"Builder",messages::add);
        var helper = arrivalPlayer(level,UUID.randomUUID(),"CabinResident",new java.util.ArrayList<>());
        var cabin = deliveryCabin(h,level,home.farm(),helper.getUUID(),home.position(0,0,48),0);
        var friends = NpcFriendshipDataManager.get(level);
        var topics = NpcDialogueEventData.get(server);
        var pendant = com.stardew.craft.item.ModItems.VOID_GHOST_PENDANT.get();
        var family = HouseholdChildren.get(server);
        var child = socialChild(family,owner.getUUID(),null,home.id(),-65,"June");
        var stand = com.stardew.craft.shop.KrobusCashBoxBlock.STAND;
        Runnable cleanup = () -> {
            family.removeChildren(java.util.List.of(family.child(child)));
            clock.setCurrentDay(previousDay);
            clock.setCurrentSeason(previousSeason);
            clock.setCurrentYear(previousYear);
            clock.setCurrentTime(previousTime);
            friends.clearPlayer(owner.getUUID());
            friends.clearPlayer(helper.getUUID());
            com.stardew.craft.shop.KrobusCashBoxBlock.refresh(level);
            home.prepare(level);
            BuildingWorldData.get(server).demolish(cabin);
            FarmInstanceRegistry.get(server).removeMember(home.farm().getOwnerUUID(),helper.getUUID());
            NpcScheduleRuntimeService.invalidateCache();
        };
        try {
            var field = net.minecraft.server.players.PlayerList.class.getDeclaredField("playersByUUID");
            field.setAccessible(true);
            var connected = (java.util.Map<UUID,net.minecraft.server.level.ServerPlayer>)field.get(server.getPlayerList());
            clock.setCurrentYear(1);
            clock.setCurrentSeason(0);
            clock.setCurrentDay(9);
            clock.setCurrentTime(360);
            h.assertTrue(NpcSpawnManager.forceNpcToCurrentSchedule(level,"krobus")
                    && NpcSpawnManager.forceNpcToCurrentSchedule(level,"leah"),"Spawn the actual gift recipients");
            var krobus = NpcSpawnManager.getTrackedNpc(level,"krobus");
            owner.setPos(krobus.position());
            helper.setPos(krobus.position());
            var state = friends.getOrCreate(owner.getUUID(),"krobus");
            owner.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,pendant.getDefaultInstance());
            h.assertFalse(NpcInteractionService.canOfferGift(owner,"krobus",owner.getMainHandItem()),"No invitation prompt below ten hearts");
            NpcInteractionService.handleConfirmedGift(owner,"krobus");
            h.assertTrue(owner.getMainHandItem().getCount()==1 && !friends.isClaimed("krobus"),"Ineligible offer retains the pendant");
            helper.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,pendant.getDefaultInstance());
            helper.setPos(NpcSpawnManager.getTrackedNpc(level,"leah").position());
            NpcInteractionService.handleConfirmedGift(helper,"leah");
            h.assertTrue(helper.getMainHandItem().isEmpty() && friends.get(helper.getUUID(),"leah").giftsThisWeek()==1,
                    "A different villager receives an ordinary weekly gift");
            owner.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,net.minecraft.world.item.ItemStack.EMPTY);
            owner.setPos(com.stardew.craft.shop.CamelMerchantEvents.POS.south(2).getCenter());
            var trader = com.stardew.craft.shop.ShopRegistry.get("DesertTrade");
            String itemId = "stardewcraft:void_ghost_pendant";
            h.assertTrue(com.stardew.craft.shop.ShopRegistry.getFilteredItemsForPlayer("DesertTrade",trader,owner)
                    .stream().noneMatch(row -> row.itemId().equals(itemId)),"Merchant hides pendant before ten hearts");
            state.addPoints(2500,2749);
            buyRoommatePendant(h,owner);
            owner.setPos(NpcSpawnManager.getTrackedNpc(level,"leah").position());
            NpcInteractionService.handleConfirmedGift(owner,"leah");
            h.assertTrue(owner.getMainHandItem().isEmpty(),"Gift the purchased pendant before returning to the trader");
            buyRoommatePendant(h,owner);
            owner.setPos(krobus.position());
            friends.getOrCreate(helper.getUUID(),"krobus").addPoints(2500,2749);
            helper.setPos(krobus.position());
            helper.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,pendant.getDefaultInstance());
            h.assertTrue(NpcInteractionService.canOfferGift(helper,"krobus",helper.getMainHandItem()),"Eligible cabin resident before the competing offer");
            NpcInteractionService.handleConfirmedGift(owner,"krobus");
            h.assertTrue(owner.getMainHandItem().isEmpty() && state.isRoommate() && !state.isMarried()
                    && state.weddingDay()==12 && state.points()==2501
                    && "stardewcraft.marriage.krobus0".equals(topics.peekQueuedDialogue(owner.getUUID(),"krobus")),
                    "Single pendant, scheduled move three days later and follow-up dialogue");
            h.assertFalse(NpcInteractionService.canOfferGift(helper,"krobus",helper.getMainHandItem()),"Claim blocks the other farmhand's prompt");
            NpcInteractionService.handleConfirmedGift(helper,"krobus");
            h.assertTrue(helper.getMainHandItem().getCount()==1 && !friends.hasCommitment(helper.getUUID()),"Stale confirmation cannot claim or consume");
            level.getChunkAt(stand);
            com.stardew.craft.shop.KrobusCashBoxBlock.refresh(level);
            h.assertTrue(level.isEmptyBlock(stand),"An accepted pendant alone does not install the shop");
            clock.setCurrentDay(12);
            friends.moveInRoommates(level,12);
            h.assertFalse(state.isMarried(),"Owner offline at the daily boundary");
            h.assertTrue(connected.putIfAbsent(owner.getUUID(),owner)==null,"Connect the simulated owner");
            try {
                clock.setCurrentDay(13);
                friends.moveInRoommates(level,13);
                h.assertTrue(!state.isMarried() && !topics.isActive(owner.getUUID(),"roommates_Krobus"),"Egg Festival postpones an overdue arrival");
                int rain = 28 + com.stardew.craft.weather.WeatherManager.greenRainDay(level.getSeed(),1);
                h.assertFalse(NpcMarriage.allowsWedding(owner,rain),"Green rain also blocks an arrival");
                clock.setCurrentDay(14);
                NpcFriendshipDailyService.onNewDay(server.overworld(),13,14);
                h.assertTrue(state.isMarried() && state.weddingDay()==14 && !NpcMarriage.weddingDue(owner)
                        && topics.isActive(owner.getUUID(),"roommates_Krobus")
                        && !topics.isActive(owner.getUUID(),"roommates_Krobus_memory_oneday")
                        && home.position(32,1,2).equals(BlockPos.containing(FarmhouseInterior.targetAt(level,home,FarmhouseInterior.ROOM))),
                        "Arrival creates the room and topic without a ceremony");
                NpcSpawnManager.resetScheduledNpcsForNewDay(level);
                h.assertTrue(home.contains(krobus.blockPosition()),"Morning schedule moved the existing Krobus home: "+krobus.position());
                var morning = krobus.position();
                h.assertTrue(!NpcSpawnManager.onNpcJoin(level,krobus) && krobus.position().equals(morning),"Loading the roommate keeps him in the farmhouse");
                clock.setCurrentTime(22*60);
                h.assertTrue(NpcSpawnManager.forceNpcToCurrentSchedule(level,"krobus")
                        && krobus.blockPosition().equals(home.position(32,1,2)),"At 22:00 the roommate uses his room");
                clock.setCurrentDay(15);
                clock.setCurrentTime(360);
                NpcFriendshipDailyService.onNewDay(server.overworld(),14,15);
                h.assertTrue(topics.isActive(owner.getUUID(),"roommates_Krobus_memory_oneday"),"One-day memory starts the following morning");
                h.assertTrue(state.weddingDay()==14,"Repeated daily processing preserves the actual move-in day");
                var visitor = checkSewerPurchases(h,level,owner,stand);
                checkRoommatePorch(h,level,home,owner,krobus,state);
                watchRoommateReturn(h,level,home,krobus,() -> {
                    dismissRoommate(h,level,home,owner,messages,child,visitor);
                },cleanup,finish);
                com.stardew.craft.StardewCraft.LOGGER.info("[ROOMMATE-QA] Spring 9 invitation, 12 owner offline, 13 festival, 14 Krobus at {}; two same-day trades at 200 essence, ordinary Leah gift, competing cabin and 22:00 private room confirmed",morning);
            } finally {
                connected.remove(owner.getUUID(),owner);
            }
        } catch (ReflectiveOperationException ex) {
            cleanup.run();
            throw new IllegalStateException("Cannot attach the test household",ex);
        } catch (RuntimeException | Error failure) {
            cleanup.run();
            throw failure;
        }
    }

    private static void checkRoommatePorch(GameTestHelper h, net.minecraft.server.level.ServerLevel level,
            com.stardew.craft.farm.SpouseResidence home, net.minecraft.server.level.ServerPlayer player,
            com.stardew.craft.entity.npc.StardewNpcEntity krobus, NpcFriendshipDataManager.FriendshipState state) {
        var clock = com.stardew.craft.time.StardewTimeManager.get();
        var weather = com.stardew.craft.weather.WeatherManager.getCurrentWeather(level);
        var spot = home.porchStandingSpot();
        var sheet = NpcDataRegistry.dialogues().get("krobus");
        try {
            // Look for an eligible day for this save seed, including the checks before the 40% roll.
            clock.setCurrentTime(360);
            clock.setCurrentSeason(1);
            clock.setCurrentYear(2);
            com.stardew.craft.weather.WeatherManager.setWeather(level,"Rain");
            state.addPoints(3500,3749);
            boolean visit = false;
            for (int date=1; date<=112 && !visit; date++) {
                clock.setCurrentYear(2+(date-1)/28);
                clock.setCurrentDay((date-1)%28+1);
                if ((clock.getCurrentDay()-1)%7==4 || FamilyMorning.resolve(level,"krobus",home,null,"Rain",clock)!=null) continue;
                visit = SpousePorch.visit(level,"krobus",home,clock,"Rain",null);
            }
            h.assertTrue(visit,"At least one eligible morning on the generated porch "+spot
                    +" floor="+level.getBlockState(spot.below())+" feet="+level.getBlockState(spot));
            var friends = NpcFriendshipDataManager.get(level);
            var saved = friends.save(new net.minecraft.nbt.CompoundTag());
            var reloaded = NpcFriendshipDataManager.load(saved,level.registryAccess()).get(player.getUUID(),"krobus");
            h.assertTrue(reloaded.porchLine==state.porchLine && reloaded.porchDecisionDay==clock.getAbsoluteDay(),"Daily porch choice survives reload");
            NpcSpawnManager.resetScheduledNpcsForNewDay(level);
            h.assertTrue(krobus.blockPosition().equals(spot),"Morning arrival on the actual porch: "+krobus.position());
            player.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(spot.east()));
            String first = MarriedHomeDialogue.next(player,krobus,"krobus",state,sheet);
            h.assertTrue(first != null && first.startsWith("stardewcraft.married.krobus.rainy_day_"),"Rain greeting first: "+first);
            String outside = "stardewcraft.married.krobus.outdoor_"+state.porchLine+".0";
            String line = MarriedHomeDialogue.next(player,krobus,"krobus",state,sheet);
            if (!outside.equals(line)) line = MarriedHomeDialogue.next(player,krobus,"krobus",state,sheet);
            h.assertTrue(outside.equals(line) && MarriedHomeDialogue.next(player,krobus,"krobus",state,sheet).isEmpty(),
                    "Personal outdoor greeting follows the rainy greeting once");
            clock.setCurrentTime(660);
            String midday = MarriedHomeDialogue.next(player,krobus,"krobus",state,sheet);
            h.assertTrue(midday != null && midday.startsWith("stardewcraft.married.krobus.outdoor_"),"11:00 outdoor conversation");
            clock.setCurrentTime(780);
            NpcSpawnManager.prepareCurrentScheduleTargets(level);
            var schedule = NpcRuntimeDataManager.get(level).states().get("krobus");
            var route = NpcRoutePlanner.resolveRoute(level,"krobus",schedule,krobus.blockPosition());
            h.assertTrue("farmhouse".equals(schedule.locationName()) && route.ready()
                    && route.destinationSteps.stream().anyMatch(step -> FarmhouseCommute.ENTER.equals(step.pointId)),
                    "13:00 return route uses the door of the same farm");
            com.stardew.craft.StardewCraft.LOGGER.info("[PORCH-QA] Actual morning position {}, dialogues {} -> {} -> {}, 13:00 route {}",
                    krobus.position(),first,outside,midday,route.destinationSteps.stream().map(step -> step.pointId).toList());
            // Repeat the same eligibility roll with a furnished porch, as on a separately loaded farm.
            var old = level.getBlockState(spot);
            try {
                com.stardew.craft.building.runtime.BuildingProtection.internal(() -> level.setBlockAndUpdate(spot,Blocks.BARREL.defaultBlockState()));
                state.porchDecisionDay = -1;
                h.assertFalse(SpousePorch.visit(level,"krobus",home,clock,"Rain",null),"Furniture blocks the morning visit");
            } finally {
                com.stardew.craft.building.runtime.BuildingProtection.internal(() -> level.setBlockAndUpdate(spot,old));
            }
            h.assertFalse(SpousePorch.visit(level,"krobus",home,clock,"Rain",null),"Clearing furniture does not reroll today's duty");
        } finally {
            com.stardew.craft.weather.WeatherManager.setWeather(level,weather);
        }
    }

    private static void watchRoommateReturn(GameTestHelper h, net.minecraft.server.level.ServerLevel level,
            com.stardew.craft.farm.SpouseResidence home, com.stardew.craft.entity.npc.StardewNpcEntity krobus,
            Runnable afterWalk, Runnable cleanup, Runnable finish) {
        var clock = com.stardew.craft.time.StardewTimeManager.get();
        var kitchen = FarmhouseInterior.targetAt(level,home,FarmhouseInterior.KITCHEN);
        var room = net.minecraft.world.phys.Vec3.atBottomCenterOf(home.position(32,1,2));
        long start = level.getGameTime();
        int[] lastActorTick = {krobus.tickCount};
        boolean[] reachedKitchen = {false};
        h.onEachTick(() -> {
            try {
                if (level.players().isEmpty() && !Boolean.getBoolean("stardewcraft.npcHeadlessScheduleTest")) {
                    // Advance the real locomotion controller on a dedicated server with no connected observers.
                    if (krobus.tickCount == lastActorTick[0]) level.tickNonPassenger(krobus);
                    lastActorTick[0] = krobus.tickCount;
                    NpcCentralMovementService.tick(level);
                }
                if (!reachedKitchen[0] && krobus.position().distanceToSqr(kitchen)<.5) {
                    reachedKitchen[0] = true;
                    com.stardew.craft.StardewCraft.LOGGER.info("[PORCH-QA] 13:00 actor walked inside to kitchen {} after {} server ticks",krobus.position(),level.getGameTime()-start);
                    clock.setCurrentTime(1320);
                    NpcSpawnManager.prepareCurrentScheduleTargets(level);
                }
                if (reachedKitchen[0] && krobus.position().distanceToSqr(room)<.5) {
                    com.stardew.craft.StardewCraft.LOGGER.info("[PORCH-QA] 22:00 actor walked to his own room {}",krobus.position());
                    afterWalk.run();
                    cleanup.run();
                    finish.run();
                    return;
                }
                var debug = NpcCentralMovementService.getDebugSnapshot("krobus");
                if ((level.getGameTime()-start)%200==0) {
                    var nav = (com.stardew.craft.entity.npc.NpcPathNavigation)krobus.getNavigation();
                    var path = nav.getPath();
                    com.stardew.craft.StardewCraft.LOGGER.info("[PORCH-QA] walk tick {} at {}, target {}, path {}/{}, stop {}, named point {}",
                            level.getGameTime()-start,krobus.position(),nav.getTargetPos(),path==null ? 0 : path.getNextNodeIndex(),
                            path==null ? 0 : path.getNodeCount(),nav.lastStopDiagnostic(),NpcRuntimeDataManager.get(level).getOrCreate("krobus").namedPointId());
                }
                h.assertTrue(level.getGameTime()-start<2300,"Roommate walk stalled at "+krobus.position()+", kitchen="+reachedKitchen[0]
                        +", stage="+(debug==null ? "none" : debug.stage+"/"+debug.pointId+"/"+debug.repathReason));
            } catch (RuntimeException | Error failure) {
                cleanup.run();
                throw failure;
            }
        });
    }

    private static net.minecraft.server.level.ServerPlayer checkSewerPurchases(GameTestHelper h, net.minecraft.server.level.ServerLevel level,
            net.minecraft.server.level.ServerPlayer owner, BlockPos stand) {
        var screens = new java.util.ArrayList<com.stardew.craft.network.payload.OpenShopScreenPayload>();
        var visitor = recordingPlayer(level,UUID.randomUUID(),"Visitor",payload -> {
            if (payload instanceof com.stardew.craft.network.payload.OpenShopScreenPayload shop) screens.add(shop);
        });
        h.assertTrue(level.getBlockState(stand.below()).is(Blocks.VERDANT_FROGLIGHT),"Shipped sewer counter foundation");
        var box = level.getBlockState(stand);
        h.assertTrue(box.is(com.stardew.craft.block.ModBlocks.KROBUS_CASH_BOX.get()),"Moved-in roommate leaves a box for visitors");
        visitor.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(stand.south()));
        com.stardew.craft.player.PlayerStardewDataAPI.setMoney(visitor,500);
        var hit = new net.minecraft.world.phys.BlockHitResult(stand.getCenter(),Direction.SOUTH,stand,false);
        PortBlockInteraction.stateUseWithoutItem(box, level,visitor,hit);
        h.assertTrue(screens.size()==1 && com.stardew.craft.port.PortJava.getFirst(screens).ownerNpcId().isEmpty()
                && com.stardew.craft.port.PortJava.getFirst(screens).ownerDialogue().equals("stardewcraft.shop.shadowshop.away"),"Visitor sees the note without a portrait");
        var shop = com.stardew.craft.port.PortJava.getFirst(screens);
        var offer = shop.items().stream().filter(it -> it.itemId().equals("stardewcraft:void_essence")).findFirst().orElseThrow();
        var buy = new com.stardew.craft.network.payload.ShopPurchasePayload(shop.shopId(),shop.items().indexOf(offer),offer.itemId(),1);
        var ctx = com.stardew.craft.port.internal.network.PortPayloadContext.serverPlay(visitor.connection.connection, visitor);
        com.stardew.craft.network.payload.ShopPurchasePayload.handle(buy,ctx);
        com.stardew.craft.network.payload.ShopPickupPayload.handle(new com.stardew.craft.network.payload.ShopPickupPayload(offer.itemId(),1,0),ctx);
        h.assertTrue(com.stardew.craft.player.PlayerStardewDataAPI.getMoney(visitor)==400
                && visitor.getInventory().countItem(com.stardew.craft.item.ModItems.VOID_ESSENCE.get())==1,
                "Buy and collect one Void Essence at the unmanned stand for 100g");
        visitor.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(stand.south(10)));
        com.stardew.craft.network.payload.ShopPurchasePayload.handle(buy,ctx);
        h.assertTrue(com.stardew.craft.player.PlayerStardewDataAPI.getMoney(visitor)==400,"Leaving the counter invalidates the purchase");
        owner.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(stand.south()));
        h.assertTrue(com.stardew.craft.shop.ShadowShopService.canTrade(owner),"The roommate owner can buy at the same counter");
        com.stardew.craft.StardewCraft.LOGGER.info("[SEWER-SHOP-QA] Visitor opened the unattended shop at {}, paid 100g, collected one Void Essence; out-of-range retry retained 400g",stand);
        return visitor;
    }

    private static void dismissRoommate(GameTestHelper h, net.minecraft.server.level.ServerLevel level,
            com.stardew.craft.farm.SpouseResidence home, net.minecraft.server.level.ServerPlayer owner,
            java.util.List<com.stardew.craft.port.net.minecraft.network.protocol.common.custom.CustomPacketPayload> messages, UUID child,
            net.minecraft.server.level.ServerPlayer visitor) {
        var book = new BlockPos(50,52,21);
        owner.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(book.south()));
        level.getChunkAt(book);
        owner.tickCount=0;
        MarriageRegister.nearRegister(new com.stardew.craft.port.net.neoforged.neoforge.event.tick.PlayerTickEvent.Post(owner));
        var before = com.stardew.craft.player.PlayerStardewDataAPI.getMoney(owner);
        var friends = NpcFriendshipDataManager.get(level);
        for (boolean expected : new boolean[]{true,false,true}) {
            messages.clear();
            var hit = new net.minecraft.world.phys.BlockHitResult(book.getCenter(), Direction.SOUTH, book, false);
            MarriageRegister.interact(new net.minecraftforge.event.entity.player.PlayerInteractEvent.RightClickBlock(
                    owner,net.minecraft.world.InteractionHand.MAIN_HAND,book,hit));
            var prompt = messages.stream().filter(FarmerProposalWindow.Window.class::isInstance)
                    .map(FarmerProposalWindow.Window.class::cast).filter(FarmerProposalWindow.Window::open).findFirst().orElseThrow();
            MarriageRegister.answer(owner,prompt.token(),true);
            h.assertTrue(friends.filedForDivorce(owner.getUUID())==expected
                    && before==com.stardew.craft.player.PlayerStardewDataAPI.getMoney(owner),"Roommate request and cancellation are free");
        }
        var clock = com.stardew.craft.time.StardewTimeManager.get();
        int day = clock.getAbsoluteDay();
        clock.advanceDay();
        h.assertTrue(clock.getAbsoluteDay()==day+1,"Real overnight advance");
        var stand = com.stardew.craft.shop.KrobusCashBoxBlock.STAND;
        h.assertTrue(level.isEmptyBlock(stand) && friends.spouseOwner("krobus")==null
                && HouseholdChildren.get(level.getServer()).children(home.id()).stream().anyMatch(k -> k.id().equals(child)),
                "Move-out removes only the stand, and the resident's child stays home");
        var clerk = NpcSpawnManager.getTrackedNpc(level,"krobus");
        h.assertTrue(clerk != null && clerk.blockPosition().equals(stand),"Dawn placed Krobus back in his sewer stall");
        visitor.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(stand.south()));
        h.assertFalse(com.stardew.craft.shop.ShadowShopService.canTrade(visitor),"Yesterday's unattended menu cannot charge the visitor");
        com.stardew.craft.StardewCraft.LOGGER.info("[SEWER-SHOP-QA] Register filed, cancelled, filed again with unchanged balance {}; move-out cleared the box, kept June and restored Krobus to {}",before,stand);
    }

    private static void buyRoommatePendant(GameTestHelper h, net.minecraft.server.level.ServerPlayer owner) {
        owner.setPos(com.stardew.craft.shop.CamelMerchantEvents.POS.south(2).getCenter());
        var trader = com.stardew.craft.shop.ShopRegistry.get("DesertTrade");
        String itemId = "stardewcraft:void_ghost_pendant";
        var pendant = com.stardew.craft.item.ModItems.VOID_GHOST_PENDANT.get();
        var stock = com.stardew.craft.shop.ShopRegistry.getFilteredItemsForPlayer("DesertTrade",trader,owner);
        h.assertTrue(NpcMarriage.canInviteRoommate(owner), "Ten-heart prospective roommate has an upgraded home and no commitment");
        var offers = stock.stream().filter(row -> row.itemId().equals(itemId)).toList();
        h.assertTrue(offers.size() == 1, "Eligible resident sees one Void Ghost Pendant at the Desert Trader");
        var offer = offers.get(0);
        var essence = com.stardew.craft.item.ModItems.VOID_ESSENCE.get();
        for (int slot=1; slot<=4; slot++) owner.getInventory().setItem(slot,new net.minecraft.world.item.ItemStack(essence,slot==4 ? 8 : 64));
        com.stardew.craft.shop.CamelMerchantEvents.openDesertTradeShop(owner);
        var buy = new com.stardew.craft.network.payload.ShopPurchasePayload("DesertTrade",stock.indexOf(offer),itemId,1);
        var context = com.stardew.craft.port.internal.network.PortPayloadContext.serverPlay(owner.connection.connection, owner);
        com.stardew.craft.network.payload.ShopPurchasePayload.handle(buy,context);
        com.stardew.craft.network.payload.ShopPickupPayload.handle(new com.stardew.craft.network.payload.ShopPickupPayload(itemId,1,0),context);
        h.assertTrue(owner.getInventory().countItem(essence)==0 && owner.getMainHandItem().is(pendant),"Exchange 200 Void Essence and collect the pendant");
        h.assertTrue(com.stardew.craft.shop.ShopRegistry.getFilteredItemsForPlayer("DesertTrade",trader,owner)
                .stream().noneMatch(row -> itemId.equals(row.itemId())),"Carried pendant hides the row");
        h.assertTrue(com.stardew.craft.api.v1.item.StardewItemDataApi.getSellPrice(owner.getMainHandItem())==4500
                && owner.getMainHandItem().getMaxStackSize()==999,"Original pendant price and stack size");
    }

    public static void checkCoupleArrival(GameTestHelper h, net.minecraft.server.level.ServerLevel level,
                                          com.stardew.craft.farm.SpouseResidence home) {
        var server = level.getServer();
        var family = HouseholdChildren.get(server);
        var clock = com.stardew.craft.time.StardewTimeManager.get();
        int day = clock.getAbsoluteDay();
        var owner = home.farm().getOwnerUUID();
        var ownerWindows = new java.util.ArrayList<FamilyNightWindow.Window>();
        var otherWindows = new java.util.ArrayList<FamilyNightWindow.Window>();
        var namer = arrivalPlayer(level,owner,"Builder",ownerWindows);
        var other = arrivalPlayer(level,UUID.randomUUID(),"Partner",otherWindows);
        var partner = other.getUUID();
        var registry = FarmInstanceRegistry.get(server);
        var pairs = NpcFriendshipDataManager.get(level).farmers();
        var id = UUID.randomUUID();
        h.assertTrue(registry.addMember(owner,partner) && pairs.engage(owner,partner,1)
                && pairs.finish(owner,1),"Married pair on the generated farm");
        var sibling = socialChild(family,owner,partner,home.id(),day-70,"June");
        family.readNotice(sibling,partner);
        var birth = new HouseholdChildren.Birth(id,owner,partner,"",home.id(),owner,day,
                HouseholdChildren.Stage.EXPECTING,true,false);
        try {
            namer.setPos(home.position(11,1,6).getCenter());
            other.setPos(home.position(11,1,7).getCenter());
            FamilyNight.deliver(level,family,birth,day,namer,other);
            FamilyNightWindow.ready(namer);
            FamilyNightWindow.ready(other);
            h.assertTrue(ownerWindows.size()==1 && com.stardew.craft.port.PortJava.getFirst(ownerWindows).kind()==FamilyNightWindow.Kind.COUPLE_ARRIVAL
                    && otherWindows.size()==1 && com.stardew.craft.port.PortJava.getFirst(otherWindows).kind()==FamilyNightWindow.Kind.NOTICE,
                    "Separate arrival windows: owner "+ownerWindows+" partner "+otherWindows+" pending "+family.births.get(id));
            FamilyNight.readArrival(other,id);
            FamilyNight.answer(other,id,false,"");
            FamilyNight.answer(namer,id,true,"Early");
            h.assertTrue(family.child(id)==null && level.getEntity(id)==null,"No child before the naming parent reads the intro");
            var achievement = server.getAdvancements().getAdvancement(new net.minecraft.resources.ResourceLocation("stardewcraft","adventure/full_house"));
            h.assertTrue(achievement!=null && !namer.getAdvancements().getOrStartProgress(achievement).isDone(),"No Full House before arrival");
            FamilyNight.readArrival(namer,id);
            FamilyNight.readArrival(namer,id);
            var baby = (CribInfant)level.getEntity(id);
            h.assertTrue(baby!=null && baby.getName().getString().equals("Baby") && baby.getY()==home.cribPosition().getY()+1
                    && ownerWindows.size()==2 && com.stardew.craft.port.PortJava.getLast(ownerWindows).kind()==FamilyNightWindow.Kind.NAME_ENTRY
                    && namer.getAdvancements().getOrStartProgress(achievement).isDone(),
                    "At arrival: actor "+baby+", crib "+home.cribPosition()+", windows "+ownerWindows+", Full House "
                            +namer.getAdvancements().getOrStartProgress(achievement).isDone());
            h.assertTrue(family.socialRows(server,partner).stream().anyMatch(row -> row.id().equals(id) && row.name().equals("Baby")),
                    "Other parent sees the same provisional child in the family overview");
            var reconnectWindows = new java.util.ArrayList<FamilyNightWindow.Window>();
            var reconnected = arrivalPlayer(level,owner,"Builder",reconnectWindows);
            FamilyNightWindow.ready(reconnected);
            h.assertTrue(reconnectWindows.size()==1 && com.stardew.craft.port.PortJava.getFirst(reconnectWindows).kind()==FamilyNightWindow.Kind.NAME_ENTRY,
                    "A new player connection resumes the naming field directly");
            FamilyNight.answer(other,id,true,"Wrong");
            var previous = net.minecraft.world.phys.Vec3.atBottomCenterOf(home.position(11,1,6));
            reconnected.setPos(previous);
            FamilyNight.answer(reconnected,id,true,"River");
            h.assertTrue(reconnected.position().equals(previous),"Player-couple naming leaves its parent in place");
            h.assertTrue(reconnectWindows.size()==2 && com.stardew.craft.port.PortJava.getLast(reconnectWindows).kind()==FamilyNightWindow.Kind.CLOSED
                    && com.stardew.craft.port.PortJava.getLast(reconnectWindows).id().equals(id) && family.child(id).name().equals("River"),
                    "The naming client receives its fade-out reply after the authoritative rename");
            FamilyNight.answer(reconnected,id,true,"Duplicate");
            h.assertTrue(level.getEntity(id)==baby && baby.getName().getString().equals("River")
                    && family.children(home.id()).size()==2 && !family.births.containsKey(id)
                    && family.socialRows(server,partner).stream().anyMatch(row -> row.id().equals(id) && row.name().equals("River")),
                    "Rename the existing actor and the other parent's social row exactly once");
            com.stardew.craft.StardewCraft.LOGGER.info("[FAMILY-ARRIVAL] Robin's tier-two crib {}: Baby then River on entity {}, Full House before name, partner saw both names, reconnect opened name entry",home.cribPosition(),id);
        } finally {
            for (UUID childId : java.util.List.of(id,sibling)) {
                if (level.getEntity(childId) instanceof CribInfant baby) baby.discard();
                var child = family.child(childId);
                if (child!=null) family.removeChildren(java.util.List.of(child));
            }
            family.remove(id);
            pairs.divorce(owner,partner);
            registry.removeMember(owner,partner);
        }
    }

    public static void checkReturnAfterBirth(GameTestHelper h, net.minecraft.server.level.ServerLevel level,
                                             com.stardew.craft.farm.SpouseResidence main) {
        var farm = main.farm();
        var helper = UUID.randomUUID();
        var cabinId = deliveryCabin(h,level,farm,helper,main.position(0,0,48),0);
        var buildings = BuildingWorldData.get(level.getServer());
        var cabin = com.stardew.craft.farm.SpouseResidence.ofResident(level,farm,helper);
        var parent = arrivalPlayer(level,farm.getOwnerUUID(),"Builder",new java.util.ArrayList<>());
        var resident = arrivalPlayer(level,helper,"CabinParent",new java.util.ArrayList<>());
        var logs = com.stardew.craft.StardewCraft.LOGGER;
        try {
            var usual = main.position(20,1,2);
            submitNpcBirth(h,level,main,parent,cabin.position(9,1,8),"Marigold");
            h.assertTrue(parent.blockPosition().closerThan(usual,5),"Owner returns to the generated double bed: "+parent.position());
            logs.info("[BIRTH-HOME] Main house bed {} returned owner to {}",usual,parent.position());
            var moved = cabin.position(11,1,5);
            var entrance = cabin.position(9,1,8);
            for (var p : BlockPos.betweenClosed(cabin.position(7,0,1),cabin.position(22,0,8)))
                level.setBlockAndUpdate(p,Blocks.OAK_PLANKS.defaultBlockState());
            var bed = com.stardew.craft.block.ModBlocks.BLUE_PINSTRIPE_DOUBLE_BED.get();
            var state = bed.defaultBlockState().setValue(com.stardew.craft.block.decor.MapDecorStaticBlock.FACING,Direction.WEST);
            level.setBlockAndUpdate(moved,state);
            bed.setPlacedBy(level,moved,state,resident,bed.asItem().getDefaultInstance());
            var pillow = bed.sleepAnchor(level,moved,state);
            h.assertTrue(!pillow.equals(moved),"Replacement bed has a real oriented pillow");
            var later = cabin.position(20,1,2);
            var secondBed = com.stardew.craft.block.ModBlocks.BED_2.get();
            var secondState = secondBed.defaultBlockState();
            level.setBlockAndUpdate(later,secondState);
            secondBed.setPlacedBy(level,later,secondState,resident,secondBed.asItem().getDefaultInstance());
            submitNpcBirth(h,level,cabin,resident,usual,"Fern");
            h.assertTrue(cabin.contains(resident.blockPosition()) && resident.blockPosition().closerThan(pillow,4)
                    && !resident.blockPosition().equals(entrance),"Helper returns to the moved double bed: "+resident.position());
            logs.info("[BIRTH-HOME] Helper's rotated pinstripe bed at {} pillow {} returned helper to {}",moved,pillow,resident.position());
            level.destroyBlock(moved,false);
            submitNpcBirth(h,level,cabin,resident,usual,"Robin");
            h.assertTrue(resident.blockPosition().closerThan(later,4),"Removing the first bed selects the next adult bed");
            logs.info("[BIRTH-HOME] Second double bed at {} became the destination after removal of the first",later);
            level.destroyBlock(later,false);
            placeChildBed(level,moved,Direction.WEST);
            submitNpcBirth(h,level,cabin,resident,usual,"Aster");
            h.assertTrue(resident.blockPosition().equals(entrance),"Only a child bed left: return just inside the cabin: "+resident.position());
            logs.info("[BIRTH-HOME] With the double bed removed, the cabin parent returned inside the entry {}",entrance);
        } finally {
            buildings.demolish(cabinId);
            FarmInstanceRegistry.get(level.getServer()).removeMember(farm.getOwnerUUID(),helper);
        }
    }

    private static void submitNpcBirth(GameTestHelper h, net.minecraft.server.level.ServerLevel level,
                                       com.stardew.craft.farm.SpouseResidence home, net.minecraft.server.level.ServerPlayer parent,
                                       BlockPos away, String name) {
        var family = HouseholdChildren.get(level.getServer());
        int day = com.stardew.craft.time.StardewTimeManager.get().getAbsoluteDay();
        var id = UUID.randomUUID();
        var birth = new HouseholdChildren.Birth(id,parent.getUUID(),null,"leah",home.id(),parent.getUUID(),day,
                HouseholdChildren.Stage.NAMING,true,false);
        try {
            family.put(birth);
            parent.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(away));
            FamilyNight.answer(parent,id,true,name);
            h.assertTrue(family.child(id)!=null && !parent.blockPosition().equals(away)
                    && level.noCollision(parent,parent.getBoundingBox()),"Saved child and safe home return: "+parent.position());
            if (name.equals("Robin")) {
                h.assertTrue(family.child(id).internalName().equals("Robin ") && family.socialRows(level.getServer(),parent.getUUID())
                        .stream().anyMatch(row -> row.id().equals(id) && row.name().equals("Robin")),
                        "Real completed naming reserves Robin internally and shows the player's spelling");
                com.stardew.craft.StardewCraft.LOGGER.info("[CHILD-NAME] Confirmed Robin on the generated farm: one internal suffix, visible Robin");
            }
            var returned = parent.position();
            parent.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(away));
            FamilyNight.answer(parent,id,true,name);
            h.assertTrue(parent.blockPosition().equals(away),"A repeated name submission cannot move the parent again");
            parent.setPos(returned);
        } finally {
            if (family.child(id)!=null) family.removeChildren(java.util.List.of(family.child(id)));
            family.remove(id);
        }
    }

    public static void checkCrawlerAtCribRail(GameTestHelper h, net.minecraft.server.level.ServerLevel level,
                                              com.stardew.craft.farm.SpouseResidence home) {
        var clock = com.stardew.craft.time.StardewTimeManager.get();
        int savedTime = clock.getCurrentTime(), day = clock.getAbsoluteDay();
        var family = HouseholdChildren.get(level.getServer());
        var parent = recordingPlayer(level,home.farm().getOwnerUUID(),"Builder",payload -> {});
        var visitor = recordingPlayer(level,UUID.randomUUID(),"NurseryVisitor",payload -> {});
        var id = socialChild(family,parent.getUUID(),null,home.id(),day-27,"June");
        try {
            var crib = home.cribPosition();
            var block = com.stardew.craft.block.ModBlocks.FARMHOUSE_CRIB.get();
            var second = BlockPos.betweenClosedStream(crib.offset(-2,0,-2),crib.offset(2,1,2))
                    .filter(cell -> !cell.equals(crib) && level.getBlockState(cell).is(block)
                            && crib.equals(block.findMainPos(level,cell,level.getBlockState(cell))))
                    .findFirst().orElseThrow().immutable();
            var floor = net.minecraft.world.phys.Vec3.atBottomCenterOf(home.position(20,4,-7));
            family.rememberFloor(id,day,floor);
            clock.setCurrentTime(17*60+50);
            parent.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(crib.south()));
            visitor.setPos(parent.position());
            useRail(parent,second);
            var baby = (CribInfant)level.getEntity(id);
            h.assertTrue(baby != null && baby.position().equals(floor),"First rail click restores the saved crawler on the nursery floor before dusk");
            clock.setCurrentTime(18*60);
            baby.tick();
            useRail(visitor,crib);
            h.assertTrue(family.childFriendship(id,parent.getUUID())==null && family.childFriendship(id,visitor.getUUID())==null,
                    "An empty crib cannot greet a child still on the floor, even after 18:00");
            CribInfant.visit(level,home,day);
            h.assertTrue(baby.crawlState()==ChildCrawling.SLEEP,"Night entry returns crawler to mattress");
            useRail(parent,second);
            useRail(parent,crib);
            h.assertTrue(family.childFriendship(id,parent.getUUID()) != null
                    && family.childFriendship(id,parent.getUUID()).points()==270
                    && family.childFriendship(id,visitor.getUUID())==null,"Both halves of the crib share one daily greeting");
            var permissions = com.stardew.craft.farm.FarmPermissionManager.get();
            permissions.setPermission(parent.getUUID(),visitor.getUUID(),com.stardew.craft.farm.FarmPermissionManager.PERM_NONE);
            useRail(visitor,crib);
            h.assertTrue(family.childFriendship(id,visitor.getUUID())==null,"Revoked visit permission blocks the rail");
            permissions.removeOverride(parent.getUUID(),visitor.getUUID());
            useRail(visitor,crib);
            h.assertTrue(family.childFriendship(id,visitor.getUUID()) != null
                    && family.childFriendship(id,visitor.getUUID()).points()==270
                    && baby.interact(visitor,net.minecraft.world.InteractionHand.MAIN_HAND)==net.minecraft.world.InteractionResult.PASS
                    && baby.crawlState()==ChildCrawling.SLEEP,"Visitor and direct click share the same sleeping child and daily mark");
            var planks = new net.minecraft.world.item.ItemStack(Blocks.OAK_PLANKS,2);
            visitor.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,planks);
            var adjacent = level.getBlockState(crib.south());
            useRail(visitor,crib);
            h.assertTrue(planks.getCount()==2 && level.getBlockState(crib.south()).equals(adjacent),
                    "Visit permission permits greeting but cannot place a block against the rail");
            com.stardew.craft.StardewCraft.LOGGER.info("[CRIB-RAIL] Tier-two farmhouse {}, secondary cell {}, floor before and after 18:00, evening re-entry, two separate 270-point greetings, repeated rail and entity clicks",crib,second);
        } finally {
            var actor = level.getEntity(id);
            if (actor != null) actor.discard();
            family.removeChildren(java.util.List.of(family.child(id)));
            clock.setCurrentTime(savedTime);
        }
    }

    public static void checkYoungerChildrenAtRail(GameTestHelper h, net.minecraft.server.level.ServerLevel level,
                                                  com.stardew.craft.farm.SpouseResidence home) {
        var clock = com.stardew.craft.time.StardewTimeManager.get();
        int savedTime = clock.getCurrentTime(), day = clock.getAbsoluteDay();
        var family = HouseholdChildren.get(level.getServer());
        var messages = new java.util.ArrayList<com.stardew.craft.network.payload.OpenObjectDialoguePayload>();
        var visitor = recordingPlayer(level,UUID.randomUUID(),"CribVisitor",payload -> {
            if (payload instanceof com.stardew.craft.network.payload.OpenObjectDialoguePayload dialogue) messages.add(dialogue);
        });
        var crib = home.cribPosition();
        visitor.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(crib.south()));
        for (int age : new int[]{12,13}) {
            var id = socialChild(family,home.farm().getOwnerUUID(),null,home.id(),day-age,"River");
            try {
                clock.setCurrentTime(age==12 ? 600 : 1080);
                useRail(visitor,crib);
                var baby = (CribInfant)level.getEntity(id);
                h.assertTrue(baby!=null && baby.holder()<0 && family.childFriendship(id,visitor.getUUID())==null,
                        "Bed inspection cannot start play with a sleeping baby");
                if (age==12) {
                    var expected = net.minecraft.network.chat.Component.translatable("stardewcraft.family.child.newborn_sleeping","River");
                    h.assertTrue(messages.size()==1 && com.stardew.craft.port.PortJava.getFirst(messages).messages().equals(java.util.List.of(expected))
                            && !baby.awake(),"Day 12 uses the sleeping newborn and returns the named message");
                    messages.clear();
                } else {
                    clock.setCurrentTime(17*60+50);
                    useRail(visitor,crib);
                    h.assertTrue(baby.holder()==visitor.getId() && baby.duration()==30 && messages.isEmpty(),
                            "On day 13 a permitted visitor can toss at 17:50 after the evening rail did nothing");
                }
            } finally {
                if (level.getEntity(id) instanceof CribInfant baby) baby.discard();
                family.removeChildren(java.util.List.of(family.child(id)));
                clock.setCurrentTime(savedTime);
            }
        }
        com.stardew.craft.StardewCraft.LOGGER.info("[CRIB-RAIL] Visit-only player received day-12 River sleeping dialogue, day-13 18:00 refused toss, 17:50 began 30-tick toss through the crib");
    }

    private static void useRail(net.minecraft.server.level.ServerPlayer player, BlockPos cell) {
        var hand = net.minecraft.world.InteractionHand.MAIN_HAND;
        var hit = new net.minecraft.world.phys.BlockHitResult(cell.getCenter(),Direction.SOUTH,cell,false);
        player.gameMode.useItemOn(player,player.serverLevel(),player.getItemInHand(hand),hand,hit);
    }

    public static void checkToddlersUpstairs(GameTestHelper h, net.minecraft.server.level.ServerLevel level,
                                           com.stardew.craft.farm.SpouseResidence home) {
        var family = HouseholdChildren.get(level.getServer());
        var clock = com.stardew.craft.time.StardewTimeManager.get();
        int savedTime = clock.getCurrentTime(), day = clock.getAbsoluteDay();
        var id = socialChild(family,home.farm().getOwnerUUID(),null,home.id(),day-55,"Upstairs");
        try {
            var start = BlockPos.containing(FarmhouseInterior.targetAt(level,home,FarmhouseInterior.KITCHEN));
            family.rememberFloor(id,day,net.minecraft.world.phys.Vec3.atBottomCenterOf(start));
            clock.setCurrentTime(18*60+50);
            CribInfant.visit(level,home,day);
            var actor = (CribInfant)level.getEntity(id);
            h.assertTrue(actor != null && actor.blockPosition().equals(start),"A toddler actually starts downstairs at the kitchen");
            var pillow = family.childBed(level,home,family.child(id));
            actor.crawlRandom().setSeed(194);
            boolean sawArrival = false;
            for (int hour=12; hour<19 && !sawArrival; hour++) {
                clock.setCurrentTime(hour*60);
                for (int tick=0; tick<700; tick++) {
                    actor.tick();
                    if (actor.toddlerClip().equals("squat") || actor.toddlerClip().equals("sit_down")) {
                        sawArrival = true;
                        break;
                    }
                }
            }
            h.assertTrue(sawArrival,"A scheduled daytime walk ends with an arrival activity on the generated farm");
            com.stardew.craft.StardewCraft.LOGGER.info("[FARMHOUSE-QA] Scheduled toddler arrival {} at {}",actor.toddlerClip(),actor.blockPosition());
            actor.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(start));
            clock.setCurrentTime(19*60);
            actor.tick();
            h.assertTrue(pillow != null && actor.reservesChildBed(pillow),"Kitchen must connect to the child's bed upstairs");
            for (int tick=0; tick<800 && actor.toddlerState()!=2; tick++) {
                actor.tick();
                if (actor.position().distanceToSqr(net.minecraft.world.phys.Vec3.atBottomCenterOf(pillow))>2)
                    h.assertTrue(!level.getBlockCollisions(actor,actor.getBoundingBox().deflate(.003)).iterator().hasNext(),
                            "Child intersects the farmhouse at "+actor.position());
            }
            h.assertTrue(actor.toddlerState()==2 && actor.blockPosition().equals(pillow),
                    "Child reaches the upstairs nursery on foot, stopped at "+actor.position());
            com.stardew.craft.StardewCraft.LOGGER.info("[FARMHOUSE-QA] Toddler walked from kitchen {} to upstairs pillow {}",start,pillow);
        } finally {
            var actor = level.getEntity(id);
            if (actor != null) actor.discard();
            family.removeChildren(java.util.List.of(family.child(id)));
            clock.setCurrentTime(savedTime);
        }
    }

    public static void checkChildShrine(GameTestHelper h, net.minecraft.server.level.ServerLevel level,
                                       com.stardew.craft.farm.SpouseResidence home) {
        var owner = home.farm().getOwnerUUID();
        var parent = new net.minecraftforge.common.util.FakePlayer(level,new GameProfile(owner,"Builder"));
        var windows = new java.util.ArrayList<UUID>();
        parent.connection = new net.minecraft.server.network.ServerGamePacketListenerImpl(level.getServer(),
                new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND),parent) {
            @Override public void send(net.minecraft.network.protocol.Packet<?> packet) {
                if (com.stardew.craft.port.net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket.unwrap(packet) instanceof com.stardew.craft.port.net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket msg
                        && msg.payload() instanceof FarmerProposalWindow.Window window && window.open())
                    windows.add(window.token());
            }
        };
        var pos = com.stardew.craft.world.WitchAreaService.SELFISHNESS_SHRINE;
        var shrine = com.stardew.craft.block.ModBlocks.WITCH_SELFISHNESS_SHRINE.get();
        var old = level.getBlockState(pos);
        int flags = net.minecraft.world.level.block.Block.UPDATE_CLIENTS | net.minecraft.world.level.block.Block.UPDATE_KNOWN_SHAPE;
        var data = HouseholdChildren.get(level.getServer());
        int day = com.stardew.craft.time.StardewTimeManager.get().getAbsoluteDay();
        var id = socialChild(data,owner,null,home.id(),day-55,"Skye");
        try {
            if (!old.is(shrine)) level.setBlock(pos,shrine.defaultBlockState(),flags);
            var state = level.getBlockState(pos);
            var hit = new net.minecraft.world.phys.BlockHitResult(pos.getCenter(),Direction.SOUTH,pos,false);
            parent.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(pos.south()));
            var shard = com.stardew.craft.item.ModItems.PRISMATIC_SHARD.get();
            parent.getInventory().setItem(2,shard.getDefaultInstance());
            var hat = com.stardew.craft.item.ModItems.STRAW_HAT.get().getDefaultInstance();
            data.setHat(id,hat);
            PortBlockInteraction.stateUseWithoutItem(state, level,parent,hit);
            h.assertTrue(windows.size()==1,"The selfishness shrine opens its confirmation");
            FarmerProposalService.answer(parent,com.stardew.craft.port.PortJava.getFirst(windows),false);
            h.assertTrue(data.child(id)!=null && parent.getInventory().countItem(shard)==1,"Cancelling retains the child and offering");
            PortBlockInteraction.stateUseWithoutItem(state, level,parent,hit);
            h.assertTrue(windows.size()==2,"Returning to the shrine opens a fresh offer");
            FarmerProposalService.answer(parent,com.stardew.craft.port.PortJava.getLast(windows),true);
            FarmerProposalService.answer(parent,com.stardew.craft.port.PortJava.getLast(windows),true);
            h.assertTrue(data.child(id)==null && parent.getInventory().countItem(shard)==0
                    && com.stardew.craft.player.PlayerStardewDataAPI.getStat(parent,"childrenTurnedToDoves")==1,
                    "One confirmed offering releases one child and spends exactly one shard");
            var ledger = com.stardew.craft.lostandfound.LostAndFoundData.get(level).save(new net.minecraft.nbt.CompoundTag());
            var returns = ledger.getCompound("Farms").getCompound(owner.toString());
            var shop = com.stardew.craft.lostandfound.LostAndFoundService.SHOP_ID_PREFIX+owner+":"+returns.getLong("Revision");
            com.stardew.craft.lostandfound.LostAndFoundService.claim(parent,shop,0,"stardewcraft:straw_hat");
            h.assertTrue(parent.getInventory().countItem(hat.getItem())==1,"The shrine returns the child's hat to Lewis on the same day");
            com.stardew.craft.StardewCraft.LOGGER.info("[FARMHOUSE-QA] Shrine cancellation, confirmation, replay and same-day hat claim passed");
        } finally {
            data.removeChildren(data.children(home.id()));
            if (!old.is(shrine)) level.setBlock(pos,old,flags);
        }
    }

    private static void checkArrivalActivities(GameTestHelper h, CribInfant actor, BlockPos start, BlockPos obstacle) {
        for (var facing : java.util.List.of(Direction.SOUTH,Direction.EAST,Direction.WEST)) {
            actor.setYRot(facing.toYRot());
            var expected = facing==Direction.SOUTH ? "squat" : "sit_down";
            boolean played = false, stood = false;
            for (int tries=0; tries<80 && !(played && stood); tries++) {
                actor.toddling.reachedDaytimeDestination(actor);
                if (actor.toddlerClip().equals(expected)) {
                    played = true;
                    h.assertTrue(actor.toddlerPoseSeconds(0)==0,"Arrival starts the clip at its first frame");
                    actor.tick();
                    h.assertTrue(actor.toddlerClip().equals(expected),"Standing on the destination retains the pose");
                } else if (actor.toddlerClip().equals("idle")) stood = true;
            }
            h.assertTrue(played && stood,"Both the original 80% activity and the quiet arrival occur for "+facing);
        }
        actor.setYRot(Direction.NORTH.toYRot());
        actor.toddling.reachedDaytimeDestination(actor);
        boolean walked = false, paused = false;
        for (int i=0; i<900; i++) {
            actor.tick();
            var pos = actor.blockPosition();
            h.assertTrue(pos.getX()>=start.getX()-2 && pos.getX()<=start.getX()+1
                            && pos.getZ()>=start.getZ()-2 && pos.getZ()<=start.getZ()+1 && !pos.equals(obstacle),
                    "Local roaming stays on its four-by-four floor and respects furniture");
            if (!pos.equals(start)) walked = true;
            if (walked && actor.toddlerClip().equals("idle")) paused = true;
        }
        h.assertTrue(walked && paused,"The north arrival walks to another square and waits");
    }

    @GameTest(templateNamespace="stardewcraft_married_household",template="empty",batch="festival_children")
    public static void festivalSiblingsKeepTheirHouseholdAndDailyFriendship(GameTestHelper h) {
        var level = h.getLevel();
        var server = level.getServer();
        var parent = FakePlayerFactory.get(level,new GameProfile(UUID.randomUUID(),"FestivalParent"));
        var guest = FakePlayerFactory.get(level,new GameProfile(UUID.randomUUID(),"FestivalGuest"));
        var registry = FarmInstanceRegistry.get(server);
        var farm = registry.createFarm(UUID.randomUUID(),"Host","Fairview",FarmType.STANDARD);
        var centre = h.absolutePos(new BlockPos(5,5,5));
        var homeFeet=centre.east(22);
        var cabin=deliveryCabin(h,farm,parent.getUUID(),homeFeet.offset(-34,-4,8),0);
        var buildings=BuildingWorldData.get(server);
        var home=new com.stardew.craft.farm.SpouseResidence(farm,buildings.find(cabin),buildings.cabinRoom(cabin));
        var family = HouseholdChildren.get(server);
        var friends = NpcFriendshipDataManager.get(level);
        var children = new FestivalChildren();
        var npc = com.stardew.craft.entity.ModEntities.STARDEW_NPC.get().create(level);
        int day = com.stardew.craft.time.StardewTimeManager.get().getAbsoluteDay();
        awaitNursery(h,java.util.List.of(centre.offset(-6,0,-6),centre.offset(6,0,6),centre.offset(-6,0,6),centre.offset(6,0,-6),homeFeet,home.cribPosition()),release -> {
            try {
                for (var cell : BlockPos.betweenClosed(centre.offset(-5,0,-5),centre.offset(5,0,5))) {
                    level.setBlockAndUpdate(cell.below(),Blocks.OAK_PLANKS.defaultBlockState());
                    level.setBlockAndUpdate(cell,Blocks.AIR.defaultBlockState());
                    level.setBlockAndUpdate(cell.above(),Blocks.AIR.defaultBlockState());
                }
                var elder = socialChild(family,parent.getUUID(),null,cabin,day-88,"Fern");
                var younger = socialChild(family,parent.getUUID(),null,cabin,day-54,"Kit");
                var unrelated = socialChild(family,guest.getUUID(),parent.getUUID(),UUID.randomUUID(),day-70,"Fern");
                var cap=com.stardew.craft.item.ModItems.STRAW_HAT.get().getDefaultInstance();
                family.setHat(elder,cap);
                level.setBlockAndUpdate(homeFeet.below(),Blocks.OAK_PLANKS.defaultBlockState());
                level.setBlockAndUpdate(homeFeet,Blocks.AIR.defaultBlockState());
                level.setBlockAndUpdate(homeFeet.above(),Blocks.AIR.defaultBlockState());
                family.rememberFloor(elder,day,net.minecraft.world.phys.Vec3.atBottomCenterOf(homeFeet));
                npc.setNpcId("maru");
                npc.moveTo(centre.getX()+.5,centre.getY(),centre.getZ()+.5,Direction.EAST.toYRot(),0);
                level.addFreshEntity(npc);
                var roster = java.util.List.of(npc);
                var venue = new net.minecraft.world.phys.AABB(centre).inflate(7);
                java.util.function.Supplier<java.util.List<CribInfant>> attendees = () ->
                        level.getEntitiesOfClass(CribInfant.class,venue,CribInfant::isFestivalChild);
                children.refresh(level,roster);
                h.assertTrue(attendees.get().isEmpty(),"An unmarried festival actor cannot bring a farmer couple's child");
                var marriage=friends.getOrCreate(parent.getUUID(),"maru");
                marriage.addPoints(3500,3500);
                h.assertTrue(friends.engage(parent.getUUID(),"maru",1,farm.getInstanceId())
                        && friends.finishWedding(parent.getUUID(),1),"Bind Maru to the helper's existing cabin");
                level.setBlockAndUpdate(centre.west(2),Blocks.CHEST.defaultBlockState());
                children.refresh(level,roster);
                var attending=attendees.get();
                h.assertTrue(attending.size()==1,"Day 54 stays home; only the spouse's older child attends");
                var copy=com.stardew.craft.port.PortJava.getFirst(attending);
                h.assertTrue(copy.festivalVisit.child.equals(elder) && !copy.getUUID().equals(elder)
                        && copy.getDirection()==Direction.EAST && copy.hat().is(cap.getItem())
                        && !copy.blockPosition().closerThan(centre.west(2),1.9),"Temporary copy carries its identity and hat to a clear site");
                var hand=net.minecraft.world.InteractionHand.MAIN_HAND;
                guest.setItemInHand(hand,com.stardew.craft.item.ModItems.FROG_HAT.get().getDefaultInstance());
                copy.interact(guest,hand); copy.interact(guest,hand); copy.interact(parent,hand);
                h.assertTrue(family.childFriendship(elder,guest.getUUID()).points()==270
                        && family.childFriendship(elder,parent.getUUID()).points()==270
                        && copy.hat().is(cap.getItem()) && guest.getMainHandItem().is(com.stardew.craft.item.ModItems.FROG_HAT.get()),
                        "Two visitors can greet separately but the event never swaps hats");
                var anchor=copy.blockPosition();
                copy.crawlRandom().setSeed(42);
                boolean moved=false;
                for (int tick=0;tick<900;tick++) {
                    copy.tick();
                    var pos=copy.blockPosition();
                    h.assertTrue(Math.abs(pos.getX()-anchor.getX())<=1 && Math.abs(pos.getZ()-anchor.getZ())<=1,"Festival patrol is three by three");
                    moved |= !pos.equals(anchor);
                }
                h.assertTrue(moved,"The child walks within the assigned festival space");
                family.removeChildren(java.util.List.of(family.child(younger)));
                var sibling=socialChild(family,parent.getUUID(),null,cabin,day-55,"Kit");
                children.refresh(level,roster); children.refresh(level,roster);
                attending=attendees.get();
                h.assertTrue(attending.size()==2 && attending.stream().anyMatch(c -> c.festivalVisit.child.equals(sibling))
                        && attending.stream().map(c->c.festivalVisit.anchor).distinct().count()==2,"Two eligible siblings get separate sites when space permits");
                children.clear(level);
                CribInfant.visit(level,home,day);
                var atHome=(CribInfant)level.getEntity(elder);
                h.assertTrue(atHome!=null && !atHome.isFestivalChild() && atHome.blockPosition().equals(homeFeet),
                        "The real cabin recreates the child on its own saved floor");
                parent.setItemInHand(hand,net.minecraft.world.item.ItemStack.EMPTY);
                parent.interactOn(atHome,hand);
                h.assertTrue(attendees.get().isEmpty() && family.childFriendship(elder,parent.getUUID()).points()==270
                        && family.hat(elder).is(cap.getItem()) && family.child(unrelated)!=null,"Returning home preserves the greeting, hat and other family");
                atHome.discard();
                family.removeChildren(java.util.List.of(family.child(unrelated)));
            } finally {
                children.clear(level); npc.discard();
                family.removeChildren(family.children(cabin)); friends.clearPlayer(parent.getUUID());
                BuildingWorldData.get(server).demolish(cabin); registry.deleteFarm(farm.getOwnerUUID()); release.run();
            }
            h.succeed();
        });
    }

    private static void placeChildBed(net.minecraft.server.level.ServerLevel level, BlockPos foot, Direction facing) {
        var state = com.stardew.craft.block.ModBlocks.CHILD_BED.get().defaultBlockState()
                .setValue(com.stardew.craft.block.decor.MapDecorStaticBlock.FACING,facing);
        level.setBlockAndUpdate(foot,state);
        level.setBlockAndUpdate(foot.relative(facing.getOpposite()),state.setValue(com.stardew.craft.block.decor.MapDecorStaticBlock.PART,
                com.stardew.craft.block.decor.MapDecorStaticBlock.Part.EXTENSION));
    }

    @GameTest(templateNamespace="stardewcraft_married_household",template="empty",batch="child_hats")
    public static void toddlerHatsGreetSwapPersistAndReturnToTheFarm(GameTestHelper h) {
        var level = h.getLevel();
        var server = level.getServer();
        var parent = FakePlayerFactory.get(level,new GameProfile(UUID.randomUUID(),"HatParent"));
        var helper = FakePlayerFactory.get(level,new GameProfile(UUID.randomUUID(),"HatHelper"));
        var farms = FarmInstanceRegistry.get(server);
        var farm = farms.createFarm(parent.getUUID(),"HatParent","Orchard",FarmType.STANDARD);
        var start = h.absolutePos(new BlockPos(3,4,3));
        var origin = start.offset(-34,-4,8);
        var cabin = deliveryCabin(h,farm,helper.getUUID(),origin,0);
        var buildings = BuildingWorldData.get(server);
        var home = new com.stardew.craft.farm.SpouseResidence(farm,buildings.find(cabin),buildings.cabinRoom(cabin));
        var family = HouseholdChildren.get(server);
        int day = com.stardew.craft.time.StardewTimeManager.get().getAbsoluteDay();
        awaitNursery(h,java.util.List.of(start,home.cribPosition()),release -> {
            var id = socialChild(family,helper.getUUID(),parent.getUUID(),cabin,day-55,"June");
            var child = family.child(id);
            try {
                level.setBlockAndUpdate(start.below(),Blocks.OAK_PLANKS.defaultBlockState());
                level.setBlockAndUpdate(start,Blocks.AIR.defaultBlockState());
                level.setBlockAndUpdate(start.above(),Blocks.AIR.defaultBlockState());
                family.rememberFloor(id,day,net.minecraft.world.phys.Vec3.atBottomCenterOf(start));
                CribInfant.visit(level,home,day);
                var actor = (CribInfant)level.getEntity(id);
                h.assertTrue(actor!=null,"Spawn the toddler through the household entrance");
                var hand = net.minecraft.world.InteractionHand.MAIN_HAND;
                var cap = com.stardew.craft.item.ModItems.STRAW_HAT.get().getDefaultInstance();
                PortItemData.set(cap, com.stardew.craft.port.net.minecraft.core.component.DataComponents.CUSTOM_NAME,net.minecraft.network.chat.Component.literal("June's straw hat"));
                var frog = com.stardew.craft.item.ModItems.FROG_HAT.get().getDefaultInstance();
                PortItemData.set(frog, com.stardew.craft.port.net.minecraft.core.component.DataComponents.CUSTOM_NAME,net.minecraft.network.chat.Component.literal("Froggy"));
                parent.setItemInHand(hand,cap.copy());
                helper.setItemInHand(hand,frog.copy());
                actor.interact(parent,hand);
                h.assertTrue(actor.hat().isEmpty() && !parent.getMainHandItem().isEmpty(),"Holding a hat during the first greeting leaves it in hand");
                actor.interact(parent,hand);
                h.assertTrue(net.minecraft.world.item.ItemStack.matches(actor.hat(),cap) && parent.getMainHandItem().isEmpty(),"Second interaction equips one named hat");
                var saved = family.save(new net.minecraft.nbt.CompoundTag());
                h.assertTrue(net.minecraft.world.item.ItemStack.matches(HouseholdChildren.load(h.getLevel().getServer(),saved,level.registryAccess(),level.getSeed()).hat(id),cap),"Named hat survives save/load");
                var previous = actor;
                previous.discard();
                CribInfant.visit(level,home,day);
                actor = (CribInfant)level.getEntity(id);
                h.assertTrue(actor != null && actor != previous && net.minecraft.world.item.ItemStack.matches(actor.hat(),cap),
                        "Returning to the nursery recreates the actor with the named hat");
                actor.interact(helper,hand);
                h.assertTrue(net.minecraft.world.item.ItemStack.matches(actor.hat(),cap),"A second farmer has a separate daily greeting");
                actor.interact(helper,hand);
                var drops = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,actor.getBoundingBox().inflate(2),
                        e -> net.minecraft.world.item.ItemStack.matches(e.getItem(),cap));
                h.assertTrue(drops.size()==1 && actor.hat().isEmpty() && net.minecraft.world.item.ItemStack.matches(helper.getMainHandItem(),frog),
                        "Removing drops the old named hat once and leaves the new one in hand");
                com.stardew.craft.port.PortJava.getFirst(drops).discard();
                actor.interact(helper,hand);
                h.assertTrue(net.minecraft.world.item.ItemStack.matches(family.hat(id),frog) && helper.getMainHandItem().isEmpty(),"Next click equips the replacement");
                var children = java.util.List.of(child);
                ChildrenShrine.returnHatsAndRemove(level,home,family,children);
                ChildrenShrine.returnHatsAndRemove(level,home,family,children);
                var ledger = com.stardew.craft.lostandfound.LostAndFoundData.get(level).save(new net.minecraft.nbt.CompoundTag());
                var returns = ledger.getCompound("Farms").getCompound(parent.getUUID().toString());
                var items = returns.getList("Items",net.minecraft.nbt.Tag.TAG_COMPOUND);
                h.assertTrue(items.size()==1 && items.getCompound(0).getInt("AvailableDay")==day && family.child(id)==null,
                        "The cabin returns one immediately claimable hat to its farm");
                var shop = com.stardew.craft.lostandfound.LostAndFoundService.SHOP_ID_PREFIX+parent.getUUID()+":"+returns.getLong("Revision");
                var outsider = FakePlayerFactory.get(level,new GameProfile(UUID.randomUUID(),"HatVisitor"));
                com.stardew.craft.lostandfound.LostAndFoundService.claim(outsider,shop,0,"stardewcraft:frog_hat");
                h.assertTrue(outsider.getInventory().countItem(frog.getItem())==0,"Another farm cannot claim this hat");
                com.stardew.craft.lostandfound.LostAndFoundService.claim(helper,shop,0,"stardewcraft:frog_hat");
                com.stardew.craft.lostandfound.LostAndFoundService.claim(helper,shop,0,"stardewcraft:frog_hat");
                h.assertTrue(helper.getInventory().countItem(frog.getItem())==1
                        && helper.getInventory().items.stream().anyMatch(stack -> net.minecraft.world.item.ItemStack.matches(stack,frog)),
                        "Lewis returns the original named hat once to a member of that farm");
            } finally {
                var actor=level.getEntity(id); if (actor!=null) actor.discard();
                family.removeChildren(family.children(cabin));
                buildings.demolish(cabin);
                farms.deleteFarm(parent.getUUID());
                release.run();
            }
            h.succeed();
        });
    }

    @GameTest(templateNamespace="stardewcraft_married_household",template="empty",batch="toddler")
    public static void toddlerWalksToTheAssignedBedAndWakesAtHome(GameTestHelper h) {
        var level = h.getLevel();
        var clock = com.stardew.craft.time.StardewTimeManager.get();
        int oldTime = clock.getCurrentTime(), oldDay = clock.getCurrentDay(), day = clock.getAbsoluteDay();
        var family = HouseholdChildren.get(level.getServer());
        var foot = h.absolutePos(new BlockPos(7,4,7));
        var origin = foot.offset(-34,-4,8);
        var record = BuildingRecord.waiting(UUID.randomUUID(),0,UtilityBuildings.CABIN,BuildingRecord.Mode.PREFAB,
                level.dimension().location(),origin,origin,Direction.SOUTH,new BuildingBounds(origin,origin.offset(3,2,3)));
        var home = new com.stardew.craft.farm.SpouseResidence(null,record,new CabinRoom(0,origin,2,0,0));
        var start = foot.offset(-4,0,2);
        awaitNursery(h,java.util.List.of(foot,foot.north(),start,home.cribPosition()),release -> {
            var parent = FakePlayerFactory.get(level,new GameProfile(UUID.randomUUID(),"Robin"));
            var id = socialChild(family,parent.getUUID(),null,record.id(),day-55,"Linn");
            try {
                for (var pos : BlockPos.betweenClosed(foot.offset(-5,0,-2),foot.offset(1,0,3))) {
                    level.setBlockAndUpdate(pos.below(),Blocks.OAK_PLANKS.defaultBlockState());
                    level.setBlockAndUpdate(pos,Blocks.AIR.defaultBlockState());
                    level.setBlockAndUpdate(pos.above(),Blocks.AIR.defaultBlockState());
                }
                placeChildBed(level,foot,Direction.SOUTH);
                var pillow = foot.north();
                var obstacle = start.east();
                level.setBlockAndUpdate(obstacle,Blocks.CHEST.defaultBlockState());
                family.rememberFloor(id,day,net.minecraft.world.phys.Vec3.atBottomCenterOf(start));
                clock.setCurrentTime(18*60+50);
                CribInfant.visit(level,home,day);
                var actor = (CribInfant)level.getEntity(id);
                h.assertTrue(actor != null && actor.toddlerState()==0 && actor.position().equals(net.minecraft.world.phys.Vec3.atBottomCenterOf(start)),
                        "On day 55 a standing child appears on the saved floor, also without a crib");
                actor.tick();
                actor.crawlRandom().setSeed(177);
                checkArrivalActivities(h,actor,start,obstacle);
                actor.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(start));
                clock.setCurrentTime(19*60);
                actor.tick();
                h.assertTrue(actor.toddlerState()==1 && actor.reservesChildBed(pillow)
                        && actor.position().distanceTo(net.minecraft.world.phys.Vec3.atBottomCenterOf(start))<.5,"19:00 starts a path and reserves a reachable bed");
                for (int i=0; i<160 && actor.toddlerState()!=2; i++) {
                    actor.tick();
                    h.assertTrue(!actor.blockPosition().equals(obstacle),"The toddler walked through a chest");
                }
                h.assertTrue(actor.toddlerState()==2 && actor.blockPosition().equals(pillow),"Child arrives at their own pillow");
                CribInfant.visit(level,home,day);
                h.assertTrue(level.getEntity(id)==actor && actor.toddlerState()==2,"Another visitor leaves the sleeping child in place");
                clock.setCurrentDay(oldDay+1);
                clock.setCurrentTime(360);
                int tomorrow = clock.getAbsoluteDay();
                CribInfant.visit(level,home,tomorrow);
                h.assertTrue(actor.toddlerState()==0 && !actor.reservesChildBed(pillow),"Next morning releases the bed");
                clock.setCurrentTime(19*60);
                for (var dir : Direction.Plane.HORIZONTAL) {
                    if (pillow.relative(dir).equals(foot)) continue;
                    level.setBlockAndUpdate(pillow.relative(dir),Blocks.OAK_PLANKS.defaultBlockState());
                }
                actor.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(start));
                family.rememberFloor(id,tomorrow,actor.position());
                actor.tick();
                h.assertTrue(!actor.reservesChildBed(pillow) && actor.toddlerState()==0,
                        "Blocked bedside leaves the child on the floor with no reservation");
                actor.discard();
            } finally {
                family.removeChildren(family.children(home.id()));
                clock.setCurrentDay(oldDay);
                clock.setCurrentTime(oldTime);
                release.run();
            }
            h.succeed();
        });
    }

    @GameTest(templateNamespace="stardewcraft_married_household",template="empty",batch="crawling")
    public static void crawlerUsesTheOccupiedHomeAndGreetsBothFarmers(GameTestHelper h) {
        var level = h.getLevel();
        var clock = com.stardew.craft.time.StardewTimeManager.get();
        int oldTime = clock.getCurrentTime(), day = clock.getAbsoluteDay();
        var family = HouseholdChildren.get(level.getServer());
        var start = h.absolutePos(new BlockPos(3,4,3));
        var origin = start.offset(-20,-4,7);
        var cabin = BuildingRecord.waiting(UUID.randomUUID(),0,UtilityBuildings.CABIN,BuildingRecord.Mode.PREFAB,
                level.dimension().location(),origin,origin,Direction.SOUTH,new BuildingBounds(origin,origin.offset(3,2,3)));
        var home = new com.stardew.craft.farm.SpouseResidence(null,cabin,new CabinRoom(0,origin,2,0,0));
        var farmer = FakePlayerFactory.get(level,new GameProfile(UUID.randomUUID(),"Parent"));
        var guest = FakePlayerFactory.get(level,new GameProfile(UUID.randomUUID(),"Visitor"));
        awaitNursery(h,java.util.List.of(start,start.east(),home.cribPosition()),release -> {
            var id = socialChild(family,farmer.getUUID(),null,cabin.id(),day-27,"June");
            try {
                clock.setCurrentTime(420);
                for (var pos : BlockPos.betweenClosed(start.offset(-2,0,-2),start.offset(2,0,2))) {
                    level.setBlockAndUpdate(pos.below(),Blocks.OAK_PLANKS.defaultBlockState());
                    level.setBlockAndUpdate(pos,Blocks.AIR.defaultBlockState());
                    level.setBlockAndUpdate(pos.above(),Blocks.AIR.defaultBlockState());
                }
                var crib = home.cribPosition();
                level.setBlockAndUpdate(crib,com.stardew.craft.block.ModBlocks.FARMHOUSE_CRIB.get().defaultBlockState()
                        .setValue(com.stardew.craft.block.decor.MapDecorStaticBlock.FACING,Direction.WEST));
                var feet = net.minecraft.world.phys.Vec3.atBottomCenterOf(start);
                h.assertTrue(home.hasChildFloor(level,start),"Test nursery floor matches tier-two layout");
                family.rememberFloor(id,day,feet);
                CribInfant.visit(level,home,day);
                var baby = (CribInfant)level.getEntity(id);
                h.assertTrue(baby != null && baby.position().equals(feet) && baby.crawlState()>=0 && baby.crawlState()<6,
                        "Day 27 restores the same child on the floor");
                h.assertTrue(!baby.play(farmer,family.child(id),day),"A crawling child cannot be tossed");
                baby.setCrawlState(1);
                for (int step=0;step<4;step++) baby.tick();
                h.assertTrue(Math.abs(baby.getX()-feet.x-12/64.0)<.0001,"Original crawling speed");
                level.setBlockAndUpdate(start.east(),Blocks.OAK_PLANKS.defaultBlockState());
                baby.tick();
                h.assertTrue(baby.crawlState()!=1 && baby.getX()<start.getX()+.70,"Furniture blocks the footprint and changes direction");
                baby.setCrawlState(4);
                var before = baby.position();
                CribInfant.visit(level,home,day);
                h.assertTrue(baby.position().equals(before) && level.getEntity(id)==baby,"Daytime visitor does not reset or duplicate the child");
                for (var viewer : java.util.List.of(farmer,guest)) {
                    baby.interact(viewer,net.minecraft.world.InteractionHand.MAIN_HAND);
                    h.assertTrue(family.childFriendship(id,viewer.getUUID()).points()==270,"First greeting per farmer");
                    h.assertTrue(baby.interact(viewer,net.minecraft.world.InteractionHand.MAIN_HAND)==net.minecraft.world.InteractionResult.PASS,
                            "Repeat greeting is exhausted");
                }
                clock.setCurrentTime(1080);
                baby.tick();
                h.assertTrue(baby.crawlState()!=6,"Crossing 18:00 on open floor in an occupied room is not an entry");
                CribInfant.visit(level,home,day);
                h.assertTrue(baby.crawlState()==6 && baby.getY()==crib.getY()+1 && baby.getYRot()==Direction.WEST.toYRot() && level.getEntity(id)==baby,
                        "Evening entry puts the child to sleep on the real mattress");
                var saved = HouseholdChildren.load(h.getLevel().getServer(),family.save(new net.minecraft.nbt.CompoundTag()),level.registryAccess(),level.getSeed());
                h.assertTrue(saved.floorPosition(id,day)!=null && saved.floorPosition(id,day+1)==null
                        && saved.childFriendship(id,guest.getUUID()).points()==270,"Residence position expires with the day and bonds persist");
                family.removeChildren(family.children(home.id()));
                baby.tick();
                h.assertTrue(baby.isRemoved(),"Removing the family record also retires the crawler");

                // Pick a parent whose seeded morning samples this small, furnished patch of the real floor plan.
                // This second child has never had a crawler position in its save.
                UUID parent = null;
                for (int seed=0;seed<1000 && parent==null;seed++) {
                    var random = com.stardew.craft.util.StardewDeterministicRandom.createFromDoubles(day,level.getSeed()/2,seed*2,0,0);
                    for (int attempt=0;attempt<200;attempt++) {
                        int x=random.nextInt(63)-12, z=random.nextInt(35)-17, height=random.nextInt(5);
                        if (x>=19 && x<=21 && z>=-8 && z<=-6 && height<=1) { parent=new UUID(0,seed); break; }
                    }
                }
                h.assertTrue(parent!=null,"Selected a fixture with a natural open-floor placement");
                clock.setCurrentTime(420);
                level.setBlockAndUpdate(start.east(),Blocks.AIR.defaultBlockState());
                var growing = socialChild(family,parent,null,cabin.id(),day-27,"April");
                CribInfant.visit(level,home,day-1);
                var infant = (CribInfant)level.getEntity(growing);
                h.assertTrue(infant!=null && infant.crawlState()<0 && infant.getY()==crib.getY()+1,"Day 26 begins on the mattress");
                CribInfant.visit(level,home,day);
                h.assertTrue(level.getEntity(growing)==infant && infant.crawlState()>=0 && infant.getY()==start.getY()
                        && !infant.blockPosition().equals(crib),"The same entity moves onto open floor on day 27 without a checkpoint");
                h.assertTrue(family.floorPosition(growing,day).equals(infant.position()),"First day's floor position is persisted");
            } finally {
                family.removeChildren(family.children(home.id()));
                clock.setCurrentTime(oldTime);
                release.run();
            }
            h.succeed();
        });
    }

    private static void awaitNursery(GameTestHelper h,java.util.List<BlockPos> cells,java.util.function.Consumer<Runnable> check) {
        var level = h.getLevel();
        var chunks = cells.stream().map(net.minecraft.world.level.ChunkPos::new).distinct().toList();
        var forced = chunks.stream().filter(c -> level.setChunkForced(c.x,c.z,true)).toList();
        Runnable release = () -> forced.forEach(c -> level.setChunkForced(c.x,c.z,false));
        h.startSequence().thenWaitUntil(() -> h.assertTrue(chunks.stream().allMatch(c ->
                level.isPositionEntityTicking(c.getMiddleBlockPosition(0)) && level.areEntitiesLoaded(c.toLong())),
                "Loading nursery entity chunks")).thenExecute(() -> check.accept(release));
    }

    private static UUID deliveryCabin(GameTestHelper h,FarmInstance farm,UUID resident,BlockPos origin,int flags) {
        return deliveryCabin(h,h.getLevel(),farm,resident,origin,flags);
    }

    static UUID deliveryCabin(GameTestHelper h,net.minecraft.server.level.ServerLevel level,FarmInstance farm,UUID resident,BlockPos origin,int flags) {
        return deliveryCabin(h,level,farm,resident,origin,flags,new BuildingBounds(origin,origin.offset(3,2,3)));
    }

    static UUID deliveryCabin(GameTestHelper h,net.minecraft.server.level.ServerLevel level,FarmInstance farm,UUID resident,
                              BlockPos origin,int flags,BuildingBounds reservation) {
        var buildings = BuildingWorldData.get(level.getServer());
        var record = BuildingRecord.waiting(farm.getInstanceId(),farm.getSlotIndex(),UtilityBuildings.CABIN,BuildingRecord.Mode.PREFAB,
                level.dimension().location(),origin,origin,Direction.SOUTH,reservation);
        h.assertTrue(buildings.register(record)==BuildingWorldData.Result.SUCCESS,"Register existing cabin");
        buildings.advance(record.id(),0,BuildingRecord.Action.START_CONSTRUCTION);
        buildings.advance(record.id(),1,BuildingRecord.Action.FINISH_CONSTRUCTION);
        if (!farm.isFarmer(resident))
            h.assertTrue(FarmInstanceRegistry.get(h.getLevel().getServer()).addMember(farm.getOwnerUUID(),resident),"Join the registered farm");
        buildings.assignCabins(farm,level.getServer());
        buildings.registerCabinRoom(record.id(),new CabinRoom(buildings.nextCabinSlot(),origin,2,flags,0));
        buildings.finishCabinRoom(record.id());
        return record.id();
    }

    @GameTest(templateNamespace="stardewcraft_married_household",template="empty")
    public static void siblingsRemainVisibleInARenovatedNursery(GameTestHelper h) {
        var level = h.getLevel();
        var day = com.stardew.craft.time.StardewTimeManager.get().getAbsoluteDay();
        var family = HouseholdChildren.get(level.getServer());
        var parent = UUID.randomUUID();
        var pos = h.absolutePos(new BlockPos(2,2,2));
        var origin = pos.offset(-29,-4,9);
        var cabin = BuildingRecord.waiting(UUID.randomUUID(),0,UtilityBuildings.CABIN,BuildingRecord.Mode.PREFAB,
                level.dimension().location(),origin,origin,Direction.SOUTH,new BuildingBounds(origin,origin.offset(3,2,3)));
        var room = new CabinRoom(0,origin,2,FarmhouseRenovation.CRIB.bit(),0);
        var house = new com.stardew.craft.farm.SpouseResidence(null,cabin,room);
        var elder = socialChild(family,parent,null,cabin.id(),day-14,"June");
        var newborn = socialChild(family,parent,null,cabin.id(),day,"River");
        try {
            for (var cell : java.util.List.of(pos,pos.east())) {
                level.setBlockAndUpdate(cell.below(),Blocks.OAK_PLANKS.defaultBlockState());
                level.setBlockAndUpdate(cell,Blocks.AIR.defaultBlockState());
            }
            CribInfant.visit(level,house,day);
            var a = (CribInfant)level.getEntity(elder);
            var b = (CribInfant)level.getEntity(newborn);
            h.assertTrue(a != null && b != null && a.distanceToSqr(b)>=1 && a.getY()==pos.getY() && b.getY()==pos.getY(),
                    "Both children rest on separate supported cells in the renovated nursery");
            level.setBlockAndUpdate(pos,com.stardew.craft.block.ModBlocks.FARMHOUSE_CRIB.get().defaultBlockState());
            CribInfant.visit(level,house,day);
            h.assertTrue(level.getEntity(elder)==a && level.getEntity(newborn)==b && a.getY()==pos.getY()+1
                    && b.getY()==a.getY() && a.distanceToSqr(b)>=1,"Reinstalling the crib moves both onto the mattress without overlap or duplicates");
        } finally {
            family.removeChildren(family.children(cabin.id()));
        }
        h.succeed();
    }

    @GameTest(templateNamespace="stardewcraft_married_household",template="empty")
    public static void childFriendshipCarriesBetweenDays(GameTestHelper h) {
        var family = new HouseholdChildren(h.getLevel().getServer());
        var a = UUID.randomUUID();
        var b = UUID.randomUUID();
        var kid = socialChild(family,a,b,UUID.randomUUID(),1,"June");
        var parents = java.util.Set.of(a,b);
        var data = PlayerDataManager.getPlayerData(a);
        data.setStat("Book_Friendship",1);
        family.finishPlay(kid,a,15);
        family.meetChild(kid,b);
        family.settleDay(15,parents);
        h.assertTrue(family.childFriendship(kid,a).points()==272 && family.childFriendship(kid,b).points()==248,
                "Book adds two to a greeting, not to the initial heart; meeting alone does not waive overnight decay");
        family = HouseholdChildren.load(h.getLevel().getServer(),family.save(new net.minecraft.nbt.CompoundTag()),h.getLevel().registryAccess(),h.getLevel().getSeed());
        family.settleDay(15,parents);
        family.settleDay(16,java.util.Set.of(a));
        h.assertTrue(family.childFriendship(kid,a).points()==270 && family.childFriendship(kid,b).points()==248,
                "A repeated day settlement after reload and an offline farmer do not lose extra points");
        for (int day=17;day<200;day++) {
            family.finishPlay(kid,a,day);
            family.settleDay(day,parents);
        }
        family.settleDay(200,parents);
        h.assertTrue(family.childFriendship(kid,a).points()==2749 && family.childFriendship(kid,b).points()==0,
                "Ten full hearts stop decaying and retain the original extra 249 points; friendships cannot drop below zero");
        h.succeed();
    }

    @GameTest(templateNamespace="stardewcraft_married_household",template="empty",batch="infant_play",timeoutTicks=260)
    public static void infantPlayAwardsOnceAndReleasesTheCrib(GameTestHelper h) {
        var level = h.getLevel();
        var clock = com.stardew.craft.time.StardewTimeManager.get();
        int today = clock.getAbsoluteDay(), previousTime = clock.getCurrentTime();

        var family = HouseholdChildren.get(level.getServer());
        var home = UUID.randomUUID();
        var id = UUID.randomUUID();
        var who = FakePlayerFactory.get(level,new GameProfile(UUID.randomUUID(),"CribParent"));
        var guest = FakePlayerFactory.get(level,new GameProfile(UUID.randomUUID(),"CribGuest"));
        var pos = h.absolutePos(new net.minecraft.core.BlockPos(2,2,2));
        awaitNursery(h,java.util.List.of(pos,pos.west(),pos.east(),pos.south()),release -> {
            clock.setCurrentTime(600);
            level.setBlockAndUpdate(pos,com.stardew.craft.block.ModBlocks.FARMHOUSE_CRIB.get().defaultBlockState());
            for (var standing : java.util.List.of(pos.west(),pos.east())) {
                level.setBlockAndUpdate(standing.below(),Blocks.OAK_PLANKS.defaultBlockState());
                level.setBlockAndUpdate(standing,Blocks.AIR.defaultBlockState());
                level.setBlockAndUpdate(standing.above(),Blocks.AIR.defaultBlockState());
            }
            who.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(pos.west()));
            guest.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(pos.east()));
            level.addNewPlayer(who); level.addNewPlayer(guest);
            family.put(new HouseholdChildren.Birth(id,who.getUUID(),null,"elliott",home,who.getUUID(),today-13,
                    HouseholdChildren.Stage.NAMING,false,true));
            var kid = family.name(id,who.getUUID(),"River");
            CribInfant.populate(level,pos,home,today);
            var baby = (CribInfant)level.getEntity(id);
            h.assertTrue(baby != null && baby.awake() && baby.play(who,kid,today),"First awake morning can play");
            h.assertTrue(!baby.play(guest,kid,today),"Two players cannot hold one baby");
            h.runAfterDelay(33,() -> {
                var bond = family.childFriendship(id,who.getUUID());
                h.assertTrue(bond!=null && bond.points()==270,"Catch gives the initial heart plus 20 points; baby ticks="
                        +baby.tickCount+", holder="+baby.holder()+", day="+clock.getAbsoluteDay()+", player="+who.position());
                h.assertTrue(baby.play(who,kid,today),"A second toss can start");
            });
            h.runAfterDelay(67,() -> {
                h.assertTrue(family.childFriendship(id,who.getUUID()).points()==270,"Repeat play awards no extra points");
                h.assertTrue(baby.play(guest,kid,today),"Visitor can play separately");
            });
            h.runAfterDelay(104,() -> {
                var saved = HouseholdChildren.load(h.getLevel().getServer(),family.save(new net.minecraft.nbt.CompoundTag()),level.registryAccess(),level.getSeed());
                h.assertTrue(saved.childFriendship(id,guest.getUUID()).points()==270 && saved.childFriendship(id,who.getUUID()).lastTalkDay()==today,
                        "Friendships are per farmer and survive a reload");
                clock.setCurrentTime(1080);
                h.assertTrue(!baby.play(who,kid,today),"No toss at 18:00");
                clock.setCurrentTime(previousTime);
                family.removeChildren(family.children(home));
                level.removePlayerImmediately(who,net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);
                level.removePlayerImmediately(guest,net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);
                release.run();
                h.succeed();
            });
        });
    }

    @GameTest(templateNamespace="stardewcraft_married_household", template="empty")
    public static void namedNewbornAppearsInItsOwnCribOnly(GameTestHelper h) {
        var level = h.getLevel();
        var children = HouseholdChildren.get(level.getServer());
        int today = com.stardew.craft.time.StardewTimeManager.get().getAbsoluteDay();
        var home = UUID.randomUUID();
        var parent = UUID.randomUUID();
        var id = UUID.randomUUID();
        var pos = h.absolutePos(new net.minecraft.core.BlockPos(2,2,2));
        var other = pos.east(5);
        var crib = com.stardew.craft.block.ModBlocks.FARMHOUSE_CRIB.get().defaultBlockState();
        level.setBlockAndUpdate(pos,crib.setValue(com.stardew.craft.block.decor.MapDecorStaticBlock.FACING,net.minecraft.core.Direction.EAST));
        level.setBlockAndUpdate(other,crib);
        children.put(new HouseholdChildren.Birth(id,parent,null,"penny",home,parent,today,HouseholdChildren.Stage.NAMING,true,false));
        h.assertTrue(children.name(id,parent,"June") != null,"Child named at delivery");
        CribInfant.populate(level,other,UUID.randomUUID(),today);
        h.assertTrue(level.getEntity(id) == null,"Another household cannot summon this baby");
        CribInfant.populate(level,pos,home,today);
        h.assertTrue(level.getEntity(id) instanceof CribInfant,"Child spawned by named family record");
        var baby = (CribInfant)level.getEntity(id);
        h.assertTrue(baby.getName().getString().equals("June") && Math.abs(baby.getX()-pos.getX()) < .001
                && Math.abs(baby.getY()-pos.getY()-1) < .001,"Child lies on the rotated mattress");
        CribInfant.populate(level,pos,home,today);
        h.assertTrue(baby == level.getEntity(id),"Repeated visits reuse the same child");
        var viewer = FakePlayerFactory.get(level,new GameProfile(parent,"NurseryParent"));
        h.assertTrue(children.childFriendship(id,parent) == null,"Seeing the crib creates no bond");
        baby.play(viewer,children.child(id),today);
        h.assertTrue(children.childFriendship(id,parent) == null,"Inspecting the rail shows the sleeping text only");
        baby.interact(viewer,net.minecraft.world.InteractionHand.MAIN_HAND);
        baby.interact(viewer,net.minecraft.world.InteractionHand.MAIN_HAND);
        var bond = children.childFriendship(id,parent);
        h.assertTrue(bond.points()==250 && bond.lastTalkDay()!=today,"Direct contact creates one heart without daily conversation credit");
        children.removeChildren(children.children(home));
        h.runAfterDelay(15, () -> {
            h.assertTrue(level.getEntity(id) == null,"Child removed from world after leaving family");
            h.succeed();
        });
    }

    @GameTest(templateNamespace="stardewcraft_married_household", template="empty")
    public static void reloadPreservesMarriedReturnRoutes(GameTestHelper h) {
        int returns = 0;
        for (var sheet : NpcDataRegistry.schedules().values()) {
            for (var route : sheet.entrySet()) {
                if (!route.getKey().startsWith("marriage") || !route.getValue().isJsonObject()) continue;
                for (var stop : NpcSchedulePlans.nodes(route.getValue().getAsJsonObject()))
                    if ("farmhouse".equals(stop.location())) returns++;
            }
        }
        h.assertTrue(returns >= 38, "Missing farmhouse destinations after server reload: " + returns);
        h.succeed();
    }

    @GameTest(templateNamespace="stardewcraft_married_household", template="empty", timeoutTicks=400)
    public static void bothSpousesReceiveTheirOwnGift(GameTestHelper h) {
        var level = h.getLevel();
        var farms = FarmInstanceRegistry.get(level.getServer());
        var a = FakePlayerFactory.get(level,new GameProfile(UUID.randomUUID(),"SpouseA"));
        var b = FakePlayerFactory.get(level,new GameProfile(UUID.randomUUID(),"SpouseB"));
        var farm = farms.createFarm(a.getUUID(),"SpouseA","House",FarmType.STANDARD);
        var door = FarmhouseInterior.origin(farm).offset(9,40,9);
        farm.bindMainHouse(new com.stardew.craft.building.runtime.MainFarmhouse(farm.getInstanceId(),
                door,FarmhouseInterior.origin(farm),false));
        var second = farms.createFarm(b.getUUID(),"SpouseB","House2",FarmType.STANDARD);
        second.bindMainHouse(new com.stardew.craft.building.runtime.MainFarmhouse(second.getInstanceId(),
                FarmhouseInterior.origin(second).offset(9,40,9),FarmhouseInterior.origin(second),true));
        var firstPos = FarmhouseInterior.position(farm,9,1,7);
        var secondPos = FarmhouseInterior.position(second,9,1,7);
        var pairs = NpcFriendshipDataManager.get(level).farmers();
        try {
            for (var pos : java.util.List.of(firstPos,secondPos)) {
                level.getChunkAt(pos);
                level.setBlockAndUpdate(pos.below(),Blocks.OAK_PLANKS.defaultBlockState());
                level.setBlockAndUpdate(pos,Blocks.AIR.defaultBlockState());
            }
            a.setPos(firstPos.getCenter()); b.setPos(firstPos.getCenter());
            h.assertTrue(pairs.engage(a.getUUID(),b.getUUID(),2),"Engage the two farmers");
            h.assertTrue(SpouseStardropParcel.siteInFarm(a,farm) == null,"No parcel while engaged");
            h.assertTrue(pairs.finish(a.getUUID(),2),"Marry the two farmers");
            h.assertTrue(firstPos.equals(SpouseStardropParcel.siteInFarm(a,farm)) && SpouseStardropParcel.siteInFarm(b,farm) == null,
                    "Only the resident sees this parcel");
            int before = PlayerDataManager.getPlayerData(a).getMaxEnergy();
            h.assertTrue(SpouseStardropParcel.consume(a) && !SpouseStardropParcel.consume(a)
                    && PlayerDataManager.getPlayerData(a).getMaxEnergy() == before + 34 && SpouseStardropParcel.siteInFarm(a,farm) == null,
                    "Claim exactly once for permanent energy");
            b.setPos(secondPos.getCenter());
            h.assertTrue(secondPos.equals(SpouseStardropParcel.siteInFarm(b,second)) && SpouseStardropParcel.consume(b),
                    "The other farmer has a separate reward in their rotated home");
        } finally {
            pairs.divorce(a.getUUID(),b.getUUID());
            farms.deleteFarm(a.getUUID()); farms.deleteFarm(b.getUUID());
        }
        h.succeed();
    }

    @GameTest(templateNamespace="stardewcraft_married_household", template="empty")
    public static void allHouseholdGiftsExist(GameTestHelper h) {
        var missing = new TreeSet<String>();
        var checked = new TreeSet<String>();
        int households = 0;
        for (var sheet : NpcDataRegistry.dialogues().values()) {
            var rows = sheet.getAsJsonObject("married_home");
            if (rows == null) continue;
            households++;
            for (var entry : rows.asMap().values()) {
                var gifts = entry.getAsJsonObject().getAsJsonObject("gifts");
                if (gifts == null) continue;
                for (var page : gifts.asMap().values()) for (var gift : page.getAsJsonArray()) {
                    String id = gift.getAsString();
                    if (checked.add(id) && FishPondQualifiedItemService.createItemStack("(O)"+id,1).isEmpty()) missing.add(id);
                }
            }
        }
        h.assertTrue(households == 13 && checked.size() > 65 && missing.isEmpty(),
                "Active household sheets=" + households + ", unique rewards=" + checked.size() + ", missing=" + missing);
        h.succeed();
    }
}
