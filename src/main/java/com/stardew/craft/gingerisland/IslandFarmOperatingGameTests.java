package com.stardew.craft.gingerisland;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.authlib.GameProfile;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.block.utility.FarmComputerReport;
import com.stardew.craft.block.utility.SprinklerBlock;
import com.stardew.craft.block.utility.SprinklerTier;
import com.stardew.craft.blockentity.BeeHouseBlockEntity;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.cutscene.network.TriggerEventPayload;
import com.stardew.craft.cutscene.server.ServerCutsceneTracker;
import com.stardew.craft.quest.QuestManager;
import com.stardew.craft.entity.monster.GreenSlimeEntity;
import com.stardew.craft.event.FarmAreaProtectionEvents;
import com.stardew.craft.event.WildTreeShakeEvents;
import com.stardew.craft.farm.FarmDailyProcessHelper;
import com.stardew.craft.farm.FarmInstanceRegistry;
import com.stardew.craft.farm.FarmType;
import com.stardew.craft.fishpond.service.FishPondQualifiedItemService;
import com.stardew.craft.interior.InteriorRegionRegistry;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.manager.ArtifactDropService;
import com.stardew.craft.manager.ArtifactSpotDigService;
import com.stardew.craft.manager.ArtifactSpotSpawnService;
import com.stardew.craft.manager.CropGrowthManager;
import com.stardew.craft.mastery.effect.TreasureTotemService;
import com.stardew.craft.mining.GoldenWalnutData;
import com.stardew.craft.monster.MonsterFactory;
import com.stardew.craft.network.payload.OpenMailPayload;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.player.PlayerStardewDataAPI;
import com.stardew.craft.shop.GeodeLootService;
import com.stardew.craft.shop.ShopRegistry;
import com.stardew.craft.network.payload.ShopPurchasePayload;
import com.stardew.craft.network.payload.ShopPickupPayload;
import com.stardew.craft.port.net.neoforged.neoforge.network.handling.IPayloadContext;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.registries.BuiltInRegistries;
import com.stardew.craft.time.StardewTimeManager;
import com.stardew.craft.util.StardewDeterministicRandom;
import com.stardew.craft.warp.ObeliskWarpService;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import com.stardew.craft.port.net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.server.level.ServerLevel;
import com.stardew.craft.port.net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import com.stardew.craft.port.PortBlockInteraction;

@GameTestHolder("stardewcraft_west_farm")
@PrefixGameTestTemplate(false)
public final class IslandFarmOperatingGameTests {
    private static final class Farmer extends FakePlayer {
        UUID offer;
        TriggerEventPayload scene;
        boolean openedMail;
        boolean openedTrader;
        @Override public void teleportTo(ServerLevel target, double x, double y, double z, float yaw, float pitch) {
            setServerLevel(target);
            setPos(x,y,z);
        }
        Farmer(ServerLevel level, String name) {
            super(level, new GameProfile(UUID.randomUUID(), name));
            connection = new ServerGamePacketListenerImpl(level.getServer(), new Connection(PacketFlow.SERVERBOUND),
                    this) {
                @Override public void send(Packet<?> packet) {
                    if (ClientboundCustomPayloadPacket.unwrap(packet) instanceof ClientboundCustomPayloadPacket custom && custom.payload() instanceof TriggerEventPayload story) scene = story;
                    if (ClientboundCustomPayloadPacket.unwrap(packet) instanceof ClientboundCustomPayloadPacket custom
                            && custom.payload() instanceof WillyDockNetwork.Offer question) offer = question.nonce();
                    if (ClientboundCustomPayloadPacket.unwrap(packet) instanceof ClientboundCustomPayloadPacket custom
                            && custom.payload() instanceof com.stardew.craft.network.payload.OpenShopScreenPayload shop
                            && IslandTraderBlock.isShop(shop.shopId())) openedTrader = true;
                    if (ClientboundCustomPayloadPacket.unwrap(packet) instanceof ClientboundCustomPayloadPacket custom
                            && custom.payload() instanceof OpenMailPayload) openedMail = true;
                }
            };
        }
        void click(BlockPos pos) {
            setPos(pos.getX() + .5, pos.getY(), pos.getZ() + 1.5);
            var hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.SOUTH, pos, false);
            IslandParrotWorks.use(new PlayerInteractEvent.RightClickBlock(this, InteractionHand.MAIN_HAND, pos, hit));
        }
    }

    // Runs in a dedicated disposable GameTest world at the builder coordinates.
    @GameTestGenerator
    public static List<TestFunction> westFarmFixture() {
        if (!Boolean.getBoolean("stardewcraft.westFarmFixture")) return List.of();
        net.minecraft.gametest.framework.GlobalTestReporter.replaceWith(new net.minecraft.gametest.framework.LogTestReporter() {
            @Override public void onTestSuccess(net.minecraft.gametest.framework.GameTestInfo result) {
                if (result.getTestName().equals("leomeetsthefarm")) StardewCraft.LOGGER.info("[Leo meeting] PASS");
                if (result.getTestName().equals("treenutanddailyhints")) StardewCraft.LOGGER.info("[Leo tree and hints] PASS");
                if (result.getTestName().equals("fourrainbirds")) StardewCraft.LOGGER.info("[Rain bird shrine] PASS");
                if (result.getTestName().equals("thepirateswife")) StardewCraft.LOGGER.info("[Birdie shore] PASS");
                if (result.getTestName().equals("westcrystalchamber"))
                    StardewCraft.LOGGER.info("[West crystal chamber] PASS");
                if (result.getTestName().equals("westhiddenwalnuts"))
                    StardewCraft.LOGGER.info("[West hidden walnuts] PASS");
                if (result.getTestName().equals("enterthecaptainscabin"))
                    StardewCraft.LOGGER.info("[Captain Room fixture] PASS");
                if (result.getTestName().equals("fourholesonthebeach"))
                    StardewCraft.LOGGER.info("[Sand Duggy fixture] PASS");
                if (result.getTestName().equals("fieldmailboxandreturnobelisk")) {
                    StardewCraft.LOGGER.info("[West farm fixture] PASS: field, rain, winter honey, computer, west shore, wild ginger, tiger grove, natural artifact spots, treasure totem, coconut cracking and barter, shared upgrades, personal mail and guest return");
                }
            }
        });
        return List.of(new TestFunction("west_farm", "fieldmailboxandreturnobelisk", "stardewcraft_west_farm:empty",
                850, 0, true, IslandFarmOperatingGameTests::fieldMailboxAndReturnObelisk),
                new TestFunction("west_farm", "fourholesonthebeach", "stardewcraft_west_farm:empty",
                        180, 0, true, IslandFarmOperatingGameTests::fourHolesOnTheBeach),
                new TestFunction("west_farm", "islandshoreresources", "stardewcraft_west_farm:empty",
                        240, 0, true, IslandFarmOperatingGameTests::islandShoreResources),
                new TestFunction("west_farm", "islandshorefishing", "stardewcraft_west_farm:empty",
                        240, 0, true, IslandFarmOperatingGameTests::islandShoreFishing),
                new TestFunction("west_farm", "enterthecaptainscabin", "stardewcraft_west_farm:empty",
                        180, 0, true, IslandFarmOperatingGameTests::enterTheCaptainsCabin),
                new TestFunction("east_grove", "leomeetsthefarm", "stardewcraft_west_farm:empty",
                        240, 0, true, IslandFarmOperatingGameTests::leoMeetsTheFarm),
                new TestFunction("east_grove", "treenutanddailyhints", "stardewcraft_west_farm:empty",
                        240, 0, true, IslandFarmOperatingGameTests::treeNutAndDailyHints),
                new TestFunction("east_grove", "fourrainbirds", "stardewcraft_west_farm:empty",
                        180, 0, true, IslandFarmOperatingGameTests::fourRainBirds),
                new TestFunction("west_farm", "thepirateswife", "stardewcraft_west_farm:empty",
                        220, 0, true, IslandFarmOperatingGameTests::thePiratesWife),
                new TestFunction("west_farm", "westcrystalchamber", "stardewcraft_west_farm:empty",
                        1400, 0, true, IslandFarmOperatingGameTests::westCrystalChamber),
                new TestFunction("west_farm", "westhiddenwalnuts", "stardewcraft_west_farm:empty",
                        240, 0, true, IslandFarmOperatingGameTests::westHiddenWalnuts));
    }

    private static void leoMeetsTheFarm(GameTestHelper h) {
        var server = h.getLevel().getServer();
        var level = server.getLevel(ModDimensions.STARDEW_VALLEY);
        var host = new Farmer(level,"LeoHost");
        var mate = new Farmer(level,"LeoMate");
        var visitor = new Farmer(level,"LeoVisitor");
        var farms = FarmInstanceRegistry.get(server);
        var farm = farms.createFarm(host.getUUID(),"Explorer","Leo",FarmType.STANDARD);
        h.assertTrue(farms.addMember(host.getUUID(),mate.getUUID()),"Cannot join farm");
        var clock = StardewTimeManager.get();
        int savedDay = clock.getCurrentDay(), savedMinutes = clock.getCurrentTime();
        String savedWeather = com.stardew.craft.weather.WeatherManager.getCurrentWeather(level);
        clock.setCurrentDay(24); // Earlier fixture dates precede this farm's first natural rain.
        WillyDockLanding.recordArrival(host,new GingerIslandArrivalService.Destination(level.dimension().location(),
                WillyDockLanding.FEET,farm.getInstanceId(),WillyDockLanding.ID,GingerIslandArrivalService.ArrivalKind.BOAT));
        var data = GoldenWalnutData.get(server,farm.getInstanceId());
        var chunk = new ChunkPos(HutFirstParrot.PERCH);
        boolean forced = level.setChunkForced(chunk.x,chunk.z,true);
        var seq = h.startSequence();
        seq.thenWaitUntil(() -> h.assertTrue(level.isPositionEntityTicking(HutFirstParrot.PERCH),"Loading hut"));
        seq.thenExecute(() -> {
            for (var farmer : List.of(host,mate,visitor)) farmer.setPos(229.5,48.0625,1825.5);
            data.discover(9);
            HutFirstParrot.finishResponse(mate,HutFirstParrot.MEETING);
            h.assertTrue(!HutFirstParrot.leoLivesOnIsland(level),"Nine walnuts recruited Leo");
            data.discover(1);
            data.spend(data.balance());
            HutFirstParrot.finishResponse(visitor,HutFirstParrot.MEETING);
            h.assertTrue(!HutFirstParrot.leoLivesOnIsland(level),"Visitor recruited Leo");
            HutFirstParrot.finishResponse(mate,HutFirstParrot.MEETING);
            h.assertTrue(HutFirstParrot.leoLivesOnIsland(level) && data.balance()==0
                    && PlayerDataManager.getPlayerData(host).hasMailFlag("addedParrotBoy")
                    && PlayerDataManager.getPlayerData(mate).hasMailFlag("addedParrotBoy")
                    && !PlayerDataManager.getPlayerData(visitor).hasMailFlag("addedParrotBoy"),"Recruitment scope or spent walnut gate");
            h.assertTrue(mate.position().distanceToSqr(Vec3.atCenterOf(LeoTreehouseDoor.OUTSIDE.south())) < 1,"Meeting must exit to tree platform");
            try {
                var id = farm.getInstanceId();
                clock.setCurrentDay(1);
                com.stardew.craft.weather.WeatherManager.setWeather(level, "Rain");
                assertLeoStop(h, level, 12, "spring", "south_path");
                clock.setCurrentDay(2);
                assertLeoStop(h, level, 17, "Tue", "north_clearing");
                clock.setCurrentDay(7);
                assertLeoStop(h, level, 10, "Sun", "shrine");
                clock.setCurrentDay(6);
                IslandWeather.rainTomorrow(level, id);
                clock.setCurrentDay(7);
                com.stardew.craft.weather.WeatherManager.setWeather(level, "Sun");
                assertLeoStop(h, level, 14, "rain", "mats");
                assertLeoStop(h, level, 21, "rain", "nest");
                var activity = com.stardew.craft.npc.data.NpcActivityCatalog.find("leo", "leo_sleep");
                h.assertTrue(activity != null && activity.playClip().equals("animation.leo.sleep"), "Missing nest pose");
            } finally {
                com.stardew.craft.weather.WeatherManager.setWeather(level, savedWeather);
                clock.setCurrentDay(savedDay);
                clock.setCurrentTime(savedMinutes);
            }
            if (forced) level.setChunkForced(chunk.x,chunk.z,false);
            for (var farmer : List.of(host,mate,visitor)) farmer.discard();
        }).thenSucceed();
    }

    private static void assertLeoStop(GameTestHelper helper, ServerLevel level, int hour, String plan, String stop) {
        StardewTimeManager.get().setCurrentTime(hour * 60);
        com.stardew.craft.npc.runtime.NpcScheduleRuntimeService.tick(level);
        var state = com.stardew.craft.npc.runtime.NpcRuntimeDataManager.get(level).states().get("leo");
        helper.assertTrue(state != null && state.activeScheduleKey().equals(plan)
                && state.namedPointId().equals("leo_island_" + stop), "Expected Leo at " + plan + "/" + stop);
    }

    private static void treeNutAndDailyHints(GameTestHelper h) {
        var server = h.getLevel().getServer();
        var level = server.getLevel(ModDimensions.STARDEW_VALLEY);
        var owner = new Farmer(level,"HutOwner");
        var mate = new Farmer(level,"HutMate");
        var guest = new Farmer(level,"HutGuest");
        var farms = FarmInstanceRegistry.get(server);
        var farm = farms.createFarm(owner.getUUID(),"Explorer","Hut",FarmType.STANDARD);
        h.assertTrue(farms.addMember(owner.getUUID(),mate.getUUID()),"Cannot add second member");
        WillyDockLanding.recordArrival(owner,new GingerIslandArrivalService.Destination(level.dimension().location(),
                WillyDockLanding.FEET,farm.getInstanceId(),WillyDockLanding.ID,GingerIslandArrivalService.ArrivalKind.BOAT));
        var root = HutWalnutTree.ROOT;
        var chunk = new ChunkPos(root);
        boolean forced = level.setChunkForced(chunk.x,chunk.z,true);
        var data = GoldenWalnutData.get(server,farm.getInstanceId());
        var all = new HutNutHints.Progress(true,true,true,true,true,true,true,false,false);
        var locked = new HutNutHints.Progress(false,false,false,false,false,false,false,false,false);
        var bag = new GoldenWalnutData();
        var full = HutNutHints.survey(bag,all);
        h.assertTrue(full.missing() == 130 && full.hints().size() == 23 && HutNutHints.survey(bag,locked).missing() == 130,
                "Fresh walnut totals or clue count disagree: " + full);
        h.assertTrue(HutNutHints.survey(bag,locked).hints().stream().noneMatch(v -> v.name().equals("WestHidden")
                || v.name().equals("Gourmand") || v.name().equals("StardropPool")), "Leaked locked area clues");
        bag.rememberParrotHint(42,"VolcanoMining");
        bag.reserveVolcanoDrop();
        var saved = GoldenWalnutData.load(bag.save(new net.minecraft.nbt.CompoundTag()),level.registryAccess());
        h.assertTrue(HutNutHints.select(saved,all,17,42).equals(new HutNutHints.Hint("VolcanoMining",4)), "Lost today's category or count");
        for (int i=0; i<4; i++) saved.reserveVolcanoDrop();
        h.assertTrue(HutNutHints.select(saved,all,17,42).equals(HutNutHints.QUIET)
                && !HutNutHints.select(saved,all,17,43).equals(HutNutHints.QUIET), "Invalidated clue rerolled early or stayed quiet tomorrow");
        for (var p : List.of(owner,mate,guest)) p.setPos(231.5,48,1824.5);
        var sequence = h.startSequence();
        sequence.thenWaitUntil(() -> h.assertTrue(level.isPositionEntityTicking(root),"Loading treehouse"));
        sequence.thenExecute(() -> {
            HutWalnutTree.fit(level);
            h.assertTrue(HutWalnutTree.present(level),"Hut plant was not fitted in the new layout");
            for (var farmer : List.of(guest,owner,mate,owner)) {
                farmer.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(farmer==mate ? ModItems.PICKAXE.get() :
                        farmer==guest ? ModItems.AXE.get() : net.minecraft.world.item.Items.STICK));
                HutWalnutTree.strike(new PlayerInteractEvent.LeftClickBlock(farmer,root,Direction.SOUTH,PlayerInteractEvent.LeftClickBlock.Action.START));
                if (farmer == guest) h.assertTrue(!data.isCollected("TreeNut"),"Visitor released the nut");
                if (farmer == mate) h.assertTrue(data.isCollected("TreeNut"),"Pickaxe failed");
            }
            h.assertTrue(!data.strikeHutTree(level.getGameTime()), "Second player claimed the same tree");
            var reloaded = GoldenWalnutData.load(data.save(new net.minecraft.nbt.CompoundTag()),level.registryAccess());
            h.assertTrue(reloaded.treeHitTick()==data.treeHitTick() && !reloaded.releaseTreeNut(() -> false)
                    && reloaded.releaseTreeNut(() -> true) && !reloaded.releaseTreeNut(() -> true),"Pending award lost or repeated after reload");
        });
        sequence.thenWaitUntil(() -> h.assertTrue(data.treeHitTick()<0,"Tree has not spat the walnut"));
        sequence.thenExecute(() -> {
            var debris = level.getEntitiesOfClass(ItemEntity.class,new AABB(root).inflate(4),e -> e.getItem().is(ModItems.GOLDEN_WALNUT.get()));
            h.assertTrue(debris.size()==1 && WalnutDebris.owner(com.stardew.craft.port.PortJava.getFirst(debris).getItem()).filter(farm.getInstanceId()::equals).isPresent(),
                    "Expected a single farm-owned reward");
            if (forced) level.setChunkForced(chunk.x,chunk.z,false);
            for (var p : List.of(owner,mate,guest)) p.discard();
        }).thenSucceed();
    }

    private static void fourRainBirds(GameTestHelper h) {
        var server = h.getLevel().getServer();
        var level = server.getLevel(ModDimensions.STARDEW_VALLEY);
        var owner = new Farmer(level, "ShrineOwner");
        var mate = new Farmer(level, "ShrineMate");
        var guest = new Farmer(level, "ShrineVisitor");
        var farms = FarmInstanceRegistry.get(server);
        var farm = farms.createFarm(owner.getUUID(), "Explorer", "Shrine", FarmType.STANDARD);
        h.assertTrue(farms.addMember(owner.getUUID(), mate.getUUID()), "Second player not a member");
        WillyDockLanding.recordArrival(owner, new GingerIslandArrivalService.Destination(level.dimension().location(),
                WillyDockLanding.FEET, farm.getInstanceId(), WillyDockLanding.ID, GingerIslandArrivalService.ArrivalKind.BOAT));
        var site = GemBirdShrine.SHRINE;
        var chunk = new ChunkPos(site);
        boolean forced = level.setChunkForced(chunk.x, chunk.z, true);
        var plaza = new AABB(site).inflate(8);
        var nuts = GoldenWalnutData.get(server, farm.getInstanceId());
        h.startSequence().thenWaitUntil(() -> h.assertTrue(level.isPositionEntityTicking(site), "Loading shrine"))
                .thenExecute(() -> {
                    try {
                        var registry = level.registryAccess();
                        var due = new GoldenWalnutData();
                        h.assertTrue(due.finishGemShrine(), "Fresh reward not reserved");
                        int[] spawned = {0};
                        due.flushShrineWalnuts(() -> spawned[0] < 2 && ++spawned[0] > 0);
                        var resumed = GoldenWalnutData.load(due.save(new net.minecraft.nbt.CompoundTag()), registry);
                        resumed.flushShrineWalnuts(() -> ++spawned[0] > 0);
                        h.assertTrue(spawned[0] == 5 && !resumed.finishGemShrine(), "Partial spawn repeated after reload");

                        var gems = GemBirdShrine.combination(server.overworld().getSeed());
                        for (int i = 0; i < 4; i++) {
                            var pos = GemBirdShrine.STANDS.get(i);
                            var be = (com.stardew.craft.blockentity.GingerIslandGemPedestalBlockEntity) level.getBlockEntity(pos);
                            h.assertTrue(be != null, "Missing builder stand " + pos);
                            var item = BuiltInRegistries.ITEM.get(new ResourceLocation("stardewcraft", gems[i].getSerializedName()));
                            var offered = new ItemStack(item, 2);
                            var hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.SOUTH, pos, false);
                            var state = level.getBlockState(pos);
                            PortBlockInteraction.stateUseItemOn(state, offered, level, guest, InteractionHand.MAIN_HAND, hit);
                            h.assertTrue(offered.getCount() == 2 && be.offering().isEmpty(), "Visitor changed the stand");
                            PortBlockInteraction.stateUseItemOn(state, offered, level, i % 2 == 0 ? owner : mate, InteractionHand.MAIN_HAND, hit);
                            h.assertTrue(offered.getCount() == 1, "Member's offering did not cost exactly one");
                        }
                        h.assertTrue(nuts.isCollected(GemBirdShrine.REWARD), "Combination failed");
                        for (var pos : GemBirdShrine.STANDS) {
                            var stack = new ItemStack(ModItems.RUBY.get());
                            PortBlockInteraction.stateUseItemOn(level.getBlockState(pos), stack, level, mate, InteractionHand.MAIN_HAND,
                                    new BlockHitResult(Vec3.atCenterOf(pos), Direction.SOUTH, pos, false));
                            h.assertTrue(stack.getCount() == 1 && GemBirdShrine.locked(level, pos), "Solved stand accepted another item");
                        }
                        GemBirdShrine.evaluate(level);
                        var drops = level.getEntitiesOfClass(ItemEntity.class, plaza, e -> e.getItem().is(ModItems.GOLDEN_WALNUT.get()));
                        h.assertTrue(drops.stream().mapToInt(e -> e.getItem().getCount()).sum() == 5
                                && drops.stream().allMatch(e -> WalnutDebris.owner(e.getItem()).filter(farm.getInstanceId()::equals).isPresent()),
                                "Shared reward duplicated or belonged to another farm");
                    } finally {
                        if (forced) level.setChunkForced(chunk.x, chunk.z, false);
                        for (var farmer : List.of(owner, mate, guest)) farmer.discard();
                    }
                }).thenSucceed();
    }

    private static void thePiratesWife(GameTestHelper h) {
        var server = h.getLevel().getServer();
        var level = server.getLevel(ModDimensions.STARDEW_VALLEY);
        var clock = StardewTimeManager.get();
        int previousYear = clock.getCurrentYear(), previousDay = clock.getCurrentDay(), previousTime = clock.getCurrentTime();
        clock.setCurrentYear(1);
        var unreleased = ModEntities.STARDEW_NPC.get().create(level);
        unreleased.setNpcId("kent");
        h.assertTrue(com.stardew.craft.npc.runtime.NpcSpawnManager.onNpcJoin(level,unreleased),"Kent appeared in year one");
        clock.setCurrentYear(2);
        clock.setCurrentDay(1);
        clock.setCurrentTime(720);
        var owner = new Farmer(level,"BirdieOwner");
        var mate = new Farmer(level,"BirdieMate");
        var guest = new Farmer(level,"BirdieGuest");
        var farms = FarmInstanceRegistry.get(server);
        var farm = farms.createFarm(owner.getUUID(),"Explorer","Birdie",FarmType.STANDARD);
        h.assertTrue(farms.addMember(owner.getUUID(),mate.getUUID()),"Cannot add second farmer");
        PlayerDataManager.getPlayerData(owner).addMailFlag("Island_Turtle");
        WillyDockLanding.recordArrival(owner,new GingerIslandArrivalService.Destination(level.dimension().location(),
                WillyDockLanding.FEET,farm.getInstanceId(),WillyDockLanding.ID,GingerIslandArrivalService.ArrivalKind.BOAT));
        var seat = new BlockPos(79,60,1897);
        var shore = new AABB(seat).inflate(2);
        var chunk = new ChunkPos(seat);
        boolean forced = level.setChunkForced(chunk.x,chunk.z,true);
        var fire = new BlockPos(87,60,1897);
        var fireChunk = new ChunkPos(fire);
        boolean fireForced = level.setChunkForced(fireChunk.x,fireChunk.z,true);
        for (var farmer : List.of(owner,mate,guest)) farmer.setPos(79.9,60,1898);
        h.startSequence().thenWaitUntil(() -> h.assertTrue(level.getEntitiesOfClass(Birdie.class,shore).size()==1,
                "Single fishing actor on a dry west shore")).thenExecute(() -> {
            var birdie = level.getEntitiesOfClass(Birdie.class,shore).get(0);
            h.assertTrue(birdie.blockPosition().equals(seat) && level.getBlockState(seat).is(ModBlocks.STOOL.get()), "Birdie missed the stool");
            birdie.interact(guest,InteractionHand.MAIN_HAND);
            h.assertTrue(guest.scene == null,"Visitor started a member's quest");
            birdie.interact(owner,InteractionHand.MAIN_HAND);
            h.assertTrue(owner.scene!=null && ServerCutsceneTracker.abortSession(owner,owner.scene.sessionId(),Birdie.INTRO),
                    "Cannot abort first visit");
            h.assertTrue(!QuestManager.of(owner).hasQuest("130"),"Abort gave quest");
            // First contact follows the personal story flag even if this farmer already knows the recipe.
            PlayerDataManager.getPlayerData(mate).unlockRecipe("fairy_dust");
            for (var farmer : List.of(owner,mate)) {
                birdie.interact(farmer,InteractionHand.MAIN_HAND);
                finishBirdieScene(h,farmer,Birdie.INTRO);
                h.assertTrue(QuestManager.of(farmer).hasQuest("130")
                                && farmer.getInventory().countItem(ModItems.WAR_MEMENTO.get())==1,"Personal quest and memento");
                // It was delivered into the selected empty hotbar slot by the intro.
                h.assertTrue(farmer.getMainHandItem().is(ModItems.WAR_MEMENTO.get()),"First photo not in empty hand");
                var tokens = List.of(ModItems.WAR_MEMENTO,ModItems.GOURMET_TOMATO_SALT,ModItems.STARDEW_VALLEY_ROSE,
                        ModItems.ADVANCED_TV_REMOTE,ModItems.ARCTIC_SHARD,ModItems.WRIGGLING_WORM,ModItems.PIRATES_LOCKET);
                var who = List.of("kent","gus","sandy","george","wizard","willy");
                for (int i=0; i<who.size(); i++) {
                    var actor = ModEntities.STARDEW_NPC.get().create(level);
                    actor.setNpcId(who.get(i));
                    actor.setPos(81,60,1898);
                    h.assertTrue(level.addFreshEntity(actor),"Town actor "+who.get(i));
                    var hand = InteractionHand.MAIN_HAND;
                    com.stardew.craft.npc.runtime.NpcInteractionService.onInteract(farmer,actor,hand);
                    h.assertTrue(farmer.getMainHandItem().is(tokens.get(i).get()),"Exchange happened before dialogue closed");
                    com.stardew.craft.npc.runtime.NpcInteractionService.handleDialogueClosed(farmer,who.get(i));
                    com.stardew.craft.npc.runtime.NpcInteractionService.handleDialogueClosed(farmer,who.get(i));
                    h.assertTrue(farmer.getMainHandItem().getCount()==1 && farmer.getMainHandItem().is(tokens.get(i+1).get()),"Exchange with "+who.get(i));
                    actor.discard();
                }
                birdie.interact(farmer,InteractionHand.MAIN_HAND);
                finishBirdieScene(h,farmer,Birdie.ENDING);
                h.assertTrue(PlayerDataManager.getPlayerData(farmer).isRecipeUnlocked("fairy_dust")
                                && farmer.getMainHandItem().isEmpty() && QuestManager.of(farmer).isQuestCompleted("130"),
                        "Personal locket, recipe and quest completion");
            }
            var quota = GoldenWalnutData.get(server,farm.getInstanceId());
            var drops = level.getEntitiesOfClass(ItemEntity.class,shore,e -> e.getItem().is(ModItems.GOLDEN_WALNUT.get()));
            h.assertTrue(quota.limitedDrops("Birdie")==5 && drops.stream().mapToInt(e->e.getItem().getCount()).sum()==5,
                    "Two farmers must receive exactly five shared walnuts");
            h.assertTrue(!level.getBlockState(fire).getValue(net.minecraft.world.level.block.CampfireBlock.LIT),"Daytime campfire");
            clock.setCurrentTime(17*60+10);
        }).thenWaitUntil(() -> h.assertTrue(level.getBlockState(fire).getValue(net.minecraft.world.level.block.CampfireBlock.LIT),
                "Campfire did not light after 17:00")).thenExecute(() -> {
            IslandWeather.rainTomorrow(level,farm.getInstanceId());
            clock.setCurrentDay(2);
            clock.setCurrentTime(7*60);
        }).thenWaitUntil(() -> h.assertTrue(level.getEntitiesOfClass(Birdie.class,shore).isEmpty()
                && !level.getBlockState(fire).getValue(net.minecraft.world.level.block.CampfireBlock.LIT),"Rainy morning visibility and fire"))
        .thenExecute(() -> {
            clock.setCurrentYear(previousYear);
            clock.setCurrentDay(previousDay);
            clock.setCurrentTime(previousTime);
            if (fireForced) level.setChunkForced(fireChunk.x,fireChunk.z,false);
            if (forced) level.setChunkForced(chunk.x,chunk.z,false);
        }).thenSucceed();
    }

    private static void finishBirdieScene(GameTestHelper h, Farmer farmer, String event) {
        h.assertTrue(farmer.scene!=null && farmer.scene.eventId().equals(event)
                        && ServerCutsceneTracker.authorizeCompletion(farmer,farmer.scene.sessionId(),event),"Expected "+event);
        ServerCutsceneTracker.clear(farmer);
        Birdie.finish(farmer,event);
        farmer.scene=null;
    }

    private static void westCrystalChamber(GameTestHelper h) {
        var server = h.getLevel().getServer();
        var level = server.getLevel(ModDimensions.STARDEW_VALLEY);
        var owner = new Farmer(level, "CrystalFarmer");
        var guest = new Farmer(level, "CrystalGuest");
        var farm = FarmInstanceRegistry.get(server).createFarm(owner.getUUID(), "Explorer", "Crystals", FarmType.STANDARD);
        WillyDockLanding.recordArrival(owner, new GingerIslandArrivalService.Destination(level.dimension().location(),
                WillyDockLanding.FEET, farm.getInstanceId(), WillyDockLanding.ID, GingerIslandArrivalService.ArrivalKind.BOAT));
        var pos = WestCrystalCave.STATUE;
        var chunk = new ChunkPos(pos);
        boolean forced = level.setChunkForced(chunk.x, chunk.z, true);
        level.getChunkAt(pos);
        var rear = new BlockPos(116, 62, 1832);
        var corner = new BlockPos(124, 62, 1833);
        var baseline = level.getBlockState(rear);
        level.setBlock(rear, Blocks.DIAMOND_BLOCK.defaultBlockState(), 2);
        WestCrystalCave.fitWalls(level);
        h.assertTrue(level.getBlockState(corner).is(ModBlocks.MINE_EARTH_DARK_WALL.get()), "Partial wall fit over player edit");
        level.setBlock(rear, baseline, 2);
        WestCrystalCave.fitWalls(level);
        h.assertTrue(level.getBlockState(rear).is(ModBlocks.MINE_LAVA_WALL.get())
                && level.getBlockState(corner).is(ModBlocks.MINE_EARTH_WALL.get()), "Missing colored wall outcrops");
        var hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.SOUTH, pos, false);
        var data = GoldenWalnutData.get(server, farm.getInstanceId());
        h.startSequence().thenWaitUntil(() -> h.assertTrue(level.isPositionEntityTicking(pos), "Loading chamber"))
                .thenExecute(() -> {
                    h.assertTrue(level.getBlockEntity(pos) instanceof com.stardew.craft.blockentity.CrystalCaveBlockEntity,
                            "Missing statue from actual map");
                    var statue = level.getBlockState(pos);
                    h.assertTrue(!PortBlockInteraction.stateUseWithoutItem(statue, level, owner, hit).consumesAction(), "Closed west started puzzle");
                    PlayerDataManager.getPlayerData(owner).addMailFlag("Island_Turtle");
                    h.assertTrue(!PortBlockInteraction.stateUseWithoutItem(statue, level, guest, hit).consumesAction(), "Guest started puzzle");
                    owner.setPos(119.5, 61, 1836.5);
                    level.addNewPlayer(owner);
                    h.assertTrue(PortBlockInteraction.stateUseWithoutItem(statue, level, owner, hit).consumesAction(), "Builder chamber cannot start");
                });
        boolean[] failed = {false};
        var rounds = new ArrayList<Integer>();
        h.onEachTick(() -> {
            if (!(level.getBlockEntity(pos) instanceof com.stardew.craft.blockentity.CrystalCaveBlockEntity cave)) return;
            // A forced builder chunk in a headless world has no connected client to drive the block entity.
            cave.serverTick();
            if (cave.puzzle().phase() == CrystalCavePuzzle.Phase.INPUT) {
                var sequence = cave.puzzle().sequence();
                if (!failed[0]) {
                    var wrong = cave.crystal((sequence[0] + 1) % 5);
                    var strike = new BlockHitResult(Vec3.atCenterOf(wrong), Direction.SOUTH, wrong, false);
                    h.assertTrue(!PortBlockInteraction.stateUseWithoutItem(level.getBlockState(wrong), level, guest, strike).consumesAction(),
                            "Guest changed the current sequence");
                    PortBlockInteraction.stateUseWithoutItem(level.getBlockState(wrong), level, owner, strike);
                    h.assertTrue(data.crystalCaveFailures() == 1 && cave.start(), "No retry after wrong note");
                    failed[0] = true;
                } else {
                    rounds.add(sequence.length);
                    for (int note : sequence) {
                        var cell = cave.crystal(note);
                        var strike = new BlockHitResult(Vec3.atCenterOf(cell), Direction.SOUTH, cell, false);
                        h.assertTrue(PortBlockInteraction.stateUseWithoutItem(level.getBlockState(cell), level, owner, strike).consumesAction(),
                                "Builder crystal rejected note " + note);
                    }
                }
            }
            if (cave.puzzle().phase() != CrystalCavePuzzle.Phase.COMPLETE) return;
            var nuts = level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(5),
                    e -> WalnutDebris.owner(e.getItem()).filter(farm.getInstanceId()::equals).isPresent());
            h.assertTrue(rounds.equals(List.of(3, 4, 5, 6, 7)) && data.isCollected(com.stardew.craft.blockentity.CrystalCaveBlockEntity.REWARD)
                    && nuts.stream().mapToInt(e -> e.getItem().getCount()).sum() == 3 && !cave.start(),
                    "Five rounds or farm reward missing");
            for (int i = 0; i < 2; i++) h.assertTrue(level.getBlockState(cave.brazier(i)).getValue(IslandFlameBlock.LIT),
                    "Builder brazier did not light");
            var interrupted = new GoldenWalnutData();
            h.assertTrue(interrupted.finishCrystalCave(), "Fresh farm cannot finish puzzle");
            interrupted.deliverCrystalNuts(i -> i == 0);
            var restored = GoldenWalnutData.load(interrupted.save(new net.minecraft.nbt.CompoundTag()), level.registryAccess());
            var remaining = new ArrayList<Integer>();
            restored.deliverCrystalNuts(remaining::add);
            restored.deliverCrystalNuts(remaining::add);
            h.assertTrue(remaining.equals(List.of(1, 2)) && !restored.finishCrystalCave(),
                    "Interrupted delivery lost or duplicated walnuts on reload");
            owner.discard();
            if (forced) level.setChunkForced(chunk.x, chunk.z, false);
            h.succeed();
        });
    }

    private static void westHiddenWalnuts(GameTestHelper h) {
        var server = h.getLevel().getServer();
        var level = server.getLevel(ModDimensions.STARDEW_VALLEY);
        var owner = new Farmer(level,"IslandExplorer");
        var mate = new Farmer(level,"Beachcomber");
        var guest = new Farmer(level,"Visitor");
        var farms = FarmInstanceRegistry.get(server);
        var farm = farms.createFarm(owner.getUUID(),"Explorer","West",FarmType.STANDARD);
        h.assertTrue(farms.addMember(owner.getUUID(),mate.getUUID()),"Cannot add second farmer");
        WillyDockLanding.recordArrival(owner,new GingerIslandArrivalService.Destination(level.dimension().location(),
                WillyDockLanding.FEET,farm.getInstanceId(),WillyDockLanding.ID,GingerIslandArrivalService.ArrivalKind.BOAT));
        var sites = List.of(new BlockPos(85,59,1922),new BlockPos(119,59,1920),IslandBuriedTreasure.GROVE,
                new BlockPos(142,62,1863),new BlockPos(103,59,1914),new BlockPos(92,59,1915),
                new BlockPos(79,59,1884),new BlockPos(157,59,1910),IslandBuriedTreasure.VOLCANO_PALM);
        var chunks = java.util.stream.Stream.concat(sites.stream(),AuthoredEastJungle.WEST_BUSHES.keySet().stream())
                .map(ChunkPos::new).distinct().toList();
        var forced = chunks.stream().filter(c -> level.setChunkForced(c.x,c.z,true)).toList();
        chunks.forEach(c -> level.getChunk(c.x,c.z));
        var ledger = GoldenWalnutData.get(server,farm.getInstanceId());
        h.startSequence().thenWaitUntil(() -> h.assertTrue(chunks.stream().allMatch(c ->
                level.isPositionEntityTicking(c.getMiddleBlockPosition(60))),"Loading west landmarks")).thenExecute(() -> {
            var bush = new BlockPos(99,60,1896);
            h.assertTrue(!IslandBuriedTreasure.canDig(owner,com.stardew.craft.port.PortJava.getFirst(sites))
                    && !AuthoredEastJungle.harvest(owner,bush,level.getBlockState(bush)), "Closed west paid out");
            PlayerDataManager.getPlayerData(owner).addMailFlag("Island_Turtle");
            var clue = IslandBuriedTreasure.GROVE.above().east();
            level.setBlock(clue,Blocks.GLASS.defaultBlockState(),2);
            IslandBuriedTreasure.fitGroveClue(level);
            h.assertTrue(level.isEmptyBlock(clue.west(2)), "Partially installed conflicting clue");
            level.removeBlock(clue,false);
            IslandBuriedTreasure.fitGroveClue(level);
            h.assertTrue(level.getBlockState(clue).is(Blocks.GRASS)
                    && level.isEmptyBlock(clue.west()), "No grass clue around the open center");
            for (var entry : AuthoredEastJungle.WEST_BUSHES.entrySet()) {
                var pos = entry.getKey();
                var state = level.getBlockState(pos);
                h.assertTrue(AuthoredEastJungle.isRewardPoint(level,pos) && !AuthoredEastJungle.harvest(guest,pos,state)
                        && AuthoredEastJungle.harvest(owner,pos,state) && ledger.isCollected(entry.getValue())
                        && !AuthoredEastJungle.harvest(mate,pos,level.getBlockState(pos)), "Bush "+pos);
            }
            for (var pos : sites.subList(0,6)) {
                h.assertTrue(!IslandBuriedTreasure.canDig(guest,pos) && IslandBuriedTreasure.canDig(owner,pos), "Eligibility "+pos);
                var before = level.getBlockState(pos);
                if (pos.equals(com.stardew.craft.port.PortJava.getFirst(sites))) {
                    owner.setGameMode(GameType.SURVIVAL);
                    owner.setPos(Vec3.atBottomCenterOf(pos.above()));
                    owner.setYRot(0);
                    owner.setXRot(90);
                    var copper = new ItemStack(ModItems.COPPER_HOE.get());
                    owner.setItemInHand(InteractionHand.MAIN_HAND, copper);
                    PlayerDataManager.getPlayerData(owner).setEnergy(250);
                    copper.releaseUsing(level, owner, copper.getUseDuration() - 18);
                } else testHoeStrike(owner,pos);
                h.assertTrue(!IslandBuriedTreasure.canDig(mate,pos) && before == level.getBlockState(pos), "Ordinary hoe "+pos);
            }
            var north = IslandBuriedTreasure.VOLCANO_PALM;
            h.assertTrue(level.getBlockState(north).is(Blocks.SUSPICIOUS_SAND)
                    && level.isEmptyBlock(north.above()), "Authored volcano palm mark is missing or blocked");
            var earlyReader = new Farmer(level,"NorthExplorer");
            h.assertTrue(farms.addMember(owner.getUUID(),earlyReader.getUUID()), "Missing northern reader");
            PlayerDataManager.getPlayerData(earlyReader).markSecretNoteSeen("stardewcraft:1010");
            PlayerDataManager.getPlayerData(guest).markSecretNoteSeen("stardewcraft:1010");
            h.assertTrue(!IslandBuriedTreasure.canDig(earlyReader,north), "Closed northern approach");
            ledger.discover(1);
            ledger.beginFirstParrot(0);
            ledger.finishFirstParrot(60);
            h.assertTrue(IslandBuriedTreasure.canDig(earlyReader,north)
                    && !IslandBuriedTreasure.canDig(guest,north), "Open northern approach or visitor permissions");
            int[] pages = {1004,1006,1010};
            var keys = List.of("Island_W_BuriedTreasureNut","Island_W_BuriedTreasureNut2","Island_N_BuriedTreasureNut");
            var flags = List.of("Island_W_BuriedTreasure","Island_W_BuriedTreasure2","Island_N_BuriedTreasure");
            var rewards = List.of(ModItems.QUALITY_BOBBER.get(),ModItems.PEARL.get(),ModItems.OSTRICH_EGG.get());
            for (int i=0;i<pages.length;i++) {
                var pos = sites.get(6+i);
                var key = keys.get(i);
                var flag = flags.get(i);
                var prize = rewards.get(i);
                for (var reader : List.of(owner,mate)) {
                    h.assertTrue(!IslandBuriedTreasure.canDig(reader,pos),"Unread journal page granted reward");
                    var data = PlayerDataManager.getPlayerData(reader);
                    data.markSecretNoteSeen("stardewcraft:"+pages[i]);
                    testHoeStrike(reader,pos);
                    h.assertTrue(data.hasMailFlagForTomorrow(flag) && !IslandBuriedTreasure.canDig(reader,pos)
                            && ledger.limitedDrops(key)==1,"Journal team limit or personal flag "+key);
                }
                var drops = level.getEntitiesOfClass(ItemEntity.class,new AABB(pos).inflate(3));
                h.assertTrue(drops.stream().filter(item -> item.getItem().is(prize)).count()==2
                        && drops.stream().filter(item -> WalnutDebris.owner(item.getItem()).filter(farm.getInstanceId()::equals).isPresent()).count()==1,
                        "Two readers must share one nut and receive two individual prizes");
            }
            for (var c : forced) level.setChunkForced(c.x,c.z,false);
        }).thenSucceed();
    }

    private static void testHoeStrike(Farmer farmer,BlockPos pos) {
        farmer.setPos(pos.getX()+.5,pos.getY()+1,pos.getZ()+1.5);
        farmer.setGameMode(GameType.SURVIVAL);
        var hoe = new ItemStack(ModItems.HOE.get());
        farmer.getCooldowns().removeCooldown(hoe.getItem());
        farmer.setItemInHand(InteractionHand.MAIN_HAND,hoe);
        PlayerDataManager.getPlayerData(farmer).setEnergy(250);
        var hit = new BlockHitResult(Vec3.atCenterOf(pos),Direction.UP,pos,false);
        hoe.useOn(new net.minecraft.world.item.context.UseOnContext(farmer,InteractionHand.MAIN_HAND,hit));
    }

    private static void islandShoreResources(GameTestHelper h) {
        var level = h.getLevel().getServer().getLevel(ModDimensions.STARDEW_VALLEY);
        var owner = new Farmer(level,"ShoreMiner");
        var guest = new Farmer(level,"ShoreGuest");
        var farm = FarmInstanceRegistry.get(level.getServer()).createFarm(owner.getUUID(),"ShoreMiner","Coast",FarmType.STANDARD);
        WillyDockLanding.recordArrival(owner,new GingerIslandArrivalService.Destination(level.dimension().location(),
                WillyDockLanding.FEET,farm.getInstanceId(),WillyDockLanding.ID,GingerIslandArrivalService.ArrivalKind.BOAT));
        PlayerDataManager.getPlayerData(owner).addMailFlag("Island_Turtle");
        PlayerDataManager.getPlayerData(owner).addMailFlag("Island_UpgradeBridge");
        var forced = new ArrayList<ChunkPos>();
        for (int x=5;x<=9;x++) for (int z=119;z<=120;z++) {
            if (level.setChunkForced(x,z,true)) forced.add(new ChunkPos(x,z));
            level.getChunk(x,z);
        }
        for (int x=8;x<=9;x++) for (int z=114;z<=115;z++) {
            if (level.setChunkForced(x,z,true)) forced.add(new ChunkPos(x,z));
            level.getChunk(x,z);
        }
        h.startSequence().thenWaitUntil(() -> h.assertTrue(level.isPositionEntityTicking(new BlockPos(112,60,1911))
                    && level.isPositionEntityTicking(new BlockPos(145,62,1833)),"Loading shore and excavation"))
                .thenExecute(() -> {
            try {
                verifyShoreHarvest(h,level,new AABB(85,60,1909,155,61,1925),owner,guest);
                var dig = BlockPos.betweenClosedStream(138,62,1827,159,62,1846)
                        .filter(NorthExcavation::ground).filter(p -> ArtifactSpotSpawnService.canPlace(level,p))
                        .findFirst().map(BlockPos::immutable).orElseThrow();
                h.assertTrue(ArtifactSpotSpawnService.place(level,dig,false),"Cannot place excavation artifact spot");
                owner.setPos(Vec3.atBottomCenterOf(dig.east()));
                h.assertTrue(ArtifactSpotDigService.dig(level,dig,owner,new ItemStack(Items.IRON_HOE))
                        && !ArtifactSpotDigService.dig(level,dig,owner,new ItemStack(Items.IRON_HOE)), "Dig failed or paid twice");
                var stone = com.stardew.craft.mining.MineStoneMining.stateForSource("32",2).orElseThrow();
                com.stardew.craft.mining.MineStoneMining.finishDrops(level,owner,dig.south(4),stone,false);
                h.assertTrue(!level.getEntitiesOfClass(ItemEntity.class,new AABB(dig.south(4)).inflate(1),
                        item -> item.getItem().is(ModItems.STONE.get())).isEmpty(),"Outdoor rock missed its guaranteed stone");
                h.assertTrue(ArtifactSpotSpawnService.place(level,dig,false),"Cannot seed persistent north marker");
                NorthExcavation.refresh(level,BlockPos.ZERO,farm.getInstanceId());
                var boneNodes = BlockPos.betweenClosedStream(138,62,1827,159,62,1846)
                        .filter(p -> level.getBlockState(p).is(ModBlocks.MINE_STONE_816.get())
                                || level.getBlockState(p).is(ModBlocks.MINE_STONE_817.get()))
                        .map(BlockPos::immutable).toList();
                h.assertTrue(!boneNodes.isEmpty() && boneNodes.stream().allMatch(NorthExcavation::ground),
                        "North excavation had missing or misplaced bone nodes");
                var bone = com.stardew.craft.port.PortJava.getFirst(boneNodes);
                owner.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(ModItems.COPPER_PICKAXE.get()));
                owner.setPos(Vec3.atBottomCenterOf(bone.east()));
                h.assertTrue(owner.gameMode.destroyBlock(bone) && level.getEntitiesOfClass(ItemEntity.class,
                        new AABB(bone).inflate(1), it -> it.getItem().is(ModItems.BONE_FRAGMENT.get())).size()>0,
                        "Cannot mine a naturally generated bone node for bone fragments");
                NorthExcavation.refresh(level,BlockPos.ZERO,farm.getInstanceId());
                h.assertTrue(level.isEmptyBlock(bone),"Bone node grew back the same day");
                var calendar = StardewTimeManager.get();
                int previousDay = calendar.getCurrentDay();
                try {
                    for (int date=1;date<=14;date++) {
                        calendar.setCurrentDay(date);
                        ArtifactSpotSpawnService.visitIsland(level,dig);
                    }
                    h.assertTrue(level.getBlockState(dig).is(ModBlocks.ARTIFACT_SPOT.get()),
                            "Excavation artifact spot decayed during two weeks");
                } finally {
                    calendar.setCurrentDay(previousDay);
                }
                verifyQuarry(h,level);
                StardewCraft.LOGGER.info("[Island shore resources] PASS");

            } finally {
                for (var chunk : forced) level.setChunkForced(chunk.x,chunk.z,false);
            }
        }).thenSucceed();
    }

    private static void verifyQuarry(GameTestHelper h,ServerLevel level) {
        var quarry = new AABB(155,81,-140,195,83,-100);
        com.stardew.craft.manager.QuarrySpawnService.ensureInitialSpawn(level,1);
        com.stardew.craft.manager.QuarrySpawnService.onNewDay(level,1);
        var rocks = BlockPos.betweenClosedStream(quarry).filter(p -> level.getBlockState(p).getBlock()
                instanceof com.stardew.craft.block.mine.MineStoneBlock).map(BlockPos::immutable).collect(Collectors.toSet());
        h.assertTrue(!rocks.isEmpty(),"Mainland quarry generated no nodes on the builder terrain");
        com.stardew.craft.manager.QuarrySpawnService.onNewDay(level,1);
        var again = BlockPos.betweenClosedStream(quarry).filter(p -> level.getBlockState(p).getBlock()
                instanceof com.stardew.craft.block.mine.MineStoneBlock).map(BlockPos::immutable).collect(Collectors.toSet());
        h.assertTrue(again.equals(rocks),"Quarry generated twice on the same date");
    }

    private static void islandShoreFishing(GameTestHelper h) {
        var level = h.getLevel().getServer().getLevel(ModDimensions.STARDEW_VALLEY);
        var angler = new Farmer(level, "ShoreAngler");
        var data = PlayerDataManager.getPlayerData(angler);
        data.addFishCatchCount("stardewcraft:sardine",1);
        var clock = StardewTimeManager.get();
        int saved = clock.getCurrentTime();
        try {
            clock.setCurrentTime(23*60);
            var waters = List.of(new BlockPos(102,59,1892), new BlockPos(121,59,1938),
                    new BlockPos(135,61,1811), new BlockPos(136,61,1852));
            var expected = List.of("midnight_carp","super_cucumber","ginger_squirrel_figurine","ginger_foliage_print");
            var random = net.minecraft.util.RandomSource.create(1207);
            for (int i = 0; i < waters.size(); i++) {
                var floatPos = waters.get(i);
                angler.setPos(floatPos.getX()+.5,floatPos.getY()+1,floatPos.getZ()+.5);
                h.assertTrue(level.getFluidState(floatPos).is(net.minecraft.tags.FluidTags.WATER), "Dry bobber at "+floatPos);
                var catches = new java.util.HashSet<String>();
                for (int cast=0;cast<256;cast++) {
                    var result = com.stardew.craft.fishing.data.FishingDataManager.get()
                            .selectFish(angler,level,floatPos,4,random).orElseThrow();
                    catches.add(BuiltInRegistries.ITEM.getKey(result.stack().getItem()).getPath());
                }
                h.assertTrue(catches.contains(expected.get(i)), "Missing "+expected.get(i)+" at "+floatPos+" catches="+catches);
                if (i==0) h.assertTrue(!catches.contains("super_cucumber"), "Sea fish in freshwater pond");
                if (i==1) h.assertTrue(!catches.contains("midnight_carp"), "Freshwater fish in sea");
                if (i>=2) h.assertTrue(!catches.contains(expected.get(5-i)), "Other north fishing treasure escaped its area");
            }
            StardewCraft.LOGGER.info("[Island shore fishing] PASS: four real waters, 256 nightly selections each");
        } finally {
            clock.setCurrentTime(saved);
        }
        h.succeed();
    }

    private static void enterTheCaptainsCabin(GameTestHelper h) {
        var server = h.getLevel().getServer();
        var level = server.getLevel(ModDimensions.STARDEW_VALLEY);
        var owner = new Farmer(level, "CaptainOwner");
        var guest = new Farmer(level, "CaptainGuest");
        var farm = FarmInstanceRegistry.get(server).createFarm(owner.getUUID(), "CaptainOwner", "Wreck", FarmType.STANDARD);
        WillyDockLanding.recordArrival(owner, new GingerIslandArrivalService.Destination(level.dimension().location(),
                WillyDockLanding.FEET, farm.getInstanceId(), WillyDockLanding.ID, GingerIslandArrivalService.ArrivalKind.BOAT));
        var forced = new ArrayList<ChunkPos>();
        for (int x=6; x<=8; x++) for (int z=120; z<=121; z++) {
            if (level.setChunkForced(x,z,true)) forced.add(new ChunkPos(x,z));
            level.getChunk(x,z);
        }
        h.startSequence().thenWaitUntil(() -> h.assertTrue(level.isPositionEntityTicking(CaptainRoom.BUSH),
                "Waiting for ship chunks")).thenExecute(() -> {
            var pos = CaptainRoom.BUSH;
            var original = level.getBlockState(pos);
            h.assertTrue(original.is(GingerIslandBlocks.get("ginger_golden_walnut_bush_rework")),
                    "Missing authored surface walnut");
            var marker = new net.minecraft.resources.ResourceLocation("stardewcraft","captain_room");
            var old = new net.minecraft.nbt.CompoundTag();
            old.putBoolean("builderHull",true);
            level.getServer().getCommandStorage().set(marker,old);
            level.removeBlock(pos,false);
            var edited = new BlockPos(118,60,1931);
            level.setBlock(edited,Blocks.GLASS.defaultBlockState(),2);
            h.assertTrue(CaptainRoom.fit(level) && level.getBlockState(pos) == original
                    && level.getBlockState(edited).is(Blocks.GLASS), "Lost surface walnut or player edit");
            owner.setPos(116.5,60,1933.5);
            for (int step=0;step<8;step++)
                owner.move(net.minecraft.world.entity.MoverType.SELF,new Vec3(.25,0,0));
            h.assertTrue(Math.abs(owner.getX()-118.5)<.01 && owner.getY()==60,
                    "Authored side opening does not lead directly onto the cabin floor");

            owner.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES,new Vec3(119.56,61.41,1932.5));
            h.assertTrue(AuthoredEastJungle.targetedFruit(owner).filter(pos::equals).isPresent(), "Cannot pick visible fruit");
            var ripe = level.getBlockState(pos);
            h.assertTrue(!AuthoredEastJungle.harvest(owner,pos,ripe), "Bypassed west turtle");
            PlayerDataManager.getPlayerData(owner).addMailFlag("Island_Turtle");
            h.assertTrue(!AuthoredEastJungle.harvest(guest,pos,ripe) && AuthoredEastJungle.harvest(owner,pos,ripe)
                    && !AuthoredEastJungle.harvest(owner,pos,ripe), "Unauthorized or duplicate captain reward");
            var drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(3),
                    item -> WalnutDebris.owner(item.getItem()).filter(farm.getInstanceId()::equals).isPresent());
            h.assertTrue(drops.size() == 1 && com.stardew.craft.port.PortJava.getFirst(drops).getItem().getCount() == 1
                    && GoldenWalnutData.get(server,farm.getInstanceId()).isCollected(CaptainRoom.SOURCE),
                    "Missing bound walnut or source receipt");
            h.assertTrue(CaptainRoom.fit(level) && level.getBlockState(pos).getValue(GingerIslandStateDecorBlock.VARIANT) == 1,
                    "Fitting a second time restored the walnut");
            for (var chunk : forced) level.setChunkForced(chunk.x,chunk.z,false);
        }).thenSucceed();
    }

    private static void fourHolesOnTheBeach(GameTestHelper h) {
        var server = h.getLevel().getServer();
        var level = server.getLevel(ModDimensions.STARDEW_VALLEY);
        var mate = new Farmer(level, "DuggyMate");
        var guest = new Farmer(level, "DuggyGuest");
        var farms = FarmInstanceRegistry.get(server);
        var farm = farms.createFarm(mate.getUUID(), "DuggyMate", "Beach", FarmType.STANDARD);
        WillyDockLanding.recordArrival(mate, new GingerIslandArrivalService.Destination(level.dimension().location(),
                WillyDockLanding.FEET, farm.getInstanceId(), WillyDockLanding.ID, GingerIslandArrivalService.ArrivalKind.BOAT));
        var ledger = GoldenWalnutData.get(server, farm.getInstanceId());
        var forced = new ArrayList<ChunkPos>();
        for (int x=5; x<=6; x++) {
            if (level.setChunkForced(x,120,true)) forced.add(new ChunkPos(x,120));
            level.getChunk(x,120);
        }
        mate.setGameMode(GameType.SURVIVAL);
        guest.setGameMode(GameType.SURVIVAL);
        h.startSequence().thenWaitUntil(() -> h.assertTrue(forced.stream().allMatch(chunk ->
                level.isPositionEntityTicking(chunk.getMiddleBlockPosition(60))), "Loading beach chunks")).thenExecute(() -> {
            h.assertTrue(!SandDuggy.canUse(mate), "Locked beach accepted tools");
            PlayerDataManager.getPlayerData(mate).addMailFlag("Island_Turtle");
            var conflict = com.stardew.craft.port.PortJava.getFirst(SandDuggy.HOLES);
            var original = level.getBlockState(conflict);
            level.setBlockAndUpdate(conflict, Blocks.GLASS.defaultBlockState());
            SandDuggy.install(level);
            h.assertTrue(level.getBlockState(conflict).is(Blocks.GLASS) && !SandDuggy.isHole(level, com.stardew.craft.port.PortJava.getLast(SandDuggy.HOLES)),
                    "Layout migration partially replaced a conflicting beach");
            level.setBlockAndUpdate(conflict, original);
            SandDuggy.install(level);
            h.assertTrue(SandDuggy.HOLES.stream().allMatch(pos -> SandDuggy.isHole(level, pos))
                    && level.getBlockState(new BlockPos(100,59,1924)).is(ModBlocks.SAND.get()),
                    "Beach holes were not spaced out from the three-hole draft");
            var duggy = SandDuggy.spawn(level);
            h.assertTrue(duggy != null, "Sand Duggy failed to spawn");
            duggy.advance(List.of());
            mate.setPos(Vec3.atBottomCenterOf(duggy.hole().above()));
            duggy.advance(List.of(mate));
            h.assertTrue(duggy.motion() == SandDuggy.Motion.DIVE, "An approaching farmer did not scare the duggy");
        }).thenExecuteAfter(12, () -> {
            var duggy = com.stardew.craft.port.PortJava.getFirst(level.getEntitiesOfClass(SandDuggy.class, new AABB(com.stardew.craft.port.PortJava.getLast(SandDuggy.HOLES)).inflate(16)));
            var previous = mate.blockPosition().below();
            duggy.advance(List.of(mate));
            if (duggy.motion() == SandDuggy.Motion.HIDDEN) duggy.advance(List.of(mate));
            h.assertTrue(!duggy.hole().equals(previous), "Duggy resurfaced at the farmer's feet");
            duggy.discard();
            var first = com.stardew.craft.port.PortJava.getFirst(SandDuggy.HOLES);
            guest.setPos(Vec3.atBottomCenterOf(first.above().north(1)));
            guest.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Blocks.OAK_PLANKS));
            guest.gameMode.useItemOn(guest, level, guest.getMainHandItem(), InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(first).add(0,.5,0), Direction.UP, first, false));
            h.assertTrue(level.isEmptyBlock(first.above()), "Visitor could cover the public puzzle");
            for (var hole : SandDuggy.HOLES) {
                h.assertTrue(level.getBlockState(hole).getCollisionShape(level, hole).bounds().equals(new AABB(0,0,0,1,1,1)),
                        "Hole is unsafe to walk on");
                if (!hole.equals(com.stardew.craft.port.PortJava.getLast(SandDuggy.HOLES))) {
                    var hit = new BlockHitResult(Vec3.atCenterOf(hole).add(0,.5,0), Direction.UP, hole, false);
                    mate.setPos(Vec3.atBottomCenterOf(hole.north(2).above()));
                    mate.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Blocks.OAK_PLANKS));
                    mate.gameMode.useItemOn(mate, level, mate.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
                    h.assertTrue(level.getBlockState(hole.above()).is(Blocks.OAK_PLANKS), "Member could not cover " + hole);
                }
            }
            duggy = SandDuggy.spawn(level);
            h.assertTrue(duggy != null, "Sand Duggy failed to respawn");
            duggy.advance(List.of(mate));
            h.assertTrue(duggy.hole().equals(com.stardew.craft.port.PortJava.getLast(SandDuggy.HOLES)) && duggy.motion() == SandDuggy.Motion.RISE
                    && !SandDuggy.hit(mate, duggy.hole()), "Duggy chose a covered hole or could be hit underground");
        }).thenExecuteAfter(9, () -> {
            var hole = com.stardew.craft.port.PortJava.getLast(SandDuggy.HOLES);
            var duggy = com.stardew.craft.port.PortJava.getFirst(level.getEntitiesOfClass(SandDuggy.class,new AABB(hole).inflate(14)));
            // This fixture has no connected client to tick the actor in the remote dimension.
            duggy.advance(List.of(mate));
            h.assertTrue(SandDuggy.ready(mate,hole) && !SandDuggy.ready(guest,hole),
                    "Duggy did not emerge or visitor can collect: " + duggy.motion());
            // Start the spray two tiles before the hole, aiming straight down and charging a copper can for one row.
            mate.setPos(Vec3.atBottomCenterOf(hole.north(2).above()));
            mate.setYRot(0); mate.setXRot(90);
            var can = new ItemStack(ModItems.COPPER_WATERING_CAN.get());
            mate.setItemInHand(InteractionHand.MAIN_HAND,can);
            var watering = (com.stardew.craft.item.tool.WateringCanItem)can.getItem();
            mate.setPos(Vec3.atBottomCenterOf(hole.north(3).above()));
            h.assertTrue(watering.getAffectedBlocks(level, hole.north(), mate, 1).contains(hole)
                            && !watering.getAffectedBlocks(level, hole.north(), mate, 0).contains(hole),
                    "Aiming at the sand just before the hole should reach it only with charge");
            mate.setPos(Vec3.atBottomCenterOf(hole.north(2).above()));
            h.assertTrue(!watering.getAffectedBlocks(level, hole, mate, 0).contains(hole),
                    "Uncharged can could bypass the puzzle using Minecraft's longer reach");
            watering.releaseUsing(can, level, mate, watering.getUseDuration(can)-16);
            h.assertTrue(ledger.isCollected(SandDuggy.KEY) && watering.getWater(can)==watering.getTier().getCapacity()-2
                    && !SandDuggy.hit(mate,hole), "Charged watering did not hit exactly once");
            var drops = level.getEntitiesOfClass(ItemEntity.class,new AABB(hole.above()).inflate(2),
                    item -> item.getItem().is(ModItems.GOLDEN_WALNUT.get())
                            && WalnutDebris.owner(item.getItem()).filter(farm.getInstanceId()::equals).isPresent());
            h.assertTrue(drops.size()==1 && com.stardew.craft.port.PortJava.getFirst(drops).getItem().getCount()==1, "Wrong beach reward");
            StardewCraft.LOGGER.info("[West farm fixture] Sand Duggy passed: four holes, solid surface, three multiplayer-safe covers, emergence, charged watering and one owned walnut");
            forced.forEach(chunk -> level.setChunkForced(chunk.x, chunk.z, false));
            farms.deleteFarm(mate.getUUID());
        }).thenSucceed();
    }

    private static void fieldMailboxAndReturnObelisk(GameTestHelper h) {
        var server = h.getLevel().getServer();
        var level = server.getLevel(ModDimensions.STARDEW_VALLEY);
        var owner = new Farmer(level, "WestOwner");
        var mate = new Farmer(level, "WestMate");
        var guest = new Farmer(level, "WestGuest");
        var farms = FarmInstanceRegistry.get(server);
        var farm = farms.createFarm(owner.getUUID(), "WestOwner", "West", FarmType.STANDARD);
        var other = farms.createFarm(guest.getUUID(), "WestGuest", "Other", FarmType.STANDARD);
        h.assertTrue(farms.addMember(owner.getUUID(), mate.getUUID()), "Member could not join");
        String previous = InteriorRegionRegistry.getCachedJson();
        JsonObject regions = JsonParser.parseString(previous).getAsJsonObject();
        var region = JsonParser.parseString("{\"dimension\":\"stardewcraft:stardew_valley\",\"priority\":1000000,"
                + "\"ledger_id\":\"IslandWest\",\"min\":[110,30,1855],\"max\":[160,74,1915],\"properties\":{}}").getAsJsonObject();
        region.addProperty("dimension", level.dimension().location().toString());
        region.getAsJsonObject("properties").addProperty(IslandContext.FARM_INSTANCE.toString(), farm.getInstanceId().toString());
        regions.add("stardewcraft:test_west_farm", region);
        var palmRegion = region.deepCopy();
        palmRegion.addProperty("ledger_id", "IslandNorth");
        palmRegion.add("min", JsonParser.parseString("[188,58,1809]"));
        palmRegion.add("max", JsonParser.parseString("[201,80,1824]"));
        regions.add("stardewcraft:test_north_palm", palmRegion);
        var traderRegion = palmRegion.deepCopy();
        traderRegion.add("min", JsonParser.parseString("[160,58,1845]"));
        traderRegion.add("max", JsonParser.parseString("[174,76,1855]"));
        regions.add("stardewcraft:test_north_trader", traderRegion);
        var shoreRegion = region.deepCopy();
        shoreRegion.add("min", JsonParser.parseString("[85,60,1909]"));
        shoreRegion.add("max", JsonParser.parseString("[154,60,1924]"));
        regions.add("stardewcraft:test_west_shore", shoreRegion);
        var gingerSouth = region.deepCopy();
        gingerSouth.add("min", JsonParser.parseString("[87,60,1883]"));
        gingerSouth.add("max", JsonParser.parseString("[116,60,1912]"));
        regions.add("stardewcraft:test_wild_ginger_south", gingerSouth);
        var gingerNorth = region.deepCopy();
        gingerNorth.add("min", JsonParser.parseString("[148,66,1811]"));
        gingerNorth.add("max", JsonParser.parseString("[156,66,1819]"));
        regions.add("stardewcraft:test_wild_ginger_north", gingerNorth);
        var groveRegion = region.deepCopy();
        groveRegion.add("min", JsonParser.parseString("[100,63,1862]"));
        groveRegion.add("max", JsonParser.parseString("[118,64,1869]"));
        regions.add("stardewcraft:test_tiger_grove", groveRegion);
        if (Boolean.getBoolean("stardewcraft.testBundledIsland")) {
            WillyDockLanding.recordArrival(owner, new GingerIslandArrivalService.Destination(level.dimension().location(),
                    WillyDockLanding.FEET, farm.getInstanceId(), WillyDockLanding.ID, GingerIslandArrivalService.ArrivalKind.BOAT));
        } else {
            InteriorRegionRegistry.applyFromJson(regions.toString());
        }

        // No network players tick the island in a dedicated server fixture.
        var forced = new ArrayList<ChunkPos>();
        for (int x=7; x<=9; x++) for (int z=117; z<=118; z++) {
            if (level.setChunkForced(x,z,true)) forced.add(new ChunkPos(x,z));
            level.getChunk(x,z);
        }
        if (level.setChunkForced(10,115,true)) forced.add(new ChunkPos(10,115));
        level.getChunk(10,115);
        for (int x = 6; x <= 7; x++) {
            if (level.setChunkForced(x,116,true)) forced.add(new ChunkPos(x,116));
            level.getChunk(x,116);
        }
        for (int x = 5; x <= 7; x++) for (int z = 117; z <= 119; z++) {
            if (level.setChunkForced(x,z,true)) forced.add(new ChunkPos(x,z));
        }
        verifyAuthoredPalms(h, level);
        var west = new BlockPos(135, 59, 1891);
        var sprinkler = west.east().above();
        var root = west.above();
        var mail = IslandParrotWorks.MAILBOX;
        var tower = IslandParrotWorks.OBELISK;
        var ledger = GoldenWalnutData.get(server, farm.getInstanceId());
        h.assertTrue(level.getBlockState(IslandFarmServices.MAILBOX).is(ModBlocks.MAILBOX.get()),
                "Builder mailbox missing before first upgrade");
        var authoredBox = (com.stardew.craft.blockentity.MailboxBlockEntity) level.getBlockEntity(IslandFarmServices.MAILBOX);
        var builder = authoredBox.getOwnerUUID();
        var builderName = authoredBox.getOwnerName();
        authoredBox.setOwnerRaw(guest.getUUID(), "WestGuest");
        IslandFarmServices.stowAuthoredMailbox(level);
        h.assertTrue(level.getBlockEntity(IslandFarmServices.MAILBOX) == authoredBox
                && !IslandFarmServices.use(guest, IslandFarmServices.MAILBOX)
                && !IslandFarmServices.install(level, farm, true), "Foreign mailbox was claimed by the island");
        authoredBox.setOwnerRaw(builder, builderName);
        for (BlockPos site : List.of(IslandFarmServices.OBELISK, mail.perch, tower.perch)) {
            h.assertTrue(level.getBlockState(site.below()).is(ModBlocks.GRASS_BLOCK.get())
                    && level.isEmptyBlock(site), "Chosen site obstructed in builder save: " + site);
        }
        level.setBlock(sprinkler.below(), ModBlocks.DIRT.get().defaultBlockState(), 2);
        level.setBlock(west, ModBlocks.FARMLAND.get().defaultBlockState(), 2);
        var data = PlayerDataManager.getPlayerData(owner.getUUID());
        h.assertTrue(!FarmAreaProtectionEvents.canBuildAt(owner, sprinkler), "Unlocked before west turtle");
        for (int x = 5; x <= 9; x++) for (int z = 119; z <= 120; z++) {
            if (level.setChunkForced(x,z,true)) forced.add(new ChunkPos(x,z));
            level.getChunk(x,z);
        }
        var shore = new AABB(85, 60, 1909, 155, 61, 1925);
        IslandWestShore.refresh(level, 1);
        h.assertTrue(shoreHarvest(level, shore).isEmpty(), "Shore spawned before the west turtle opened");
        data.addMailFlag("Island_Turtle");
        h.assertTrue(FarmAreaProtectionEvents.canBuildAt(mate, sprinkler)
                && !FarmAreaProtectionEvents.canBuildAt(guest, sprinkler)
                && !IslandFarmField.cultivation(level, sprinkler.above(3)), "Equipment permission or height");
        level.setBlock(sprinkler, ModBlocks.SPRINKLER.get().defaultBlockState(), 2);
        level.setBlock(root, ModBlocks.MELON_CROP.get().defaultBlockState(), 2);
        SprinklerBlock.waterNow(level, sprinkler, SprinklerTier.BASIC, false);
        h.assertTrue(level.getBlockState(west).getValue(FarmBlock.MOISTURE) == 7, "Sprinkler missed melon");
        var crops = CropGrowthManager.get(level);
        int day = StardewTimeManager.get().getAbsoluteDay();
        var roots = List.of(GlobalPos.of(level.dimension(), root));
        crops.settleCrops(level, roots, day, 3, false);
        var growth = crops.getOrCreateState(level, root);
        int progress = growth.dayInPhase;
        h.assertTrue(growth.lastDailyWatered && growth.lastDailyDay == day, "Crop lost the irrigated day");
        crops.settleCrops(level, roots, day, 3, false);
        h.assertTrue(growth.dayInPhase == progress, "Crop settled a date twice");
        IslandWeather.rainTomorrow(level, farm.getInstanceId());
        level.setBlock(west, ModBlocks.FARMLAND.get().defaultBlockState(), 2);
        crops.settleCrops(level, roots, day + 2, 3, false);
        h.assertTrue(growth.lastDailyWatered, "Island rain lost when no random ticks occurred");
        var report = FarmComputerReport.create(level, sprinkler, guest);
        h.assertTrue(report.islandLocation() && report.totalCrops() >= 1 && !report.hasGreenhouse(),
                "Report followed the visiting farmer to the mainland");

        verifyWinterHoney(h, level, sprinkler.east(3), owner);
        farm.markActiveOnDay(Math.max(1, day - 1));
        FarmDailyProcessHelper.beginDailyProcess(level);
        try {
            ArtifactSpotSpawnService.onNewDay(level, 3);
            var sites = BlockPos.betweenClosedStream(new BlockPos(110, 57, 1855), new BlockPos(160, 75, 1915))
                    .filter(p -> ArtifactSpotDigService.isSpot(level.getBlockState(p)))
                    .map(BlockPos::immutable).collect(Collectors.toSet());
            ArtifactSpotSpawnService.onNewDay(level, 3);
            var again = BlockPos.betweenClosedStream(new BlockPos(110, 57, 1855), new BlockPos(160, 75, 1915))
                    .filter(p -> ArtifactSpotDigService.isSpot(level.getBlockState(p)))
                    .map(BlockPos::immutable).collect(Collectors.toSet());
            h.assertTrue(sites.equals(again), "Daily spawn pass repeated");
        } finally {
            FarmDailyProcessHelper.endDailyProcess(level);
        }
        verifyIslandDigging(h, level, owner, guest, root);
        level.setChunkForced(12, 113, true);
        level.getChunk(12, 113);
        data.addMailFlag("Island_UpgradeHouse");
        h.onEachTick(() -> {
            mail.visit(level);
            tower.visit(level);
            ObeliskWarpService.onPlayerTick(new PlayerTickEvent.Post(guest));
        });
        h.startSequence().thenWaitUntil(() -> h.assertTrue(level.isPositionEntityTicking(new BlockPos(194,66,1815))
                && level.isPositionEntityTicking(IslandFarmServices.OBELISK)
                && forced.stream().allMatch(chunk -> level.areEntitiesLoaded(chunk.toLong())
                && level.isPositionEntityTicking(chunk.getMiddleBlockPosition(63))), "Waiting for entity-ticking island chunks"))
                .thenExecuteAfter(15, () -> {
            verifyShoreHarvest(h, level, shore, mate, guest);
            verifyWildGinger(h, level, mate, guest);
            verifyCoconutHarvest(h, level, owner, mate, guest, farm.getInstanceId(), ledger);
            ledger.discover(24);
            h.assertTrue(!level.getBlockState(tower.perch).is(GingerIslandBlocks.get("ginger_parrot_perch")), "Early obelisk offer");
            h.assertTrue(level.isEmptyBlock(IslandFarmServices.MAILBOX) && IslandFarmServices.ready(level,true),
                    "Authored mailbox was not stowed or target obstructed");
            h.assertTrue(level.getBlockState(mail.perch.above()).is(GingerIslandBlocks.get("ginger_parrot_perch")),
                    "No active mailbox perch");
            guest.click(mail.perch);
            h.assertTrue(guest.offer == null, "Visitor offered shared construction");
            mate.click(mail.perch);
            h.assertTrue(mate.offer != null && IslandParrotWorks.confirm(mate, mate.offer), "No mailbox offer");
            h.assertTrue(ledger.balance() == 20, "Wrong mailbox price");
        }).thenExecuteAfter(170, () -> {
            h.assertTrue(mail.completed(farm) && level.getBlockState(IslandFarmServices.MAILBOX).is(ModBlocks.MAILBOX.get()),
                    "Mailbox was not constructed");
            PlayerDataManager.getPlayerData(mate.getUUID()).addToMailbox("willyHours");
            mate.click(IslandFarmServices.MAILBOX.above());
            h.assertTrue(mate.openedMail && !data.hasMailFlag("willyHours"), "Mail not delivered to the reader");
            owner.click(tower.perch);
            h.assertTrue(owner.offer != null && IslandParrotWorks.confirm(owner, owner.offer), "No obelisk offer");
            h.assertTrue(ledger.balance() == 0 && !tower.completed(farm), "Wrong obelisk payment or premature unlock");
            level.setBlockAndUpdate(IslandFarmServices.OBELISK.above(), Blocks.GLASS.defaultBlockState());
        }).thenExecuteAfter(170, () -> {
            h.assertTrue(!tower.completed(farm) && ledger.balance() == 0
                    && level.getBlockState(IslandFarmServices.OBELISK.above()).is(Blocks.GLASS), "Obstructed tower replaced a block");
            level.removeBlock(IslandFarmServices.OBELISK.above(), false);
        }).thenExecuteAfter(15, () -> {
            h.assertTrue(tower.completed(farm) && level.getBlockState(IslandFarmServices.OBELISK)
                    .is(GingerIslandBlocks.get("ginger_farm_return_obelisk")), "Missing completed tower");
            var drops = level.getEntitiesOfClass(ItemEntity.class,
                    new AABB(IslandFarmServices.OBELISK).inflate(5),
                    e -> e.getItem().is(ModItems.WARP_TOTEM_ISLAND.get()));
            h.assertTrue(drops.size() == 1 && com.stardew.craft.port.PortJava.getFirst(drops).getItem().getCount() == 1, "One-time return ticket");
            MapDecorStaticBlock.runWithDropsSuppressed(() -> level.removeBlock(IslandFarmServices.OBELISK, false));
            h.assertTrue(IslandFarmServices.install(level, farm, false)
                    && level.getEntitiesOfClass(ItemEntity.class, new AABB(IslandFarmServices.OBELISK).inflate(5),
                    e -> e.getItem().is(ModItems.WARP_TOTEM_ISLAND.get())).size() == 1,
                    "Restoring a legacy obelisk failed or repeated the ticket reward");
            h.assertTrue(!IslandParrotWorks.confirm(owner, owner.offer), "Replayed payment");
            var arrival = other.getFarmTotemPos().east();
            level.setBlock(arrival, Blocks.STONE.defaultBlockState(), 2);
            level.setBlock(arrival.above(), Blocks.AIR.defaultBlockState(), 2);
            level.setBlock(arrival.above(2), Blocks.AIR.defaultBlockState(), 2);
            var body = IslandFarmServices.OBELISK.above();
            var state = level.getBlockState(body);
            var obelisk = (MapDecorStaticBlock) GingerIslandBlocks.get("ginger_farm_return_obelisk");
            h.assertTrue(state.is(obelisk), "Obelisk shaft unoccupied: " + state
                    + " footprint " + obelisk.placementPositions(IslandFarmServices.OBELISK, Direction.NORTH));
            h.assertTrue(IslandFarmServices.OBELISK.equals(obelisk.findMainPos(level, body, state)), "Disconnected shaft");
            guest.click(body);
            h.assertTrue(guest.isInvisible(), "Return warp did not start: alive=" + guest.isAlive() + " state=" + guest.getPersistentData());
        }).thenExecuteAfter(35, () -> {
            h.assertTrue(guest.blockPosition().closerThan(other.getFarmTotemPos(), 9)
                    && !guest.isInvisible() && !guest.isInvulnerable(), "Guest did not land at their own farm");
            var trader=IslandParrotWorks.TRADER;
            // Earlier in this fixture a full day of dig spots spawned on the bare sand.
            var base = IslandTraderBlock.BASE;
            for (var site : BlockPos.betweenClosed(base.offset(-3,0,-1),base.offset(3,0,1))) {
                if (ArtifactSpotDigService.isSpot(level.getBlockState(site))) level.removeBlock(site,false);
            }
            if (ArtifactSpotDigService.isSpot(level.getBlockState(trader.perch))) level.removeBlock(trader.perch,false);
            h.assertTrue(IslandTraderBlock.structure(level,false) && !trader.completed(farm),"Unbuilt trader footprint");
            ledger.discover(9);
            mate.offer=null;
            mate.click(trader.perch);
            h.assertTrue(mate.offer==null,"Island trader offered below ten walnuts");
            ledger.discover(1);
            guest.click(trader.perch);
            h.assertTrue(guest.offer==null,"Visitor could buy the trader");
            mate.click(trader.perch);
            h.assertTrue(mate.offer!=null && IslandParrotWorks.confirm(mate,mate.offer) && ledger.balance()==0,
                    "Island trader purchase failed");
            level.setBlockAndUpdate(IslandTraderBlock.BASE,Blocks.GLASS.defaultBlockState());
        }).thenExecuteAfter(170, () -> {
            h.assertTrue(!IslandParrotWorks.TRADER.completed(farm) && level.getBlockState(IslandTraderBlock.BASE).is(Blocks.GLASS),
                    "Trader construction overwrote an obstruction");
            level.removeBlock(IslandTraderBlock.BASE,false);
        }).thenExecuteAfter(15, () -> {
            var base=IslandTraderBlock.BASE;
            h.assertTrue(IslandParrotWorks.TRADER.completed(farm) && level.getBlockEntity(base) instanceof IslandTraderBlock.Merchant,
                    "No completed stall/merchant");
            h.assertTrue(level.getBlockState(base.offset(3,1,1)).getLightEmission()==13
                    && level.getBlockState(base.offset(-3,1,1)).getLightEmission()==13,"Missing trader torch light");
            for (int x=-2; x<=2; x++) {
                var counter=base.offset(x,0,1);
                mate.setPos(Vec3.atBottomCenterOf(counter.south()));
                mate.openedTrader=false;
                var state=level.getBlockState(counter);
                PortBlockInteraction.stateUseWithoutItem(state, level,mate,new BlockHitResult(Vec3.atCenterOf(counter),Direction.SOUTH,counter,false));
                h.assertTrue(mate.openedTrader && !state.getShape(level,counter).isEmpty(), "Inactive counter at " + counter);
            }
            verifyTraderStock(h,mate);
            verifyCounterTrade(h, mate, FishPondQualifiedItemService.createItemStack("(O)791", 1).getItem(), FishPondQualifiedItemService.createItemStack("(O)88", 10));
            verifyCounterTrade(h, mate, ModItems.LUAU_SKIRT.get(), FishPondQualifiedItemService.createItemStack("(O)830", 50));
            verifyLuauSkirtEquipment(h, mate);
            var legacy = IslandTraderBlock.LEGACY_BASE;
            var marker = Blocks.GLASS.defaultBlockState();
            level.setBlockAndUpdate(legacy,level.getBlockState(base));
            level.setBlockAndUpdate(legacy.south(),marker);
            level.removeBlock(base,false);
            level.setBlockAndUpdate(base,marker);
            h.assertTrue(!IslandTraderBlock.structure(level,true) && level.getBlockState(legacy).is(ModBlocks.ISLAND_TRADER.get()),
                    "Blocked relocation removed the old stall");
            level.removeBlock(base,false);
            h.assertTrue(IslandTraderBlock.structure(level,true) && level.isEmptyBlock(legacy)
                    && level.getBlockEntity(base) instanceof IslandTraderBlock.Merchant
                    && level.getBlockState(legacy.south()).is(Blocks.GLASS), "Trader migration lost a player edit");
            StardewCraft.LOGGER.info("[West farm fixture] Trader construction, two lights, five counter cells, rotating stock and barter passed");
            verifyTigerGrove(h, level, mate, ledger, farm.getInstanceId());
            forced.forEach(chunk -> level.setChunkForced(chunk.x, chunk.z, false));
            InteriorRegionRegistry.applyFromJson(previous);
            farms.deleteFarm(owner.getUUID());
            farms.deleteFarm(guest.getUUID());
        }).thenSucceed();
    }
    private static List<BlockPos> shoreHarvest(ServerLevel level, AABB shore) {
        return BlockPos.betweenClosedStream(BlockPos.containing(shore.minX, shore.minY, shore.minZ),
                        BlockPos.containing(shore.maxX - 1, shore.maxY - 1, shore.maxZ - 1))
                .filter(pos -> IslandWestShore.isHarvest(level, pos, level.getBlockState(pos)))
                .map(BlockPos::immutable).toList();
    }

    private static void verifyTigerGrove(GameTestHelper h, ServerLevel level, Farmer mate, GoldenWalnutData walnuts, UUID farm) {
        var grove = new AABB(IslandTigerGrove.START).minmax(new AABB(IslandTigerGrove.END.above()));
        IslandTigerGrove.refresh(level);
        var wave = level.getEntitiesOfClass(GreenSlimeEntity.class, grove, GreenSlimeEntity::isAlive);
        h.assertTrue(wave.size() >= 2 && wave.size() <= 5 && wave.stream().allMatch(slime ->
                slime.getType() == ModEntities.TIGER_SLIME.get() && slime.getHealth() == 415
                        && level.getBlockState(slime.blockPosition().below()).is(ModBlocks.GRASS_BLOCK.get())),
                "No valid naturally spawned tiger grove wave: " + wave.size());
        IslandTigerGrove.refresh(level);
        h.assertTrue(level.getEntitiesOfClass(GreenSlimeEntity.class, grove, GreenSlimeEntity::isAlive).size() == wave.size(),
                "Returning to the grove duplicated the day's wave");
        int balance = walnuts.balance();
        var damage = level.damageSources().playerAttack(mate);
        var parent = com.stardew.craft.port.PortJava.getFirst(wave);
        var outsider = ModEntities.TIGER_SLIME.get().create(level);
        outsider.setPos(parent.position());
        outsider.initialize(1);
        MonsterFactory.add(level, outsider);
        outsider.hurt(damage, 10000);
        h.assertTrue(outsider.isDeadOrDying() && walnuts.limitedDrops(IslandTigerGrove.WALNUT) == 0
                && !IslandTigerGrove.mayMate(parent, outsider), "An untracked tiger slime joined the grove's rewards");

        var child = ModEntities.TIGER_SLIME.get().create(level);
        child.setPos(parent.position());
        child.initialize(parent.monsterState().context().offspring());
        h.assertTrue(MonsterFactory.addOffspring(level, child), "Could not add grove descendant fixture");
        IslandTigerGrove.offspringAdded(parent, child, level);
        // Simulate unload and reload while players clear the rest of the grove.
        var saved = child.saveWithoutId(new net.minecraft.nbt.CompoundTag());
        child.discard();
        for (var slime : wave) {
            slime.hurt(damage, 10000);
            h.assertTrue(slime.isDeadOrDying() && walnuts.limitedDrops(IslandTigerGrove.WALNUT) == 0,
                    "An unloaded living member did not count toward clearing the grove");
        }
        var restored = ModEntities.TIGER_SLIME.get().create(level);
        restored.load(saved);
        h.assertTrue(MonsterFactory.add(level, restored), "Could not reload the saved grove member");
        restored.hurt(damage, 10000);
        var drops = level.getEntitiesOfClass(ItemEntity.class, grove.inflate(2),
                item -> item.getItem().is(ModItems.GOLDEN_WALNUT.get()));
        h.assertTrue(restored.isDeadOrDying() && walnuts.limitedDrops(IslandTigerGrove.WALNUT) == 1
                && walnuts.balance() == balance && drops.size() == 1
                && WalnutDebris.owner(com.stardew.craft.port.PortJava.getFirst(drops).getItem()).orElseThrow().equals(farm),
                "The last actual member did not drop exactly one walnut for the host farm");

        var clock = StardewTimeManager.get();
        int day = clock.getCurrentDay();
        try {
            clock.setCurrentDay(day + 1);
            IslandTigerGrove.refresh(level);
            var next = level.getEntitiesOfClass(GreenSlimeEntity.class, grove, GreenSlimeEntity::isAlive);
            h.assertTrue(!next.isEmpty(), "The grove did not refresh on the next day");
            com.stardew.craft.port.PortJava.getFirst(next).hurt(damage, 10000);
            clock.setCurrentDay(day + 2);
            next.forEach(GreenSlimeEntity::tick);
            h.assertTrue(next.stream().allMatch(GreenSlimeEntity::isRemoved)
                            && walnuts.limitedDrops(IslandTigerGrove.WALNUT) == 1,
                    "Overnight cleanup left old residents or repeated the walnut reward");
        } finally {
            clock.setCurrentDay(day);
        }
        StardewCraft.LOGGER.info("[West farm fixture] Tiger grove passed: population, accepted kills, unloaded offspring, shared last-member walnut and overnight cleanup");
    }

    private static void verifyShoreHarvest(GameTestHelper h, ServerLevel level, AABB shore, Farmer mate, Farmer guest) {
        var furnishing = new BlockPos(112, 60, 1923);
        var original = level.getBlockState(furnishing);
        level.setBlockAndUpdate(furnishing, Blocks.GLASS.defaultBlockState());
        IslandWestShore.refresh(level, 1);
        // Catch up after several weeks without loading the island.
        for (int i = 0; i < 4; i++) IslandWestShore.refresh(level, 90);
        var spawned = shoreHarvest(level, shore);
        var stones = spawned.stream().filter(pos -> level.getBlockState(pos).is(ModBlocks.MINE_STONE_25.get())).toList();
        var pools = spawned.stream().filter(pos -> !stones.contains(pos)).toList();
        h.assertTrue(stones.size() == 10 && !pools.isEmpty() && pools.size() <= 5,
                "Daily shore populations or caps failed: " + stones.size() + "/" + pools.size());
        h.assertTrue(level.getBlockState(furnishing).is(Blocks.GLASS)
                && spawned.stream().allMatch(pos -> level.getBlockState(pos.below()).is(net.minecraft.tags.BlockTags.SAND)
                && level.getFluidState(pos).isEmpty()), "Spawns overwrote scenery or appeared in water");
        level.setBlockAndUpdate(furnishing, original);

        var stone = com.stardew.craft.port.PortJava.getFirst(stones);
        var shell = com.stardew.craft.port.PortJava.getFirst(pools);
        mate.setGameMode(GameType.SURVIVAL);
        guest.setGameMode(GameType.SURVIVAL);
        for (var player : List.of(mate, guest)) {
            player.setPos(Vec3.atBottomCenterOf(stone.south()));
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.COPPER_PICKAXE.get()));
            PlayerDataManager.getPlayerData(player).setEnergy(100);
        }
        h.assertTrue(!guest.gameMode.destroyBlock(stone), "Visitor mined a shared mussel stone");
        h.assertTrue(mate.gameMode.destroyBlock(stone) && level.isEmptyBlock(stone), "Farm member could not mine mussel stone");
        int mussels = level.getEntitiesOfClass(ItemEntity.class, new AABB(stone).inflate(1),
                        drop -> drop.getItem().is(ModItems.MUSSEL.get())).stream()
                .mapToInt(drop -> drop.getItem().getCount()).sum();
        h.assertTrue(mussels >= 2 && mussels <= 4, "Wrong mussel mining yield: " + mussels);

        var hit = new BlockHitResult(Vec3.atCenterOf(shell), Direction.SOUTH, shell, false);
        guest.setPos(Vec3.atBottomCenterOf(shell.south()));
        mate.setPos(Vec3.atBottomCenterOf(shell.south()));
        guest.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        mate.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        guest.gameMode.useItemOn(guest, level, ItemStack.EMPTY, InteractionHand.MAIN_HAND, hit);
        h.assertTrue(!level.isEmptyBlock(shell), "Visitor picked shared tide-pool forage");
        mate.gameMode.useItemOn(mate, level, ItemStack.EMPTY, InteractionHand.MAIN_HAND, hit);
        h.assertTrue(level.isEmptyBlock(shell), "Farm member could not pick tide-pool forage");
        int shoreCount = shoreHarvest(level, shore).size();
        IslandWestShore.refresh(level, 90);
        h.assertTrue(shoreHarvest(level, shore).size() == shoreCount, "Same day refreshed the shore twice");
        IslandWestShore.refresh(level, 91);
        h.assertTrue(stones.subList(1, stones.size()).stream().allMatch(pos ->
                level.getBlockState(pos).is(ModBlocks.MINE_STONE_25.get())), "Weekly cleanup removed mussel stones");
        StardewCraft.LOGGER.info("[West farm fixture] Shore passed: {} stones, {} shells, natural placement, mining yield, shared access, catch-up and one update per day",
                stones.size(), pools.size());
    }

    private static void verifyWildGinger(GameTestHelper h, ServerLevel level, Farmer mate, Farmer guest) {
        for (int x = 5; x <= 7; x++) for (int z = 117; z <= 119; z++) level.getChunk(x, z);
        var occupied = new BlockPos(89, 60, 1887);
        var oldState = level.getBlockState(occupied);
        level.setBlockAndUpdate(occupied, Blocks.GLASS.defaultBlockState());
        List<BlockPos> plants = List.of();
        int day = 1;
        while (day < 30 && plants.size() < 2) {
            IslandWildGinger.refresh(level, ++day);
            plants = wildGingerAt(level, new BlockPos(87,60,1883), new BlockPos(116,60,1912));
        }
        h.assertTrue(plants.size() >= 2 && plants.size() <= 80, "No natural wild ginger on the lower dirt patches");
        h.assertTrue(level.getBlockState(occupied).is(Blocks.GLASS) && plants.stream().allMatch(pos ->
                level.getBlockState(pos.below()).is(ModBlocks.DIRT.get()) && !IslandFarmField.cultivation(level, pos)
                        && level.getBlockEntity(pos) instanceof WildGingerBlock.Plant), "Wild ginger overwrote scenery or spawned outside its soil");
        level.setBlockAndUpdate(occupied, oldState);

        var first = com.stardew.craft.port.PortJava.getFirst(plants);
        var tool = new ItemStack(ModItems.HOE.get());
        var hit = new BlockHitResult(Vec3.atCenterOf(first.below()), Direction.UP, first.below(), false);
        guest.setPos(Vec3.atBottomCenterOf(first.south()));
        mate.setPos(Vec3.atBottomCenterOf(first.south()));
        guest.setItemInHand(InteractionHand.MAIN_HAND, tool.copy());
        guest.gameMode.useItemOn(guest, level, guest.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
        h.assertTrue(WildGingerBlock.isPlant(level.getBlockState(first)), "Visitor harvested wild ginger");

        mate.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        mate.gameMode.useItemOn(mate, level, ItemStack.EMPTY, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(first), Direction.UP, first, false));
        h.assertTrue(WildGingerBlock.isPlant(level.getBlockState(first)), "Hand picking harvested wild ginger");

        mate.setItemInHand(InteractionHand.MAIN_HAND, tool);
        var use = mate.gameMode.useItemOn(mate, level, tool, InteractionHand.MAIN_HAND, hit);
        var ginger = new ResourceLocation("stardewcraft", "ginger");
        var drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(first).inflate(1), entity ->
                net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(entity.getItem().getItem()).equals(ginger));
        h.assertTrue(level.isEmptyBlock(first) && level.getBlockState(first.below()).is(ModBlocks.DIRT.get())
                        && drops.size() == 1 && com.stardew.craft.port.PortJava.getFirst(drops).getItem().getCount() == 1,
                "Normal hoe should yield one ginger and preserve the authored dirt: " + use
                        + ", " + level.getBlockState(first) + " over " + level.getBlockState(first.below())
                        + ", drops " + drops.size() + ", allowed " + IslandWildGinger.canDig(mate, first));
        IslandWildGinger.refresh(level, day);
        h.assertTrue(level.isEmptyBlock(first), "Same day regrew a harvested plant");
        var remaining = com.stardew.craft.port.PortJava.getLast(plants);
        var charged = new ItemStack(ModItems.COPPER_HOE.get());
        mate.setItemInHand(InteractionHand.MAIN_HAND, charged);
        mate.setPos(Vec3.atBottomCenterOf(remaining));
        mate.setXRot(90);
        var hoe = (com.stardew.craft.item.tool.HoeItem) charged.getItem();
        hoe.releaseUsing(charged, level, mate, hoe.getUseDuration(charged) - 12);
        h.assertTrue(level.isEmptyBlock(remaining), "Charged hoe did not uproot the plant");
        mate.setXRot(0);
        level.setBlockAndUpdate(first, Blocks.GLASS.defaultBlockState());
        IslandWildGinger.refresh(level, ++day);
        h.assertTrue(level.getBlockState(first).is(Blocks.GLASS), "Next day's plant cleanup removed a player edit");

        // The upper terrace loads later and must receive the current date rather than yesterday's plants.
        level.getChunk(9, 113);
        List<BlockPos> upper = List.of();
        for (int end = day + 25; upper.isEmpty() && day <= end; day++) {
            IslandWildGinger.refresh(level, day);
            upper = wildGingerAt(level, new BlockPos(148,66,1811), new BlockPos(156,66,1819));
        }
        h.assertTrue(!upper.isEmpty(), "No natural wild ginger on the upper terrace");
        mate.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        guest.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        StardewCraft.LOGGER.info("[West farm fixture] Wild ginger passed: upper and lower sites, hoe-only harvest, one item, same-day protection and overnight refresh");
    }

    private static List<BlockPos> wildGingerAt(ServerLevel level, BlockPos min, BlockPos max) {
        return BlockPos.betweenClosedStream(min, max)
                .filter(pos -> WildGingerBlock.isPlant(level.getBlockState(pos))).map(BlockPos::immutable).toList();
    }

    private static void verifyWinterHoney(GameTestHelper h, ServerLevel level, BlockPos field, Farmer farmer) {
        var clock = StardewTimeManager.get();
        int season = clock.getCurrentSeason();
        clock.setCurrentSeason(3);
        try {
            var state = ModBlocks.BEE_HOUSE.get().defaultBlockState();
            level.setBlockAndUpdate(field, state);
            var hive = (BeeHouseBlockEntity) level.getBlockEntity(field);
            BeeHouseBlockEntity.serverTick(level, field, state, hive);
            h.assertTrue(hive.getRemainingAbsMinutes() > 0, "Island hive did not start in mainland winter");
            hive.advanceDays(5);
            BeeHouseBlockEntity.serverTick(level, field, state, hive);
            h.assertTrue(hive.isReady() && FarmComputerReport.create(level, field, farmer).machinesReady() > 0,
                    "Ready winter honey was missing from the island report");
        } finally {
            clock.setCurrentSeason(season);
        }
    }

    private static void verifyAuthoredPalms(GameTestHelper h, ServerLevel level) {
        var id = new ResourceLocation("stardewcraft", "island_coconut_palms/authored.json");
        int west = 0, north = 0, fruitCells = 0;
        try (var reader = level.getServer().getResourceManager().openAsReader(id)) {
            var trees = JsonParser.parseReader(reader).getAsJsonObject().getAsJsonArray("trees");
            for (var tree : trees) {
                var site = tree.getAsJsonObject();
                var source = site.getAsJsonArray("source").get(0).getAsString();
                if ("IslandWest".equals(source)) west++;
                if ("IslandNorth".equals(source)) north++;
                for (var cell : site.getAsJsonArray("other_fruit")) {
                    var xyz = cell.getAsJsonArray();
                    var at = new BlockPos(xyz.get(0).getAsInt(), xyz.get(1).getAsInt(), xyz.get(2).getAsInt());
                    h.assertTrue(level.getBlockState(at).is(ModBlocks.PALM_COCONUT_BLOCK.get()), "Missing coconut at " + at);
                    fruitCells++;
                }
                fruitCells++;
                for (String part : List.of("root", "fruit")) {
                    var xyz = site.getAsJsonArray(part);
                    var at = new BlockPos(xyz.get(0).getAsInt(), xyz.get(1).getAsInt(), xyz.get(2).getAsInt());
                    var block = part.equals("root") ? ModBlocks.PALM_WOOD.get() : ModBlocks.PALM_COCONUT_BLOCK.get();
                    h.assertTrue(level.getBlockState(at).is(block), "Missing authored " + part + " at " + at);
                }
            }
            h.assertTrue(west == 23 && north == 9 && trees.size() == 32 && fruitCells == 112, "Wrong regional palm totals");
        } catch (java.io.IOException e) {
            throw new IllegalStateException("Could not read bundled coconut palm sites", e);
        }
    }

    private static void verifyTraderStock(GameTestHelper h, Farmer buyer) {
        var clock=StardewTimeManager.get();
        int oldDay=clock.getCurrentDay();
        var shop=ShopRegistry.get("IslandTrade");
        h.assertTrue(shop.items().size()==23,"Missing registered Island Trader stock");
        String[] weekly={"small_cap","ginger_palm_wall_ornament_left","bluebird_mask","ginger_volcano_photo",
                "deluxe_cowboy_hat","ginger_oceanic_rug","ginger_tropical_bed"};
        try {
            for (int day=1;day<=7;day++) {
                clock.setCurrentDay(day);
                var stock=ShopRegistry.getFilteredItemsForPlayer("IslandTrade",shop,buyer).stream()
                        .map(entry -> entry.itemId()).collect(Collectors.toSet());
                for (int i=0;i<weekly.length;i++) h.assertTrue(stock.contains("stardewcraft:"+weekly[i])==(day==i+1),
                        "Wrong rotating item on day "+day);
                h.assertTrue(stock.contains("stardewcraft:wild_double_bed"), "Missing daily wild double bed");
                h.assertTrue(stock.contains("stardewcraft:tropical_single_bed"), "Missing daily tropical single bed");
                h.assertTrue(stock.contains("stardewcraft:ginger_tropical_chair")==(day%2==0),"Chair parity");
            }
            clock.setCurrentDay(28);
            var data=PlayerDataManager.getPlayerData(buyer);
            data.incrementStat(IslandTraderBlock.KILLS,50);
            h.assertTrue(ShopRegistry.getFilteredItemsForPlayer("IslandTrade",shop,buyer).stream()
                    .noneMatch(e->e.itemId().endsWith(":galaxy_soul")), "Early Galaxy Soul");
            data.incrementStat(IslandTraderBlock.KILLS,1);
            h.assertTrue(ShopRegistry.getFilteredItemsForPlayer("IslandTrade",shop,buyer).stream()
                    .anyMatch(e->e.itemId().endsWith(":galaxy_soul") && e.tradeItemCount()==10), "Galaxy Soul missing at 51 kills");
        } finally { clock.setCurrentDay(oldDay); }
    }
    private static void verifyLuauSkirtEquipment(GameTestHelper h, Farmer mate) {
        var level = mate.serverLevel();
        var inventory = mate.getInventory();
        int slot = inventory.findSlotMatchingItem(new ItemStack(ModItems.LUAU_SKIRT.get()));
        h.assertTrue(slot >= 0, "Luau skirt missing after barter");
        var skirt = inventory.getItem(slot);
        var tailor = new com.stardew.craft.menu.TailoringMenu(1, inventory);
        tailor.getSlot(0).set(skirt.copy());
        tailor.getSlot(1).set(new ItemStack(ModItems.BLUEBERRY.get()));
        h.assertTrue(!tailor.validRecipe() && !tailor.clickMenuButton(mate, 0), "Luau skirt accepted dye");
        var data = PlayerDataManager.getPlayerData(mate);
        h.assertTrue(com.stardew.craft.network.payload.EquipmentActionPayload.tryQuickEquip(mate, skirt)
                && data.getEquippedPantsStack().is(ModItems.LUAU_SKIRT.get()), "Luau skirt could not be worn");
        var cabinet = new com.stardew.craft.blockentity.WardrobeBlockEntity(BlockPos.ZERO, ModBlocks.OAK_WARDROBE.get().defaultBlockState());
        h.assertTrue(cabinet.addFromInventory(data.getEquippedPantsStack()), "Wardrobe rejected Luau skirt");
        data.setEquippedPantsStack(ItemStack.EMPTY);
        var restored = new com.stardew.craft.blockentity.WardrobeBlockEntity(BlockPos.ZERO, cabinet.getBlockState());
        restored.load(cabinet.saveWithFullMetadata());
        h.assertTrue(ItemStack.isSameItemSameTags(new ItemStack(ModItems.LUAU_SKIRT.get()), restored.removeAt(0)),
                "Stored Luau skirt changed on reload");
    }

    private static void verifyCounterTrade(GameTestHelper h, Farmer buyer, net.minecraft.world.item.Item product, ItemStack payment) {
        var registry = net.minecraft.core.registries.BuiltInRegistries.ITEM;
        String itemId = registry.getKey(product).toString();
        int cost = payment.getCount();
        var stock = ShopRegistry.getFilteredItemsForPlayer("IslandTrade", ShopRegistry.get("IslandTrade"), buyer);
        var offer = stock.stream().filter(entry -> itemId.equals(entry.itemId())).findFirst().orElseThrow();
        h.assertTrue(registry.getKey(payment.getItem()).toString().equals(offer.tradeItemId()) && offer.tradeItemCount() == cost,
                "Island Trader quoted the wrong payment");
        var context = (IPayloadContext) java.lang.reflect.Proxy.newProxyInstance(IPayloadContext.class.getClassLoader(),
                new Class<?>[]{IPayloadContext.class}, (proxy, method, args) -> switch (method.getName()) {
                    case "player" -> buyer;
                    case "enqueueWork" -> {
                        ((Runnable) args[0]).run();
                        yield java.util.concurrent.CompletableFuture.completedFuture(null);
                    }
                    default -> throw new AssertionError(method.getName());
                });
        var buy = new ShopPurchasePayload("IslandTrade", stock.indexOf(offer), itemId, 1);
        var collect = new ShopPickupPayload(itemId, 1, -1);
        var inventory = buyer.getInventory();
        inventory.setItem(8, payment.copyWithCount(cost - 1));
        ShopPurchasePayload.handle(buy, context);
        ShopPickupPayload.handle(collect, context);
        h.assertTrue(inventory.countItem(payment.getItem()) == cost - 1 && inventory.countItem(product) == 0,
                "Underpaid barter " + itemId);
        inventory.setItem(8, payment.copy());
        var atCounter = buyer.position();
        buyer.setPos(atCounter.add(0, 0, 16));
        ShopPurchasePayload.handle(buy, context);
        ShopPickupPayload.handle(collect, context);
        h.assertTrue(inventory.countItem(payment.getItem()) == cost && inventory.countItem(product) == 0,
                "A stale shop screen allowed a remote trade");
        buyer.setPos(atCounter);
        ShopPurchasePayload.handle(buy, context);
        ShopPickupPayload.handle(collect, context);
        ShopPickupPayload.handle(collect, context);
        h.assertTrue(inventory.countItem(payment.getItem()) == 0
                && inventory.countItem(product) == 1, "Wrong payment or duplicate delivery for " + itemId);
    }

    private static void verifyCoconutHarvest(GameTestHelper h, ServerLevel level, Farmer owner, Farmer mate, Farmer guest,
                                            UUID farm, GoldenWalnutData ledger) {
        BlockPos root = new BlockPos(194, 66, 1815);
        level.getChunkAt(root);
        level.getChunkAt(root.west());
        var clock = StardewTimeManager.get();
        int originalYear = clock.getCurrentYear(), originalSeason = clock.getCurrentSeason(), originalDay = clock.getCurrentDay();
        int ripe = 1;
        for (; ripe <= 4096; ripe++) {
            var roll = StardewDeterministicRandom.create(ripe, level.getSeed() / 2,
                    root.asLong(), farm.getMostSignificantBits(), farm.getLeastSignificantBits());
            if (roll.nextDouble() < .15 && roll.nextDouble() < .1) break;
        }
        h.assertTrue(ripe <= 4096, "Could not select a ripe coconut test date");
        clock.setCurrentYear(1 + (ripe - 1) / 112);
        clock.setCurrentSeason((ripe - 1) / 28 % 4);
        clock.setCurrentDay(1 + (ripe - 1) % 28);
        try {
            BlockPos approach = BlockPos.betweenClosedStream(root.offset(-3,-2,-3), root.offset(3,2,3))
                    .filter(pos -> level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP)
                            && level.noCollision(new AABB(pos.getX()+.2, pos.getY(), pos.getZ()+.2,
                            pos.getX()+.8, pos.getY()+1.85, pos.getZ()+.8))
                            && Vec3.atBottomCenterOf(pos).add(0, 1.62, 0).distanceToSqr(Vec3.atCenterOf(root)) < 16)
                    .map(BlockPos::immutable)
                    .min(java.util.Comparator.comparingDouble(pos -> pos.distSqr(root))).orElseThrow();
            for (Farmer visitor : List.of(owner, mate, guest)) visitor.setPos(Vec3.atBottomCenterOf(approach));
            h.assertTrue(!IslandCoconutPalms.canShake(guest, root) && IslandCoconutPalms.canShake(owner, root), "Palm permission owner=" + IslandCoconutPalms.canShake(owner,root) + " guest=" + IslandCoconutPalms.canShake(guest,root) + " root=" + level.getBlockState(root) + " fruit=" + level.getBlockState(new BlockPos(193,71,1815)) + " host=" + IslandWeather.host(level, root) + " hand=" + owner.getMainHandItem());
            BlockPos fruit = new BlockPos(193,71,1815);
            IslandCoconutPalms.refreshAt(level, root);
            var ripeFruit = level.getBlockState(fruit);
            h.assertTrue(!ripeFruit.getValue(PalmCoconutBlock.DORMANT)
                    && ripeFruit.getRenderShape() == net.minecraft.world.level.block.RenderShape.MODEL
                    && !ripeFruit.getCollisionShape(level, fruit).isEmpty(), "Ripe fruit was hidden");
            for (Farmer picker : List.of(owner, mate)) {
                var hit = new BlockHitResult(Vec3.atCenterOf(root), Direction.SOUTH, root, false);
                var event = new PlayerInteractEvent.RightClickBlock(picker, InteractionHand.MAIN_HAND, root, hit);
                WildTreeShakeEvents.onRightClickBlock(event);
                h.assertTrue(event.isCanceled(), "Tree gesture not handled");
            }
            IslandCoconutPalms.refreshAt(level, root);
            var bare = level.getBlockState(fruit);
            h.assertTrue(bare.getValue(PalmCoconutBlock.DORMANT) && bare.getCollisionShape(level, fruit).isEmpty()
                    && bare.getShape(level, fruit).isEmpty() && bare.getLightBlock(level, fruit) == 0
                    && bare.getRenderShape() == net.minecraft.world.level.block.RenderShape.INVISIBLE,
                    "Harvested fruit still obstructs the canopy");
            var around = new AABB(root).inflate(5).expandTowards(0, 12, 0);
            var drops = level.getEntitiesOfClass(ItemEntity.class, around);
            var gold = drops.stream().filter(e -> FishPondQualifiedItemService
                    .matches("(O)791", e.getItem())).toList();
            h.assertTrue(gold.size() == 1 && drops.stream().filter(e -> FishPondQualifiedItemService
                    .matches("(O)88", e.getItem())).count() == 1, "Shared palm drops: " + drops.stream().map(e -> e.getItem().toString()).toList() + ", date " + clock.getAbsoluteDay() + "/" + ripe + ", host " + IslandWeather.host(level,root)
                    + ", harvest " + level.getServer().getCommandStorage().get(net.minecraft.resources.ResourceLocation
                    .fromNamespaceAndPath("stardewcraft","coconut_palms/" + farm)));
            var item = com.stardew.craft.port.PortJava.getFirst(gold);
            h.assertTrue(item.getY() > owner.getY() + 1, "Low fruit spawn: " + item.position() + " from " + approach);
            for (int tick = 0; tick < 80 && (item.hasPickUpDelay() || item.distanceToSqr(owner) > 2.25); tick++) item.tick();
            h.assertTrue(!item.hasPickUpDelay() && item.distanceToSqr(owner) <= 2.25, "Palm fruit landed out of reach");
            item.playerTouch(owner);
            int slot = owner.getInventory().findSlotMatchingItem(FishPondQualifiedItemService.createItemStack("(O)791", 1));
            h.assertTrue(slot >= 0, "Dropped coconut could not be picked up");
            PlayerStardewDataAPI.setMoney(owner, 25);
            GeodeLootService.handleGeodeCrack(owner, slot);
            h.assertTrue(ShopRegistry.getFilteredItemsForPlayer("IslandTrade", ShopRegistry.get("IslandTrade"), mate)
                    .stream().noneMatch(entry -> entry.itemId().equals("stardewcraft:golden_coconut")),
                    "Trader unlocked before first coconut was delivered");
            GeodeLootService.handleGeodeClaim(owner);
            GeodeLootService.handleGeodeClaim(owner);
            h.assertTrue(ledger.balance() == 1 && ledger.goldenCoconutCracked()
                    && PlayerStardewDataAPI.getMoney(owner) == 0, "First coconut reward or price");
            int next = ripe + 1;
            while (StardewDeterministicRandom.create(next, level.getSeed() / 2, root.asLong(),
                    farm.getMostSignificantBits(), farm.getLeastSignificantBits()).nextDouble() >= .15) next++;
            clock.setCurrentYear(1 + (next - 1) / 112);
            clock.setCurrentSeason((next - 1) / 28 % 4);
            clock.setCurrentDay(1 + (next - 1) % 28);
            IslandCoconutPalms.refreshAt(level, root);
            h.assertTrue(!level.getBlockState(fruit).getValue(PalmCoconutBlock.DORMANT), "Fruit did not regrow on a later ripe date");
            StardewCraft.LOGGER.info("[West farm fixture] All 32 sites, shared harvest and first coconut passed");
        } finally {
            level.setChunkForced(root.getX() >> 4, root.getZ() >> 4, false);
            clock.setCurrentDay(originalDay);
            clock.setCurrentSeason(originalSeason);
            clock.setCurrentYear(originalYear);
        }
    }

    private static void verifyIslandDigging(GameTestHelper h, ServerLevel level, Farmer farmer, Farmer guest, BlockPos crop) {
        var center = crop.south(4);
        farmer.setPos(Vec3.atBottomCenterOf(center));
        guest.setPos(Vec3.atBottomCenterOf(center));
        h.assertTrue(TreasureTotemService.canActivateAt(farmer)
                && !TreasureTotemService.canActivateAt(guest), "Island totem permissions");
        TreasureTotemService.activate(farmer);
        var marker = BlockPos.betweenClosedStream(center.offset(-3,0,-3), center.offset(3,0,3))
                .filter(p -> level.getBlockState(p).is(ModBlocks.ARTIFACT_SPOT.get())).findFirst().map(BlockPos::immutable).orElse(null);
        h.assertTrue(marker != null, "Treasure totem placed no dig sites");
        var hoe = new ItemStack(Items.IRON_HOE);
        h.assertTrue(!ArtifactSpotDigService.dig(level, marker, guest, hoe)
                && ArtifactSpotDigService.dig(level, marker, farmer, hoe)
                && !ArtifactSpotDigService.dig(level, marker, farmer, hoe)
                && level.getBlockState(marker.below()).is(ModBlocks.FARMLAND.get()), "Dig permission, soil or repeated drops");
        int day = ArtifactSpotSpawnService.totalDays();
        for (BlockPos pos : BlockPos.betweenClosed(new BlockPos(125, 59, 1884), new BlockPos(152, 59, 1906))) {
            int x = pos.getX();
            var source = StardewDeterministicRandom.create(day, level.getSeed() / 2, x * 2000L, pos.getZ(), 0);
            if (source.nextDouble() >= .33) continue;
            int count = source.nextInt(3) + 2;
            var drops = ArtifactDropService.rollDrops(level, pos, farmer, hoe);
            long tubers = drops.stream().filter(stack -> FishPondQualifiedItemService
                    .matches("(O)831", stack)).mapToInt(ItemStack::getCount).sum();
            h.assertTrue(tubers == count, "Expected " + count + " taro tubers, got " + tubers);
            return;
        }
        h.fail("No taro position found in surveyed test row");
    }

    /** Exercise the same per-player face that the summit places once the host farm reaches perfection. */
    public static ItemStack claimTailoringMask(GameTestHelper h, ServerLevel level, FakePlayer farmer, FakePlayer visitor) {
        farmer.setPos(7.6, 94.25, 35.4);
        visitor.setPos(farmer.position());
        var bounds = farmer.getBoundingBox().inflate(3);
        CalderaMaskEntity.showFor(farmer, level);
        h.assertTrue(level.getEntitiesOfClass(CalderaMaskEntity.class, bounds).isEmpty(), "Mask appeared before host perfection");
        PlayerDataManager.getPlayerData(farmer).addMailFlag("Farm_Eternal");
        CalderaMaskEntity.showFor(farmer, level);
        var face = com.stardew.craft.port.PortJava.getFirst(level.getEntitiesOfClass(CalderaMaskEntity.class, bounds));
        h.assertTrue(face.broadcastToPlayer(farmer) && !face.broadcastToPlayer(visitor)
                && !face.interact(visitor, InteractionHand.MAIN_HAND).consumesAction(), "Another player can take this mask");
        for (int slot = 0; slot < 36; slot++) farmer.getInventory().setItem(slot, new ItemStack(Items.STONE, 64));
        face.interact(farmer, InteractionHand.MAIN_HAND);
        var data = PlayerDataManager.getPlayerData(farmer);
        h.assertTrue(face.isAlive() && !data.hasMailFlag("gotCAMask"), "Full bag spent a personal mask claim");
        farmer.getInventory().setItem(0, ItemStack.EMPTY);
        face.interact(farmer, InteractionHand.MAIN_HAND);
        h.assertTrue(!face.isAlive() && data.hasMailFlag("gotCAMask"), "Summit mask claim not recorded");
        CalderaMaskEntity.showFor(farmer, level);
        h.assertTrue(level.getEntitiesOfClass(CalderaMaskEntity.class, bounds).isEmpty(), "Personal mask could be claimed again");
        return farmer.getInventory().removeItem(0, 1);
    }

}
