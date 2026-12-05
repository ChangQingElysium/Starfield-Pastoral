package com.stardew.craft.shop;

import com.stardew.craft.port.PortGameTests;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.block.decor.FurnitureCatalogueBlock;
import com.stardew.craft.time.StardewTimeManager;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.item.UpholsteredSeatItem;
import com.stardew.craft.block.utility.SofaBlock;
import com.stardew.craft.block.utility.DyeableChairBlock;
import com.stardew.craft.player.PlayerStardewDataAPI;
import com.stardew.craft.network.payload.ShopPurchasePayload;
import com.stardew.craft.network.payload.ShopPickupPayload;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.context.UseOnContext;
import com.mojang.authlib.GameProfile;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import com.stardew.craft.port.PortBlockInteraction;

@GameTestHolder("stardewcraft_farmhouse_exterior")
@PrefixGameTestTemplate(false)
public final class RobinFurnitureGameTests {
    @GameTest(templateNamespace="stardewcraft_farmhouse_exterior",template="empty",timeoutTicks=1000)
    public static void countryLampFollowsWeather(GameTestHelper h) {
        var level = h.getLevel();
        var clock = StardewTimeManager.get();
        var season = clock.getCurrentSeason();
        var time = clock.getCurrentTime();
        var weather = com.stardew.craft.weather.WeatherManager.getCurrentWeather(level);
        var buyer = FakePlayerFactory.get(level,new GameProfile(UUID.randomUUID(),"CountryLamp"));
        var root = h.absolutePos(new BlockPos(3,2,3));
        var shade = root.above();
        try {
            var offers = new ArrayList<ShopItemEntry>();
            for (int week=0; week<112 && offers.stream().noneMatch(row -> row.itemId().equals("stardewcraft:country_lamp")); week++) {
                offers.clear();
                RobinFurnitureStock.addOffers(1,5+week*7,4,offers);
            }
            h.assertTrue(offers.stream().anyMatch(row -> row.itemId().equals("stardewcraft:country_lamp") && row.price()==500)
                    && TravelingCartStockPool.INSTANCE.furniture().rows().stream().anyMatch(row -> "stardewcraft:country_lamp".equals(row.item())),
                    "Friday lamp rotation 500g and traveling merchant furniture pool");
            buyRotatingFurniture(h,buyer,ModItems.ORNATE_LAMP.get(),1050);
            buyRotatingFurniture(h,buyer,ModItems.CANDLE_LAMP.get(),1000);
            for (var lamp : java.util.List.of(ModBlocks.COUNTRY_LAMP.get(),ModBlocks.ORNATE_LAMP.get(),ModBlocks.CANDLE_LAMP.get())) {
                level.setBlockAndUpdate(root.below(),Blocks.OAK_PLANKS.defaultBlockState());
                level.removeBlock(root,false);
                level.removeBlock(shade,false);
                var floor = new BlockHitResult(root.below().getCenter().add(0,.5,0),Direction.UP,root.below(),false);
                buyer.setPos(root.getCenter().add(0,0,3));
                var catalogue = root.south(2).east();
                level.setBlockAndUpdate(catalogue,ModBlocks.FURNITURE_CATALOGUE.get().defaultBlockState());
                PortBlockInteraction.stateUseWithoutItem(level.getBlockState(catalogue), level,buyer,new BlockHitResult(catalogue.getCenter(),Direction.UP,catalogue,false));
                for (var facing : Direction.Plane.HORIZONTAL) {
                    buyer.setYRot(facing.getOpposite().toYRot());
                    buyer.getInventory().clearContent();
                    h.assertTrue(FurnitureCatalogueBlock.take(buyer,lamp.asItem(),1)==1,"Obtain a whole floor lamp from catalogue");
                    buyer.setItemInHand(InteractionHand.MAIN_HAND,buyer.getInventory().removeItem(buyer.getInventory().findSlotMatchingItem(new ItemStack(lamp)),1));
                    var use = new UseOnContext(buyer,InteractionHand.MAIN_HAND,floor);
                    level.setBlockAndUpdate(shade,Blocks.WATER.defaultBlockState());
                    h.assertTrue(!buyer.getMainHandItem().useOn(use).consumesAction(),"Flooded shade space prevents placement");
                    level.setBlockAndUpdate(shade,Blocks.AIR.defaultBlockState());
                    com.stardew.craft.weather.WeatherManager.setWeather(level,"Rain");
                    h.assertTrue(buyer.getMainHandItem().useOn(use).consumesAction() && level.getBlockState(shade).getLightEmission(level,shade)==13
                            && level.getBlockState(root).getValue(com.stardew.craft.block.decor.MapDecorStaticBlock.FACING)==facing,"A lamp placed in rain is already lit");
                    com.stardew.craft.weather.WeatherManager.setWeather(level,"Sun");
                    for (int seasonIndex=0; seasonIndex<4; seasonIndex++) {
                        clock.setCurrentSeason(seasonIndex);
                        int dusk = new int[]{19,19,18,16}[seasonIndex]*60;
                        for (int offset : new int[]{-10,0}) {
                            clock.setCurrentTime(dusk+offset);
                            level.getBlockState(root).tick(level,root,level.random);
                            h.assertTrue(level.getBlockState(shade).getLightEmission(level,shade)==(offset<0 ? 0 : 13)
                                    && level.getBlockState(root).getLightEmission(level,root)==0,"Only the shade illuminates at seasonal dusk");
                        }
                    }
                    buyer.gameMode.destroyBlock(shade);
                    var drops = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,new net.minecraft.world.phys.AABB(root).inflate(3),
                            item -> item.getItem().is(lamp.asItem()));
                    h.assertTrue(level.isEmptyBlock(root) && level.isEmptyBlock(shade) && drops.stream().mapToInt(item -> item.getItem().getCount()).sum()==1,
                            "Survival break at shade returns exactly one complete lamp");
                    drops.forEach(net.minecraft.world.entity.Entity::discard);
                }
            }
            StardewCraft.LOGGER.info("[COUNTRY-LAMP] Passed Robin ornate 1050g and candle 1000g purchases and pickups, country rotation 500g, three floor lamps catalogue placement, four facings, rain, four seasonal dusk thresholds, blocked water, shade removal, Robin and night market");
            h.succeed();
        } finally {
            clock.setCurrentSeason(season);
            clock.setCurrentTime(time);
            com.stardew.craft.weather.WeatherManager.setWeather(level,weather);
        }
    }

    static void buyRotatingFurniture(GameTestHelper h,net.minecraft.server.level.ServerPlayer buyer,net.minecraft.world.item.Item item,int price) {
        var clock = StardewTimeManager.get();
        int day=clock.getCurrentDay(), season=clock.getCurrentSeason(), year=clock.getCurrentYear();
        try {
            var shop=ShopRegistry.get("CarpenterShop");
            for (int d=0;d<4000;d++) {
                clock.setCurrentYear(1+d/112);
                clock.setCurrentSeason(d/28%4);
                clock.setCurrentDay(1+d%28);
                var stock=ShopRegistry.getFilteredItemsForPlayer("CarpenterShop",shop,buyer);
                for (int index=0;index<stock.size();index++) {
                    var offer=stock.get(index);
                    if (!offer.itemId().equals(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item).toString())) continue;
                    h.assertTrue(offer.price()==price && offer.purchaseStack()==1,"Price and quantity for "+offer.itemId());
                    buyer.getInventory().clearContent();
                    PlayerStardewDataAPI.setMoney(buyer,price);
                    var buy=new ShopPurchasePayload("CarpenterShop",index,offer.itemId(),1);
                    var context=com.stardew.craft.port.internal.network.PortPayloadContext.serverPlay(buyer.connection.connection, buyer);
                    ShopPurchasePayload.handle(buy,context);
                    ShopPickupPayload.handle(new ShopPickupPayload(offer.itemId(),1,0),context);
                    h.assertTrue(PlayerStardewDataAPI.getMoney(buyer)==0 && buyer.getMainHandItem().is(item)
                            && buyer.getMainHandItem().getCount()==1,"Collect the purchased furniture after paying Robin");
                    return;
                }
            }
            h.fail("Missing furniture in Robin's rotating stock: "+item);
        } finally {
            clock.setCurrentYear(year); clock.setCurrentSeason(season); clock.setCurrentDay(day);
        }
    }

    @GameTest(templateNamespace="stardewcraft_farmhouse_exterior",template="empty",timeoutTicks=160)
    public static void twoPlayersUseElegantFireplace(GameTestHelper h) {
        var level = h.getLevel();
        var owner = FakePlayerFactory.get(level,new GameProfile(UUID.randomUUID(),"HearthOwner"));
        var guest = PortGameTests.makeMockPlayer(h, net.minecraft.world.level.GameType.SURVIVAL);
        var hearth = (com.stardew.craft.block.decor.DesertPrizeFurniture.Light)ModBlocks.ELEGANT_FIREPLACE.get();
        var flame = com.stardew.craft.block.decor.DesertPrizeFurniture.Light.FLAME;
        var root = h.absolutePos(new BlockPos(4,2,4));
        var catalogue = root.west(4);
        level.setBlockAndUpdate(catalogue.below(),Blocks.OAK_PLANKS.defaultBlockState());
        level.setBlockAndUpdate(catalogue,ModBlocks.FURNITURE_CATALOGUE.get().defaultBlockState());
        owner.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(catalogue.south()));
        PortBlockInteraction.stateUseWithoutItem(level.getBlockState(catalogue), level,owner,new BlockHitResult(catalogue.getCenter(),Direction.SOUTH,catalogue,false));
        h.assertTrue(FurnitureCatalogueBlock.take(owner,hearth.asItem(),1)==1 && owner.getInventory().countItem(hearth.asItem())==1,
                "Claim a whole elegant fireplace from the normal catalogue");
        for (var facing : Direction.Plane.HORIZONTAL) {
            var second = root.relative(facing.getClockWise());
            var crown = second.above(3);
            var cells = hearth.placementPositions(root,facing);
            cells.forEach(cell -> level.removeBlock(cell,false));
            level.setBlockAndUpdate(root.below(),Blocks.STONE.defaultBlockState());
            level.setBlockAndUpdate(second.below(),Blocks.STONE.defaultBlockState());
            owner.setPos(root.relative(facing,3).getCenter());
            owner.setYRot(facing.getOpposite().toYRot());
            owner.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(hearth));
            var floor = new BlockHitResult(root.below().getCenter().add(0,.5,0),Direction.UP,root.below(),false);
            var context = new UseOnContext(owner,InteractionHand.MAIN_HAND,floor);
            level.setBlockAndUpdate(crown,Blocks.GLASS.defaultBlockState());
            h.assertTrue(!owner.getMainHandItem().useOn(context).consumesAction() && level.isEmptyBlock(root),"Clock needs headroom");
            level.removeBlock(crown,false);
            level.setBlockAndUpdate(second,Blocks.WATER.defaultBlockState());
            h.assertTrue(!owner.getMainHandItem().useOn(context).consumesAction(),"Flooded footprint is not placeable");
            level.setBlockAndUpdate(second,Blocks.AIR.defaultBlockState());
            var placed = owner.getMainHandItem().useOn(context);
            h.assertTrue(placed.consumesAction() && cells.size()==8,"Place eight cells "+facing+" "+placed+" "+cells.stream().map(cell -> level.getBlockState(cell).toString()).toList());
            if (facing == Direction.NORTH) {
                var mouth = level.getBlockState(root).getCollisionShape(level, root).toAabbs();
                var clock = level.getBlockState(crown).getShape(level, crown).toAabbs();
                h.assertTrue(mouth.stream().noneMatch(b -> b.contains(.85, .7, .4))
                        && mouth.stream().anyMatch(b -> b.contains(.2, .7, .4)), "Open firebox between masonry piers");
                h.assertTrue(clock.stream().noneMatch(b -> b.contains(.75, .86, .65))
                        && clock.stream().anyMatch(b -> b.contains(.08, .86, .65)), "Only the centre of the clock reaches the crown");
            }
            var crownHit = new BlockHitResult(crown.getCenter(),facing,crown,false);
            PortBlockInteraction.stateUseWithoutItem(level.getBlockState(crown), level,owner,crownHit);
            h.assertTrue(cells.stream().allMatch(cell -> level.getBlockState(cell).getValue(flame)==1) &&
                    level.getBlockState(second).getLightEmission(level,second)==13 && level.getBlockState(crown).getLightEmission(level,crown)==0,
                    "The clock switches the fire and the light comes from the hearth");
            level.getBlockState(root).tick(level,root,level.random);
            h.assertTrue(cells.stream().allMatch(cell -> level.getBlockState(cell).getValue(flame)==2),"Four-frame fire advances across both halves");
            PortBlockInteraction.stateUseWithoutItem(level.getBlockState(second), level,guest,new BlockHitResult(second.getCenter(),facing,second,false));
            h.assertTrue(cells.stream().allMatch(cell -> level.getBlockState(cell).getValue(flame)==0),"Second player extinguishes both halves");
            if (facing==Direction.WEST) level.removeBlock(second.below(),false);
            else owner.gameMode.destroyBlock(crown);
            var drops = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                    new net.minecraft.world.phys.AABB(root).inflate(5),e -> e.getItem().is(hearth.asItem()));
            h.assertTrue(cells.stream().allMatch(level::isEmptyBlock) && drops.stream().mapToInt(e -> e.getItem().getCount()).sum()==1,
                    "One fireplace returned after breaking the clock or removing the far foundation");
            drops.forEach(net.minecraft.world.entity.Entity::discard);
        }
        StardewCraft.LOGGER.info("[ELEGANT-FIREPLACE] Passed catalogue claim, four facings, water, blocked top, two players lighting and extinguishing, shared fire frames, light at the hearth and single recovery");
        h.succeed();
    }

    @GameTest(templateNamespace="stardewcraft_farmhouse_exterior",template="couch_room",timeoutTicks=800)
    public static void twoPlayersUseWoodsyCouch(GameTestHelper h) {
        var level = h.getLevel();
        var buyer = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(),"CouchOwner"));
        var couch = (com.stardew.craft.block.decor.WoodsyCouchBlock)ModBlocks.WOODSY_COUCH.get();
        var root = h.absolutePos(new BlockPos(4,2,4));
        for (var facing : Direction.Plane.HORIZONTAL) {
            var across = facing.getClockWise();
            var middle = root.relative(across);
            var end = middle.relative(across);
            var cells = couch.placementPositions(root,facing);
            for (var cell : cells) level.removeBlock(cell,false);
            for (var foot : java.util.List.of(root,middle,end))
                level.setBlockAndUpdate(foot.below(),Blocks.OAK_PLANKS.defaultBlockState());
            var first = PortGameTests.makeMockPlayer(h, net.minecraft.world.level.GameType.SURVIVAL);
            var second = PortGameTests.makeMockPlayer(h, net.minecraft.world.level.GameType.SURVIVAL);
            var third = PortGameTests.makeMockPlayer(h, net.minecraft.world.level.GameType.SURVIVAL);
            first.setPos(root.relative(facing,3).getCenter());
            second.setPos(first.position());
            third.setPos(first.position());
            first.setYRot(facing.getOpposite().toYRot());
            first.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(couch));
            var floor = new BlockHitResult(root.below().getCenter().add(0,.5,0),Direction.UP,root.below(),false);
            var context = new UseOnContext(first,InteractionHand.MAIN_HAND,floor);
            level.setBlockAndUpdate(middle.above(),Blocks.GLASS.defaultBlockState());
            h.assertTrue(!first.getMainHandItem().useOn(context).consumesAction() && level.isEmptyBlock(root),"Obstructed back blocks the whole couch");
            level.removeBlock(middle.above(),false);
            h.assertTrue(first.getMainHandItem().useOn(context).consumesAction() && cells.size()==6
                    && cells.stream().allMatch(cell -> level.getBlockState(cell).is(couch)),"Place complete couch "+facing);
            var back = middle.above();
            var hit = new BlockHitResult(back.getCenter(),facing,back,false);
            for (var player : java.util.List.of(first,second,third)) PortBlockInteraction.stateUseWithoutItem(level.getBlockState(back), level,player,hit);
            h.assertTrue(first.isPassenger() && second.isPassenger() && !third.isPassenger(),
                    "Closest free cushion, then full: " + facing + " at " + root + ", riders "
                            + first.isPassenger() + "/" + second.isPassenger() + "/" + third.isPassenger()
                            + ", ticking " + level.isPositionEntityTicking(root) + "/" + level.isPositionEntityTicking(end));
            first.getVehicle().tick();
            second.getVehicle().tick();
            var half = net.minecraft.world.phys.Vec3.atLowerCornerOf(across.getNormal()).scale(.5);
            var a = first.getVehicle().position();
            var b = second.getVehicle().position();
            h.assertTrue(a.subtract(root.getCenter().add(half)).horizontalDistanceSqr()<.0001 &&
                    b.subtract(end.getCenter().subtract(half)).horizontalDistanceSqr()<.0001,"Both riders sit on inset cushions "+facing+" "+a+" "+b);
            buyer.setPos(root.relative(facing,3).getCenter());
            buyer.gameMode.destroyBlock(back);
            var drops = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                    new net.minecraft.world.phys.AABB(middle).inflate(3), e -> e.getItem().is(couch.asItem()));
            h.assertTrue(!first.isPassenger() && !second.isPassenger() && cells.stream().allMatch(level::isEmptyBlock)
                    && drops.stream().mapToInt(e -> e.getItem().getCount()).sum()==1,"Back recovers the entire couch once");
            drops.forEach(net.minecraft.world.entity.Entity::discard);
        }
        StardewCraft.LOGGER.info("[WOODSY-COUCH] Passed four facings, six owned cells, blocked back, nearest available inset cushions, full couch, dismount and single survival drop");
        h.succeed();
    }

    @GameTest(templateNamespace="stardewcraft_farmhouse_exterior",template="empty",timeoutTicks=800)
    public static void twoPlayersUseWalnutBench(GameTestHelper h) {
        var level = h.getLevel();
        var buyer = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(),"BenchOwner"));
        var bench = (com.stardew.craft.block.decor.WalnutBenchBlock)ModBlocks.WALNUT_BENCH.get();
        var root = h.absolutePos(new BlockPos(3,2,3));
        for (var facing : Direction.Plane.HORIZONTAL) {
            var one = PortGameTests.makeMockPlayer(h, net.minecraft.world.level.GameType.SURVIVAL);
            var two = PortGameTests.makeMockPlayer(h, net.minecraft.world.level.GameType.SURVIVAL);
            var second = root.relative(facing.getClockWise());
            for (var cell : bench.placementPositions(root, facing)) level.removeBlock(cell, false);
            one.setPos(root.getCenter().add(0, 0, 3));
            level.setBlockAndUpdate(root.below(), Blocks.OAK_PLANKS.defaultBlockState());
            level.setBlockAndUpdate(second.below(), Blocks.OAK_PLANKS.defaultBlockState());
            one.setYRot(facing.getOpposite().toYRot());
            one.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(bench));
            var floor = new BlockHitResult(root.below().getCenter().add(0,.5,0), Direction.UP, root.below(), false);
            var place = new UseOnContext(one, InteractionHand.MAIN_HAND, floor);
            level.removeBlock(second.below(), false);
            h.assertTrue(!one.getMainHandItem().useOn(place).consumesAction(), "Both ends need floor support");
            level.setBlockAndUpdate(second.below(), Blocks.OAK_PLANKS.defaultBlockState());
            level.setBlockAndUpdate(second, Blocks.WATER.defaultBlockState());
            h.assertTrue(!one.getMainHandItem().useOn(place).consumesAction(), "Water at the far end blocks placement");
            level.setBlockAndUpdate(second, Blocks.AIR.defaultBlockState());
            level.setBlockAndUpdate(second.above(), Blocks.GLASS.defaultBlockState());
            var blockedResult = one.getMainHandItem().useOn(place);
            h.assertTrue(!blockedResult.consumesAction() && level.isEmptyBlock(root), "Occupied far back: " + facing
                    + " " + blockedResult + " root=" + level.getBlockState(root) + " far=" + level.getBlockState(second.above())
                    + " footprint=" + bench.placementPositions(root, facing));
            level.removeBlock(second.above(), false);
            h.assertTrue(one.getMainHandItem().useOn(place).consumesAction(), "Place bench " + facing);
            var firstHit = new BlockHitResult(root.above().getCenter(), facing, root.above(), false);
            var nextHit = new BlockHitResult(second.above().getCenter(), facing, second.above(), false);
            var firstUse = PortBlockInteraction.stateUseWithoutItem(level.getBlockState(root.above()), level, one, firstHit);
            var secondUse = PortBlockInteraction.stateUseWithoutItem(level.getBlockState(root.above()), level, two, firstHit);
            h.assertTrue(one.isPassenger() && !two.isPassenger(), "Occupied seat is exclusive " + facing + " first=" + firstUse + "/" + one.isPassenger() + " next=" + secondUse + "/" + two.isPassenger() + " state=" + level.getBlockState(root.above()));
            PortBlockInteraction.stateUseWithoutItem(level.getBlockState(second.above()), level, two, nextHit);
            h.assertTrue(two.isPassenger() && one.getVehicle()!=two.getVehicle() &&
                    ((com.stardew.craft.entity.seat.SofaSeatEntity)two.getVehicle()).getSofaPos().equals(second), "Second backrest selects its own seat");
            one.getVehicle().tick();
            two.getVehicle().tick();
            h.assertTrue(one.isPassenger() && two.isPassenger(), "Both positions remain mounted");
            buyer.setPos(root.getCenter().add(0, 0, 3));
            buyer.gameMode.destroyBlock(second.above());
            var drops = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                    new net.minecraft.world.phys.AABB(root).inflate(3), e -> e.getItem().is(bench.asItem()));
            h.assertTrue(!one.isPassenger() && !two.isPassenger() && level.isEmptyBlock(root) && level.isEmptyBlock(second)
                    && drops.stream().mapToInt(e -> e.getItem().getCount()).sum() == 1, "Far backrest break recovers one bench and releases both players");
            drops.forEach(net.minecraft.world.entity.Entity::discard);
            one.setPos(root.getCenter().add(0, 0, 3));
            one.setYRot(facing.getOpposite().toYRot());
            one.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(bench));
            h.assertTrue(one.getMainHandItem().useOn(new UseOnContext(one, InteractionHand.MAIN_HAND, floor)).consumesAction(), "Place for floor removal");
            level.removeBlock(second.below(), false);
            var fallen = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                    new net.minecraft.world.phys.AABB(root).inflate(3), e -> e.getItem().is(bench.asItem()));
            h.assertTrue(level.isEmptyBlock(root) && level.isEmptyBlock(second.above())
                    && fallen.stream().mapToInt(e -> e.getItem().getCount()).sum() == 1, "Unsupported far foot retires whole bench once");
            fallen.forEach(net.minecraft.world.entity.Entity::discard);
        }
        var clock = StardewTimeManager.get();
        int day = clock.getCurrentDay();
        try {
            clock.setCurrentDay(2);
            var stock = ShopRegistry.getFilteredItemsForPlayer("CarpenterShop",ShopRegistry.get("CarpenterShop"),buyer);
            h.assertTrue(stock.stream().filter(e -> e.itemId().equals("stardewcraft:walnut_bench") && e.price()==750).count()==1
                    && FurnitureCatalogueBlock.isListed(new ItemStack(bench)), "Tuesday 750g and furniture catalogue");
        } finally { clock.setCurrentDay(day); }
        StardewCraft.LOGGER.info("[WALNUT-BENCH] Passed four facings, water and floor support, far foot removed, blocked far back, two independent seats, occupied-seat denial, dismount on survival break, Tuesday stock and catalogue");
        h.succeed();
    }

    @GameTest(templateNamespace="stardewcraft_farmhouse_exterior",template="empty",timeoutTicks=1200)
    public static void buyAndMoveOriginalUpholstery(GameTestHelper helper) {
        var level = helper.getLevel();
        var buyer = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "SeatBuyer"));
        var clock = StardewTimeManager.get();
        int day = clock.getCurrentDay(), season = clock.getCurrentSeason(), year = clock.getCurrentYear();
        String shopId = "CarpenterShop";
        var shop = ShopRegistry.get(shopId);
        var wanted = new HashSet<>(java.util.Set.of("stardewcraft:dining_chair_iron", "stardewcraft:sofa"));
        var catalogue = helper.absolutePos(new BlockPos(2,2,2));
        level.setBlockAndUpdate(catalogue.below(), Blocks.OAK_PLANKS.defaultBlockState());
        level.setBlockAndUpdate(catalogue, ModBlocks.FURNITURE_CATALOGUE.get().defaultBlockState());
        buyer.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(catalogue.south()));
        PortBlockInteraction.stateUseWithoutItem(level.getBlockState(catalogue), level, buyer, new BlockHitResult(catalogue.getCenter(), Direction.SOUTH, catalogue, false));
        PlayerStardewDataAPI.setMoney(buyer, 6000);
        try {
            for (int d = 0; d < 4000 && !wanted.isEmpty(); d++) {
                clock.setCurrentYear(d / 112 + 1);
                clock.setCurrentSeason(d / 28 % 4);
                clock.setCurrentDay(d % 28 + 1);
                var stock = ShopRegistry.getFilteredItemsForPlayer(shopId, shop, buyer);
                for (var offer : stock) {
                    if (offer.itemId().equals("stardewcraft:sofa") && offer.purchaseStack() == 1) continue;
                    if (!wanted.remove(offer.itemId())) continue;
                    boolean chair = offer.itemId().equals("stardewcraft:dining_chair_iron");
                    var item = net.minecraft.core.registries.BuiltInRegistries.ITEM.get(new net.minecraft.resources.ResourceLocation(offer.itemId()));
                    int color = com.stardew.craft.block.utility.WoodenChestColorPalette.defaultColorIndex();
                    int units = chair ? 1 : 2;
                    int price = chair ? 750 : 1750;
                    int balance = PlayerStardewDataAPI.getMoney(buyer);
                    helper.assertTrue(offer.price() == price && offer.purchaseStack() == units, "Original price for complete piece");
                    var buy = new ShopPurchasePayload(shopId, stock.indexOf(offer), offer.itemId(), 1);
                    var context = com.stardew.craft.port.internal.network.PortPayloadContext.serverPlay(buyer.connection.connection, buyer);
                    ShopPurchasePayload.handle(buy, context);
                    ShopPickupPayload.handle(new ShopPickupPayload(offer.itemId(), units, 0), context);
                    var hand = buyer.getMainHandItem();
                    helper.assertTrue(PlayerStardewDataAPI.getMoney(buyer) == balance - price && hand.is(item)
                            && hand.getCount() == units && UpholsteredSeatItem.color(hand) == color, "Buy and collect " + offer.itemId());
                    var root = catalogue.east(2);
                    buyer.setYRot(180);
                    for (int seat = 0; seat < units; seat++) {
                        var pos = root.east(seat);
                        level.setBlockAndUpdate(pos.below(), Blocks.OAK_PLANKS.defaultBlockState());
                        var hit = new BlockHitResult(pos.below().getCenter().add(0,.5,0), Direction.UP, pos.below(), false);
                        helper.assertTrue(hand.useOn(new UseOnContext(buyer, InteractionHand.MAIN_HAND, hit)).consumesAction()
                                && level.getBlockState(pos).getValue(chair ? DyeableChairBlock.COLOR : SofaBlock.COLOR) == color, "Place purchased seat " + seat);
                    }
                    helper.assertTrue(hand.isEmpty(), "All supplied modules used");
                    if (chair) {
                        var state = level.getBlockState(root);
                        var rider = PortGameTests.makeMockPlayer(helper, net.minecraft.world.level.GameType.SURVIVAL);
                        PortBlockInteraction.stateUseWithoutItem(state, level, rider, new BlockHitResult(root.getCenter(), Direction.UP, root, false));
                        helper.assertTrue(rider.isPassenger(), "Purchased chair seats a player: " + offer.itemId());
                        rider.stopRiding();
                    } else {
                        var state = level.getBlockState(root);
                        helper.assertTrue(state.getValue(SofaBlock.LEFT_CONNECTED) || state.getValue(SofaBlock.RIGHT_CONNECTED), "Bought pair joins");
                    }
                    for (int seat = 0; seat < units; seat++) buyer.gameMode.destroyBlock(root.east(seat));
                    var drops = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                            new net.minecraft.world.phys.AABB(root).inflate(3), e -> e.getItem().is(item));
                    helper.assertTrue(drops.stream().mapToInt(e -> e.getItem().getCount()).sum() == units
                            && drops.stream().allMatch(e -> UpholsteredSeatItem.color(e.getItem()) == color), "Mine matching coloured seats");
                    drops.forEach(net.minecraft.world.entity.Entity::discard);
                    helper.assertTrue(FurnitureCatalogueBlock.take(buyer, item, 1) == units
                            && buyer.getInventory().countItem(item) == units, "Same whole piece from the catalogue");
                    buyer.getInventory().clearContent();
                }
            }
            helper.assertTrue(wanted.isEmpty() && PlayerStardewDataAPI.getMoney(buyer) == 3500, "One chair finish and one complete sofa purchased");
            helper.assertTrue(ModBlocks.SOFA.get().asItem() == ModItems.SOFA.get()
                    && ModBlocks.DINING_CHAIR_IRON.get().asItem() == ModItems.DINING_CHAIR_IRON.get(), "Original block items remain registered");
            var merchantIds = TravelingCartStockPool.INSTANCE.furniture().rows().stream().map(TravelingCartStockPool.Row::item).toList();
            helper.assertTrue(merchantIds.containsAll(java.util.List.of("stardewcraft:dining_chair_iron", "stardewcraft:sofa")), "Traveling merchant pool");
            StardewCraft.LOGGER.info("[UPHOLSTERY] Passed dyeable diner chair and sofa, counter payments and pickups, seating, complete couch pairs, placement, dye retention on mining, furniture catalogue and merchant pool");
            helper.succeed();
        } finally {
            clock.setCurrentDay(day);
            clock.setCurrentSeason(season);
            clock.setCurrentYear(year);
        }
    }

    @GameTest(templateNamespace="stardewcraft_farmhouse_exterior",template="empty",timeoutTicks=1200)
    public static void robinAndCatalogueSellFurniture(GameTestHelper h) {
        var level = h.getLevel();
        var player = FakePlayerFactory.get(level,new GameProfile(UUID.randomUUID(),"FurnitureBuyer"));
        var time = StardewTimeManager.get();
        int savedDay = time.getCurrentDay();
        try {
            var shop = ShopRegistry.get("CarpenterShop");
            for (int d=1;d<=3;d++) {
                time.setCurrentDay(d);
                var rows = ShopRegistry.getFilteredItemsForPlayer("CarpenterShop",shop,player);
                var fixed = d==1 ? "oak_table" : "oak_end_table";
                int price = d==1 ? 750 : 500;
                h.assertTrue(rows.stream().filter(row -> row.itemId().equals("stardewcraft:"+fixed) && row.price()==price).count()==1,
                        "Robin weekday offer and source price for "+fixed);
                h.assertTrue(rows.stream().filter(row -> row.itemId().equals("stardewcraft:ginger_stove_fireplace")
                        && row.price()==3000).count()==1,"Stove fireplace is a permanent 3000g offer");
                if (d==2) h.assertTrue(rows.stream().filter(row -> row.itemId().equals("stardewcraft:walnut_table")
                        && row.price()==750).count()==1,"One Tuesday walnut table at its source price");
                if (d==2) h.assertTrue(rows.stream().filter(row -> row.itemId().equals("stardewcraft:walnut_chair")
                        && row.price()==350).count()==1,"Robin offers one walnut chair entry for 350g on Tuesday");
                h.assertTrue(rows.stream().noneMatch(row -> row.itemId().equals("stardewcraft:furniture_catalogue")),
                        "Catalogue requires an upgraded residence");
            }
            h.assertTrue(TravelingCartStockPool.INSTANCE.furniture().rows().stream().anyMatch(row -> "stardewcraft:ochre_potted_tree".equals(row.item()) && row.price()==250),
                    "Traveling merchant carries the original golden potted tree at source price");
            h.assertTrue(TravelingCartStockPool.INSTANCE.furniture().rows().stream().anyMatch(row -> "stardewcraft:arching_leaf_planter".equals(row.item()) && row.price()==250),
                    "Traveling merchant carries the arching house plant for 250");
            h.assertTrue(TravelingCartStockPool.INSTANCE.furniture().rows().stream().anyMatch(row -> "stardewcraft:variegated_house_plant".equals(row.item()) && row.price()==250),
                    "Traveling merchant offers the variegated house plant for 250");
            h.assertTrue(TravelingCartStockPool.INSTANCE.furniture().rows().stream().anyMatch(row -> "stardewcraft:woodsy_couch".equals(row.item()) && row.price()==3000),
                    "Traveling merchant offers the woodsy couch for 3000");
            var winterTable = ModBlocks.WINTER_END_TABLE.get().asItem();
            h.assertTrue(RobinFurnitureStock.furnitureItem(1401).is(winterTable)
                    && FurnitureCatalogueBlock.isListed(new ItemStack(winterTable))
                    && TravelingCartStockPool.INSTANCE.furniture().rows().stream().anyMatch(row -> "stardewcraft:winter_end_table".equals(row.item()) && row.price()==800),
                    "Morning decoration, catalogue and night market share the same winter end table");
            buyRotatingFurniture(h,player,winterTable,800);
            buyRotatingFurniture(h,player,ModBlocks.WOODSY_COUCH.get().asItem(),3000);
            buyRotatingFurniture(h,player,ModBlocks.VARIEGATED_HOUSE_PLANT.get().asItem(),250);
            buyRotatingFurniture(h,player,ModBlocks.ARCHING_LEAF_PLANTER.get().asItem(),250);
            buyRotatingFurniture(h,player,ModBlocks.OCHRE_POTTED_TREE.get().asItem(),250);
            player.getInventory().clearContent();
            var found = new HashSet<String>();
            for (int day=1;day<=1200;day++) {
                var stock = new ArrayList<ShopItemEntry>();
                RobinFurnitureStock.addOffers(10481L,day,(day-1)%7,stock);
                h.assertTrue(stock.stream().map(ShopItemEntry::itemId).distinct().count()==stock.size(),"No duplicate daily stock");
                if (day==200) {
                    var second = new ArrayList<ShopItemEntry>();
                    RobinFurnitureStock.addOffers(10481L,day,(day-1)%7,second);
                    h.assertTrue(stock.equals(second),"Reopening the counter reproduces today's stock");
                }
                for (var row : stock) {
                    int expected = switch (row.itemId()) {
                        case "stardewcraft:porthole" -> 700;
                        case "stardewcraft:carved_window","stardewcraft:ornate_window" -> 900;
                        case "stardewcraft:ceiling_flags" -> 50;
                        case "stardewcraft:woodsy_couch" -> 3000;
                        case "stardewcraft:diviner_table" -> 2250;
                        case "stardewcraft:variegated_house_plant", "stardewcraft:arching_leaf_planter", "stardewcraft:ochre_potted_tree", "stardewcraft:blue_glaze_cactus", "stardewcraft:red_bowl_house_plant", "stardewcraft:winter_holly_planter" -> 250;
                        case "stardewcraft:decorative_lantern" -> 500;
                        default -> 0;
                    };
                    if (expected>0) {
                        h.assertTrue(row.price()==expected,"Original shop price");
                        found.add(row.itemId());
                    }
                }
            }
            h.assertTrue(found.size()==13,"Found all three windows, ceiling flags, diviner table, six house plants, woodsy couch and decorative lantern in Robin's rotating stock: "+found);
            var items = FurnitureCatalogueBlock.buildCatalogueItems().stream().map(ShopItemEntry::itemId).collect(java.util.stream.Collectors.toSet());
            h.assertTrue(items.containsAll(java.util.List.of("stardewcraft:woodsy_couch","stardewcraft:variegated_house_plant","stardewcraft:arching_leaf_planter","stardewcraft:ochre_potted_tree","stardewcraft:blue_glaze_cactus","stardewcraft:winter_holly_planter","stardewcraft:diviner_table","stardewcraft:red_bowl_house_plant","stardewcraft:decorative_lantern","stardewcraft:walnut_table","stardewcraft:walnut_chair","stardewcraft:porthole","stardewcraft:carved_window","stardewcraft:ceiling_flags",
                    "stardewcraft:blue_city","stardewcraft:queen_of_the_gem_sea","stardewcraft:wallpaper_block","stardewcraft:flooring_block")),
                    "Transferable wall furnishings and existing decoration materials in the catalogue");
            h.assertTrue(java.util.List.of("strawberry_decal","carpet_11","carpet_9","pirate_flag","starry_double_bed","furniture_catalogue","ginger_stove_fireplace").stream()
                    .noneMatch(path -> items.contains("stardewcraft:"+path)),"Penny exclusives and catalogue itself omitted");
            var seatCell = h.absolutePos(new BlockPos(4,2,2));
            var chair = (com.stardew.craft.block.utility.ChairBlock)ModBlocks.WALNUT_CHAIR.get();
            level.setBlockAndUpdate(seatCell.below(),Blocks.OAK_PLANKS.defaultBlockState());
            for (var facing : Direction.Plane.HORIZONTAL) {
                var back = seatCell.above();
                var hit = new BlockHitResult(back.getCenter(),facing,back,false);
                // MinecraftForge FakePlayer explicitly rejects riding. Vanilla mock players exercise normal mount behavior.
                var first = PortGameTests.makeMockPlayer(h, net.minecraft.world.level.GameType.SURVIVAL);
                var visitor = PortGameTests.makeMockPlayer(h, net.minecraft.world.level.GameType.SURVIVAL);
                first.setYRot(facing.getOpposite().toYRot());
                first.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,new net.minecraft.world.item.ItemStack(chair));
                var use = new net.minecraft.world.item.context.UseOnContext(first,net.minecraft.world.InteractionHand.MAIN_HAND,
                        new BlockHitResult(seatCell.below().getCenter().add(0,.5,0),Direction.UP,seatCell.below(),false));
                h.assertTrue(first.getMainHandItem().useOn(use).consumesAction() && level.getBlockState(back).is(chair),
                        "Place both halves of chair from item facing "+facing);
                PortBlockInteraction.stateUseWithoutItem(level.getBlockState(back), level,first,hit);
                h.assertTrue(first.getVehicle() instanceof com.stardew.craft.entity.seat.SofaSeatEntity
                        && first.getDirection()==facing,"Walnut chair sits facing "+facing+" via its back");
                h.assertTrue(Math.abs(first.getY()+.75-seatCell.getY()-9.0/16.0)<.0001,"Rider meets the seat board");
                PortBlockInteraction.stateUseWithoutItem(level.getBlockState(back), level,visitor,hit);
                h.assertTrue(!visitor.isPassenger(),"A second user cannot take the occupied chair");
                first.stopRiding();
                PortBlockInteraction.stateUseWithoutItem(level.getBlockState(back), level,visitor,hit);
                h.assertTrue(visitor.isPassenger(),"Seat is available after dismounting");
                level.destroyBlock(seatCell,false);
                h.assertTrue(!visitor.isPassenger() && level.isEmptyBlock(back),"Removal releases the seat and its back");
            }
            var root = h.absolutePos(new BlockPos(2,2,2));
            var catalogue = ModBlocks.FURNITURE_CATALOGUE.get();
            level.setBlockAndUpdate(root.below(),Blocks.OAK_PLANKS.defaultBlockState());
            level.setBlockAndUpdate(root,catalogue.defaultBlockState());
            player.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(root.south()));
            var flags = ModBlocks.CEILING_FLAGS.get().asItem();
            h.assertTrue(FurnitureCatalogueBlock.take(player,flags,3)==0,"Catalogue must be opened");
            PortBlockInteraction.stateUseWithoutItem(level.getBlockState(root), level,player,new BlockHitResult(root.getCenter(),Direction.SOUTH,root,false));
            h.assertTrue(FurnitureCatalogueBlock.take(player,flags,3)==3 && player.getInventory().countItem(flags)==3,"Three free segments collected");
            h.assertTrue(FurnitureCatalogueBlock.take(player,ModBlocks.PIRATE_FLAG.get().asItem(),1)==0,"Exclusive gift cannot be collected");
            var wall = root.east(3);
            level.setBlockAndUpdate(wall,Blocks.OAK_PLANKS.defaultBlockState());
            level.setBlockAndUpdate(wall.south(),Blocks.AIR.defaultBlockState());
            h.assertTrue(player.getMainHandItem().is(flags), "Collected stack is in the empty hotbar");
            var use = new net.minecraft.world.item.context.UseOnContext(player,net.minecraft.world.InteractionHand.MAIN_HAND,
                    new BlockHitResult(wall.getCenter(),Direction.SOUTH,wall,false));
            h.assertTrue(player.getMainHandItem().useOn(use).consumesAction() && level.getBlockState(wall.south()).is(ModBlocks.CEILING_FLAGS.get())
                            && player.getInventory().countItem(flags) == 2,
                    "Flags collected from catalogue can be placed on an ordinary wall");
            checkWalnutTableAndLantern(h,player);
            // Leave room for a single flag in a full inventory and claim three.
            var bag = player.getInventory();
            var stack = player.getMainHandItem();
            stack.setCount(stack.getMaxStackSize() - 1);
            for (int i = 0; i < bag.items.size(); i++) {
                if (bag.getItem(i).isEmpty()) bag.setItem(i, Blocks.COBBLESTONE.asItem().getDefaultInstance());
            }
            h.assertTrue(FurnitureCatalogueBlock.take(player,flags,3)==3 && stack.getCount()==stack.getMaxStackSize(),
                    "Catalogue uses the remaining inventory space");
            var dropped = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                    player.getBoundingBox().inflate(4), entity -> entity.getItem().is(flags));
            h.assertTrue(dropped.stream().mapToInt(entity -> entity.getItem().getCount()).sum()==2,
                    "Only the uncollected remainder drops at the player's feet");
            level.removeBlock(root,false);
            h.assertTrue(FurnitureCatalogueBlock.take(player,flags,1)==0,"Removed catalogue no longer supplies items");
            StardewCraft.LOGGER.info("[ROBIN-FURNITURE] Passed winter end table bought for 800 and shared with spouse morning selection, woodsy couch bought for 3000, variegated and arching planters purchased for 250 and claimed from the catalogue, second player retrieves it from the opposite corner exactly once; weekday and daily stock, prices, shared catalogue eligibility, collection, ordinary wall placement, four-way walnut table, diviner table at 2250, red bowl plant at 250, 250g golden tree purchase and pickup, tabletop tree and cactus with both model cells, shared display and ordinary floor placement");
            h.succeed();
        } finally {
            time.setCurrentDay(savedDay);
        }
    }

    private static void checkWalnutTableAndLantern(GameTestHelper h, net.minecraft.server.level.ServerPlayer player) {
        var level = h.getLevel();
        var table = (com.stardew.craft.block.decor.WinterDiningTableBlock)ModBlocks.WALNUT_TABLE.get();
        h.assertTrue(FurnitureCatalogueBlock.take(player,table.asItem(),1)==1,"Collect a free walnut table");
        var secondPlayer = FakePlayerFactory.get(level,new GameProfile(UUID.randomUUID(),"TableGuest"));
        var desk = h.absolutePos(new BlockPos(5,10,5));
        int slot = player.getInventory().findSlotMatchingItem(new net.minecraft.world.item.ItemStack(table));
        h.assertTrue(slot >= 0,"Claimed table reached the buyer's inventory");
        player.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND,player.getInventory().removeItem(slot,1));
        for (var facing : Direction.Plane.HORIZONTAL) {
            var cells = table.placementPositions(desk,facing);
            var side = desk.relative(facing.getClockWise());
            var far = side.relative(facing.getOpposite());
            for (var cell : cells) {
                level.setBlockAndUpdate(cell,Blocks.AIR.defaultBlockState());
                level.setBlockAndUpdate(cell.below(),Blocks.OAK_PLANKS.defaultBlockState());
            }
            // Any doorway, missing floor or water within the two-by-two footprint prevents partial placement.
            level.removeBlock(far.below(),false);
            player.setYRot(facing.getOpposite().toYRot());
            var hand = net.minecraft.world.InteractionHand.OFF_HAND;
            var context = new net.minecraft.world.item.context.UseOnContext(player,hand,
                    new BlockHitResult(desk.below().getCenter().add(0,.5,0),Direction.UP,desk.below(),false));
            var unsupported = player.getItemInHand(hand).useOn(context);
            h.assertTrue(!unsupported.consumesAction() && cells.stream().allMatch(level::isEmptyBlock),
                    "Missing corner support facing "+facing+" at "+desk+" result="+unsupported+" cells="+cells.stream().map(level::getBlockState).toList());
            level.setBlockAndUpdate(far.below(),Blocks.OAK_PLANKS.defaultBlockState());
            level.setBlockAndUpdate(far,Blocks.WATER.defaultBlockState());
            h.assertTrue(!player.getItemInHand(hand).useOn(context).consumesAction() && level.isEmptyBlock(desk),"No placement over water");
            level.setBlockAndUpdate(far,Blocks.AIR.defaultBlockState());
            h.assertTrue(player.getItemInHand(hand).useOn(context).consumesAction() && cells.stream().allMatch(c->level.getBlockState(c).is(table)),
                    "Table placed as a unit facing "+facing);
            var center = table.displayCenter(facing).add(side.getX(),side.getY(),side.getZ());
            h.assertTrue(center.distanceTo(desk.getCenter().add(far.getCenter()).scale(.5).add(0,.5,0))<1e-6,"Display centered across the four cells");
            if (facing==Direction.NORTH || facing==Direction.SOUTH) {
                var housePlant = (facing==Direction.NORTH ? ModBlocks.ARCHING_LEAF_PLANTER : ModBlocks.VARIEGATED_HOUSE_PLANT).get().asItem();
                h.assertTrue(FurnitureCatalogueBlock.take(player,housePlant,1)==1,"Claim the tall plant from the catalogue");
                var stock = player.getInventory();
                var plantStack = stock.removeItem(stock.findSlotMatchingItem(new ItemStack(housePlant)),1);
                player.setItemInHand(hand,plantStack);
                var nearHit = new BlockHitResult(desk.getCenter(),Direction.UP,desk,false);
                var farHit = new BlockHitResult(far.getCenter(),Direction.UP,far,false);
                secondPlayer.setPos(far.getCenter().add(0,0,1));
                h.assertTrue(PortBlockInteraction.stateUseItemOn(level.getBlockState(desk), plantStack,level,player,hand,nearHit).consumesAction()
                        && plantStack.isEmpty(),"First player puts one catalogue plant on the table");
                h.assertTrue(PortBlockInteraction.stateUseWithoutItem(level.getBlockState(far), level,secondPlayer,farHit).consumesAction()
                        && !PortBlockInteraction.stateUseWithoutItem(level.getBlockState(desk), level,player,nearHit).consumesAction()
                        && secondPlayer.getInventory().countItem(housePlant)==1,"Two players share one plant across table corners");
            }
            var displayBlock = switch (facing) {
                case NORTH -> ModBlocks.OCHRE_POTTED_TREE.get();
                case EAST -> ModBlocks.RED_BOWL_HOUSE_PLANT.get();
                case SOUTH -> ModBlocks.DECORATIVE_LANTERN.get();
                default -> ModBlocks.BLUE_GLAZE_CACTUS.get();
            };
            var ornament=new net.minecraft.world.item.ItemStack(displayBlock,2);
            player.setItemInHand(hand,ornament);
            var hit = new BlockHitResult(far.getCenter(),Direction.UP,far,false);
            h.assertTrue(PortBlockInteraction.stateUseItemOn(level.getBlockState(far), ornament,level,player,hand,hit).consumesAction() && ornament.getCount()==1,
                    "Display one upright ornament from the far corner");
            var holder=(com.stardew.craft.blockentity.TableDisplayBlockEntity)level.getBlockEntity(side);
            h.assertTrue(holder!=null && holder.getDisplayItem().getCount()==1 && holder.getDisplayItem().is(displayBlock.asItem()),
                    "One physical item in the shared slot");
            PortBlockInteraction.stateUseWithoutItem(level.getBlockState(desk), level,player,new BlockHitResult(desk.getCenter(),Direction.UP,desk,false));
            h.assertTrue(!holder.hasDisplayItem(),"Retrieve from opposite corner");
            level.destroyBlock(desk,false);
            h.assertTrue(cells.stream().allMatch(level::isEmptyBlock),"Picking up clears the entire footprint");
            var floorHit = new BlockHitResult(desk.below().getCenter().add(0,.5,0),Direction.UP,desk.below(),false);
            var setDown = ornament.useOn(new net.minecraft.world.item.context.UseOnContext(player,hand,floorHit));
            var onFloor = level.getBlockState(desk);
            h.assertTrue(setDown.consumesAction() && onFloor.is(displayBlock) && onFloor.getLightEmission(level,desk)==0,
                    "Set down the ornament facing "+facing+" result="+setDown+" state="+onFloor+" remaining="+ornament);
            if (displayBlock instanceof MapDecorStaticBlock tall && tall.hasSingleUpperExtension()) {
                var crown=level.getBlockState(desk.above());
                h.assertTrue(new ItemStack(displayBlock).is(com.stardew.craft.core.ModTags.Items.UPRIGHT_TABLE_DECOR)
                        && crown.equals(tall.upperDisplayState().setValue(MapDecorStaticBlock.FACING,onFloor.getValue(MapDecorStaticBlock.FACING))),
                        "Held planter uses the same upper model on the table and on the floor");
            }
            level.destroyBlock(desk,false);
            player.setItemInHand(hand,new net.minecraft.world.item.ItemStack(table));
        }
    }
}
