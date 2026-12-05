package com.stardew.craft.shop;

import com.stardew.craft.port.PortGameTests;
import com.mojang.authlib.GameProfile;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.decor.FurnitureCatalogueBlock;
import com.stardew.craft.block.decor.BrickFireplaceBlock;
import com.stardew.craft.block.decor.DesertPrizeFurniture.Light;
import com.stardew.craft.block.decor.LargeFireplaceDecorBlock;
import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.network.payload.ShopPurchasePayload;
import com.stardew.craft.network.payload.ShopPickupPayload;
import com.stardew.craft.player.PlayerStardewDataAPI;
import com.stardew.craft.port.internal.network.PortPayloadContext;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import com.stardew.craft.port.PortBlockInteraction;

@GameTestHolder("stardewcraft_player_furniture")
@PrefixGameTestTemplate(false)
public final class BrickFireplaceGameTests {
    @GameTest(templateNamespace = "stardewcraft_player_furniture", template = "empty", timeoutTicks = 600)
    public static void buyAndUseKrobusMonsterFireplace(GameTestHelper h) {
        var level = h.getLevel();
        var buyer = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "MonsterStoveBuyer"));
        buyer.setGameMode(GameType.SURVIVAL);
        var guest = PortGameTests.makeMockPlayer(h, GameType.SURVIVAL);
        var hearth = (Light) ModBlocks.MONSTER_FIREPLACE.get();
        var root = h.absolutePos(new BlockPos(4, 1, 4));
        var counter = root.west(3);
        level.setBlockAndUpdate(counter.below(), Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(counter, ModBlocks.FURNITURE_CATALOGUE.get().defaultBlockState());
        buyer.setPos(counter.south().getCenter());
        PortBlockInteraction.stateUseWithoutItem(level.getBlockState(counter), level, buyer, new BlockHitResult(counter.getCenter(), Direction.UP, counter, false));
        h.assertTrue(FurnitureCatalogueBlock.take(buyer, hearth.asItem(), 1) == 0, "Ordinary catalogue excludes the monster fireplace");

        String shop = ShadowShopService.SHOP_ID;
        String id = "stardewcraft:monster_fireplace";
        var stock = ShopRegistry.getFilteredItemsForPlayer(shop, ShopRegistry.get(shop), buyer);
        var offers = stock.stream().filter(row -> row.itemId().equals(id)).toList();
        h.assertTrue(offers.size() == 1 && com.stardew.craft.port.PortJava.getFirst(offers).price() == 20000 && com.stardew.craft.port.PortJava.getFirst(offers).dayOfWeek() == -1,
                "Krobus has one permanent fireplace offer at 20000g");
        PlayerStardewDataAPI.setMoney(buyer, 20000);
        var buy = new ShopPurchasePayload(shop, stock.indexOf(com.stardew.craft.port.PortJava.getFirst(offers)), id, 1);
        var context = PortPayloadContext.serverPlay(buyer.connection.connection, buyer);
        ShopPurchasePayload.handle(buy, context);
        ShopPickupPayload.handle(new ShopPickupPayload(id, 1, 0), context);
        h.assertTrue(PlayerStardewDataAPI.getMoney(buyer) == 0 && buyer.getMainHandItem().is(hearth.asItem())
                && buyer.getMainHandItem().getCount() == 1, "Pay Krobus and collect one fireplace");

        var hit = new BlockHitResult(root.below().getCenter().add(0, .5, 0), Direction.UP, root.below(), false);
        for (var facing : Direction.Plane.HORIZONTAL) {
            var foot = root.relative(facing.getClockWise());
            var chimney = foot.above(2);
            var cells = hearth.placementPositions(root, facing);
            buyer.setPos(root.relative(facing, 3).getCenter());
            buyer.setYRot(facing.getOpposite().toYRot());
            var use = new UseOnContext(buyer, InteractionHand.MAIN_HAND, hit);
            level.setBlockAndUpdate(root.below(), Blocks.STONE.defaultBlockState());
            level.removeBlock(foot.below(), false);
            h.assertTrue(!buyer.getMainHandItem().useOn(use).consumesAction(), "Both jaw supports need a floor");
            level.setBlockAndUpdate(foot.below(), Blocks.STONE.defaultBlockState());
            level.setBlockAndUpdate(chimney, Blocks.WATER.defaultBlockState());
            h.assertTrue(!buyer.getMainHandItem().useOn(use).consumesAction(), "Submerged chimney refuses placement");
            level.setBlockAndUpdate(chimney, Blocks.AIR.defaultBlockState());
            h.assertTrue(buyer.getMainHandItem().useOn(use).consumesAction() && cells.size() == 6 &&
                    cells.stream().allMatch(p -> level.getBlockState(p).is(hearth) && level.getBlockState(p).getValue(Light.FLAME) == 0),
                    "Place a complete, unlit three-high hearth facing " + facing + " in " + cells.size() + " cells: " + level.getBlockState(root));
            if (facing == Direction.NORTH) {
                var shape = level.getBlockState(root).getCollisionShape(level, root).toAabbs();
                var top = root.above(2);
                var flue = level.getBlockState(top).getCollisionShape(level, top).toAabbs();
                h.assertTrue(shape.stream().noneMatch(b -> b.contains(.95,.75,.4)) && shape.stream().anyMatch(b -> b.contains(.25,.75,.5)),
                        "Open mouth between the stone cheeks");
                h.assertTrue(flue.stream().noneMatch(b -> b.contains(.95,.3,.68)) && flue.stream().anyMatch(b -> b.contains(.95,.3,.5)),
                        "Hollow chimney with a solid rim");
            }
            PortBlockInteraction.stateUseWithoutItem(level.getBlockState(chimney), level, buyer, new BlockHitResult(chimney.getCenter(), facing, chimney, false));
            for (int frame = 1; frame <= 4; frame++) {
                int expected = frame;
                h.assertTrue(cells.stream().allMatch(p -> level.getBlockState(p).getValue(Light.FLAME) == expected)
                        && level.getBlockState(foot).getLightEmission(level, foot) == 13, "Both halves share fire frame " + frame);
                level.getBlockState(root).tick(level, root, level.random);
            }
            PortBlockInteraction.stateUseWithoutItem(level.getBlockState(foot), level, guest, new BlockHitResult(foot.getCenter(), facing, foot, false));
            h.assertTrue(cells.stream().allMatch(p -> level.getBlockState(p).getValue(Light.FLAME) == 0), "Guest extinguishes both halves");
            buyer.gameMode.destroyBlock(chimney);
            var drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(root).inflate(4), e -> e.getItem().is(hearth.asItem()));
            h.assertTrue(cells.stream().allMatch(level::isEmptyBlock) && drops.size() == 1 && com.stardew.craft.port.PortJava.getFirst(drops).getItem().getCount() == 1,
                    "Take down from the chimney and recover exactly one hearth");
            buyer.setItemInHand(InteractionHand.MAIN_HAND, com.stardew.craft.port.PortJava.getFirst(drops).getItem().copy());
            com.stardew.craft.port.PortJava.getFirst(drops).discard();
        }
        h.succeed();
    }

    @GameTest(templateNamespace = "stardewcraft_player_furniture", template = "empty", timeoutTicks = 600)
    public static void buyToggleAndReplantBrickFireplace(GameTestHelper h) {
        checkMasonryFireplace(h, (BrickFireplaceBlock) ModBlocks.BRICK_FIREPLACE.get(), "stardewcraft:fireplace_large", 1000);
    }

    @GameTest(templateNamespace = "stardewcraft_player_furniture", template = "empty", timeoutTicks = 600)
    public static void buyToggleAndReplantStoneFireplace(GameTestHelper h) {
        checkMasonryFireplace(h, (BrickFireplaceBlock) ModBlocks.STONE_FIREPLACE.get(), "stardewcraft:stone_fireplace", 1500);
    }

    @GameTest(templateNamespace = "stardewcraft_player_furniture", template = "empty")
    public static void iridiumFireplaceHasAnOpenFireboxAndFlue(GameTestHelper h) {
        var hearth = (Light) ModBlocks.IRIDIUM_FIREPLACE.get();
        var level = h.getLevel();
        var root = h.absolutePos(new BlockPos(3, 0, 3));
        var buyer = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "IridiumBuyer"));
        buyer.setGameMode(GameType.SURVIVAL);
        for (int night = 1; night <= 3; night++) {
            var shopId = "Festival_NightMarket_MagicBoat_Day" + night;
            var offers = ShopRegistry.getFilteredItemsForPlayer(shopId, ShopRegistry.get(shopId), buyer).stream()
                    .filter(row -> row.itemId().equals("stardewcraft:iridium_fireplace")).toList();
            h.assertTrue(offers.size() == 1 && com.stardew.craft.port.PortJava.getFirst(offers).price() == 15000, "Magic boat offer on night " + night);
        }
        var floor = new BlockHitResult(root.below().getCenter().add(0, .5, 0), Direction.UP, root.below(), false);
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            var cells = hearth.placementPositions(root, facing);
            h.assertTrue(cells.size() == 10, "Ten occupied cells in every facing");
            level.setBlockAndUpdate(root.below(), Blocks.BRICKS.defaultBlockState());
            level.setBlockAndUpdate(root.relative(facing.getClockWise()).below(), Blocks.BRICKS.defaultBlockState());
            buyer.setPos(root.relative(facing, 3).getCenter());
            buyer.setYRot(facing.getOpposite().toYRot());
            buyer.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(hearth.asItem()));
            h.assertTrue(buyer.getMainHandItem().useOn(new UseOnContext(buyer, InteractionHand.MAIN_HAND, floor)).consumesAction()
                    && cells.stream().allMatch(p -> level.getBlockState(p).is(hearth)), "Place the iridium hearth facing " + facing);
            var top = root.above(4);
            if (facing == Direction.NORTH) {
                var lower = level.getBlockState(root).getCollisionShape(level, root).toAabbs();
                var upper = level.getBlockState(top).getCollisionShape(level, top).toAabbs();
                h.assertTrue(lower.stream().noneMatch(b -> b.contains(.85,.8,.35))
                        && lower.stream().anyMatch(b -> b.contains(.2,.8,.35)), "Open firebox between solid piers");
                h.assertTrue(upper.stream().noneMatch(b -> b.contains(.15,.5,.5) || b.contains(.8,.5,.6))
                        && upper.stream().anyMatch(b -> b.contains(.8,.5,.35)), "Narrow chimney with a hollow flue");
            }
            buyer.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            buyer.gameMode.useItemOn(buyer, level, ItemStack.EMPTY, InteractionHand.MAIN_HAND,
                    new BlockHitResult(top.getCenter(), Direction.NORTH, top, false));
            h.assertTrue(cells.stream().allMatch(p -> level.getBlockState(p).getValue(Light.FLAME) == 1),
                    "Chimney interaction lights the connected hearth");
            buyer.gameMode.destroyBlock(top);
            var drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(root).inflate(3), e -> e.getItem().is(hearth.asItem()));
            h.assertTrue(cells.stream().allMatch(level::isEmptyBlock) && drops.size() == 1
                    && com.stardew.craft.port.PortJava.getFirst(drops).getItem().getCount() == 1, "Breaking a chimney releases one iridium fireplace");
            com.stardew.craft.port.PortJava.getFirst(drops).discard();
        }
        h.succeed();
    }

    @GameTest(templateNamespace = "stardewcraft_player_furniture", template = "empty", timeoutTicks = 600)
    public static void robinsStoveNeedsBothFeetAndPreservesItsSourceItem(GameTestHelper h) {
        var level = h.getLevel();
        var stove = (com.stardew.craft.gingerisland.IslandStoveBlock)
                com.stardew.craft.gingerisland.GingerIslandBlocks.get("ginger_stove_fireplace");
        var player = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "StoveBuyer"));
        player.setGameMode(GameType.SURVIVAL);
        var pos = h.absolutePos(new BlockPos(3, 0, 3));
        var catalogue = pos.south(2);
        level.setBlockAndUpdate(catalogue, ModBlocks.FURNITURE_CATALOGUE.get().defaultBlockState());
        player.setPos(catalogue.getCenter());
        PortBlockInteraction.stateUseWithoutItem(level.getBlockState(catalogue), level, player, new BlockHitResult(catalogue.getCenter(), Direction.UP, catalogue, false));
        h.assertTrue(FurnitureCatalogueBlock.take(player, stove.asItem(), 1) == 0, "The ordinary catalogue excludes the stove");
        RobinFurnitureGameTests.buyRotatingFurniture(h, player, stove.asItem(), 3000);
        var hit = new BlockHitResult(pos.below().getCenter().add(0, .5, 0), Direction.UP, pos.below(), false);
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            player.setYRot(facing.getOpposite().toYRot());
            player.setPos(pos.relative(facing, 3).getCenter());
            var second = pos.below().relative(facing.getClockWise());
            level.setBlockAndUpdate(pos.below(), Blocks.BRICKS.defaultBlockState());
            level.removeBlock(second, false);
            h.assertTrue(!player.getMainHandItem().useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit)).consumesAction(),
                    "Do not place a stove with an unsupported foot");
            level.setBlockAndUpdate(second, Blocks.BRICKS.defaultBlockState());
            var cells = stove.placementPositions(pos, facing);
            var cap = cells.stream().max(java.util.Comparator.comparingInt(BlockPos::getY)).orElseThrow();
            h.assertTrue(cap.getY() == pos.getY() + 4, "Bent stovepipe reaches the fifth layer");
            level.setBlockAndUpdate(cap, Blocks.BRICKS.defaultBlockState());
            h.assertTrue(!player.getMainHandItem().useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit)).consumesAction()
                    && level.isEmptyBlock(pos), "Occupied stovepipe cannot overwrite the ceiling");
            level.removeBlock(cap, false);
            h.assertTrue(player.getMainHandItem().useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit)).consumesAction()
                    && cells.stream().allMatch(c -> level.getBlockState(c).is(stove)), "Place purchased or recovered stove");
            for (var part : java.util.List.of(cap, pos)) {
                player.gameMode.useItemOn(player, level, ItemStack.EMPTY, InteractionHand.MAIN_HAND,
                        new BlockHitResult(part.getCenter(), Direction.UP, part, false));
                h.assertTrue(cells.stream().allMatch(c -> level.getBlockState(c).getValue(
                        com.stardew.craft.gingerisland.IslandFlameBlock.LIT) == part.equals(cap)), "Connected stove switch");
            }
            player.gameMode.destroyBlock(cap);
            var drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(5), e -> e.getItem().is(stove.asItem()));
            h.assertTrue(cells.stream().allMatch(level::isEmptyBlock) && drops.size() == 1 && com.stardew.craft.port.PortJava.getFirst(drops).getItem().getCount() == 1,
                    "Take down the stovepipe and recover exactly one stove");
            player.setItemInHand(InteractionHand.MAIN_HAND, com.stardew.craft.port.PortJava.getFirst(drops).getItem().copy());
            com.stardew.craft.port.PortJava.getFirst(drops).discard();
        }
        h.succeed();
    }

    private static void checkMasonryFireplace(GameTestHelper h, BrickFireplaceBlock hearth, String itemId, int price) {
        var level = h.getLevel();
        var player = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "HearthBuyer"));
        player.setGameMode(GameType.SURVIVAL);
        var root = h.absolutePos(new BlockPos(3, 0, 3));
        player.setPos(root.getCenter().add(0, 0, 3));

        var shop = ShopRegistry.get("CarpenterShop");
        h.assertTrue(shop.items().stream().anyMatch(row -> row.itemId().equals(itemId)
                && row.price() == price && row.dayOfWeek() == -1), "Robin has a permanent masonry fireplace offer");
        h.assertTrue(ShopRegistry.getFilteredItemsForPlayer("CarpenterShop", shop, player).stream()
                .filter(row -> row.itemId().equals(itemId)).count() == 1, "Single fireplace offer");
        var catalogue = root.east(2);
        level.setBlockAndUpdate(catalogue, ModBlocks.FURNITURE_CATALOGUE.get().defaultBlockState());
        PortBlockInteraction.stateUseWithoutItem(level.getBlockState(catalogue), level, player,
                new BlockHitResult(catalogue.getCenter(), Direction.UP, catalogue, false));
        h.assertTrue(FurnitureCatalogueBlock.take(player, hearth.asItem(), 1) == 1, "Catalogue can deliver the same item");
        RobinFurnitureGameTests.buyRotatingFurniture(h, player, hearth.asItem(), price);
        var floor = new BlockHitResult(root.below().getCenter().add(0, .5, 0), Direction.UP, root.below(), false);
        for (var facing : Direction.Plane.HORIZONTAL) {
            player.setYRot(facing.getOpposite().toYRot());
            var cells = hearth.placementPositions(root, facing);
            h.assertTrue(cells.size() == 8, "Two columns of four cells");
            var top = cells.stream().filter(p -> p.getY() > root.getY()).max(BlockPos::compareTo).orElseThrow();
            for (var cell : cells) if (cell.getY() == root.getY()) level.setBlockAndUpdate(cell.below(), Blocks.BRICKS.defaultBlockState());
            for (var cell : cells) if (cell.getY() == root.getY() + 3)
                level.setBlockAndUpdate(cell.above(), Blocks.BRICKS.defaultBlockState());
            level.removeBlock(root.relative(facing.getClockWise()).below(), false);
            h.assertTrue(!player.getMainHandItem().useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, floor)).consumesAction()
                    && level.isEmptyBlock(root), "Both base columns need support");
            level.setBlockAndUpdate(root.relative(facing.getClockWise()).below(), Blocks.BRICKS.defaultBlockState());
            level.setBlockAndUpdate(top, Blocks.WATER.defaultBlockState());
            h.assertTrue(!player.getMainHandItem().useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, floor)).consumesAction()
                    && level.isEmptyBlock(root), "Water in the flue space prevents placement");
            level.setBlockAndUpdate(top, Blocks.GLASS.defaultBlockState());
            var context = new UseOnContext(player, InteractionHand.MAIN_HAND, floor);
            h.assertTrue(!player.getMainHandItem().useOn(context).consumesAction() && level.isEmptyBlock(root), "Obstructed hearth is not placed");
            level.removeBlock(top, false);
            var result = player.getMainHandItem().useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, floor));
            h.assertTrue(result.consumesAction() && level.getBlockState(root).is(hearth)
                    && level.getBlockState(root).getValue(MapDecorStaticBlock.FACING) == facing, "Place the purchased or recovered native hearth facing " + facing);
            if (facing == Direction.NORTH) {
                var shape = level.getBlockState(root).getCollisionShape(level, root);
                h.assertTrue(shape.toAabbs().stream().noneMatch(b -> b.contains(.8, .75, .3))
                        && shape.toAabbs().stream().anyMatch(b -> b.contains(.35, .75, .3)),
                        "Collision leaves the firebox open between its two brick piers");
            }
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            for (boolean lit : new boolean[]{false, true}) {
                var hitPos = lit ? root : top;
                if (lit) {
                    for (int frame = 1; frame <= 4; frame++) {
                        for (var cell : cells) h.assertTrue(level.getBlockState(cell).getValue(Light.FLAME) == frame,
                                "One animation phase across the fireplace");
                        level.getBlockState(root).tick(level, root, level.random);
                    }
                }
                for (var cell : cells) {
                    var state = level.getBlockState(cell);
                    h.assertTrue(state.is(hearth) && (state.getValue(Light.FLAME) > 0) == lit
                            && state.getLightEmission(level, cell) == (lit && cell.getY() == root.getY() ? 13 : 0),
                            "Every cell tracks the switch and only the fuel level emits light");
                }
                h.assertTrue(player.gameMode.useItemOn(player, level, ItemStack.EMPTY, InteractionHand.MAIN_HAND,
                        new BlockHitResult(hitPos.getCenter(), Direction.NORTH, hitPos, false)).consumesAction(), "Either half toggles the fire");
            }
            h.assertTrue(cells.stream().noneMatch(p -> level.getBlockState(p).getValue(Light.FLAME) > 0), "Extinguish the whole fireplace");
            player.gameMode.destroyBlock(top);
            var drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(root).inflate(3), e -> e.getItem().is(hearth.asItem()));
            h.assertTrue(cells.stream().allMatch(level::isEmptyBlock) && drops.size() == 1 && com.stardew.craft.port.PortJava.getFirst(drops).getItem().getCount() == 1,
                    "Taking down the extension gives one portable fireplace");
            player.setItemInHand(InteractionHand.MAIN_HAND, com.stardew.craft.port.PortJava.getFirst(drops).getItem().copy());
            com.stardew.craft.port.PortJava.getFirst(drops).discard();
        }
        h.succeed();
    }

    @GameTest(templateNamespace = "stardewcraft_player_furniture", template = "empty")
    public static void oldHearthKeepsOccupiedCellsAndDropsTheSharedItem(GameTestHelper h) {
        var level = h.getLevel();
        var old = (LargeFireplaceDecorBlock) ModBlocks.FIREPLACE_LARGE.get();
        var hearth = ModBlocks.BRICK_FIREPLACE.get();
        var player = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "OldHearth"));
        player.setGameMode(GameType.SURVIVAL);
        var pos = h.absolutePos(new BlockPos(3, 2, 3));
        player.setPos(pos.getCenter().add(0, 0, 3));
        var facing = Direction.WEST;
        var cells = old.placementPositions(pos, facing);
        for (var cell : cells) if (cell.getY() == pos.getY()) level.setBlockAndUpdate(cell.below(), Blocks.BRICKS.defaultBlockState());
        for (var cell : cells) {
            var state = old.displayStateAt(old.defaultBlockState().setValue(MapDecorStaticBlock.FACING, facing), cell.subtract(pos));
            var tag = NbtUtils.writeBlockState(state);
            tag.getCompound("Properties").remove("lit");
            var fromSave = NbtUtils.readBlockState(level.holderLookup(Registries.BLOCK), tag);
            level.setBlock(cell, fromSave, net.minecraft.world.level.block.Block.UPDATE_CLIENTS | net.minecraft.world.level.block.Block.UPDATE_KNOWN_SHAPE);
        }
        h.assertTrue(cells.stream().allMatch(p -> level.getBlockState(p).is(old) && level.getBlockState(p).getValue(BlockStateProperties.LIT))
                && level.getBlockEntity(pos) != null, "Old locations still load the burning farmhouse model and its root entity");
        var hitPos = pos.above();
        PortBlockInteraction.stateUseWithoutItem(level.getBlockState(hitPos), level, player,
                new BlockHitResult(hitPos.getCenter(), Direction.NORTH, hitPos, false));
        h.assertTrue(cells.stream().noneMatch(p -> level.getBlockState(p).getValue(BlockStateProperties.LIT)), "Old extension toggles its whole hearth");
        player.gameMode.destroyBlock(hitPos);
        var drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(3));
        h.assertTrue(cells.stream().allMatch(level::isEmptyBlock) && drops.size() == 1
                && old.asItem() == hearth.asItem() && com.stardew.craft.port.PortJava.getFirst(drops).getItem().is(hearth.asItem())
                && com.stardew.craft.port.PortJava.getFirst(drops).getItem().getCount() == 1, "Old fireplace returns one current fireplace item");
        h.succeed();
    }

}
