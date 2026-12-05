package com.stardew.craft.gametest;

import com.stardew.craft.port.PortGameTests;
import com.mojang.authlib.GameProfile;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.decor.DesertPrizeFurniture.Light;
import com.stardew.craft.block.decor.FurnitureCatalogueBlock;
import com.stardew.craft.communitycenter.state.CCStoryFlags;
import com.stardew.craft.festival.FestivalMapOverlayPhase;
import com.stardew.craft.festival.FestivalRegistry;
import com.stardew.craft.festival.FestivalSessionPhase;
import com.stardew.craft.festival.FestivalWorldData;
import com.stardew.craft.festival.desert.DesertFestivalService;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.network.payload.ShopPickupPayload;
import com.stardew.craft.network.payload.ShopPurchasePayload;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.shop.ShopRegistry;
import com.stardew.craft.time.StardewTimeManager;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import com.stardew.craft.port.internal.network.PortPayloadContext;
import com.stardew.craft.port.PortBlockInteraction;

@GameTestHolder("stardewcraft_player_furniture")
@PrefixGameTestTemplate(false)
public class DesertFireplaceGameTests {
    private static void buyAtEggCounter(GameTestHelper h, FakePlayer buyer) throws ReflectiveOperationException {
        var clock = StardewTimeManager.get();
        int season = clock.getCurrentSeason(), day = clock.getCurrentDay(), time = clock.getCurrentTime();
        var storage = buyer.server.overworld().getDataStorage();
        var previous = FestivalWorldData.get(h.getLevel());
        var data = PlayerDataManager.getPlayerData(buyer);
        boolean unlocked = data.hasMailFlag(CCStoryFlags.CC_VAULT);
        try (var valley = new PetRefinementGameTests.FarmLevel(h)) {
            var festival = FestivalRegistry.get("DesertFestival").orElseThrow();
            var world = new FestivalWorldData();
            storage.set("stardew_festival_world", world);
            clock.setCurrentSeason(0);
            clock.setCurrentTime(12 * 60);
            data.addMailFlag(CCStoryFlags.CC_VAULT);
            String shop = DesertFestivalService.EGG_SHOP_ID;
            String item = "stardewcraft:desert_fireplace";
            for (int festivalDay = 15; festivalDay <= 17; festivalDay++) {
                clock.setCurrentDay(festivalDay);
                var offers = ShopRegistry.getFilteredItemsForPlayer(shop, ShopRegistry.get(shop), buyer);
                h.assertTrue(offers.stream().filter(row -> item.equals(row.itemId())).count() == (festivalDay == 17 ? 1 : 0),
                        "Only the Wednesday counter sells the copper fireplace");
            }
            int year = clock.getCurrentYear();
            world.getOrCreateOverlayState(festival.mapOverlayId()).begin(festival.id(), year, 0, 17, FestivalMapOverlayPhase.APPLIED);
            world.getOrCreateSession(festival, year, 0, 17).setPhase(FestivalSessionPhase.OPEN);
            buyer.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(DesertFestivalService.EGG_SHOP_INTERACTION_POS.south()));
            h.assertTrue(DesertFestivalService.canBuyFromEggShop(buyer) && DesertFestivalService.openEggShop(buyer), "Open the egg counter");
            var stock = ShopRegistry.getFilteredItemsForPlayer(shop, ShopRegistry.get(shop), buyer);
            var row = stock.stream().filter(r -> item.equals(r.itemId())).findFirst().orElseThrow();
            h.assertTrue(row.tradeItemCount() == 20 && "stardewcraft:calico_egg".equals(row.tradeItemId()), "20 Calico Eggs per fireplace");
            buyer.getInventory().add(ModItems.CALICO_EGG.toStack(20));
            var purchase = new ShopPurchasePayload(shop, stock.indexOf(row), item, 1);
            var context = PortPayloadContext.serverPlay(buyer.connection.connection, buyer);
            ShopPurchasePayload.handle(purchase, context);
            ShopPickupPayload.handle(new ShopPickupPayload(item, 1, 0), context);
            h.assertTrue(buyer.getInventory().countItem(ModItems.CALICO_EGG.get()) == 0
                    && buyer.getMainHandItem().is(ModItems.DESERT_FIREPLACE.get()) && buyer.getMainHandItem().getCount() == 1,
                    "Pay twenty eggs and collect one fireplace");
        } finally {
            storage.set("stardew_festival_world", previous);
            if (!unlocked) data.removeMailFlag(CCStoryFlags.CC_VAULT);
            clock.setCurrentSeason(season);
            clock.setCurrentDay(day);
            clock.setCurrentTime(time);
        }
    }

    @GameTest(templateNamespace = "stardewcraft_player_furniture", template = "empty", timeoutTicks = 300)
    public static void redeemAndPlaceCopperFireplace(GameTestHelper h) throws ReflectiveOperationException {
        var level = h.getLevel();
        var buyer = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "CopperHearth"));
        buyer.setGameMode(GameType.SURVIVAL);
        var guest = PortGameTests.makeMockPlayer(h, GameType.SURVIVAL);
        var hearth = (Light) ModBlocks.DESERT_FIREPLACE.get();
        var root = h.absolutePos(new BlockPos(3, 1, 3));
        var book = root.west(3);
        level.setBlockAndUpdate(book.below(), Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(book, ModBlocks.FURNITURE_CATALOGUE.get().defaultBlockState());
        buyer.setPos(book.south().getCenter());
        PortBlockInteraction.stateUseWithoutItem(level.getBlockState(book), level, buyer, new BlockHitResult(book.getCenter(), Direction.UP, book, false));
        h.assertTrue(FurnitureCatalogueBlock.take(buyer, hearth.asItem(), 1) == 0, "Ordinary catalogue excludes this festival prize");
        buyAtEggCounter(h, buyer);
        var floor = root.below();
        var hit = new BlockHitResult(floor.getCenter().add(0, .5, 0), Direction.UP, floor, false);
        for (var facing : Direction.Plane.HORIZONTAL) {
            buyer.setYRot(facing.getOpposite().toYRot());
            buyer.setPos(root.relative(facing, 3).getCenter());
            var foot = root.relative(facing.getClockWise());
            var rim = root.above(4);
            var cells = hearth.placementPositions(root, facing);
            level.setBlockAndUpdate(floor, Blocks.STONE.defaultBlockState());
            level.setBlockAndUpdate(foot.below(), Blocks.AIR.defaultBlockState());
            var use = new UseOnContext(buyer, InteractionHand.MAIN_HAND, hit);
            h.assertFalse(buyer.getMainHandItem().useOn(use).consumesAction(), "Two supported feet required");
            level.setBlockAndUpdate(foot.below(), Blocks.STONE.defaultBlockState());
            level.setBlockAndUpdate(rim, Blocks.WATER.defaultBlockState());
            h.assertFalse(buyer.getMainHandItem().useOn(use).consumesAction(), "Submerged chimney cannot be placed");
            level.setBlockAndUpdate(rim, Blocks.AIR.defaultBlockState());
            h.assertTrue(buyer.getMainHandItem().useOn(use).consumesAction() && cells.size() == 10
                    && cells.stream().allMatch(p -> level.getBlockState(p).is(hearth)), "Ten connected cells facing " + facing);
            if (facing == Direction.NORTH) {
                var mouth = level.getBlockState(root).getCollisionShape(level, root).toAabbs();
                var chimney = level.getBlockState(rim).getShape(level, rim).toAabbs();
                h.assertTrue(mouth.stream().noneMatch(b -> b.contains(.92, .87, .45))
                        && mouth.stream().anyMatch(b -> b.contains(.24, .87, .45)), "Open firebox, solid cheek");
                h.assertTrue(chimney.stream().noneMatch(b -> b.contains(.95, .84, .5) || b.contains(.25, .1, .4))
                        && chimney.stream().anyMatch(b -> b.contains(.95, .84, .24)), "Hollow rim and space beside the collar");
            }
            PortBlockInteraction.stateUseWithoutItem(level.getBlockState(rim), level, buyer, new BlockHitResult(rim.getCenter(), facing, rim, false));
            for (int frame = 1; frame <= 4; frame++) {
                int expected = frame;
                h.assertTrue(cells.stream().allMatch(p -> level.getBlockState(p).getValue(Light.FLAME) == expected)
                        && level.getBlockState(foot).getLightEmission(level, foot) == 13, "Four fire frames synchronised across the hearth");
                level.getBlockState(root).tick(level, root, level.random);
            }
            PortBlockInteraction.stateUseWithoutItem(level.getBlockState(foot), level, guest, new BlockHitResult(foot.getCenter(), facing, foot, false));
            h.assertTrue(cells.stream().allMatch(p -> level.getBlockState(p).getValue(Light.FLAME) == 0), "Guest extinguishes the hearth");
            buyer.gameMode.destroyBlock(rim);
            var drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(root).inflate(5), e -> e.getItem().is(hearth.asItem()));
            h.assertTrue(cells.stream().allMatch(level::isEmptyBlock) && drops.size() == 1 && com.stardew.craft.port.PortJava.getFirst(drops).getItem().getCount() == 1,
                    "Breaking the rim recovers a single hearth");
            buyer.setItemInHand(InteractionHand.MAIN_HAND, com.stardew.craft.port.PortJava.getFirst(drops).getItem().copy());
            com.stardew.craft.port.PortJava.getFirst(drops).discard();
        }
        h.succeed();
    }
}
