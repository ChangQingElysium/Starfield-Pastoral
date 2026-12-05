package com.stardew.craft.npc.runtime;

import com.stardew.craft.port.PortItemData;
import com.stardew.craft.item.cosmetic.EmilyClothingGift;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.cutscene.CutsceneSystem;
import com.stardew.craft.cutscene.data.EventRegistry;
import com.stardew.craft.cutscene.network.CutsceneAnchorPayload;
import com.stardew.craft.cutscene.network.CutsceneServerActionPayload;
import com.stardew.craft.cutscene.network.MarkEventSeenPayload;
import com.stardew.craft.cutscene.network.TriggerEventPayload;
import com.stardew.craft.cutscene.server.EventSeenData;
import com.stardew.craft.cutscene.server.FarmArrivalScene;
import com.stardew.craft.cutscene.server.ServerPreconditionEvaluator;
import com.stardew.craft.farm.FarmInstanceRegistry;
import com.stardew.craft.farm.FarmType;
import com.stardew.craft.farm.FarmhouseRenovation;
import com.stardew.craft.farm.SpouseResidence;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.network.payload.OpenNpcDialogueScreenPayload;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.player.PlayerStardewDataAPI;
import com.stardew.craft.quest.QuestManager;
import com.stardew.craft.time.StardewTimeManager;
import com.stardew.craft.world.WitchAreaService;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import com.stardew.craft.port.net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import com.stardew.craft.port.net.neoforged.neoforge.network.handling.IPayloadContext;
import com.stardew.craft.port.PortBlockInteraction;

@GameTestHolder("stardewcraft_farmhouse_exterior")
@PrefixGameTestTemplate(false)
public class MarriageRecoveryGameTests {
    @GameTest(batch = "former_spouse_accepts_bouquet_after_memory_shrine", templateNamespace="stardewcraft_farmhouse_exterior", template="empty", timeoutTicks=350)
    public static void formerSpouseAcceptsBouquetAfterMemoryShrine(GameTestHelper h) {
        var level = h.getLevel().getServer().getLevel(ModDimensions.STARDEW_VALLEY);
        var shrine = WitchAreaService.MEMORY_SHRINE;
        var chunks = Set.of(new ChunkPos(shrine));
        h.startSequence().thenWaitUntil(() -> {
            FarmhouseRenovation.prepareSite(level, chunks);
            h.assertTrue(level.getBlockState(shrine).is(ModBlocks.WITCH_MEMORY_SHRINE.get()),
                    "Waiting for the memory shrine on the original hut floor: " + level.getBlockState(shrine));
        })
                .thenExecute(() -> exercise(h, level)).thenSucceed();
    }

    private static void exercise(GameTestHelper h, ServerLevel level) {
        var clock = StardewTimeManager.get();
        int date = clock.getAbsoluteDay(), time = clock.getCurrentTime();
        var friends = NpcFriendshipDataManager.get(level);
        var topics = NpcDialogueEventData.get(level.getServer());
        var packets = new ArrayList<CustomPacketPayload>();
        var farmer = UUID.randomUUID();
        var neighbour = UUID.randomUUID();
        var host = UUID.randomUUID();
        var owner = MarriageHouseholdGameTests.recordingPlayer(level, farmer, "Reunion", packets::add);
        try {
            setDay(clock, 10);
            clock.setCurrentTime(420);
            PlayerStardewDataAPI.setMoney(owner, 80000);
            var state = friends.getOrCreate(farmer, "emily");
            state.addPoints(2500, 2500);
            h.assertTrue(friends.engage(farmer, "emily", 10), "Prepare the wedding day");
            NpcMarriage.registerNpcWedding(owner);
            NpcMarriage.registerNpcWedding(owner);
            h.assertTrue(state.isMarried() && topics.isActive(farmer, "married_Emily")
                    && topics.isActive(farmer, "married") && !topics.isActive(farmer, "married_twice"), "First wedding topics");
            var quests = QuestManager.of(owner);
            quests.acceptQuest("126", owner);
            h.assertTrue(quests.hasQuest("126") && quests.getQuest("126").getTotalObjectiveCount() == 200, "Active fiber errand");
            friends.getOrCreate(neighbour, "emily").divorce();
            var book = new BlockPos(50, 52, 21);
            level.getChunkAt(book);
            owner.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(book.south()));
            MarriageRegister.nearRegister(new PlayerTickEvent.Post(owner));
            for (int expected : new int[]{30000, 80000, 30000}) {
                packets.clear();
                MarriageRegister.interact(new PlayerInteractEvent.RightClickBlock(owner, InteractionHand.MAIN_HAND, book, hit(book)));
                FarmerProposalService.answer(owner, question(packets), true);
                h.assertTrue(PlayerStardewDataAPI.getMoney(owner) == expected && state.isMarried(), "Same-day filing or refund");
            }
            clock.advanceDay();
            h.assertTrue(state.isDivorced() && state.points() == 0 && !quests.hasQuest("126")
                    && !quests.isQuestCompleted("126") && !friends.isClaimed("emily"), "Offline overnight divorce cancels the errand");
            h.assertTrue(!topics.isActive(farmer, "married_Emily") && !topics.isActive(farmer, "married_Emily_memory_oneday")
                    && topics.isActive(farmer, "divorced_Emily") && topics.isActive(farmer, "divorced_once")
                    && !topics.isActive(farmer, "divorced_once_memory_oneday"), "The divorce topics start today");
            h.assertTrue(NpcSpawnManager.forceNpcToCurrentSchedule(level, "emily"), "Emily returns to her town schedule");
            var emily = NpcSpawnManager.getTrackedNpc(level, "emily");
            owner.setPos(emily.position());
            NpcInteractionService.onInteract(owner, emily, InteractionHand.MAIN_HAND);
            h.assertTrue(topics.peekQueuedDialogue(farmer, "emily").equals("conversation:1/2:stardewcraft.npc.emily.divorced")
                    && state.points() == 0, "Emily's personal second divorce line is waiting without any friendship gain");
            offer(owner, ModItems.BOUQUET.get().getDefaultInstance());
            h.assertTrue(!owner.getMainHandItem().isEmpty() && !state.isDating(), "Emily declines the bouquet from her ex");
            var shrine = WitchAreaService.MEMORY_SHRINE;
            owner.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(shrine.south()));
            owner.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            for (boolean confirm : new boolean[]{false, true}) {
                packets.clear();
                PortBlockInteraction.stateUseWithoutItem(level.getBlockState(shrine), level, owner, hit(shrine));
                var token = question(packets);
                FarmerProposalService.answer(owner, token, confirm);
                FarmerProposalService.answer(owner, token, confirm);
                h.assertTrue(PlayerStardewDataAPI.getMoney(owner) == (confirm ? 0 : 30000)
                        && friends.hasDivorced(farmer) != confirm, "Only a fresh confirmed offering spends the fee");
            }
            state = friends.get(farmer, "emily");
            h.assertTrue(state.points() == 0 && !state.isDating() && friends.hasDivorced(neighbour)
                    && PlayerStardewDataAPI.getStat(owner, "exMemoriesWiped") == 1, "Only the supplicant's memory resets");
            owner.setPos(emily.position());
            packets.clear();
            NpcInteractionService.onInteract(owner, emily, InteractionHand.MAIN_HAND);
            h.assertTrue(packets.stream().anyMatch(p -> p instanceof OpenNpcDialogueScreenPayload screen
                    && screen.translateKey().equals("conversation:0/2:stardewcraft.family.memory.greeting"))
                    && topics.peekQueuedDialogue(farmer, "emily").equals("conversation:1/2:stardewcraft.family.memory.greeting"), "Emily greets the forgotten farmer");
            int gifts = 0;
            while (state.points() < 2000 && gifts < 26) {
                setDay(clock, 12 + gifts * 7);
                offer(owner, ModItems.AMETHYST.get().getDefaultInstance());
                h.assertTrue(owner.getMainHandItem().isEmpty(), "Emily accepts the amethyst in week " + gifts);
                gifts++;
            }
            h.assertTrue(state.points() >= 2000, "Loved gifts restore eight hearts");
            int before = state.points();
            offer(owner, ModItems.BOUQUET.get().getDefaultInstance());
            h.assertTrue(owner.getMainHandItem().isEmpty() && state.isDating() && topics.isActive(farmer, "dating_Emily"),
                    "Emily accepts a new bouquet");
            StardewCraft.LOGGER.info("[MARRIAGE-RECOVERY] Register: register 80000 -> 30000 -> 80000 -> 30000; overnight quest 126 removed, divorce topics start; shrine 30000 -> 0; greeting received; {} amethysts, {} -> {} points with bouquet; other farmer still divorced", gifts, before, state.points());
            // Continue the alternate outcome with the same couple and an active errand.
            int week = gifts;
            while (state.points() < 2500 && week < gifts + 8) {
                setDay(clock, 12 + week++ * 7);
                offer(owner, ModItems.AMETHYST.get().getDefaultInstance());
            }
            h.assertTrue(friends.engage(farmer, "emily", clock.getAbsoluteDay()), "Prepare a second wedding");
            NpcMarriage.registerNpcWedding(owner);
            h.assertTrue(topics.isActive(farmer, "married_twice") && topics.isActive(farmer, "married_Emily"), "Remarriage topics");
            requestFiberAtCabin(h, level, owner, host, packets);
            h.assertTrue(quests.hasQuest("126"), "The morning event starts the fiber errand");
            owner.setPos(emily.position());
            owner.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.FIBER.get(), 199));
            NpcInteractionService.handleConfirmedQuestDelivery(owner, "emily", "126");
            h.assertTrue(owner.getMainHandItem().getCount() == 199 && quests.hasQuest("126"), "Incomplete handoff");
            owner.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.FIBER.get(), 201));
            NpcInteractionService.handleConfirmedQuestDelivery(owner, "emily", "126");
            NpcInteractionService.handleConfirmedQuestDelivery(owner, "emily", "126");
            var journal = PlayerDataManager.getPlayerData(owner);
            h.assertTrue(owner.getMainHandItem().getCount() == 1 && quests.isQuestCompleted("126")
                    && journal.hasMailFlag("emilyFiber") && topics.isActive(farmer, "emilyFiber"), "Exactly 200 fiber delivered");
            for (int morning = 1; morning <= 3; morning++) {
                clock.advanceDay();
                h.assertTrue(topics.isActive(farmer, "emilyFiber") == (morning <= 2)
                        && journal.hasMailFlag("emilyFiber"), "Permanent receipt and short wait on morning " + morning);
            }
            receiveEveningOutfit(h, level, owner, packets);
            StardewCraft.LOGGER.info("[MARRIAGE-RECOVERY] Emily: second wedding recognized, 199 refused, 201 -> 1 on delivery, duplicate ignored, permanent emilyFiber receipt and three dawns verified");
        } finally {
            setDay(clock, date);
            clock.setCurrentTime(time);
            friends.clearPlayer(farmer);
            friends.clearPlayer(neighbour);
            FarmInstanceRegistry.get(level.getServer()).deleteFarm(host);
            NpcScheduleRuntimeService.invalidateCache();
        }
    }

    private static void requestFiberAtCabin(GameTestHelper h, ServerLevel level, ServerPlayer owner, UUID host,
                                           List<CustomPacketPayload> packets) {
        var farms = FarmInstanceRegistry.get(owner.server);
        var farm = farms.createFarm(host, "Host", "Textile", FarmType.STANDARD);
        var cabinId = com.stardew.craft.farm.FarmhouseExteriorGameTests.furnishedLegacyCabin(h, level, farm, owner.getUUID());
        var home = SpouseResidence.of(level, "emily");
        h.assertTrue(home != null && home.id().equals(cabinId), "Emily resolves to the resident's cabin");
        var scene = EventRegistry.getById("3917600");
        var state = NpcFriendshipDataManager.get(level).get(owner.getUUID(), "emily");
        var clock = StardewTimeManager.get();
        clock.setCurrentTime(500); // 08:20 in the game's minute clock
        h.assertFalse(ServerPreconditionEvaluator.evaluate(owner, level, scene.preconditions()),
                "Marriage alone cannot start the fourteen-heart event");
        state.addPoints(3500 - state.points(), 3749);
        clock.setCurrentTime(510);
        h.assertFalse(ServerPreconditionEvaluator.evaluate(owner, level, scene.preconditions()),
                "08:30 misses the morning window");
        clock.setCurrentTime(500);
        owner.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(home.porch()));
        FarmArrivalScene.crossedFarmhouseExit(owner, home.porch().relative(home.porchFacing().getOpposite()));
        packets.clear();
        owner.tickCount = 0;
        CutsceneSystem.onPlayerTick(new PlayerTickEvent.Post(owner));
        var start = packets.stream().filter(TriggerEventPayload.class::isInstance)
                .map(TriggerEventPayload.class::cast)
                .filter(msg -> msg.eventId().equals(scene.id())).findFirst().orElseThrow();
        var porch = packets.stream().filter(CutsceneAnchorPayload.class::isInstance)
                .map(CutsceneAnchorPayload.class::cast)
                .filter(point -> point.name().equals("spouse_porch")).findFirst().orElseThrow();
        h.assertTrue(Math.abs(porch.x() - home.porch().getX() - .5) < .001
                && Math.abs(porch.z() - home.porch().getZ() - .5) < .001, "The scene uses the spouse's own exterior door");
        var context = context(owner);
        var commands = scene.rawCommands();
        for (int i = 0; i < commands.size(); i++) {
            var cmd = commands.get(i);
            String key = cmd.get("cmd").getAsString();
            String value;
            switch (key) {
                case "scene_spouse_porch" -> value = "";
                case "add_quest" -> value = cmd.get("quest_id").getAsString();
                case "queue_npc_dialogue" -> value = cmd.get("npc").getAsString() + ":" + cmd.get("text").getAsString();
                default -> { continue; }
            }
            var action = new CutsceneServerActionPayload(scene.id(), start.sessionId(), i, key, value);
            CutsceneServerActionPayload.handle(action, context);
        }
        MarkEventSeenPayload.handle(
                new MarkEventSeenPayload(scene.id(), start.sessionId()), context);
        h.assertTrue(EventSeenData.get(level).hasSeen(owner.getUUID(), "3917600")
                && NpcDialogueEventData.get(owner.server).peekQueuedDialogue(owner.getUUID(), "emily")
                .equals("event.emily.secret_project.no_peeking"), "Original event ID and after-event dialogue");
        StardewCraft.LOGGER.info("[MARRIAGE-RECOVERY] Emily's morning request began at 08:20 at the resident cabin {}, with quest 126 and her no-peeking continuation", home.porch());
    }

    private static void receiveEveningOutfit(GameTestHelper h, ServerLevel level, ServerPlayer owner,
                                             List<CustomPacketPayload> packets) {
        var clock = StardewTimeManager.get();
        var scene = EventRegistry.getById("3917601");
        var home = SpouseResidence.of(level, "emily");
        var emily = NpcSpawnManager.getTrackedNpc(level, "emily");
        var door = home.cabin().door();
        var outside = net.minecraft.world.phys.Vec3.atBottomCenterOf(home.porch());
        owner.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(door));
        emily.setPos(outside);
        clock.setCurrentTime(1200);
        packets.clear();
        FarmArrivalScene.crossedFarmhouseEntry(owner, door);
        CutsceneSystem.onPlayerTick(new PlayerTickEvent.Post(owner));
        h.assertFalse(packets.stream().anyMatch(p -> p instanceof TriggerEventPayload t && t.eventId().equals(scene.id())),
                "Emily must already be inside");
        emily.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(home.position(8, 1, 7)));
        CutsceneSystem.onPlayerTick(new PlayerTickEvent.Post(owner));
        h.assertFalse(packets.stream().anyMatch(p -> p instanceof TriggerEventPayload t && t.eventId().equals(scene.id())),
                "Staying inside cannot trigger the scene as Emily returns");
        clock.setCurrentTime(1190);
        h.assertFalse(ServerPreconditionEvaluator.evaluate(owner, level, scene.preconditions()), "19:50 is too early");
        clock.setCurrentTime(1440);
        h.assertTrue(ServerPreconditionEvaluator.evaluate(owner, level, scene.preconditions()), "Midnight is included");
        clock.setCurrentTime(1450);
        h.assertFalse(ServerPreconditionEvaluator.evaluate(owner, level, scene.preconditions()), "00:10 is too late");
        clock.setCurrentTime(1200);
        FarmArrivalScene.crossedFarmhouseEntry(owner, door);
        CutsceneSystem.onPlayerTick(new PlayerTickEvent.Post(owner));
        var start = packets.stream().filter(TriggerEventPayload.class::isInstance).map(TriggerEventPayload.class::cast)
                .filter(msg -> msg.eventId().equals(scene.id())).findFirst().orElseThrow();
        var inv = owner.getInventory();
        for (int slot = 0; slot < 35; slot++) inv.setItem(slot, new ItemStack(net.minecraft.world.item.Items.COBBLESTONE, 64));
        inv.setItem(35, ItemStack.EMPTY);
        var ctx = context(owner);
        int token = java.util.stream.IntStream.range(0, scene.rawCommands().size())
                .filter(i -> "emily_outfit".equals(scene.rawCommands().get(i).get("cmd").getAsString())).findFirst().orElseThrow();
        var prize = new CutsceneServerActionPayload(scene.id(), start.sessionId(), token, "emily_outfit", "");
        CutsceneServerActionPayload.handle(prize, ctx);
        h.assertTrue(inv.getItem(35).is(ModItems.GENIE_PANTS) && PortItemData.get(inv.getItem(35), com.stardew.craft.port.net.minecraft.core.component.DataComponents.DYED_COLOR).rgb() == 0x008fef,
                "The last free slot gets the original bright blue genie pants");
        h.assertTrue(packets.stream().anyMatch(p -> p instanceof com.stardew.craft.network.payload.EmilyOutfitWindow w && w.remaining() == 7),
                "All three uncollected pieces reach the overflow menu");
        MarkEventSeenPayload.handle(new MarkEventSeenPayload(scene.id(), start.sessionId()), ctx);
        h.assertFalse(EventSeenData.get(level).hasSeen(owner.getUUID(), scene.id()), "Cannot finish with uncollected clothes");
        com.stardew.craft.cutscene.server.ServerCutsceneTracker.abortSession(owner, start.sessionId(), scene.id());
        // Read a snapshot in a separate player instance, as on login before re-entering the scene.
        var restored = new net.minecraftforge.common.util.FakePlayer(level, owner.getGameProfile()) {
            @Override public java.util.OptionalInt openMenu(net.minecraft.world.MenuProvider provider) {
                containerMenu = provider.createMenu(2, getInventory(), this);
                return java.util.OptionalInt.of(2);
            }
        };
        var snapshot = new net.minecraft.nbt.CompoundTag();
        owner.saveWithoutId(snapshot);
        restored.load(snapshot);
        EmilyClothingGift.openPending(restored);
        h.assertTrue(restored.containerMenu instanceof com.stardew.craft.gingerisland.ParcelOverflowMenu,
                "Relogging restores the unclaimed gift without waiting for another evening");
        var recovery = ((com.stardew.craft.gingerisland.ParcelOverflowMenu) restored.containerMenu).getContainer();
        for (int i = 0; i < 3; i++)
            h.assertTrue(ItemStack.isSameItemSameTags(recovery.getItem(i), EmilyClothingGift.piece(i)), "Saved overflow retains piece " + i);
        h.assertTrue(recovery.getItem(3).isEmpty() && restored.getInventory().countItem(ModItems.GENIE_PANTS.get()) == 1,
                "Already received pants stayed in the saved inventory");
        restored.containerMenu = restored.inventoryMenu;
        EmilyClothingGift.openPending(restored);
        EmilyClothingGift.award(restored);
        h.assertTrue(restored.containerMenu == restored.inventoryMenu && EmilyClothingGift.received(restored),
                "Neither reopening the saved overflow nor a legacy reward cue can regenerate it");
        FarmArrivalScene.crossedFarmhouseEntry(owner, door);
        packets.clear();
        CutsceneSystem.onPlayerTick(new PlayerTickEvent.Post(owner));
        var resumed = packets.stream().filter(TriggerEventPayload.class::isInstance).map(TriggerEventPayload.class::cast)
                .filter(msg -> msg.eventId().equals(scene.id())).findFirst().orElseThrow();
        CutsceneServerActionPayload.handle(new CutsceneServerActionPayload(scene.id(), resumed.sessionId(), token, "emily_outfit", ""), ctx);
        for (int i = 0; i < 3; i++) inv.setItem(i, ItemStack.EMPTY);
        EmilyClothingGift.collect(owner, start.sessionId(), -1);
        h.assertTrue(inv.getItem(0).isEmpty(), "Expired menu cannot take a gift");
        EmilyClothingGift.collect(owner, resumed.sessionId(), 1);
        h.assertTrue(inv.countItem(ModItems.EMILYS_MAGIC_HAT.get()) == 1 && inv.countItem(ModItems.EMILYS_MAGIC_BOOTS.get()) == 0,
                "The selected hat can be collected separately");
        EmilyClothingGift.collect(owner, resumed.sessionId(), -1);
        EmilyClothingGift.collect(owner, resumed.sessionId(), -1);
        for (int i = 0; i < 4; i++)
            h.assertTrue(inv.countItem(EmilyClothingGift.piece(i).getItem()) == 1, "Each outfit piece is awarded once");
        int dialogue = java.util.stream.IntStream.range(0, scene.rawCommands().size())
                .filter(i -> "queue_npc_dialogue".equals(scene.rawCommands().get(i).get("cmd").getAsString())).findFirst().orElseThrow();
        CutsceneServerActionPayload.handle(new CutsceneServerActionPayload(scene.id(), resumed.sessionId(), dialogue,
                "queue_npc_dialogue", "emily:event.emily.handmade_outfit.bed"),ctx);
        MarkEventSeenPayload.handle(new MarkEventSeenPayload(scene.id(), resumed.sessionId()), ctx);
        h.assertTrue(EventSeenData.get(level).hasSeen(owner.getUUID(), "3917601")
                && NpcDialogueEventData.get(owner.server).peekQueuedDialogue(owner.getUUID(), "emily").equals("event.emily.handmade_outfit.bed"),
                "Completes once and queues Time for bed");
        StardewCraft.LOGGER.info("[EMILY-OUTFIT] 20:00 cabin reunion, absent spouse and idle entry rejected; one open slot received dyed pants #008FEF, three overflow choices survived player NBT reload and scene replay, all four delivered once, event 3917601 and bedtime dialogue saved");
    }

    static IPayloadContext context(ServerPlayer owner) {
        var type = IPayloadContext.class;
        return (IPayloadContext) Proxy.newProxyInstance(
                type.getClassLoader(), new Class<?>[]{type}, (proxy, method, args) -> switch (method.getName()) {
                    case "player" -> owner;
                    case "enqueueWork" -> {
                        ((Runnable) args[0]).run();
                        yield CompletableFuture.completedFuture(null);
                    }
                    default -> throw new AssertionError(method.getName());
                });
    }

    private static UUID question(List<CustomPacketPayload> packets) {
        return packets.stream().filter(FarmerProposalWindow.Window.class::isInstance)
                .map(FarmerProposalWindow.Window.class::cast).filter(FarmerProposalWindow.Window::open)
                .findFirst().orElseThrow().token();
    }

    private static BlockHitResult hit(BlockPos pos) {
        return new BlockHitResult(pos.getCenter(), Direction.SOUTH, pos, false);
    }

    private static void setDay(StardewTimeManager clock, int day) {
        clock.setCurrentYear((day - 1) / 112 + 1);
        clock.setCurrentSeason((day - 1) / 28 % 4);
        clock.setCurrentDay((day - 1) % 28 + 1);
    }

    private static void offer(ServerPlayer farmer, ItemStack stack) {
        farmer.setItemInHand(InteractionHand.MAIN_HAND, stack);
        NpcInteractionService.handleConfirmedGift(farmer, "emily");
    }
}
