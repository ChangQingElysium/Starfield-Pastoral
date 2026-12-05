package com.stardew.craft.shop;

import com.mojang.authlib.GameProfile;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.decor.DaylightFurnitureBlock;
import com.stardew.craft.block.decor.FurnitureCatalogueBlock;
import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.block.utility.UpholsteredChairBlock;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.network.payload.ApplySofaColorPayload;
import com.stardew.craft.time.StardewTimeManager;
import com.stardew.craft.weather.WeatherManager;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import com.stardew.craft.port.internal.network.PortPayloadContext;
import com.stardew.craft.port.PortBlockInteraction;

@GameTestHolder("stardewcraft_player_furniture")
@PrefixGameTestTemplate(false)
public final class BoxLampGameTests {
    @GameTest(templateNamespace = "stardewcraft_player_furniture", template = "empty", timeoutTicks = 600)
    public static void buyPaintAndReplantBoxLamp(GameTestHelper h) {
        verifyLamp(h, ModBlocks.BOX_LAMP.get(), "1445", 750, true);
    }

    @GameTest(templateNamespace = "stardewcraft_player_furniture", template = "empty", timeoutTicks = 600)
    public static void buyPaintAndPlaceModernLamp(GameTestHelper h) {
        verifyLamp(h, ModBlocks.MODERN_LAMP.get(), "1447", 750, true);
    }

    @GameTest(templateNamespace = "stardewcraft_player_furniture", template = "empty", timeoutTicks = 600)
    public static void buyPaintAndPlaceOrnateLamp(GameTestHelper h) {
        verifyLamp(h, ModBlocks.ORNATE_LAMP.get(), "1758", 1050, false);
    }

    @GameTest(templateNamespace = "stardewcraft_player_furniture", template = "empty", timeoutTicks = 600)
    public static void buyPaintAndPlaceCountryLamp(GameTestHelper h) {
        verifyLamp(h, ModBlocks.COUNTRY_LAMP.get(), "1443", 500, true);
    }


    @GameTest(templateNamespace = "stardewcraft_player_furniture", template = "empty", timeoutTicks = 600)
    public static void neighborsKeepTheirOwnShadeAndDrops(GameTestHelper h) {
        var level = h.getLevel();
        var owner = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "LampOwner"));
        var guest = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "LampGuest"));
        var row = java.util.List.of(ModBlocks.COUNTRY_LAMP.get(), ModBlocks.BOX_LAMP.get(), ModBlocks.MODERN_LAMP.get(),
                ModBlocks.CLASSIC_LAMP.get(), ModBlocks.CANDLE_LAMP.get(), ModBlocks.ORNATE_LAMP.get(), ModBlocks.RETRO_LAMP.get());
        var first = h.absolutePos(new BlockPos(1, 2, 2));
        for (var player : java.util.List.of(owner, guest)) {
            player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
            player.setPos(first.getCenter().add(2, 0, 2));
        }
        for (int i = 0; i < row.size(); i++) {
            var pos = first.east(i);
            level.setBlockAndUpdate(pos.below(), Blocks.OAK_PLANKS.defaultBlockState());
            var hit = new BlockHitResult(pos.below().getCenter().add(0, .5, 0), Direction.UP, pos.below(), false);
            owner.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(row.get(i)));
            h.assertTrue(owner.getMainHandItem().useOn(new UseOnContext(owner, InteractionHand.MAIN_HAND, hit)).consumesAction(),
                    "Place the floor lamps side by side");
        }
        for (int i = 0; i < row.size(); i++) {
            if (!(row.get(i) instanceof com.stardew.craft.block.decor.PaintedFurniture)) continue;
            var painter = i % 2 == 0 ? owner : guest;
            painter.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.PAINTBRUSH.get()));
            var selection = new ApplySofaColorPayload(first.east(i).above(), i + 2);
            ApplySofaColorPayload.handle(selection, PortPayloadContext.serverPlay(painter.connection.connection, painter));
        }
        // Remove the middle lamp through its shade while both adjacent lamps still stand.
        guest.gameMode.destroyBlock(first.east(2).above());
        for (int i = 0; i < row.size(); i++) {
            for (int height = 0; height <= 1; height++) {
                var pos = first.east(i).above(height);
                var state = level.getBlockState(pos);
                if (i == 2) {
                    h.assertTrue(state.isAir(), "Only the dismantled lamp disappears");
                    continue;
                }
                h.assertTrue(state.is(row.get(i)), "Neighbor keeps its own lamp and two cells");
                if (row.get(i) instanceof com.stardew.craft.block.decor.PaintedFurniture) {
                    var picked = row.get(i).getCloneItemStack(level, pos, state);
                    h.assertTrue(UpholsteredChairBlock.itemFinish(picked) == i + 3,
                            "Both players' finishes remain on their own lamp");
                }
            }
        }
        var drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(first.east(2)).inflate(2));
        h.assertTrue(drops.size() == 1 && com.stardew.craft.port.PortJava.getFirst(drops).getItem().is(row.get(2).asItem())
                        && com.stardew.craft.port.PortJava.getFirst(drops).getItem().getCount() == 1 && UpholsteredChairBlock.itemFinish(com.stardew.craft.port.PortJava.getFirst(drops).getItem()) == 5,
                "One painted modern lamp drops from the middle of the row");
        h.succeed();
    }

    @GameTest(templateNamespace = "stardewcraft_player_furniture", template = "empty", timeoutTicks = 600)
    public static void claimAndPlaceRetroLamp(GameTestHelper h) {
        verifyLamp(h, ModBlocks.RETRO_LAMP.get(), "RetroLamp", 0, false);
    }

    private static void verifyLamp(GameTestHelper h, net.minecraft.world.level.block.Block lamp, String source,
                                   int robinPrice, boolean soldAtNightMarket) {
        var level = h.getLevel();
        var player = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "LampBuyer"));
        var item = lamp.asItem();
        var itemId = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item).toString();
        var root = h.absolutePos(new BlockPos(3, 2, 3));
        var top = root.above();
        var finish = UpholsteredChairBlock.UPHOLSTERY;
        var clock = StardewTimeManager.get();
        var previousTime = clock.getCurrentTime();
        var previousWeather = WeatherManager.getCurrentWeather(level);
        try {
            player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
            player.setPos(root.getCenter().add(0, 0, 3));
            var nightMarket = TravelingCartStockPool.INSTANCE.furniture().rows().stream()
                    .filter(row -> source.equals(row.source()) || itemId.equals(row.item())).toList();
            h.assertTrue(soldAtNightMarket ? nightMarket.size() == 1 && source.equals(com.stardew.craft.port.PortJava.getFirst(nightMarket).source())
                            && itemId.equals(com.stardew.craft.port.PortJava.getFirst(nightMarket).item()) && com.stardew.craft.port.PortJava.getFirst(nightMarket).price() == robinPrice
                            : nightMarket.isEmpty(), "Original night market availability for " + source);
            var catalogue = root.east();
            level.setBlockAndUpdate(catalogue, ModBlocks.FURNITURE_CATALOGUE.get().defaultBlockState());
            PortBlockInteraction.stateUseWithoutItem(level.getBlockState(catalogue), level, player,
                    new BlockHitResult(catalogue.getCenter(), Direction.UP, catalogue, false));
            if (lamp == ModBlocks.RETRO_LAMP.get()) {
                h.assertTrue(FurnitureCatalogueBlock.take(player, item, 1) == 0, "General catalogue excludes the retro lamp");
                level.setBlockAndUpdate(catalogue.below(), Blocks.OAK_PLANKS.defaultBlockState());
                level.setBlockAndUpdate(catalogue, ModBlocks.RETRO_CATALOGUE.get().defaultBlockState());
                PortBlockInteraction.stateUseWithoutItem(level.getBlockState(catalogue), level, player,
                        new BlockHitResult(catalogue.getCenter(), Direction.UP, catalogue, false));
                h.assertTrue(FurnitureCatalogueBlock.openedItems(player).stream().filter(row ->
                        row.itemId().equals(itemId) && row.price() == 0).count() == 1
                        && FurnitureCatalogueBlock.take(player, item, 1) == 1, "Claim the single free retro listing");
            } else {
                h.assertTrue(FurnitureCatalogueBlock.take(player, item, 1) == 1, "Available from the furniture catalogue");
                RobinFurnitureGameTests.buyRotatingFurniture(h, player, item, robinPrice);
            }
            level.setBlockAndUpdate(root.below(), Blocks.OAK_PLANKS.defaultBlockState());
            var floor = new BlockHitResult(root.below().getCenter().add(0, .5, 0), Direction.UP, root.below(), false);
            var use = new UseOnContext(player, InteractionHand.MAIN_HAND, floor);
            level.setBlockAndUpdate(top, Blocks.OAK_PLANKS.defaultBlockState());
            h.assertTrue(!player.getMainHandItem().useOn(use).consumesAction() && level.isEmptyBlock(root),
                    "Blocked shade rejects the purchase placement without leaving a root");
            level.removeBlock(top, false);
            int expected = 0;
            for (var facing : Direction.Plane.HORIZONTAL) {
                clock.setCurrentTime(12 * 60);
                WeatherManager.setWeather(level, "Sun");
                player.setYRot(facing.getOpposite().toYRot());
                h.assertTrue(player.getMainHandItem().useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, floor)).consumesAction(),
                        "Place the purchased or retrieved item");
                for (var cell : new BlockPos[]{root, top}) {
                    var state = level.getBlockState(cell);
                    h.assertTrue(state.is(lamp) && state.getValue(MapDecorStaticBlock.FACING) == facing
                            && state.getValue(finish) == expected && state.getValue(DaylightFurnitureBlock.DAYLIGHT),
                            "Placement restores the same finish and orientation on both lamp cells");
                }
                var selected = expected == 0 ? 6 : -1;
                var target = expected == 0 ? top : root;
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.PAINTBRUSH.get()));
                var hit = new BlockHitResult(target.getCenter(), Direction.NORTH, target, false);
                h.assertTrue(player.gameMode.useItemOn(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND, hit).consumesAction(),
                        "Paintbrush reaches the palette through either half");
                var selection = new ApplySofaColorPayload(target, selected);
                ApplySofaColorPayload.handle(selection, PortPayloadContext.serverPlay(player.connection.connection, player));
                expected = selected + 1;
                WeatherManager.setWeather(level, "Rain");
                level.getBlockState(root).tick(level, root, level.random);
                h.assertTrue(level.getBlockState(root).getValue(finish) == expected && level.getBlockState(top).getValue(finish) == expected
                        && level.getBlockState(top).getLightEmission(level, top) == 13, "Rain lights the wick and preserves both painted cells");
                WeatherManager.setWeather(level, "Sun");
                clock.setCurrentTime(22 * 60);
                level.getBlockState(root).tick(level, root, level.random);
                h.assertTrue(level.getBlockState(top).getLightEmission(level, top) == 13,
                        "Clear night keeps the lamp lit");
                clock.setCurrentTime(12 * 60);
                level.getBlockState(root).tick(level, root, level.random);
                h.assertTrue(level.getBlockState(top).getLightEmission(level, top) == 0
                        && level.getBlockState(top).getValue(finish) == expected, "Daylight restores an unlit shade in its chosen color");
                player.gameMode.destroyBlock(target);
                var drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(root).inflate(2), e -> e.getItem().is(item));
                h.assertTrue(level.isEmptyBlock(top) && level.isEmptyBlock(root) && drops.size() == 1
                        && com.stardew.craft.port.PortJava.getFirst(drops).getItem().getCount() == 1 && UpholsteredChairBlock.itemFinish(com.stardew.craft.port.PortJava.getFirst(drops).getItem()) == expected,
                        "Survival removal through either cell returns exactly one lamp in its current finish");
                player.setItemInHand(InteractionHand.MAIN_HAND, com.stardew.craft.port.PortJava.getFirst(drops).getItem().copy());
                com.stardew.craft.port.PortJava.getFirst(drops).discard();
            }
            h.succeed();
        } finally {
            clock.setCurrentTime(previousTime);
            WeatherManager.setWeather(level, previousWeather);
        }
    }
}
