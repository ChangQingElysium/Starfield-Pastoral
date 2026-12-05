package com.stardew.craft.npc.runtime;

import com.stardew.craft.farm.FarmhouseExteriorGameTests;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.decor.SpousePatioPotBlock;
import com.stardew.craft.block.decor.SpousePatioPotBlock.Display;
import com.stardew.craft.farm.*;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.mining.StructureLoader;
import com.stardew.craft.npc.data.NpcDataRegistry;
import com.stardew.craft.player.PlayerStardewDataAPI;
import com.stardew.craft.time.StardewTimeManager;
import com.stardew.craft.weather.WeatherManager;
import java.util.List;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("stardewcraft_farmhouse_exterior")
@PrefixGameTestTemplate(false)
public final class SpousePatioGameTests {
    @GameTest(batch = "spouses_use_their_saturday_patio", templateNamespace="stardewcraft_farmhouse_exterior",template="empty",timeoutTicks=2000)
    public static void spousesUseTheirSaturdayPatio(GameTestHelper h) {
        var level = h.getLevel().getServer().getLevel(ModDimensions.STARDEW_VALLEY);
        var registry = FarmInstanceRegistry.get(level.getServer());
        var lines = new java.util.ArrayList<String>();
        var owner = MarriageHouseholdGameTests.recordingPlayer(level,UUID.randomUUID(),"PatioHost",packet -> {
            if (packet instanceof com.stardew.craft.network.payload.OpenNpcDialogueScreenPayload screen) lines.add(screen.translateKey());
        });
        var guest = MarriageHouseholdGameTests.recordingPlayer(level,UUID.randomUUID(),"Visitor",ignored -> {});
        var farm = registry.createFarm(owner.getUUID(),"Host","Home",FarmType.STANDARD);
        var neighbor = registry.createFarm(guest.getUUID(),"Visitor","Meadow",FarmType.BEACH);
        var clock = StardewTimeManager.get();
        int year=clock.getCurrentYear(),season=clock.getCurrentSeason(),date=clock.getCurrentDay(),time=clock.getCurrentTime();
        String weather = WeatherManager.getCurrentWeather(level);
        var friends = NpcFriendshipDataManager.get(level);
        var home = SpouseResidence.main(farm);
        var chunks = new java.util.HashSet<net.minecraft.world.level.ChunkPos>();
        for (var center : List.of(home.position(16,1,8),farm.getOrigin().offset(199,26,88),
                SpouseResidence.main(neighbor).position(16,1,8), SpousePatioPots.site(neighbor))) {
            net.minecraft.world.level.ChunkPos.rangeClosed(new net.minecraft.world.level.ChunkPos(center.offset(-35,0,-30)),
                    new net.minecraft.world.level.ChunkPos(center.offset(46,0,27))).forEach(chunks::add);
        }
        h.startSequence().thenWaitUntil(() -> FarmhouseExteriorGameTests.awaitChunkWork(h, FarmhouseRenovation.prepareSite(level,chunks),"Waiting for farm occupants"))
                .thenExecute(() -> {
            try {
                var upgrades = FarmhouseUpgrades.get(level.getServer());
                clock.setCurrentDay(1);
                for (var farmer : List.of(owner,guest)) {
                    var site = registry.getFarm(farmer.getUUID());
                    h.assertTrue(StructureLoader.loadAndPlaceFarmSchematicWithResult(level,site.getFarmLayout().schematic(),site.getOrigin()),
                            "Generate test farm "+site.getFarmLayout().schematic());
                    site.markInitialized();
                    h.assertTrue(FarmhouseInterior.prepare(level,site),"Initialize starter home");
                    PlayerStardewDataAPI.setMoney(farmer,10000);
                    for (int i=0;i<8;i++) farmer.getInventory().setItem(i,new ItemStack(ModItems.WOOD_NORMAL.get(),64));
                    h.assertTrue(upgrades.purchase(farmer,FarmhouseUpgrades.Offer.KITCHEN)==FarmhouseUpgrades.PurchaseResult.ACCEPTED,"Buy kitchen upgrade");
                    farmer.getInventory().clearContent();
                }
                clock.setCurrentDay(4);
                FarmhouseUpgrades.finishDueOrders(level);
                h.assertTrue(upgrades.tier(farm.getInstanceId())==1 && upgrades.tier(neighbor.getInstanceId())==1,"Deliver both kitchens");
                com.stardew.craft.player.PlayerDataManager.getPlayerData(owner).addMailFlag(SpouseStardropParcel.RECEIPT);
                guest.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(farm.getSpawnPoint()));
                level.addNewPlayer(guest);
                int n=0;
                for (var npc : List.of("abigail","alex","elliott","emily","haley","harvey","leah","maru","penny","sam","sebastian","shane")) {
                    clock.setCurrentYear(3+n++);
                    clock.setCurrentSeason(0); clock.setCurrentDay(1); clock.setCurrentTime(360);
                    var id = owner.getUUID();
                    var state = friends.getOrCreate(id,npc);
                    state.addPoints(3500,3749);
                    h.assertTrue(friends.engage(id,npc,clock.getAbsoluteDay()),"Engagement "+npc);
                    if ("sebastian".equals(npc)) {
                        var bike = SpousePatioMotorcycle.site(farm);
                        SpousePatioScenery.refresh(level,farm);
                        h.assertTrue(level.isEmptyBlock(bike),"Engaged host has no motorcycle");
                        var chestPos = bike.west();
                        level.setBlockAndUpdate(chestPos,Blocks.CHEST.defaultBlockState());
                        var chest = (net.minecraft.world.Container) level.getBlockEntity(chestPos);
                        chest.setItem(0,new ItemStack(net.minecraft.world.item.Items.DIAMOND,3));
                        NpcMarriage.registerNpcWedding(owner);
                        h.assertTrue(state.isMarried() && farm.patioMotorcycle()==null && chest.getItem(0).getCount()==3
                                && level.isEmptyBlock(bike) && level.isEmptyBlock(bike.east()),"Occupied front wheel preserves chest and defers the entire motorcycle");
                        level.removeBlock(chestPos,false);
                        guest.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(bike));
                        SpousePatioScenery.refresh(level,farm);
                        h.assertTrue(level.isEmptyBlock(bike) && farm.patioMotorcycle()==null,"Visitor defers placement");
                        guest.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(SpousePatio.of(npc).spot(home).south()));
                        SpousePatioScenery.refresh(level,farm);
                        h.assertTrue(bike.equals(FarmInstance.load(farm.save()).patioMotorcycle()),"Persist Monday motorcycle anchor");
                        // An older farm record has no fixture anchor. Reconcile with the saved chunk.
                        farm.setPatioMotorcycle(null);
                        SpousePatioScenery.refresh(level,farm);
                        h.assertTrue(bike.equals(farm.patioMotorcycle()),"Recover missing legacy anchor");
                        for (var part : com.stardew.craft.block.decor.PatioMotorcycleBlock.Part.values()) {
                            var pos = part.at(bike);
                            var block = level.getBlockState(pos);
                            h.assertTrue(block.is(com.stardew.craft.block.ModBlocks.PATIO_MOTORCYCLE.get())
                                    && block.getValue(com.stardew.craft.block.decor.PatioMotorcycleBlock.PART)==part
                                    && !block.getCollisionShape(level,pos).isEmpty() && block.getDestroySpeed(level,pos)<0,
                                    "Protected motorcycle collision "+part);
                        }
                        h.assertTrue(level.isEmptyBlock(SpousePatio.of(npc).spot(home)) && neighbor.patioMotorcycle()==null,"Actor and neighbor remain clear");
                    } else if (SpousePatioPots.Layout.of(npc) == SpousePatioPots.Layout.THREE_POTS) {
                        var first = SpousePatioPots.site(farm);
                        var chestPos = first.east();
                        level.setBlockAndUpdate(chestPos, Blocks.CHEST.defaultBlockState());
                        var chest = (net.minecraft.world.Container) level.getBlockEntity(chestPos);
                        chest.setItem(0, new ItemStack(net.minecraft.world.item.Items.DIAMOND,3));
                        guest.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(first.east(3)));
                        NpcMarriage.registerNpcWedding(owner);
                        assertPot(h, level, first, Display.LEAVES);
                        h.assertTrue(level.isEmptyBlock(first.east(3)) && chest.getItem(0).getCount()==3,
                                "Install single unobstructed pot at wedding "+npc);
                        guest.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(neighbor.getSpawnPoint()));
                        level.removeBlock(chestPos,false);
                        for (int patioSeason=0; patioSeason<4; patioSeason++) {
                            clock.setCurrentSeason(patioSeason);
                            if (patioSeason==3) {
                                guest.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(chestPos).add(0,9.0/16.0,0));
                                SpousePatioScenery.refresh(level,farm);
                                assertPot(h,level,chestPos,Display.EMPTY);
                                assertPot(h,level,first,Display.SNOW);
                                guest.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(neighbor.getSpawnPoint()));
                            }
                            SpousePatioScenery.refresh(level,farm);
                            var ends = patioSeason==3 ? Display.SNOW : patioSeason==2 ? Display.MUSHROOM : Display.LEAVES;
                            assertPot(h,level,first,ends);
                            assertPot(h,level,chestPos,patioSeason==3 ? Display.SNOW : Display.EMPTY);
                            assertPot(h,level,first.east(3),ends);
                            h.assertTrue(level.isEmptyBlock(first.east(2)), "Keep original actor marker free");
                        }
                        h.assertTrue(first.equals(FarmInstance.load(farm.save()).patioPots()) && neighbor.patioPots()==null,
                                "Save only on the homeowner's farm");
                        clock.setCurrentSeason(0);
                        SpousePatioScenery.refresh(level,farm);
                    } else if (npc.equals("haley") || npc.equals("leah")) {
                        clock.setCurrentSeason(3);
                        var first = SpousePatioPots.site(farm);
                        var pot = npc.equals("haley") ? first.east(3) : first.east();
                        var unused = npc.equals("haley") ? first.east() : first.east(3);
                        // A surviving chunk from the previous household can predate its SavedData.
                        level.setBlockAndUpdate(unused, ModBlocks.SPOUSE_PATIO_POT.get().defaultBlockState());
                        level.setBlockAndUpdate(pot, Blocks.CHEST.defaultBlockState());
                        var chest = (net.minecraft.world.Container) level.getBlockEntity(pot);
                        chest.setItem(0, new ItemStack(net.minecraft.world.item.Items.DIAMOND,3));
                        h.assertTrue(NpcMarriage.registerNpcWedding(owner), "Winter wedding "+npc);
                        h.assertTrue(level.isEmptyBlock(unused) && chest.getItem(0).getCount()==3,
                                "Reconcile the old layout while retaining the player's chest "+npc);
                        level.removeBlock(pot,false);
                        guest.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(pot));
                        SpousePatioScenery.refresh(level,farm);
                        h.assertTrue(level.isEmptyBlock(pot),"Visitor defers winter scenery "+npc);
                        guest.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(neighbor.getSpawnPoint()));
                        SpousePatioScenery.refresh(level,farm);
                        assertPot(h,level,pot,Display.SNOW);
                        if (npc.equals("haley")) assertPot(h,level,first,Display.SNOW);
                        else h.assertTrue(level.isEmptyBlock(first),"Leah has exactly one snow pot");
                        h.assertTrue(first.equals(FarmInstance.load(farm.save()).patioPots())
                                && neighbor.patioPots()==null,"Winter scenery belongs to one farm "+npc);
                        clock.setCurrentSeason(0);
                        SpousePatioScenery.refresh(level,farm);
                        if (npc.equals("haley")) {
                            assertPot(h,level,first,Display.PALM_BASE);
                            assertPot(h,level,pot.above(),Display.STEM);
                            assertPot(h,level,pot.above(2),Display.GREEN_CROWN);
                            clock.setCurrentSeason(2);
                            level.setBlockAndUpdate(first.above(),Blocks.CHEST.defaultBlockState());
                            var shelf = (net.minecraft.world.Container) level.getBlockEntity(first.above());
                            shelf.setItem(0,new ItemStack(net.minecraft.world.item.Items.DIAMOND,2));
                            SpousePatioScenery.refresh(level,farm);
                            h.assertTrue(level.isEmptyBlock(first) && level.isEmptyBlock(first.above(2))
                                    && shelf.getItem(0).getCount()==2,"Blocked stem defers just one palm");
                            assertPot(h,level,pot.above(2),Display.PURPLE_CROWN);
                            level.removeBlock(first.above(),false);
                            SpousePatioScenery.refresh(level,farm);
                            assertPot(h,level,first.above(2),Display.PURPLE_CROWN);
                            clock.setCurrentSeason(3);
                            SpousePatioScenery.refresh(level,farm);
                            assertPot(h,level,pot,Display.SNOW);
                            h.assertTrue(level.isEmptyBlock(first.above()) && level.isEmptyBlock(pot.above(2)),
                                    "Winter retires stems and crowns");
                            clock.setCurrentSeason(0);
                            SpousePatioScenery.refresh(level,farm);
                        } else h.assertTrue(level.isEmptyBlock(pot) && farm.patioPots()==null,
                                "Thaw clears Leah's winter pot");
                        StardewCraft.LOGGER.info("[WINTER-PATIO] {} winter wedding, stale scenery, occupied chest, visitor, saved anchor and thaw passed",npc);
                    } else h.assertTrue(friends.finishWedding(id,clock.getAbsoluteDay()),"Marry "+npc);
                    clock.setCurrentDay(6);
                    WeatherManager.setWeather(level,"Sun");
                    if (npc.equals("alex")) {
                        NpcSpawnManager.prepareCurrentScheduleTargets(level);
                        h.assertFalse(state.atPatio,"Alex's spring 6 dialogue takes priority");
                        clock.setCurrentDay(20);
                    }
                    var spot = SpousePatio.of(npc).spot(home);
                    guest.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(spot.south()));
                    NpcSpawnManager.prepareCurrentScheduleTargets(level);
                    var runtime = NpcRuntimeDataManager.get(level).getOrCreate(npc);
                    h.assertTrue(SpousePatio.POINT.equals(runtime.namedPointId()),"Saturday stop "+npc+" "+runtime.namedPointId()+" bed="+state.sleptInBed()+" floor="+level.getBlockState(spot.below()));
                    if (!SpousePatio.of(npc).activity().isEmpty())
                        h.assertTrue(com.stardew.craft.npc.data.NpcActivityCatalog.find(npc,runtime.routeBehaviorToken()) != null,"Resolved activity "+npc);
                    h.assertTrue(NpcSpawnManager.forceNpcToCurrentSchedule(level,npc),"Spawn "+npc);
                    var actor = NpcSpawnManager.getTrackedNpc(level,npc);
                    h.assertTrue(actor.blockPosition().equals(spot),"Correct map marker "+npc);
                    owner.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(spot.south()));
                    var dialogue = NpcDataRegistry.dialogues().get(npc);
                    String line;
                    if (SpousePatio.of(npc).activity().isEmpty()) {
                        line = MarriedHomeDialogue.next(owner,actor,npc,state,dialogue);
                    } else {
                        actor.setOnGround(true);
                        var activity = new com.stardew.craft.npc.animation.NpcScheduleActivity(actor);
                        for (int tick=0; tick<64 && actor.getScheduleActivityEvent().isEmpty(); tick++) activity.tick();
                        h.assertTrue(actor.continuesActivityDuringConversation(),"Start patio activity "+npc+" "+actor.getScheduleActivityEvent());
                        // An earlier spouse can hand the farmer breakfast. Greet this spouse empty-handed.
                        owner.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,ItemStack.EMPTY);
                        lines.clear();
                        NpcInteractionService.onInteract(owner,actor,net.minecraft.world.InteractionHand.MAIN_HAND);
                        line = lines.isEmpty() ? null : com.stardew.craft.port.PortJava.getLast(lines);
                        NpcInteractionService.handleDialogueClosed(owner,npc);
                    }
                    h.assertTrue(("stardewcraft.married."+npc+".patio_"+npc+".0").equals(line),"Morning dialogue "+npc+" "+line);
                    if (npc.equals("emily"))
                        h.assertTrue("stardewcraft.married.emily.patio_emily.1".equals(MarriedHomeDialogue.next(owner,actor,npc,state,dialogue)),"Second meditation page");
                    var saved = friends.save(new CompoundTag());
                    h.assertTrue(NpcFriendshipDataManager.load(saved,level.registryAccess()).get(id,npc).atPatio,"Persist visit");
                    clock.setCurrentTime(660);
                    var afternoon = MarriedHomeDialogue.next(owner,actor,npc,state,dialogue);
                    h.assertTrue(afternoon!=null && afternoon.startsWith("stardewcraft.married."+npc+".outdoor_"),"11:00 dialogue "+npc);
                    clock.setCurrentTime(780);
                    NpcSpawnManager.prepareCurrentScheduleTargets(level);
                    h.assertTrue(SpousePatio.POINT.equals(runtime.namedPointId()),"Guest outside keeps "+npc+" on patio");
                    guest.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(neighbor.getSpawnPoint()));
                    clock.setCurrentTime(790);
                    NpcSpawnManager.prepareCurrentScheduleTargets(level);
                    h.assertTrue(FarmhouseInterior.KITCHEN.equals(runtime.namedPointId()) && !state.atPatio,"Neighbor farm cannot keep patio active");
                    var route = NpcRoutePlanner.resolveRoute(level,npc,runtime,spot);
                    h.assertTrue(route.ready() && route.destinationSteps.stream().anyMatch(step -> FarmhouseCommute.ENTER.equals(step.pointId)),
                            "Return through own house entrance "+npc);
                    guest.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(spot.south()));
                    clock.setCurrentTime(800);
                    NpcSpawnManager.prepareCurrentScheduleTargets(level);
                    h.assertFalse(state.atPatio,"Returning visitor cannot restart activity");
                    StardewCraft.LOGGER.info("[SPOUSE-PATIO] {} at {}: {}, 11:00 {}, 13:00 visitor, 13:10 home",npc,spot,line,afternoon);
                    checkOutings(h,level,owner,guest.getUUID(),npc,actor);
                    if (npc.equals("shane")) {
                        clock.setCurrentDay(20); clock.setCurrentTime(360);
                        level.setBlockAndUpdate(spot,Blocks.CHEST.defaultBlockState());
                        NpcSpawnManager.prepareCurrentScheduleTargets(level);
                        h.assertFalse(state.atPatio,"Chest blocks Saturday spot");
                        level.removeBlock(spot,false);
                        NpcSpawnManager.prepareCurrentScheduleTargets(level);
                        h.assertFalse(state.atPatio,"Clearing space does not reroll the day");
                    }
                    if (npc.equals("sebastian")) {
                        var bike = SpousePatioMotorcycle.site(farm);
                        friends.fileDivorce(id,npc);
                        h.assertTrue(level.getBlockState(bike).is(com.stardew.craft.block.ModBlocks.PATIO_MOTORCYCLE.get()),"Filing alone retains the motorcycle");
                        friends.settleDivorces(level);
                        h.assertTrue(farm.patioMotorcycle()==null && state.isDivorced(),"Remove fixture record on settled divorce");
                        for (var part : com.stardew.craft.block.decor.PatioMotorcycleBlock.Part.values())
                            h.assertTrue(level.isEmptyBlock(part.at(bike)),"Remove every collision cell");
                        StardewCraft.LOGGER.info("[PATIO-BIKE] Ceremony, occupied chest, visiting player, weekday installation, five protected cells, NBT roundtrip, legacy anchor recovery, Saturday activity, divorce passed");
                    }
                    if (SpousePatioPots.Layout.of(npc) == SpousePatioPots.Layout.THREE_POTS) {
                        var first = SpousePatioPots.site(farm);
                        level.setBlockAndUpdate(first.east(),ModBlocks.POTTED_PLANT_2.get().defaultBlockState());
                        friends.fileDivorce(id,npc);
                        assertPot(h, level, first, Display.LEAVES);
                        friends.settleDivorces(level);
                        h.assertTrue(farm.patioPots()==null && level.isEmptyBlock(first) && level.isEmptyBlock(first.east(3))
                                && level.getBlockState(first.east()).is(ModBlocks.POTTED_PLANT_2.get()),
                                "Divorce removes scenery and retains player's replacement pot");
                        level.removeBlock(first.east(),false);
                        StardewCraft.LOGGER.info("[PATIO-POTS] {} wedding, occupied chest, visitor, four seasons, saved anchor and divorce verified",npc);
                    }
                    if (npc.equals("haley")) {
                        var first = SpousePatioPots.site(farm);
                        friends.fileDivorce(id,npc);
                        assertPot(h,level,first.above(2),Display.GREEN_CROWN);
                        friends.settleDivorces(level);
                        for (var base : List.of(first,first.east(3))) for (int y=0;y<3;y++)
                            h.assertTrue(level.isEmptyBlock(base.above(y)),"Clear entire palm after settled divorce");
                        StardewCraft.LOGGER.info("[HALEY-PALMS] Two palms, green and purple crowns, elevated chest, winter pruning, spring regrowth and divorce passed");
                    }
                    actor.discard();
                    friends.clearPlayer(id);
                }
                clock.setCurrentYear(1); clock.setCurrentSeason(1); clock.setCurrentDay(10); clock.setCurrentTime(600);
                friends.getOrCreate(owner.getUUID(),"krobus").addPoints(2500,2749);
                h.assertTrue(friends.engage(owner.getUUID(),"krobus",clock.getAbsoluteDay(),farm.getInstanceId())
                        && friends.finishWedding(owner.getUUID(),clock.getAbsoluteDay()),"Roommate household established");
                WeatherManager.setWeather(level,"GreenRain");
                h.assertTrue(FarmhouseCommute.HOME.equals(outingStop(level,"krobus").activeScheduleKey())
                        && "GreenRain".equals(outingStop(level,"alex").activeScheduleKey()), "First-year green rain respects individual shelter entries");
                StardewCraft.LOGGER.info("[MARRIED-OUTINGS] First-year green rain: Krobus stays at home, Alex uses his shelter");
                friends.clearPlayer(owner.getUUID());
                WeatherManager.setWeather(level,"Sun");
                h.assertFalse(SpousePatio.saturday("krobus",home,clock,"Sun") || SpousePatio.saturday("emily",home,clock,"Storm"),"Roommate and storms excluded");
                clock.setCurrentSeason(3);
                h.assertFalse(SpousePatio.saturday("emily",home,clock,"Sun"),"Winter excluded");
                friends.getOrCreate(owner.getUUID(),"abigail").addPoints(3500,3749);
                h.assertTrue(friends.engage(owner.getUUID(),"abigail",clock.getAbsoluteDay()),"Engage simultaneous abigail household");
                NpcMarriage.registerNpcWedding(owner);
                friends.getOrCreate(guest.getUUID(),"sebastian").addPoints(3500,3749);
                h.assertTrue(friends.engage(guest.getUUID(),"sebastian",clock.getAbsoluteDay()),"Engage simultaneous sebastian household");
                NpcMarriage.registerNpcWedding(guest);
                var neighboringBike = SpousePatioMotorcycle.site(neighbor);
                assertPot(h,level,SpousePatioPots.site(farm),Display.SNOW);
                h.assertTrue(level.getBlockState(neighboringBike).is(ModBlocks.PATIO_MOTORCYCLE.get()) && neighbor.patioPots()==null
                        && farm.patioMotorcycle()==null,"Two simultaneous marriages have distinct scenery");
                friends.fileDivorce(owner.getUUID(),"abigail");
                friends.settleDivorces(level);
                h.assertTrue(level.isEmptyBlock(SpousePatioPots.site(farm)) && level.getBlockState(neighboringBike).is(ModBlocks.PATIO_MOTORCYCLE.get()),
                        "Settling one farm's divorce leaves the neighbor's scenery in place");
                StardewCraft.LOGGER.info("[PATIO-POTS] Simultaneous standard and beach households retained separate scenery through divorce");
                StardewCraft.LOGGER.info("[SPOUSE-PATIO] Twelve Saturday spouses passed on the generated farm");
                h.succeed();
            } finally {
                guest.discard(); friends.clearPlayer(owner.getUUID()); friends.clearPlayer(guest.getUUID());
                registry.deleteFarm(owner.getUUID()); registry.deleteFarm(guest.getUUID());
                clock.setCurrentYear(year); clock.setCurrentSeason(season); clock.setCurrentDay(date); clock.setCurrentTime(time);
                WeatherManager.setWeather(level,weather);
            }
        });
    }
    private static void checkOutings(GameTestHelper h, net.minecraft.server.level.ServerLevel level,
                                     net.minecraft.server.level.ServerPlayer owner, UUID neighbor, String npc,
                                     com.stardew.craft.entity.npc.StardewNpcEntity actor) {
        var clock = StardewTimeManager.get();
        int season = clock.getCurrentSeason(), day = clock.getCurrentDay(), minutes = clock.getCurrentTime();
        String weather = WeatherManager.getCurrentWeather(level);
        var flags = com.stardew.craft.player.PlayerDataManager.getPlayerData(neighbor);
        String sports = com.stardew.craft.shop.SaloonService.SPORTS_ROOM_FLAG;
        String bus = com.stardew.craft.communitycenter.state.CCStoryFlags.CC_VAULT;
        try {
            clock.setCurrentSeason(1);
            clock.setCurrentDay(8);
            var house = SpouseResidence.of(level,npc);
            var kitchen = house.position(4,1,3);
            clock.setCurrentTime(600);
            var monday = outingStop(level,npc);
            String morningTown = switch (npc) {
                case "abigail","harvey","penny" -> "seedshop";
                case "alex" -> "joshhouse";
                case "elliott" -> "beach";
                case "emily","haley" -> "haleyhouse";
                case "leah" -> "forest";
                case "maru" -> "sciencehouse";
                case "sam" -> "samhouse";
                case "sebastian" -> "mountain";
                case "shane" -> "animalshop";
                default -> throw new IllegalArgumentException(npc);
            };
            var outward = NpcRoutePlanner.resolveRoute(level,npc,monday,kitchen);
            h.assertTrue(morningTown.equals(monday.locationName()) && outward.ready()
                    && outward.destinationSteps.stream().anyMatch(step -> "town_farm_entry".equals(step.pointId)),
                    npc+" Monday route from own kitchen to "+morningTown);
            var returnTime = switch (npc) {
                case "sam" -> 900; case "haley" -> 940; case "elliott","harvey","sebastian","shane" -> 1020;
                case "leah" -> 1050; case "maru","alex" -> 1080; case "penny" -> 1090;
                case "abigail" -> 1230; case "emily" -> 1320; default -> throw new IllegalArgumentException(npc);
            };
            clock.setCurrentTime(returnTime-10);
            var lastStop = outingStop(level,npc);
            var from = NpcScheduleRuntimeService.resolveWorldTarget(level,lastStop,null);
            h.assertTrue(from!=null,npc+" final public stop resolves");
            clock.setCurrentTime(returnTime);
            var destination = outingStop(level,npc);
            var inward = NpcRoutePlanner.resolveRoute(level,npc,destination,net.minecraft.core.BlockPos.containing(from.position()));
            h.assertTrue((returnTime>=1320 ? FarmhouseInterior.BED : FarmhouseInterior.KITCHEN).equals(destination.namedPointId())
                    && inward.ready() && inward.destinationSteps.stream().anyMatch(step -> FarmhouseCommute.ENTER.equals(step.pointId)),
                    npc+" Monday return from "+from.position()+" to "+destination.namedPointId());
            StardewCraft.LOGGER.info("[MARRIED-OUTINGS] {} Monday: {} at 10:00, own threshold -> {} at {}",npc,morningTown,
                    destination.namedPointId(),String.format(java.util.Locale.ROOT,"%02d:%02d",returnTime/60,returnTime%60));
            if ("alex".equals(npc) || "shane".equals(npc)) {
                var home = SpouseResidence.of(level,npc);
                var state = NpcFriendshipDataManager.get(level).get(owner.getUUID(),npc);
                var dialogue = NpcDataRegistry.dialogues().get(npc);
                for (boolean open : List.of(false,true)) {
                    if (open) flags.addMailFlag(sports);
                    clock.setCurrentDay(open ? 21 : 14);
                    clock.setCurrentTime(360);
                    NpcSpawnManager.prepareCurrentScheduleTargets(level);
                    h.assertTrue(NpcSpawnManager.forceNpcToCurrentSchedule(level,npc),"Morning placement for "+npc);
                    owner.setPos(actor.position().add(0,0,1));
                    String line = MarriedHomeDialogue.next(owner,actor,npc,state,dialogue);
                    h.assertTrue(line!=null && !line.isEmpty() && line.contains(".funleave_")==open,
                            npc+" sports room open="+open+" morning greeting "+line);
                    clock.setCurrentTime(11*60);
                    var stop = outingStop(level,npc);
                    if (open) h.assertTrue((npc + "_saloon_sports").equals(stop.namedPointId()),
                            npc+" spectator position "+stop.namedPointId());
                    else h.assertTrue(FarmhouseCommute.HOME.equals(stop.activeScheduleKey()),npc+" stays on own farm");
                    StardewCraft.LOGGER.info("[MARRIED-OUTINGS] {} Sunday sports={} morning={} 11:00={}",npc,open,line,stop.namedPointId());
                }
                WeatherManager.setWeather(level,"Rain");
                clock.setCurrentDay(28);
                h.assertTrue(FarmhouseCommute.HOME.equals(outingStop(level,npc).activeScheduleKey()),"Rain cancels Sunday visit "+npc);
                WeatherManager.setWeather(level,"Sun");
                clock.setCurrentDay(21);
                clock.setCurrentTime("alex".equals(npc) ? 1320 : 1200);
                var expected = "alex".equals(npc) ? FarmhouseInterior.BED : FarmhouseInterior.KITCHEN;
                h.assertTrue(expected.equals(outingStop(level,npc).namedPointId()),npc+" returns to "+expected+" in "+home.id());
                if ("shane".equals(npc)) {
                    h.assertTrue(NpcSpawnManager.forceNpcToCurrentSchedule(level,npc),"Place Shane at his home arrival");
                    owner.setPos(actor.position().add(0,0,1));
                    String returned = MarriedHomeDialogue.next(owner,actor,npc,state,dialogue);
                    h.assertTrue("stardewcraft.married.shane.funreturn_shane.0".equals(returned),"20:00 Sunday return dialogue "+returned);
                    clock.setCurrentDay(5);
                    clock.setCurrentTime(1020);
                    h.assertTrue("shane_saloon_drink".equals(outingStop(level,npc).namedPointId()),"Friday bar before arcade story");
                    flags.addMailFlag("shanePK");
                    clock.setCurrentDay(12);
                    h.assertTrue("saloon_arcade_front".equals(outingStop(level,npc).namedPointId()),"Friday arcade after world flag");
                    StardewCraft.LOGGER.info("[MARRIED-OUTINGS] Shane Friday 17:00 bar and arcade branches passed");
                }
            } else if ("emily".equals(npc)) {
                clock.setCurrentSeason(2);
                clock.setCurrentDay(15);
                clock.setCurrentTime(720);
                h.assertTrue("emily_town_walk".equals(outingStop(level,npc).namedPointId()),"Unrepaired bus falls back to Monday");
                flags.addMailFlag(bus);
                h.assertTrue("emily_sandy_birthday_greeting".equals(outingStop(level,npc).namedPointId()),"Repaired bus permits Sandy's birthday visit");
                StardewCraft.LOGGER.info("[MARRIED-OUTINGS] Emily fall 15 at noon: town walk before bus repair, Sandy's shop afterwards");
            } else if (List.of("penny","maru","harvey").contains(npc)) {
                clock.setCurrentDay(9);
                clock.setCurrentTime(540);
                WeatherManager.setWeather(level,"Storm");
                var stop = outingStop(level,npc);
                h.assertTrue("marriageJob".equals(stop.activeScheduleKey())
                        && ("penny".equals(npc) ? "archaeologyhouse" : "hospital").equals(stop.locationName()),npc+" works during storm");
                StardewCraft.LOGGER.info("[MARRIED-OUTINGS] {} storm Tuesday 09:00={}",npc,stop.namedPointId());
            }
        } finally {
            if ("alex".equals(npc) || "shane".equals(npc)) flags.removeMailFlag(sports);
            if ("shane".equals(npc)) flags.removeMailFlag("shanePK");
            if ("emily".equals(npc)) flags.removeMailFlag(bus);
            clock.setCurrentSeason(season); clock.setCurrentDay(day); clock.setCurrentTime(minutes);
            WeatherManager.setWeather(level,weather);
        }
    }

    private static NpcRuntimeState outingStop(net.minecraft.server.level.ServerLevel level, String npc) {
        NpcScheduleRuntimeService.invalidateCache();
        NpcSpawnManager.prepareCurrentScheduleTargets(level);
        return NpcRuntimeDataManager.get(level).getOrCreate(npc);
    }

    private static void assertPot(GameTestHelper h, net.minecraft.server.level.ServerLevel level,
                                  net.minecraft.core.BlockPos pos, Display display) {
        var state = level.getBlockState(pos);
        h.assertTrue(state.is(ModBlocks.SPOUSE_PATIO_POT.get()) && state.getValue(SpousePatioPotBlock.DISPLAY)==display
                && state.getDestroySpeed(level,pos)<0 && !state.getCollisionShape(level,pos).isEmpty(),
                "Expected protected "+display+" pot at "+pos+", found "+state);
    }

}
