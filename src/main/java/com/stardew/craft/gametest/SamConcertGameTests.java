package com.stardew.craft.gametest;

import com.mojang.authlib.GameProfile;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.cutscene.CutsceneSystem;
import com.stardew.craft.cutscene.data.EventRegistry;
import com.stardew.craft.cutscene.network.*;
import com.stardew.craft.cutscene.server.*;
import com.stardew.craft.farm.FarmInstanceRegistry;
import com.stardew.craft.farm.FarmType;
import com.stardew.craft.mail.MailService;
import com.stardew.craft.npc.runtime.NpcDialogueEventData;
import com.stardew.craft.npc.runtime.NpcFriendshipDataManager;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.time.StardewTimeManager;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.network.payload.ShopPurchasePayload;
import com.stardew.craft.network.payload.OpenObjectDialoguePayload;
import com.stardew.craft.network.payload.OpenNpcDialogueScreenPayload;
import com.stardew.craft.npc.runtime.NpcInteractionService;
import com.stardew.craft.npc.runtime.NpcSpawnManager;
import com.stardew.craft.player.PlayerStardewDataAPI;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import com.stardew.craft.port.net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.server.level.ServerLevel;
import com.stardew.craft.port.net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayer;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import com.stardew.craft.port.net.neoforged.neoforge.network.handling.IPayloadContext;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

@GameTestHolder("stardewcraft_sam_show")
@PrefixGameTestTemplate(false)
public final class SamConcertGameTests {
    private static final class Attendee extends FakePlayer {
        TriggerEventPayload session;
        final java.util.Map<String, Vec3> anchors = new java.util.HashMap<>();
        final IPayloadContext context;
        Object lastDialogue;

        Attendee(ServerLevel level) {
            super(level, new GameProfile(UUID.randomUUID(), "ConcertGuest"));
            connection = new ServerGamePacketListenerImpl(level.getServer(), new Connection(PacketFlow.SERVERBOUND),
                    this) {
                @Override public void send(Packet<?> packet) {
                    if (ClientboundCustomPayloadPacket.unwrap(packet) instanceof ClientboundCustomPayloadPacket message) {
                        if (message.payload() instanceof OpenObjectDialoguePayload || message.payload() instanceof OpenNpcDialogueScreenPayload)
                            lastDialogue = message.payload();
                        if (message.payload() instanceof TriggerEventPayload start) session = start;
                        if (message.payload() instanceof CutsceneAnchorPayload point)
                            anchors.put(point.name(), new Vec3(point.x(), point.y(), point.z()));
                    }
                }
            };
            context = (IPayloadContext) java.lang.reflect.Proxy.newProxyInstance(IPayloadContext.class.getClassLoader(),
                    new Class<?>[]{IPayloadContext.class}, (proxy, method, args) -> switch (method.getName()) {
                        case "player" -> this;
                        case "enqueueWork" -> {
                            ((Runnable) args[0]).run();
                            yield CompletableFuture.completedFuture(null);
                        }
                        default -> throw new AssertionError(method.getName());
                    });
        }

        @Override public void teleportTo(ServerLevel target, double x, double y, double z, float yaw, float pitch) {
            setServerLevel(target);
            setPos(x, y, z);
            setYRot(yaw);
            setXRot(pitch);
        }

        void action(String name, String value) {
            var script = EventRegistry.getById(session.eventId()).rawCommands();
            for (int token = 0; token < script.size(); token++)
                if (name.equals(script.get(token).get("cmd").getAsString())) {
                    CutsceneServerActionPayload.handle(new CutsceneServerActionPayload(
                            session.eventId(),session.sessionId(),token,name,value), context);
                    return;
                }
            throw new AssertionError("Missing script action " + name);
        }

        void finish() {
            MarkEventSeenPayload.handle(new MarkEventSeenPayload(session.eventId(),session.sessionId()),context);
            session = null;
        }
    }

    @GameTest(templateNamespace = "stardewcraft_sam_show", template = "empty")
    public static void concertRegistryRoundTrip(GameTestHelper h) {
        h.assertTrue("sam_concert".equals(EventRegistry.canonicalId("4081148"))
                && "sam_concert_invitation".equals(EventRegistry.canonicalId("47")),
                "Original event IDs must resolve in the synchronized registry");
        var sync = SyncEventRegistryPayload.current();
        var buffer = io.netty.buffer.Unpooled.buffer();
        try {
            SyncEventRegistryPayload.STREAM_CODEC.encode(buffer,sync);
            h.assertTrue(SyncEventRegistryPayload.STREAM_CODEC.decode(buffer).eventJsonMap().equals(sync.eventJsonMap()),
                    "Dedicated login truncated the concert script");
        } finally {
            buffer.release();
        }
        h.succeed();
    }

    // The vanilla GameTestServer constructs only vanilla dimensions. The route
    // requires the registered farm and venue in a dedicated server's world set.
    private static void pierreBouquetAndSamDating(GameTestHelper h) {
        var level = h.getLevel().getServer().getLevel(ModDimensions.STARDEW_VALLEY);
        var chunk = new net.minecraft.world.level.ChunkPos(new BlockPos(-11, 65, 44));
        boolean wasForced = level.getForcedChunks().contains(chunk.toLong());
        level.setChunkForced(chunk.x, chunk.z, true);
        h.runAfterDelay(10, () -> {
            try {
                checkBouquetAndDating(h, level);
            } finally {
                if (!wasForced) level.setChunkForced(chunk.x, chunk.z, false);
            }
        });
    }

    private static void checkBouquetAndDating(GameTestHelper h, ServerLevel level) {
        var first = new Attendee(level);
        var other = new Attendee(level);
        var friendships = NpcFriendshipDataManager.get(level);
        var sam = friendships.getOrCreate(first.getUUID(), "sam");
        var neighbour = friendships.getOrCreate(other.getUUID(), "sam");
        level.getChunkAt(new BlockPos(-11, 65, 44));
        var npc = NpcSpawnManager.getTrackedNpc(level, "sam");
        if (npc == null) {
            npc = com.stardew.craft.entity.ModEntities.STARDEW_NPC.get().create(level);
            npc.setNpcId("sam");
            npc.setPos(-10.5, 65, 44.5);
            level.getChunkAt(npc.blockPosition());
            h.assertTrue(level.addFreshEntity(npc), "Test Sam rejected on join");
        }
        h.assertTrue(NpcSpawnManager.getTrackedNpc(level, "sam") == npc, "Test Sam is outside the active entity lookup");
        first.setPos(npc.position());
        other.setPos(npc.position());
        int money = 500;
        PlayerStardewDataAPI.setMoney(first, money);
        var purchase = new ShopPurchasePayload("SeedShop", -1, "stardewcraft:bouquet", 1);
        sam.addPoints(1999, 2249);
        friendships.getOrCreate(first.getUUID(), "jodi").addPoints(2500, 2749);
        ShopPurchasePayload.handle(purchase, first.context);
        h.assertTrue(PlayerStardewDataAPI.getMoney(first) == money, "Bouquet offered below eight datable hearts");
        ItemStack flowers = new ItemStack(ModItems.BOUQUET.get(), 3);
        first.setItemInHand(InteractionHand.MAIN_HAND, flowers);
        h.assertTrue(NpcInteractionService.canBeGivenAsGift(first.getMainHandItem()), "Held bouquet excluded from gift interaction");
        h.assertTrue(com.stardew.craft.npc.data.NpcSocialRules.canReceiveGifts("sam", first), "Sam excluded from gifts");
        NpcInteractionService.handleConfirmedGift(first, "sam");
        h.assertTrue(!sam.isDating() && flowers.getCount() == 3 && first.lastDialogue instanceof OpenNpcDialogueScreenPayload,
                "Low-heart refusal: dating=" + sam.isDating() + ", flowers=" + flowers.getCount() + ", response=" + first.lastDialogue);
        sam.addPoints(1, 2249);
        ShopPurchasePayload.handle(purchase, first.context);
        h.assertTrue(PlayerStardewDataAPI.getMoney(first) == money - 200, "Eight-heart bouquet did not cost 200g");
        var calendar = StardewTimeManager.get();
        int day = (calendar.getCurrentYear() - 1) * 112 + calendar.getCurrentSeason() * 28 + calendar.getCurrentDay();
        sam.applyGiftCounters(day, day / 7);
        sam.applyGiftCounters(day, day / 7);
        NpcInteractionService.handleConfirmedGift(first, "sam");
        h.assertTrue(sam.isDating() && sam.points() == 2025 && sam.giftsThisWeek() == 2 && flowers.getCount() == 2,
                "Accepted bouquet mishandled points, gift limit, or stack");
        h.assertTrue(NpcInteractionService.getMaxFriendshipPointsFor("sam", sam) == 2749
                && NpcInteractionService.getMaxFriendshipPointsFor("sam", neighbour) == 2249, "Per-player cap leaked");
        var topics = NpcDialogueEventData.get(level.getServer());
        h.assertTrue(topics.isActive(first.getUUID(), "dating_Sam") && !topics.isActive(other.getUUID(), "dating_Sam"),
                "Dating topic leaked or missing");
        NpcInteractionService.handleConfirmedGift(first, "sam");
        h.assertTrue(first.lastDialogue instanceof OpenObjectDialoguePayload && flowers.getCount() == 2 && sam.points() == 2025,
                "Duplicate bouquet changed the relationship");
        var saved = friendships.save(new net.minecraft.nbt.CompoundTag());
        var loaded = NpcFriendshipDataManager.load(saved, level.registryAccess());
        h.assertTrue(loaded.get(first.getUUID(), "sam").isDating() && !loaded.get(other.getUUID(), "sam").isDating(),
                "Reload mixed up dating status");
        sam.addPoints(2501 - sam.points(), NpcInteractionService.getMaxFriendshipPointsFor("sam", sam));
        com.stardew.craft.npc.runtime.NpcFriendshipRewardService.queueRelationshipMailAtDayEnd(first);
        h.assertTrue(!MailService.hasOrWillReceiveMail(first, "samMessage"), "Sam letter arrived at 2501");
        sam.addPoints(1, NpcInteractionService.getMaxFriendshipPointsFor("sam", sam));
        com.stardew.craft.npc.runtime.NpcFriendshipRewardService.queueRelationshipMailAtDayEnd(first);
        com.stardew.craft.npc.runtime.NpcFriendshipRewardService.queueRelationshipMailAtDayEnd(first);
        var mail = PlayerDataManager.getPlayerData(first);
        h.assertTrue(java.util.Collections.frequency(mail.getMailForTomorrow(), "samMessage") == 1
                && !mail.hasMailFlag("samMessage") && !MailService.hasOrWillReceiveMail(other, "samMessage"),
                "Sam's letter was duplicated, marked read early, or shared");
        neighbour.addPoints(2000, 2249);
        other.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.BOUQUET.get()));
        NpcInteractionService.handleConfirmedGift(other, "sam");
        first.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.WILTED_BOUQUET.get()));
        NpcInteractionService.handleConfirmedGift(first, "sam");
        h.assertTrue(!sam.isDating() && sam.points() == 1250 && first.getMainHandItem().isEmpty()
                && !topics.isActive(first.getUUID(), "dating_Sam") && neighbour.isDating()
                && topics.isActive(other.getUUID(), "dating_Sam"), "Breakup affected the wrong player or topic");
        h.succeed();
    }

    @GameTestGenerator
    public static List<TestFunction> townAndConcertRoutes() {
        if (net.minecraftforge.gametest.ForgeGameTestHooks.isGametestServer()) return List.of();
        return List.of(new TestFunction("sam_romance", "pierrebouquetandsamdating", "stardewcraft_sam_show:empty",
                300, 0, true, SamConcertGameTests::pierreBouquetAndSamDating),
                new TestFunction("sam_night", "samnightvisitentry", "stardewcraft_sam_show:empty",
                        300, 0, true, SamConcertGameTests::nightVisitEntry), new TestFunction(
                "sam_show", "invitationbusreturnandletter", "stardewcraft_sam_show:empty",
                300, 0, true, SamConcertGameTests::invitationBusReturnAndLetter),
                new TestFunction("sam_street", "townstreetandflowerbox", "stardewcraft_sam_show:empty",
                        300, 0, true, SamConcertGameTests::townStreetAndFlowerbox));
    }

    private static void nightVisitEntry(GameTestHelper h) {
        var valley = h.getLevel().getServer().getLevel(ModDimensions.STARDEW_VALLEY);
        var guest = new Attendee(valley);
        var time = StardewTimeManager.get();
        int previousTime = time.getCurrentTime();
        var previousWeather = com.stardew.craft.weather.WeatherManager.getCurrentWeather(valley);
        String event = EventRegistry.canonicalId("233104");
        try {
            guest.setPos(-39.5, 64, -41.5);
            var friendship = NpcFriendshipDataManager.get(valley).getOrCreate(guest.getUUID(), "sam");
            friendship.addPoints(2500, 2749);
            time.setCurrentTime(1200);
            com.stardew.craft.weather.WeatherManager.setWeather(valley, "Sun");
            MailService.addMail(guest, "samMessage");
            h.assertTrue(!ServerCutsceneTracker.requestEnterAreaEvent(guest, event), "Unread invitation admitted");
            MailService.openNextMail(guest);
            friendship.addPoints(-1, 2749);
            h.assertTrue(!ServerCutsceneTracker.requestEnterAreaEvent(guest, event), "2499 points admitted");
            friendship.addPoints(1, 2749);
            for (int minute : new int[]{1199, 1441}) {
                time.setCurrentTime(minute);
                h.assertTrue(!ServerCutsceneTracker.requestEnterAreaEvent(guest, event), "Outside night visit hours");
            }
            time.setCurrentTime(1200);
            for (String weather : List.of("Rain", "Storm", "GreenRain")) {
                com.stardew.craft.weather.WeatherManager.setWeather(valley, weather);
                h.assertTrue(!ServerCutsceneTracker.requestEnterAreaEvent(guest, event), "Allowed during " + weather);
            }
            com.stardew.craft.weather.WeatherManager.setWeather(valley, "Sun");
            guest.setPos(-43.5, 64, -41.5);
            h.assertTrue(!ServerCutsceneTracker.requestEnterAreaEvent(guest, event), "Bus stop admitted");
            guest.setPos(-39.5, 64, -41.5);
            h.assertTrue(ServerCutsceneTracker.requestEnterAreaEvent(guest, event), "20:00 Town entry failed");
            ServerCutsceneTracker.clear(guest);
            time.setCurrentTime(1440);
            h.assertTrue(ServerCutsceneTracker.requestEnterAreaEvent(guest, event), "Midnight Town entry failed");
            guest.finish();
            h.assertTrue(EventSeenData.get(valley).hasSeen(guest.getUUID(), "233104")
                    && !ServerCutsceneTracker.requestEnterAreaEvent(guest, event), "Night visit repeated");
            h.succeed();
        } finally {
            ServerCutsceneTracker.clear(guest);
            time.setCurrentTime(previousTime);
            com.stardew.craft.weather.WeatherManager.setWeather(valley, previousWeather);
            guest.discard();
        }
    }

    private static void townStreetAndFlowerbox(GameTestHelper h) {
        var valley = h.getLevel().getServer().getLevel(ModDimensions.STARDEW_VALLEY);
        var guest = new Attendee(valley);
        var time = StardewTimeManager.get();
        int oldTime = time.getCurrentTime();
        var weather = com.stardew.craft.weather.WeatherManager.getCurrentWeather(valley);
        String event = "sam_town_six_hearts";
        try {
            guest.setPos(-25.5, 64, 42.5);
            var friendship = NpcFriendshipDataManager.get(valley).getOrCreate(guest.getUUID(), "sam");
            friendship.addPoints(1499, 2500);
            time.setCurrentTime(720);
            com.stardew.craft.weather.WeatherManager.setWeather(valley, "Sun");
            h.assertTrue(!ServerCutsceneTracker.requestEnterAreaEvent(guest, event), "Allowed below six hearts");
            friendship.addPoints(1, 2500);
            time.setCurrentTime(710);
            h.assertTrue(!ServerCutsceneTracker.requestEnterAreaEvent(guest, event), "Allowed before noon");
            time.setCurrentTime(960);
            for (String rain : List.of("Rain", "Storm", "GreenRain")) {
                com.stardew.craft.weather.WeatherManager.setWeather(valley, rain);
                h.assertTrue(!ServerCutsceneTracker.requestEnterAreaEvent(guest, event), "Allowed during " + rain);
            }
            com.stardew.craft.weather.WeatherManager.setWeather(valley, "WindFall");
            guest.setPos(-60.5, 64, -55.5);
            h.assertTrue(!ServerCutsceneTracker.requestEnterAreaEvent(guest, event), "Bus stop counted as Town");
            guest.setPos(-25.5, 64, 42.5);
            h.assertTrue(ServerCutsceneTracker.requestEnterAreaEvent(guest, event), "Windy 16:00 not admitted");
            Vec3 arrival = guest.position();
            guest.action("scene_location", "-10.5,64.0,44.5");
            h.assertTrue(guest.blockPosition().equals(new BlockPos(-11,64,44)), "Camera patron at wrong location");
            for (int x = -6; x <= -4; x++) {
                var pos = new BlockPos(x,64,40);
                var shape = valley.getBlockState(pos).getCollisionShape(valley,pos).bounds();
                h.assertTrue(shape.maxY == 1 && shape.minZ == 0 && shape.maxZ == 3.0/16,
                        "Flowerbox truck contact differs from published map at " + pos);
            }
            guest.finish();
            h.assertTrue(EventSeenData.get(valley).hasSeen(guest.getUUID(),"45") && guest.position().equals(arrival)
                    && !ServerCutsceneTracker.requestEnterAreaEvent(guest,event), "Street did not restore arrival and progress");
            com.stardew.craft.StardewCraft.LOGGER.info("Sam street route passed: friendship and weather gates, town entrance, three flowerbox contacts, return and original event ID");
            h.succeed();
        } finally {
            ServerCutsceneTracker.clear(guest);
            time.setCurrentTime(oldTime);
            com.stardew.craft.weather.WeatherManager.setWeather(valley,weather);
            guest.discard();
        }
    }

    private static void invitationBusReturnAndLetter(GameTestHelper h) {
        var server = h.getLevel().getServer();
        var valley = server.getLevel(ModDimensions.STARDEW_VALLEY);
        var guest = new Attendee(valley);
        var time = StardewTimeManager.get();
        int oldTime = time.getCurrentTime(), oldDay = time.getCurrentDay();
        var registry = FarmInstanceRegistry.get(server);
        var farm = registry.createFarm(guest.getUUID(),"Concert","Guest",FarmType.STANDARD);
        var seen = EventSeenData.get(valley);
        var dialogue = NpcDialogueEventData.get(server);
        var id = guest.getUUID();
        try {
            h.assertTrue(com.stardew.craft.mining.StructureLoader.loadAndPlaceFarmSchematicWithResult(
                    valley, farm.getFarmLayout().schematic(), farm.getOrigin()), "Generate the rebuilt standard farm");
            farm.markInitialized();
            time.setCurrentDay(11);
            time.setCurrentTime(390);
            guest.setPos(Vec3.atBottomCenterOf(farm.getEastEntryPos()));
            var friendship = NpcFriendshipDataManager.get(valley).getOrCreate(id,"sam");
            friendship.addPoints(1999,2500);
            seen.markSeen(id,"44");
            guest.tickCount = 10;
            CutsceneSystem.onPlayerTick(new PlayerTickEvent.Post(guest));
            h.assertTrue(guest.session == null, "Early invitation at 1999 friendship");
            friendship.addPoints(1,2500);
            CutsceneSystem.onPlayerTick(new PlayerTickEvent.Post(guest));
            h.assertTrue(guest.session == null, "Standing at a gate counted as another farm entry");
            guest.setPos(-65.5,64,-56.5);
            CutsceneSystem.onPlayerTick(new PlayerTickEvent.Post(guest));
            com.stardew.craft.warp.ModTeleport.to(guest, valley, Vec3.atBottomCenterOf(farm.getEastEntryPos()).x,
                    farm.getEastEntryPos().getY(), farm.getEastEntryPos().getZ() + .5, 0, 0);
            CutsceneSystem.onPlayerTick(new PlayerTickEvent.Post(guest));
            h.assertTrue(guest.session != null && guest.session.eventId().equals("sam_concert_invitation"), "Farm entrance did not invite");
            var door = farm.farmhouseFrontDoor();
            var farmer = net.minecraft.world.phys.Vec3.atBottomCenterOf(door.south(2));
            var visitor = net.minecraft.world.phys.Vec3.atBottomCenterOf(door.south(4).below());
            h.assertTrue(farmer.equals(guest.anchors.get("farm_spawn")) && visitor.equals(guest.anchors.get("farm_visit_guest")),
                    "Invitation should face south from the porch to the lower yard: " + guest.anchors);
            var focus = farmer.lerp(visitor,.5).add(0,1.13,0);
            var lens = guest.anchors.get("farm_visit_camera");
            h.assertTrue(focus.equals(guest.anchors.get("farm_visit_focus")) && lens.z > farmer.z
                    && Math.abs(lens.x - farmer.x) > 2, "Camera must frame both speakers from the yard");
            guest.action("scene_farm_spawn","");
            h.assertTrue(guest.position().equals(farmer) && guest.getYRot() == 0, "Scene relocation missed the porch");
            guest.action("queue_npc_dialogue","sam:event.sam.concert.after_invitation");
            guest.finish();
            h.assertTrue(seen.hasSeen(id,"47") && dialogue.takeQueuedDialogue(id,"sam").equals("event.sam.concert.after_invitation"),
                    "Invitation lost its original alias or same-day line");
            guest.setPos(-65.5,64,-56.5);
            h.assertTrue(!ServerCutsceneTracker.requestEnterAreaEvent(guest,"sam_concert"),"Morning bus admitted player");
            time.setCurrentDay(12);
            time.setCurrentTime(960);
            dialogue.markDialogueAnswer(id,"78");
            h.assertTrue(ServerCutsceneTracker.requestEnterAreaEvent(guest,"sam_concert")
                    && guest.session.answers().contains("78"),"Bus did not honor an earlier invitation and genre");
            Vec3 returnPoint = guest.position();
            guest.action("scene_sam_show","");
            h.assertTrue(guest.level().dimension()==SamConcert.VENUE && guest.blockPosition().equals(SamConcert.LANDING),
                    "Concert map did not load through its authorized transition");
            var venue = guest.serverLevel();
            for (var pos : BlockPos.betweenClosed(17, 63, 19, 20, 63, 25)) {
                var paving = pos.getX() == 17 || pos.getX() == 20 ? Blocks.GRAVEL : Blocks.ANDESITE;
                h.assertTrue(venue.getBlockState(pos).is(paving) && venue.getBlockState(pos.below()).is(Blocks.COBBLED_DEEPSLATE),
                        "Missing concert entrance paving or roadbed at " + pos);
            }
            h.assertTrue(!venue.isEmptyBlock(new BlockPos(19,65,11)) && !venue.isEmptyBlock(new BlockPos(21,65,13)),
                    "Venue missing its amplifier or keyboard");
            h.assertTrue(venue.getEntitiesOfClass(com.stardew.craft.cutscene.runtime.ConcertActorEntity.class,
                    new net.minecraft.world.phys.AABB(-48,63,-58,86,149,73)).isEmpty(),"Performance actors leaked between viewers");
            AbortCutscenePayload.handle(new AbortCutscenePayload(guest.session.eventId(),guest.session.sessionId()),guest.context);
            h.assertTrue(!seen.hasSeen(id,"4081148") && guest.level()==valley && guest.position().equals(returnPoint),
                    "Interrupted concert marked seen or stranded the player");
            h.assertTrue(ServerCutsceneTracker.requestEnterAreaEvent(guest,"sam_concert"),"Aborted show could not restart");
            guest.action("scene_sam_show","");
            guest.action("add_mail_for_tomorrow","afterSamShow");
            guest.action("queue_npc_dialogue","sam:event.sam.concert.after_show");
            guest.finish();
            var data = PlayerDataManager.getPlayerData(guest);
            h.assertTrue(seen.hasSeen(id,"4081148") && guest.level()==valley && guest.position().equals(returnPoint)
                    && !guest.isSpectator(), "Concert completion or return failed");
            h.assertTrue(dialogue.takeQueuedDialogue(id,"sam").equals("event.sam.concert.after_show")
                    && data.getMailForTomorrow().contains("afterSamShow") && !data.getMailbox().contains("afterSamShow"),
                    "Show did not queue Sam's goodbye and next-day letter");
            time.setCurrentDay(13);
            MailService.flushOnLogin(guest);
            h.assertTrue(data.getMailbox().contains("afterSamShow") && !ServerCutsceneTracker.requestEnterAreaEvent(guest,"sam_concert"),
                    "Missing thank-you letter or duplicate concert");
            com.stardew.craft.StardewCraft.LOGGER.info("SamShow route passed: farm entrance, prior-day invitation, genre answer, venue, retry, return, farewell and next-day letter");
            h.succeed();
        } catch (RuntimeException | AssertionError ex) {
            com.stardew.craft.StardewCraft.LOGGER.error("SamShow route failed", ex);
            throw ex;
        } finally {
            ServerCutsceneTracker.clear(guest);
            registry.deleteFarm(id);
            time.setCurrentDay(oldDay);
            time.setCurrentTime(oldTime);
            guest.discard();
        }
    }
}
