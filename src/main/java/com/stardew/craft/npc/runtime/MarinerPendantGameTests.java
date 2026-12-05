package com.stardew.craft.npc.runtime;

import com.stardew.craft.port.PortItemData;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.farm.FarmInstanceRegistry;
import com.stardew.craft.farm.FarmType;
import com.stardew.craft.farm.FarmhouseExteriorGameTests;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.network.payload.OpenObjectDialoguePayload;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.player.PlayerStardewDataAPI;
import com.stardew.craft.time.StardewTimeManager;
import com.stardew.craft.weather.WeatherManager;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import com.stardew.craft.port.net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.network.chat.contents.TranslatableContents;
import com.stardew.craft.port.net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import com.stardew.craft.port.net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("stardewcraft_farmhouse_exterior")
@PrefixGameTestTemplate(false)
public final class MarinerPendantGameTests {
    @GameTest(batch = "mariner_rain", templateNamespace = "stardewcraft_farmhouse_exterior", template = "empty", timeoutTicks = 2400)
    public static void lostPendantAtTheMariner(GameTestHelper h) {
        var level = h.getLevel().getServer().getLevel(ModDimensions.STARDEW_VALLEY);
        var server = level.getServer();
        var farms = FarmInstanceRegistry.get(server);
        var farm = farms.createFarm(UUID.randomUUID(), "Captain", "Shore", FarmType.STANDARD);
        var messages = new ArrayList<CustomPacketPayload>();
        var buyer = MarriageHouseholdGameTests.recordingPlayer(level, UUID.randomUUID(), "Buyer", messages::add);
        var other = MarriageHouseholdGameTests.recordingPlayer(level, UUID.randomUUID(), "Holder", packet -> {});
        var profileFile = server.getWorldPath(LevelResource.ROOT).resolve("playerdata").resolve(other.getUUID() + ".dat");
        var clock = StardewTimeManager.get();
        int before = clock.getCurrentTime();
        String weather = WeatherManager.getCurrentWeather(level);
        var chestPos = h.absolutePos(new BlockPos(1, 2, 1));
        var stand = OldMariner.STAND;
        var mariners = new AABB(stand).inflate(2);
        var chunk = new ChunkPos(stand);
        // The recording buyer is outside the player list and cannot hold a beach ticket.
        boolean forced = level.setChunkForced(chunk.x, chunk.z, true);
        var friends = NpcFriendshipDataManager.get(level);
        var pendant = ModItems.MERMAIDS_PENDANT.get();
        var original = new ItemStack[1];
        clock.setCurrentTime(600);
        WeatherManager.setWeather(level, "Rain");
        buyer.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(stand.south()));
        var sequence = h.startSequence();
        sequence.thenWaitUntil(() -> {
            h.assertTrue(!level.getEntitiesOfClass(OldMariner.class, mariners).isEmpty(), "Wait for the rainy beach visitor");
        }).thenExecute(() -> {
            FarmhouseExteriorGameTests.furnishedLegacyCabin(h, level, farm, buyer.getUUID());
            PlayerDataManager.getPlayerData(buyer).addMailFlag(EastBeachBridge.REPAIRED);
            PlayerStardewDataAPI.setMoney(buyer, 15000);
            friends.getOrCreate(buyer.getUUID(), "harvey").addPoints(2500, 2500);
        });
        Runnable talk = () -> {
            messages.clear();
            var visitors = level.getEntitiesOfClass(OldMariner.class, mariners);
            h.assertTrue(!visitors.isEmpty(), "The rainy beach visitor remains available throughout the purchase (time=" + clock.getCurrentTime()
                    + ", raining=" + WeatherManager.isRaining(level, stand) + ", ticking=" + level.isPositionEntityTicking(stand) + ")");
            visitors.get(0).mobInteract(buyer, InteractionHand.MAIN_HAND);
        };
        sequence.thenExecute(talk).thenExecute(() -> {
            accept(h, buyer, messages);
            h.assertTrue(PlayerStardewDataAPI.getMoney(buyer) == 10000, "First pendant costs 5000g");
            original[0] = buyer.getInventory().removeItemNoUpdate(0);
            h.assertTrue(original[0].is(pendant), "Purchased pendant in the first backpack slot");
            other.getInventory().setItem(0, original[0]);
            h.assertTrue(OldMariner.reply(other).equals("PlayerHasItem"), "No second purchase in the tick of transfer");
            original[0].inventoryTick(level, other, 0, true);
            h.assertTrue(PlayerDataManager.getPlayerData(other).hasSpecialItem("460"), "A transferred purchase registers with its holder");
            var box = Items.SHULKER_BOX.getDefaultInstance();
            PortItemData.set(box, DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(other.getInventory().removeItemNoUpdate(0))));
            other.getEnderChestInventory().setItem(0, box);
            try {
                Files.createDirectories(profileFile.getParent());
                com.stardew.craft.port.PortNbtIo.writeCompressed(other.saveWithoutId(new CompoundTag()), profileFile);
            } catch (java.io.IOException e) { throw new java.io.UncheckedIOException(e); }
        }).thenExecute(talk).thenExecute(() -> {
            // The headless server can consume thousands of simulated ticks while the actual offline
            // profile and region scan is reading disk. Pump its result on the server executor.
            var scan = com.stardew.craft.farm.WorldRewardSearch.prepare(server).toCompletableFuture();
            server.managedBlock(scan::isDone);
            h.assertTrue(!scan.isCompletedExceptionally(), "The saved world inventory index loaded");
        }).thenWaitUntil(() -> dialogue(h, messages, "PlayerHasItem"))
        .thenExecute(() -> {
            other.getEnderChestInventory().clearContent();
            MinecraftForge.EVENT_BUS.post(new PlayerEvent.PlayerLoggedOutEvent(other));
            h.getLevel().setBlockAndUpdate(chestPos, Blocks.CHEST.defaultBlockState());
            ((ChestBlockEntity) h.getLevel().getBlockEntity(chestPos)).setItem(0, original[0]);
        }).thenExecute(talk).thenWaitUntil(() -> dialogue(h, messages, "PlayerHasItem"))
        .thenExecute(() -> {
            ((ChestBlockEntity) h.getLevel().getBlockEntity(chestPos)).clearContent();
            var loose = new net.minecraft.world.entity.item.ItemEntity(h.getLevel(), chestPos.getX(), chestPos.getY(), chestPos.getZ(), pendant.getDefaultInstance());
            h.getLevel().addFreshEntity(loose);
        }).thenExecute(talk).thenWaitUntil(() -> dialogue(h, messages, "PlayerHasItem"))
        .thenExecute(() -> h.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new AABB(chestPos).inflate(2),
                entity -> entity.getItem().is(pendant)).forEach(net.minecraft.world.entity.Entity::discard))
        .thenExecute(talk).thenWaitUntil(() -> h.assertTrue(messages.stream().anyMatch(BeachOffer.Question.class::isInstance), "Lost worldwide: replacement offer"))
        .thenExecute(() -> {
            accept(h, buyer, messages);
            h.assertTrue(PlayerStardewDataAPI.getMoney(buyer) == 5000 && buyer.getInventory().countItem(pendant) == 1,
                    "One replacement even after repeated confirmation");
            h.assertTrue(friends.farmers().engage(buyer.getUUID(), other.getUUID(), 1)
                    && friends.farmers().finish(buyer.getUUID(), 1), "Prepare a married player couple");
        }).thenExecute(talk).thenWaitUntil(() -> dialogue(h, messages, "PlayerMarried"))
        .thenExecute(() -> {
            try { Files.deleteIfExists(profileFile); } catch (java.io.IOException e) { throw new java.io.UncheckedIOException(e); }
            h.getLevel().removeBlock(chestPos, false);
            farms.deleteFarm(farm.getOwnerUUID());
            friends.farmers().divorce(buyer.getUUID(), other.getUUID());
            friends.clearPlayer(buyer.getUUID());
            for (var p : List.of(buyer, other)) PlayerDataManager.get().removePlayerData(p.getUUID());
            clock.setCurrentTime(before);
            WeatherManager.setWeather(level, weather);
            if (forced) level.setChunkForced(chunk.x, chunk.z, false);
            StardewCraft.LOGGER.info("[MARINER] Actual rainy shore offer: 15000 -> 10000 -> 5000. Transferred pendant in cold offline nested ender storage, chest in another dimension, and an unmarked loose copy each blocked repurchase. Last copy removed, one replacement granted; married player couple refused.");
        }).thenSucceed();
    }

    private static void accept(GameTestHelper h, net.minecraft.server.level.ServerPlayer player, List<CustomPacketPayload> packets) {
        var questions = packets.stream().filter(BeachOffer.Question.class::isInstance).map(BeachOffer.Question.class::cast).toList();
        h.assertTrue(questions.size() == 1, "The mariner sends exactly one sale offer");
        var question = questions.get(0);
        h.assertTrue(question.pendant(), "The actual mariner sale question");
        BeachOffer.accept(player, question.token());
        BeachOffer.accept(player, question.token());
    }

    private static void dialogue(GameTestHelper h, List<CustomPacketPayload> packets, String key) {
        h.assertTrue(packets.stream().filter(OpenObjectDialoguePayload.class::isInstance).map(OpenObjectDialoguePayload.class::cast)
                .flatMap(message -> message.messages().stream()).anyMatch(line -> line.getContents() instanceof TranslatableContents text
                        && text.getKey().startsWith("beach.mariner." + key + ".")), "Expected mariner dialogue " + key + ", got " + packets);
    }
}
