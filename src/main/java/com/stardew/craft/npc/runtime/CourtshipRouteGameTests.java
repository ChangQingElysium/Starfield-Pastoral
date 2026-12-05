package com.stardew.craft.npc.runtime;

import com.stardew.craft.farm.FarmhouseExteriorGameTests;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.cutscene.network.PlayerWokeUpPayload;
import com.stardew.craft.cutscene.network.WeddingPlaybackPayload;
import com.stardew.craft.cutscene.server.WeddingProcession;
import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.entity.npc.StardewNpcEntity;
import com.stardew.craft.farm.*;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.mining.StructureLoader;
import com.stardew.craft.network.payload.OpenShopScreenPayload;
import com.stardew.craft.network.payload.ShopPurchasePayload;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.player.PlayerStardewDataAPI;
import com.stardew.craft.time.StardewTimeManager;
import com.stardew.craft.weather.WeatherManager;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import com.stardew.craft.port.net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("stardewcraft_farmhouse_exterior")
@PrefixGameTestTemplate(false)
public final class CourtshipRouteGameTests {
    private static final BlockPos BRIDGE = new BlockPos(91,59,106);
    private static final BlockPos COUNTER = new BlockPos(22,37,-21);

    @GameTest(batch="courtship_calendar",templateNamespace="stardewcraft_farmhouse_exterior",template="empty",timeoutTicks=3000)
    public static void bouquetToWeddingAtTheMainFarmhouse(GameTestHelper h) {
        var level = h.getLevel().getServer().getLevel(ModDimensions.STARDEW_VALLEY);
        var farms = FarmInstanceRegistry.get(level.getServer());
        var farm = farms.createFarm(UUID.randomUUID(), "Bride", "Summer courtship", FarmType.STANDARD);
        var chunks = new HashSet<>(Set.of(new ChunkPos(COUNTER), new ChunkPos(BRIDGE), new ChunkPos(OldMariner.STAND)));
        ChunkPos.rangeClosed(new ChunkPos(FarmhouseInterior.position(farm,-15,0,-20)),
                new ChunkPos(FarmhouseInterior.position(farm,61,0,29))).forEach(chunks::add);
        var clock = StardewTimeManager.get();
        int year = clock.getCurrentYear(), season = clock.getCurrentSeason(), date = clock.getCurrentDay(), time = clock.getCurrentTime();
        String weather = WeatherManager.getCurrentWeather(level);
        clock.setCurrentYear(2); clock.setCurrentSeason(1); clock.setCurrentDay(9); clock.setCurrentTime(600);
        WeatherManager.setWeather(level,"Rain");
        h.startSequence().thenWaitUntil(() -> {
            FarmhouseExteriorGameTests.awaitChunkWork(h, FarmhouseRenovation.prepareSite(level,chunks),"Shore, shop and farmhouse chunks ready");
            h.assertTrue(!level.getEntitiesOfClass(OldMariner.class,new AABB(OldMariner.STAND).inflate(2)).isEmpty(),"Rainy visitor arrived");
        }).thenExecute(() -> {
            try {
                followRoute(h,level,farm);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            } finally {
                farms.deleteFarm(farm.getOwnerUUID());
                clock.setCurrentYear(year); clock.setCurrentSeason(season); clock.setCurrentDay(date); clock.setCurrentTime(time);
                WeatherManager.setWeather(level,weather);
            }
        }).thenSucceed();
    }

    @SuppressWarnings("unchecked")
    private static void followRoute(GameTestHelper h, ServerLevel level, FarmInstance farm) throws ReflectiveOperationException {
        var id = farm.getOwnerUUID();
        var messages = new ArrayList<CustomPacketPayload>();
        var guestMessages = new ArrayList<CustomPacketPayload>();
        var owner = MarriageHouseholdGameTests.recordingPlayer(level,id,"Bride",messages::add);
        var guest = MarriageHouseholdGameTests.recordingPlayer(level,UUID.randomUUID(),"Guest",guestMessages::add);
        var friends = NpcFriendshipDataManager.get(level);
        var state = friends.getOrCreate(id,"alex");
        var homes = FarmhouseUpgrades.get(level.getServer());
        var clock = StardewTimeManager.get();
        var log = Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS,Direction.Axis.X);
        var previousDeck = level.getBlockState(BRIDGE);
        var previousGap = level.getBlockState(BRIDGE.east());
        var players = level.getServer().getPlayerList();
        var idsField = PlayerList.class.getDeclaredField("playersByUUID"); idsField.setAccessible(true);
        var listField = PlayerList.class.getDeclaredField("players"); listField.setAccessible(true);
        var ids = (Map<UUID,ServerPlayer>)idsField.get(players);
        var online = (List<ServerPlayer>)listField.get(players);
        try {
            h.assertTrue(StructureLoader.loadAndPlaceFarmSchematicWithResult(level,farm.getFarmLayout().schematic(),farm.getOrigin()),"Generated standard farm");
            farm.markInitialized();
            h.assertTrue(FarmInstanceRegistry.get(level.getServer()).addMember(id,guest.getUUID()),"Second player joins the same farm");
            h.assertTrue(FarmhouseInterior.prepare(level,farm),"Starter house");
            PlayerStardewDataAPI.setMoney(owner,15200);
            Item wood = ModItems.WOOD_NORMAL.get();
            for (int i=0; i<7; i++) owner.getInventory().add(new ItemStack(wood,64));
            owner.getInventory().add(new ItemStack(wood,2));
            h.assertTrue(homes.purchase(owner,FarmhouseUpgrades.Offer.KITCHEN)==FarmhouseUpgrades.PurchaseResult.ACCEPTED,"Robin's kitchen order");
            clock.setCurrentDay(12);
            FarmhouseUpgrades.finishDueOrders(level);
            h.assertTrue(homes.tier(farm.getInstanceId())==1 && PlayerStardewDataAPI.getMoney(owner)==5200,"Upgraded home and paid carpenter");

            owner.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(COUNTER));
            state.addPoints(2000,2249);
            var pierre = actor(level,"pierre",COUNTER.north(2));
            pierre.mobInteract(owner,InteractionHand.MAIN_HAND);
            var shop = messages.stream().filter(OpenShopScreenPayload.class::isInstance).map(OpenShopScreenPayload.class::cast)
                    .filter(open -> open.shopId().equals("SeedShop")).findFirst().orElseThrow(() -> new IllegalStateException("Pierre's shop did not open"));
            h.assertTrue(shop.items().stream().anyMatch(row -> row.itemId().equals("stardewcraft:bouquet") && row.price()==200),"Flower available for 200g");
            ShopPurchasePayload.handle(new ShopPurchasePayload("SeedShop",-1,"stardewcraft:bouquet",1),MarriageRecoveryGameTests.context(owner));
            com.stardew.craft.network.payload.ShopPickupPayload.handle(new com.stardew.craft.network.payload.ShopPickupPayload("stardewcraft:bouquet",1,0),MarriageRecoveryGameTests.context(owner));
            var alex = actor(level,"alex",COUNTER.south(8));
            owner.setPos(alex.position());
            hold(owner,ModItems.BOUQUET.get());
            give(h,owner,alex,messages);
            h.assertTrue(state.isDating() && state.points()==2025 && owner.getInventory().countItem(ModItems.BOUQUET.get())==0
                    && PlayerStardewDataAPI.getMoney(owner)==5000,"Bought bouquet starts dating");
            NpcInteractionService.handleDialogueClosed(owner,"alex");
            clock.setCurrentDay(13);
            var breakfast = BuiltInRegistries.ITEM.get(new ResourceLocation("stardewcraft:complete_breakfast"));
            owner.getInventory().add(new ItemStack(breakfast)); hold(owner,breakfast);
            give(h,owner,alex,messages);
            int birthdayPoints = state.points();
            h.assertTrue(birthdayPoints==2665 && owner.getInventory().countItem(breakfast)==0,"His birthday gift reaches ten hearts: "+state.points());
            NpcInteractionService.handleDialogueClosed(owner,"alex");

            level.setBlockAndUpdate(BRIDGE,log); level.setBlockAndUpdate(BRIDGE.east(),log);
            owner.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(BRIDGE.above())); guest.setPos(owner.position());
            for (int i=0; i<4; i++) owner.getInventory().add(new ItemStack(wood,64));
            owner.getInventory().add(new ItemStack(wood,44));
            var hit = new BlockHitResult(BRIDGE.getCenter(),Direction.UP,BRIDGE,false);
            MinecraftForge.EVENT_BUS.post(new PlayerInteractEvent.RightClickBlock(owner,InteractionHand.MAIN_HAND,BRIDGE,hit));
            answer(messages,owner,false);
            h.assertTrue(EastBeachBridge.repaired(owner) && !EastBeachBridge.repaired(guest) && owner.getInventory().countItem(wood)==0,"300 wood repairs only the buyer's bridge");
            h.assertTrue(EastBeachBridge.view(owner,BRIDGE.east(),log).equals(log)
                    && EastBeachBridge.view(guest,BRIDGE.east(),log).is(Blocks.WATER),"Individual bridge decks");
            var boundary = new BlockPos(92,62,106);
            h.assertTrue(TidepoolShore.blocksMovement(guest,boundary) && !TidepoolShore.blocksMovement(owner,boundary),"Individual shore collision");

            var mariner = com.stardew.craft.port.PortJava.getFirst(level.getEntitiesOfClass(OldMariner.class,new AABB(OldMariner.STAND).inflate(2)));
            owner.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(OldMariner.STAND.south()));
            guest.setPos(owner.position());
            mariner.mobInteract(guest,InteractionHand.MAIN_HAND);
            h.assertTrue(guestMessages.stream().noneMatch(BeachOffer.Question.class::isInstance),"Unrepaired visitor cannot buy");
            mariner.mobInteract(owner,InteractionHand.MAIN_HAND);
            answer(messages,owner,true);
            hold(owner,ModItems.MERMAIDS_PENDANT.get());
            owner.setPos(alex.position());
            give(h,owner,alex,messages);
            h.assertTrue(PlayerStardewDataAPI.getMoney(owner)==0 && owner.getInventory().countItem(ModItems.MERMAIDS_PENDANT.get())==0
                    && state.weddingDay()==clock.getAbsoluteDay()+3 && !state.isMarried(),"Paid pendant consumed for three-day engagement");
            NpcInteractionService.handleDialogueClosed(owner,"alex");
            int wedding = state.weddingDay();
            for (int date=14; date<=16; date++) {
                clock.setCurrentDay(date); clock.setCurrentTime(360);
                NpcMarriage.prepareNpcWeddingMorning(owner);
                h.assertTrue(state.isMarried()==(clock.getAbsoluteDay()==wedding),"Marriage occurs on the due morning only");
            }
            var people = List.of(owner,guest);
            for (var person : people) { ids.put(person.getUUID(),person); online.add(person); }
            PlayerWokeUpPayload.handle(new PlayerWokeUpPayload(),MarriageRecoveryGameTests.context(owner));
            WeddingProcession.tick(new ServerTickEvent.Post(() -> true,level.getServer()));
            var sessions = new HashMap<UUID,WeddingPlaybackPayload>();
            for (var person : people) {
                var events = person == owner ? messages : guestMessages;
                var ceremony = events.stream().filter(WeddingPlaybackPayload.class::isInstance).map(WeddingPlaybackPayload.class::cast).findFirst().orElseThrow(() -> new IllegalStateException("No wedding playback for "+person.getGameProfile().getName()+"; received "+events.stream().map(e -> e.type().id()).toList()));
                h.assertTrue(ceremony.cast().spouse().equals("alex"),"Correct spouse for both viewers");
                sessions.put(person.getUUID(),ceremony);
                FarmerWeddingGameTests.enterPlaza(person,ceremony);
            }
            FarmerWeddingGameTests.finish(h,people,sessions);
            var home = SpouseResidence.of(level,"alex");
            h.assertTrue(home!=null && home.id().equals(farm.getInstanceId()) && home.cabin()==null
                    && NpcSpawnManager.getTrackedNpc(level,"alex").blockPosition().equals(home.porchStandingSpot()),"Alex returned to the main farmhouse");
            StardewCraft.LOGGER.info("[COURTSHIP] Summer 12 Pierre bouquet 200g, Summer 13 birthday breakfast {} points, 300 wood personal bridge, 5000g rainy pendant, summer 16 two-viewer wedding and main farmhouse return",birthdayPoints);
        } finally {
            for (var person : List.of(owner,guest)) {
                ids.remove(person.getUUID()); online.remove(person);
                friends.clearPlayer(person.getUUID());
                PlayerDataManager.get().removePlayerData(person.getUUID());
            }
            level.setBlockAndUpdate(BRIDGE,previousDeck); level.setBlockAndUpdate(BRIDGE.east(),previousGap);
        }
    }

    private static StardewNpcEntity actor(ServerLevel level,String id,BlockPos pos) {
        var npc = NpcSpawnManager.getTrackedNpc(level,id);
        if (npc!=null) return npc;
        npc = ModEntities.STARDEW_NPC.get().create(level);
        npc.setNpcId(id); npc.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(pos)); level.addFreshEntity(npc);
        return npc;
    }

    private static void give(GameTestHelper h,ServerPlayer player,StardewNpcEntity npc,List<CustomPacketPayload> messages) {
        messages.clear();
        player.setPos(npc.position().add(0,0,1));
        npc.mobInteract(player,InteractionHand.MAIN_HAND);
        // The active gift preference may accept the gift in the initial right-click.
        if (player.getMainHandItem().isEmpty()) return;
        for (int i=0; i<65 && messages.stream().noneMatch(com.stardew.craft.network.payload.OpenGiftConfirmPayload.class::isInstance); i++) {
            player.server.getWorldData().overworldData().setGameTime(player.serverLevel().getGameTime()+1);
            player.serverLevel().tickNonPassenger(npc);
        }
        h.assertTrue(messages.stream().anyMatch(com.stardew.craft.network.payload.OpenGiftConfirmPayload.class::isInstance),
                "Missing gift confirmation for "+player.getMainHandItem()+"; received "+messages.stream().map(m -> m.type().id()).toList());
        com.stardew.craft.network.payload.ConfirmGiftPayload.handle(new com.stardew.craft.network.payload.ConfirmGiftPayload(npc.getNpcId(),true),
                MarriageRecoveryGameTests.context(player));
    }

    private static void answer(List<CustomPacketPayload> messages,ServerPlayer player,boolean purchase) {
        var prompt = messages.stream().filter(BeachOffer.Question.class::isInstance).map(BeachOffer.Question.class::cast)
                .filter(question -> question.pendant()==purchase).findFirst().orElseThrow();
        BeachOffer.accept(player,prompt.token());
    }

    private static void hold(ServerPlayer player,Item item) {
        for (int slot=0; slot<9; slot++) {
            if (player.getInventory().getItem(slot).is(item)) { player.getInventory().selected=slot; return; }
        }
        throw new IllegalStateException("Expected the received item in the hotbar: "+item);
    }
}
