package com.stardew.craft.npc.runtime;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.cutscene.data.EventRegistry;
import com.stardew.craft.cutscene.network.CutsceneServerActionPayload;
import com.stardew.craft.cutscene.network.MarkEventSeenPayload;
import com.stardew.craft.cutscene.network.PlayerWokeUpPayload;
import com.stardew.craft.cutscene.network.WeddingPlaybackPayload;
import com.stardew.craft.cutscene.server.ServerCutsceneTracker;
import com.stardew.craft.cutscene.server.WakeUpEventQueueData;
import com.stardew.craft.cutscene.server.WeddingProcession;
import com.stardew.craft.farm.FarmInstanceRegistry;
import com.stardew.craft.farm.FarmType;
import com.stardew.craft.time.StardewTimeManager;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("stardewcraft_farmhouse_exterior")
@PrefixGameTestTemplate(false)
public final class FarmerWeddingGameTests {
    private static final String EVENT = NpcMarriage.CEREMONY;

    @GameTest(batch = "two_farmer_weddings_share_one_morning", templateNamespace="stardewcraft_farmhouse_exterior", template="empty")
    @SuppressWarnings("unchecked")
    public static void twoFarmerWeddingsShareOneMorning(GameTestHelper h) throws ReflectiveOperationException {
        var server = h.getLevel().getServer();
        var level = server.getLevel(ModDimensions.STARDEW_VALLEY);
        var field = PlayerList.class.getDeclaredField("playersByUUID");
        field.setAccessible(true);
        var lookup = (Map<UUID,ServerPlayer>) field.get(server.getPlayerList());
        field = PlayerList.class.getDeclaredField("players");
        field.setAccessible(true);
        var online = (List<ServerPlayer>) field.get(server.getPlayerList());
        var clock = StardewTimeManager.get();
        long gameTime = level.getGameTime();
        int year = clock.getCurrentYear(), season = clock.getCurrentSeason(), day = clock.getCurrentDay(), time = clock.getCurrentTime();
        var farms = FarmInstanceRegistry.get(server);
        var people = new ArrayList<ServerPlayer>();
        var sessions = new HashMap<UUID,WeddingPlaybackPayload>();
        var spoken = new ArrayList<String>();
        var pairs = NpcFriendshipDataManager.get(level).farmers();
        var queue = WakeUpEventQueueData.get(level);
        var tick = new ServerTickEvent.Post(() -> true, server);
        long prefix = UUID.randomUUID().getMostSignificantBits();
        try {
            for (int i = 0; i < 5; i++) {
                var id = new UUID(prefix, i + 1);
                var viewer = MarriageHouseholdGameTests.recordingPlayer(level, id, "Guest" + i, packet -> {
                    if (packet instanceof com.stardew.craft.network.payload.OpenNpcDialogueScreenPayload line)
                        spoken.add(line.npcId() + "/" + line.translateKey());
                    if (packet instanceof WeddingPlaybackPayload wedding) sessions.put(id, wedding);
                });
                people.add(viewer);
                if (i < 4) {
                    var farm = farms.createFarm(id, "Guest" + i, "Wedding" + i, FarmType.STANDARD);
                    var door = farm.getSpawnPoint().above(4);
                    boolean west = i % 2 == 1;
                    farm.bindMainHouse(new com.stardew.craft.building.runtime.MainFarmhouse(farm.getInstanceId(), door,
                            com.stardew.craft.farm.FarmhouseInterior.origin(farm), west));
                    level.setBlock(door.below(), net.minecraft.world.level.block.Blocks.OAK_PLANKS.defaultBlockState(), 2);
                    level.setBlock(door, net.minecraft.world.level.block.Blocks.OAK_DOOR.defaultBlockState(), 2);
                    var porch = west ? door.west(2) : door.south(2);
                    level.setBlock(porch.below(), net.minecraft.world.level.block.Blocks.OAK_PLANKS.defaultBlockState(), 2);
                    h.assertTrue(farm.weddingReturnPoint(level,id).equals(porch), "Resident uses the bound door rather than the farm spawn");
                }
                viewer.setPos(10.5 + i, 70, 12.5);
                lookup.put(id, viewer);
                online.add(viewer);
            }
            var lead = people.get(0);
            var second = people.get(1);
            var secondPartner = people.get(2);
            var proposer = people.get(3);
            var resident = people.get(4);
            var farm = farms.getFarm(lead.getUUID());
            var cabin = com.stardew.craft.farm.FarmhouseExteriorGameTests.furnishedLegacyCabin(h, level, farm, resident.getUUID());
            var building = com.stardew.craft.building.runtime.BuildingWorldData.get(server).find(cabin);
            var cabinPorch = com.stardew.craft.building.runtime.PrefabDefinitions.world(new net.minecraft.core.BlockPos(2,1,2),
                    net.minecraft.core.BlockPos.ZERO, building.anchor(), com.stardew.craft.building.runtime.PrefabDefinitions.rotation(building.facing()));
            com.stardew.craft.building.runtime.BuildingProtection.internal(() -> {
                level.setBlock(cabinPorch, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
                level.setBlock(cabinPorch.above(), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
                level.setBlock(cabinPorch.below(), net.minecraft.world.level.block.Blocks.OAK_PLANKS.defaultBlockState(), 2);
            });
            clock.setCurrentYear(1); clock.setCurrentSeason(0); clock.setCurrentDay(14); clock.setCurrentTime(360);
            h.assertTrue(pairs.engage(proposer.getUUID(), lead.getUUID(), 12)
                    && pairs.engage(second.getUUID(), secondPartner.getUUID(), 14), "Two engaged couples");
            var firstPorch = NpcMarriage.weddingReturnPoint(proposer);
            var leadPorch = NpcMarriage.weddingReturnPoint(lead);
            var secondPorch = NpcMarriage.weddingReturnPoint(second);
            var partnerPorch = NpcMarriage.weddingReturnPoint(secondPartner);
            h.assertTrue(firstPorch != null && leadPorch != null && !firstPorch.equals(leadPorch)
                    && secondPorch != null && partnerPorch != null && !secondPorch.equals(partnerPorch), "Distinct resident porches");

            lookup.remove(lead.getUUID());
            online.remove(lead);
            h.assertTrue(!NpcMarriage.weddingDue(proposer), "An offline partner must not trigger wedding weather");
            wake(proposer, queue);
            WeddingProcession.tick(tick);
            h.assertTrue(sessions.isEmpty() && !pairs.commitment(proposer.getUUID()).married()
                    && !queue.getQueue(proposer.getUUID()).contains(EVENT), "Absent partner defers this wake without blocking the queue");
            lookup.put(lead.getUUID(), lead);
            online.add(lead);
            var weatherState = com.stardew.craft.weather.WeatherSavedData.get(level).getWeatherState(level.dimension());
            var previousWeather = new net.minecraft.nbt.CompoundTag();
            weatherState.saveToNBT(previousWeather);
            try {
                com.stardew.craft.weather.WeatherManager.setTomorrowWeather(level, "Storm");
                com.stardew.craft.weather.WeatherManager.applyWeatherForNewDay(level, 14, "spring", 14,
                        NpcMarriage.weddingDue(proposer));
                h.assertTrue("Wedding".equals(com.stardew.craft.weather.WeatherManager.getCurrentWeather(level))
                        && !com.stardew.craft.weather.WeatherManager.isRaining(level), "Wedding must replace the storm");
            } finally {
                weatherState.loadFromNBT(previousWeather);
            }
            var dress = com.stardew.craft.item.ModItems.DRESS.toStack();
            com.stardew.craft.port.PortItemData.set(dress, com.stardew.craft.port.net.minecraft.core.component.DataComponents.DYED_COLOR,
                    new com.stardew.craft.port.net.minecraft.world.item.component.DyedItemColor(0xF3DFE9, false));
            com.stardew.craft.player.PlayerDataManager.getPlayerData(lead).setEquippedPantsStack(dress);
            var friendships = NpcFriendshipDataManager.get(level);
            friendships.getOrCreate(lead.getUUID(),"sandy");
            friendships.getOrCreate(lead.getUUID(),"alex").divorce();
            friendships.getOrCreate(second.getUUID(),"dwarf");
            var maru = friendships.getOrCreate(resident.getUUID(), "maru");
            maru.addPoints(2500, 2749);
            h.assertTrue(friendships.engage(resident.getUUID(), "maru", 12, farm.getInstanceId()), "Maru engaged to cabin resident");
            NpcFriendshipDailyService.onNewDay(level, 13, 14);
            var home = com.stardew.craft.farm.SpouseResidence.of(level, "maru");
            var topics = NpcDialogueEventData.get(server);
            h.assertTrue(maru.isMarried() && maru.weddingDay() == 14 && home != null && home.id().equals(cabin)
                    && topics.isActive(resident.getUUID(), "married_Maru") && topics.isActive(resident.getUUID(), "married")
                    && queue.getQueue(resident.getUUID()).contains(EVENT), "Maru joins the assigned cabin and starts dialogue at dawn");
            var residentPorch = NpcMarriage.weddingReturnPoint(resident);
            h.assertTrue(cabinPorch.equals(residentPorch), "Cabin entrance " + cabinPorch + ", expected return " + residentPorch
                    + ", floor " + level.getBlockState(cabinPorch.below()) + ", feet " + level.getBlockState(cabinPorch));
            NpcMarriage.prepareNpcWeddingMorning(resident);
            h.assertTrue(!topics.isActive(resident.getUUID(), "married_twice"), "Wake catch-up does not register a second marriage");
            var porch = home.porchStandingSpot();
            com.stardew.craft.building.runtime.BuildingProtection.internal(() -> {
                level.setBlock(porch.below(), net.minecraft.world.level.block.Blocks.OAK_PLANKS.defaultBlockState(), 2);
                level.removeBlock(porch, false);
                level.removeBlock(porch.above(), false);
            });
            NpcSpawnManager.prepareCurrentScheduleTargets(level);
            var runtime = NpcRuntimeDataManager.get(level).getOrCreate("maru");
            h.assertTrue(com.stardew.craft.farm.FarmhouseInterior.BEDSIDE.equals(runtime.namedPointId()) && runtime.facing() == 2,
                    "Wedding morning starts at the assigned bed before the plaza opens");
            maru.readHomePart(14 * 4, "Indoor_Day_0", 1);
            var legacy = maru.toNbt();
            legacy.remove("WeddingStarted");
            var oldMarriage = NpcFriendshipDataManager.FriendshipState.fromNbt(legacy);
            h.assertTrue(oldMarriage.celebratingOn(14) && !oldMarriage.celebratingOn(15), "Old married saves retain only the actual wedding day");
            h.assertTrue(!NpcFriendshipDataManager.FriendshipState.fromNbt(maru.toNbt()).celebratingOn(14),
                    "A modern dawn save retains its pending ceremony");
            wake(second, queue);
            wake(proposer, queue);
            WeddingProcession.tick(tick);
            h.assertTrue(sessions.size() == 5, "All five viewers received a wedding");
            var firstCast = sessions.get(second.getUUID()).cast();
            var encoded = new com.stardew.craft.port.net.minecraft.network.RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(), level.registryAccess());
            try {
                WeddingPlaybackPayload.STREAM_CODEC.encode(encoded, sessions.get(second.getUUID()));
                var received = WeddingPlaybackPayload.STREAM_CODEC.decode(encoded);
                h.assertTrue(net.minecraft.world.item.ItemStack.isSameItemSameTags(
                                dress, received.cast().farmer().outfit().pants()),
                        "The guest's wedding packet lost the farmer's dyed dress");
            } finally {
                encoded.release();
            }
            h.assertTrue(firstCast.farmer().profile().getId().equals(lead.getUUID())
                    && firstCast.partner().orElseThrow().profile().getId().equals(proposer.getUUID())
                    && WeddingProcession.guest(second) && !WeddingProcession.guest(proposer), "Roster order uses the lower farmer, regardless of proposer");
            var firstAbsent=java.util.Set.of("alex","dwarf","kent");
            h.assertTrue(people.stream().allMatch(viewer -> firstAbsent.equals(java.util.Set.copyOf(sessions.get(viewer.getUUID()).cast().absent()))),
                    "Every viewer sees the lead farmer’s ex absent, Sandy present, Dwarf unmet and Kent not yet home");
            var marriage = pairs.commitment(lead.getUUID());
            h.assertTrue(marriage.married() && marriage.proposer().equals(proposer.getUUID()) && marriage.weddingDay() == 14
                    && !pairs.commitment(second.getUUID()).married(), "Actual marriage date persisted before vows for the current couple only");
            for (var viewer : people) enterPlaza(viewer, sessions.get(viewer.getUUID()));
            h.assertTrue(people.stream().allMatch(p -> p.position().equals(new net.minecraft.world.phys.Vec3(5.5,64,16.5))), "All five actually entered the town plaza");
            var old = sessions.get(proposer.getUUID());
            ServerCutsceneTracker.onDisconnect(proposer);
            lookup.remove(proposer.getUUID());
            online.remove(proposer);
            h.assertTrue(proposer.blockPosition().equals(firstPorch) && !NpcMarriage.weddingDue(proposer)
                    && !ServerCutsceneTracker.authorizeCompletion(proposer, old.sessionId(), EVENT), "Disconnected newlywed returns home and old playback expires");
            finish(h, List.of(lead, second, secondPartner, resident), sessions);
            h.assertTrue(lead.blockPosition().equals(leadPorch) && second.blockPosition().equals(secondPorch)
                    && queue.getQueue(second.getUUID()).contains(EVENT), "Guest returns to own home and keeps wedding invitation; spouse returns to own home");

            WeddingProcession.tick(tick);
            var next = sessions.get(second.getUUID());
            h.assertTrue(next.cast().farmer().profile().getId().equals(second.getUUID())
                    && next.cast().partner().orElseThrow().profile().getId().equals(secondPartner.getUUID())
                    && WeddingProcession.guest(lead) && !WeddingProcession.guest(secondPartner), "Second couple has its own cast");
            h.assertTrue(java.util.Set.copyOf(next.cast().absent()).equals(java.util.Set.of("sandy","kent")),
                    "Second household knows Dwarf, invites Alex, and has not met Sandy");
            finish(h, List.of(lead, second, secondPartner, resident), sessions);
            h.assertTrue(second.blockPosition().equals(secondPorch) && secondPartner.blockPosition().equals(partnerPorch), "Both second-couple porches");
            WeddingProcession.tick(tick);
            var npcCast = sessions.get(resident.getUUID()).cast();
            h.assertTrue(java.util.Set.copyOf(npcCast.absent()).equals(java.util.Set.of("sandy","dwarf","kent","maru")),
                    "NPC partner stands at the altar and has no guest seat");
            StardewCraft.LOGGER.info("[WEDDING-GUESTS] Five viewers shared the first guest list. Three ceremonies excluded {}, {} and {}",
                    firstCast.absent(),next.cast().absent(),npcCast.absent());
            h.assertTrue(npcCast.spouse().equals("maru") && npcCast.partner().isEmpty()
                    && npcCast.farmer().profile().getId().equals(resident.getUUID()) && WeddingProcession.guest(lead),
                    "Third wedding uses Maru and the cabin resident");
            finish(h, List.of(lead, second, secondPartner, resident), sessions);
            h.assertTrue(resident.blockPosition().equals(residentPorch), "Maru ceremony exits at " + resident.blockPosition() + ", expected " + residentPorch);
            h.assertTrue(!topics.isActive(resident.getUUID(), "married_twice")
                    && !queue.getQueue(resident.getUUID()).contains(EVENT), "Cabin return, one set of topics and invitation consumed");
            var actor = NpcSpawnManager.getTrackedNpc(level,"maru");
            h.assertTrue(actor != null && actor.blockPosition().equals(porch) && runtime.facing() == 2 && actor.getYRot() == 0,
                    "Maru actually stands facing out on her own cabin porch: " + (actor == null ? "missing" : actor.position()));
            var sheet = com.stardew.craft.npc.data.NpcDataRegistry.dialogues().get("maru");
            var key = "stardewcraft.marriage.after_wedding";
            String first = new com.stardew.craft.npc.data.NpcDialoguePart(key,0,2).reference();
            String last = new com.stardew.craft.npc.data.NpcDialoguePart(key,1,2).reference();
            for (var expected : List.of(first,last)) {
                spoken.clear();
                talk(h,resident,actor,spoken,expected);
                if (expected.equals(first)) {
                    var saved = friendships.save(new CompoundTag());
                    var restored = NpcFriendshipDataManager.load(saved,level.registryAccess()).get(resident.getUUID(),"maru");
                    h.assertTrue(restored.celebratingOn(14) && last.equals(MarriedHomeDialogue.next(resident,actor,"maru",restored,sheet)),
                            "Reload resumes at the second wedding interaction");
                }
            }
            h.assertTrue("".equals(MarriedHomeDialogue.next(resident,actor,"maru",maru,sheet)), "No third morning greeting");
            var wishes = NpcDialogueEventData.load(topics.save(new CompoundTag()),level.registryAccess());
            for (var viewer : List.of(lead,second,secondPartner,resident)) {
                for (int i=0; i<3; i++) h.assertTrue(wishes.takeQueuedDialogue(viewer.getUUID(),"lewis")
                        .equals("stardewcraft.marriage.lewis_congratulations"), "Lewis congratulates once per ceremony attended");
                h.assertTrue(wishes.peekQueuedDialogue(viewer.getUUID(),"lewis").isEmpty(),"No extra congratulations after reload");
            }
            h.assertTrue(topics.peekQueuedDialogue(proposer.getUUID(),"lewis").isEmpty(), "A disconnected viewer did not finish the ceremony");
            clock.setCurrentTime(660);
            var afternoon = MarriedHomeDialogue.next(resident,actor,"maru",maru,sheet);
            h.assertTrue(afternoon != null && afternoon.startsWith("stardewcraft.married.maru.outdoor_"), "11:00 outdoor conversation: " + afternoon);
            clock.setCurrentTime(780);
            NpcScheduleRuntimeService.tick(level);
            var path = NpcRoutePlanner.resolveRoute(level,"maru",runtime,porch);
            h.assertTrue(com.stardew.craft.farm.FarmhouseInterior.KITCHEN.equals(runtime.namedPointId()) && path.ready()
                    && path.destinationSteps.stream().anyMatch(s -> FarmhouseCommute.ENTER.equals(s.pointId)), "13:00 return via own cabin door");
            clock.setCurrentTime(1320);
            NpcScheduleRuntimeService.tick(level);
            h.assertTrue(com.stardew.craft.farm.FarmhouseInterior.BED.equals(runtime.namedPointId())
                    && runtime.routeBehaviorToken().equals("maru_sleep"), "22:00 double bed");
            topics.onNewDay();
            h.assertTrue(topics.peekQueuedDialogue(resident.getUUID(),"lewis").isEmpty(),"Unread congratulations expire next day");
            clock.setCurrentDay(15);
            NpcScheduleRuntimeService.tick(level);
            h.assertTrue(!maru.celebratingOn(15), "Ordinary married schedule resumes after wedding day");
            var tag = new CompoundTag();
            pairs.save(tag);
            var restored = new FarmerRelationships(() -> {});
            restored.load(tag);
            h.assertTrue(restored.commitment(lead.getUUID()).equals(marriage)
                    && restored.commitment(secondPartner.getUUID()).married()
                    && !restored.finish(proposer.getUUID(),15), "Reload preserves original proposer and actual day; duplicate completion cannot change either");
            sessions.clear();
            lookup.put(proposer.getUUID(), proposer);
            online.add(proposer);
            com.stardew.craft.cutscene.server.WakeUpEventScheduler.dispatchNext(proposer);
            WeddingProcession.tick(tick);
            h.assertTrue(sessions.isEmpty(), "No additional wedding on return");
            var lewis = NpcSpawnManager.getTrackedNpc(level,"lewis");
            // Verify normal dialogue selection as well as the saved stack.
            if (lewis == null) {
                h.assertTrue(NpcSpawnManager.forceNpcToCurrentSchedule(level,"lewis"), "Lewis available to talk");
                lewis = NpcSpawnManager.getTrackedNpc(level,"lewis");
            }
            for (var npc : List.of("abigail","alex","elliott","emily","haley","harvey","leah","penny","sam","sebastian","shane")) {
                // Each rehearsal starts with a fresh engagement at the same upgraded home.
                friendships.clearPlayer(resident.getUUID());
                clock.setCurrentDay(14);
                clock.setCurrentTime(360);
                friendships.getOrCreate(resident.getUUID(),npc).addPoints(2500,2749);
                h.assertTrue(friendships.engage(resident.getUUID(),npc,14,farm.getInstanceId()),"Prepare " + npc);
                NpcMarriage.prepareNpcWeddingMorning(resident);
                wake(resident,queue);
                WeddingProcession.tick(tick);
                h.assertTrue(sessions.get(resident.getUUID()).cast().spouse().equals(npc),"Current wedding cast " + npc);
                finish(h,people,sessions);
                var spouse = NpcSpawnManager.getTrackedNpc(level,npc);
                h.assertTrue(spouse != null && spouse.blockPosition().equals(porch), "Correct porch for " + npc);
                talk(h,resident,spouse,spoken,first);
                talk(h,resident,spouse,spoken,last);
                if (npc.equals("abigail")) {
                    lead.setPos(lewis.position().add(.5,0,.5));
                    talk(h,lead,lewis,spoken,"stardewcraft.marriage.lewis_congratulations");
                }
                WeddingProcession.tick(tick);
                StardewCraft.LOGGER.info("[WEDDING-PORCH] {} reached own porch and delivered both wedding lines",npc);
            }
            StardewCraft.LOGGER.info("[FARMER-WEDDING] PASS offline deferral, two ordered casts, actual wedding date at entry, disconnect, both gates, independent home returns, Maru marriage at dawn, cabin identity, mixed queue and reload; Maru porch position/facing, both greeting packets, Lewis, 11:00 dialogue, 13:00 cabin route and 22:00 bed; twelve spouse actors and Lewis spoke through interaction");
        } finally {
            for (var viewer : people) {
                ServerCutsceneTracker.onDisconnect(viewer);
                online.remove(viewer);
                lookup.remove(viewer.getUUID());
                NpcFriendshipDataManager.get(level).clearPlayer(viewer.getUUID());
                farms.deleteFarm(viewer.getUUID());
                var pair = pairs.commitment(viewer.getUUID());
                if (pair != null) pairs.divorce(pair.proposer(), pair.recipient());
            }
            server.getWorldData().overworldData().setGameTime(gameTime);
            clock.setCurrentYear(year); clock.setCurrentSeason(season); clock.setCurrentDay(day); clock.setCurrentTime(time);
        }
        h.succeed();
    }

    private static void talk(GameTestHelper h, ServerPlayer viewer, com.stardew.craft.entity.npc.StardewNpcEntity actor,
                             List<String> spoken, String expected) {
        var level = viewer.serverLevel();
        spoken.clear();
        actor.mobInteract(viewer,net.minecraft.world.InteractionHand.MAIN_HAND);
        for (int i=0; spoken.isEmpty() && i<60; i++) {
            viewer.server.getWorldData().overworldData().setGameTime(level.getGameTime()+1);
            level.tickNonPassenger(actor);
        }
        h.assertTrue(spoken.equals(List.of(actor.getNpcId() + "/" + expected)),
                actor.getNpcId() + " expected " + expected + ", delivered " + spoken);
        NpcInteractionService.handleDialogueClosed(viewer,actor.getNpcId());
    }

    private static void wake(ServerPlayer player, WakeUpEventQueueData queue) {
        queue.enqueueUnique(player.getUUID(), EVENT);
        PlayerWokeUpPayload.handle(new PlayerWokeUpPayload(), MarriageRecoveryGameTests.context(player));
    }

    static void enterPlaza(ServerPlayer viewer, WeddingPlaybackPayload playback) {
        var script = EventRegistry.getById(EVENT).rawCommands();
        for (int i = 0; i < script.size(); i++) {
            var step = script.get(i);
            if (!"scene_location".equals(step.get("cmd").getAsString())) continue;
            String position = step.get("x").getAsDouble() + "," + step.get("y").getAsDouble() + "," + step.get("z").getAsDouble();
            CutsceneServerActionPayload.handle(new CutsceneServerActionPayload(EVENT, playback.sessionId(), i, "scene_location", position),
                    MarriageRecoveryGameTests.context(viewer));
            return;
        }
    }

    static void finish(GameTestHelper h, List<ServerPlayer> viewers, Map<UUID,WeddingPlaybackPayload> sessions) {
        var script = EventRegistry.getById(EVENT).rawCommands();
        int gates = 0;
        for (int i = 0; i < script.size(); i++) {
            var step = script.get(i);
            if (!"wait_for_other_players".equals(step.get("cmd").getAsString())) continue;
            gates++;
            for (var viewer : viewers) {
                long session = sessions.get(viewer.getUUID()).sessionId();
                h.assertTrue(!ServerCutsceneTracker.authorizeCompletion(viewer,session,EVENT), "Cannot finish before wedding gate " + gates);
                CutsceneServerActionPayload.handle(new CutsceneServerActionPayload(EVENT,session,i,"festival_ready",step.get("gate").getAsString()),
                        MarriageRecoveryGameTests.context(viewer));
            }
        }
        h.assertTrue(gates == 2, "Wedding kiss and exit gates");
        for (var viewer : viewers) {
            long session = sessions.get(viewer.getUUID()).sessionId();
            h.assertTrue(ServerCutsceneTracker.authorizeCompletion(viewer,session,EVENT), "Remaining viewers can complete after both gates");
            MarkEventSeenPayload.handle(new MarkEventSeenPayload(EVENT,session), MarriageRecoveryGameTests.context(viewer));
        }
    }
}
