package com.stardew.craft.forest;

import com.stardew.craft.api.v1.farm.StardewFarmPersistentData;
import com.stardew.craft.farm.FarmInstanceRegistry;
import com.stardew.craft.farm.FarmType;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.time.StardewTimeManager;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("stardewcraft_utility_facing")
@PrefixGameTestTemplate(false)
public final class RaccoonFamilyGameTests {
    @GameTest(templateNamespace = "stardewcraft_utility_facing", template = "ring_utilities", timeoutTicks = 400)
    public static void twoVisitorsShareTheFirstRequest(GameTestHelper h) {
        var level = h.getLevel().getServer().getLevel(ModDimensions.STARDEW_VALLEY);
        var stand = net.minecraft.core.BlockPos.containing(ForestRaccoon.FATHER);
        var chunk = new net.minecraft.world.level.ChunkPos(stand);
        boolean forced = level.setChunkForced(chunk.x, chunk.z, true);
        h.startSequence().thenWaitUntil(() -> h.assertTrue(level.isPositionEntityTicking(stand), "Forest clearing is loading"))
                .thenExecute(() -> {
                    try { sharedRequest(h, level); }
                    finally { if (forced) level.setChunkForced(chunk.x, chunk.z, false); }
                }).thenSucceed();
    }

    private static void sharedRequest(GameTestHelper h, net.minecraft.server.level.ServerLevel level) {
        var server = level.getServer();
        var farms = FarmInstanceRegistry.get(server);
        var owner = new RaccoonStumpGameTests.Visitor(level, "RaccoonOwner");
        var helper = new RaccoonStumpGameTests.Visitor(level, "RaccoonHelper");
        var stranger = new RaccoonStumpGameTests.Visitor(level, "RaccoonVisitor");
        var key = owner.getUUID();
        var site = AABB.ofSize(ForestRaccoon.FATHER, 2, 3, 2);
        var clock = StardewTimeManager.get();
        int originalDay = clock.getCurrentDay();
        try {
            level.getChunkAt(net.minecraft.core.BlockPos.containing(ForestRaccoon.FATHER));
            farms.createFarm(key, "RaccoonOwner", "Oak", FarmType.STANDARD);
            farms.addMember(key, helper.getUUID());
            farms.createFarm(stranger.getUUID(), "RaccoonVisitor", "Ash", FarmType.STANDARD);
            verifyBush(h, owner, helper, stranger);
            owner.setPos(ForestRaccoon.FATHER.add(0, 0, 1.5));
            helper.setPos(owner.position());
            stranger.setPos(owner.position());
            clock.setCurrentDay(21);
            var tag = new CompoundTag();
            tag.putInt("RepairDay", clock.getAbsoluteDay());
            StardewFarmPersistentData.write(server, key, RaccoonStump.FAMILY, tag);
            ForestRaccoon.showFor(owner);
            h.assertTrue(level.getEntitiesOfClass(ForestRaccoon.class, site).isEmpty(), "Father arrived on repair day");
            clock.setCurrentDay(22);
            ForestRaccoon.showFor(owner);
            ForestRaccoon.showFor(helper);
            ForestRaccoon.showFor(stranger);
            var actors = level.getEntitiesOfClass(ForestRaccoon.class, site);
            h.assertTrue(actors.size() == 2 && actors.stream().noneMatch(a -> a.broadcastToPlayer(stranger)), "Wrong audience, spawned " + actors.size());
            var first = actors.stream().filter(a -> a.broadcastToPlayer(owner)).findFirst().orElseThrow();
            var second = actors.stream().filter(a -> a.broadcastToPlayer(helper)).findFirst().orElseThrow();
            RaccoonMenu.open(owner, first);
            h.assertTrue(owner.containerMenu == owner.inventoryMenu && owner.dialogue != null, "Greeting should precede the request");
            RaccoonDialogue.finish(owner, owner.dialogue);
            var menu = (RaccoonMenu) owner.containerMenu;
            RaccoonMenu.open(helper, second);
            h.assertTrue(helper.containerMenu == helper.inventoryMenu, "Farm request lock was bypassed");
            var shell = menu.icons[0].copy();
            owner.getInventory().setItem(0, shell.copyWithCount(2));
            h.assertTrue(!menu.clickMenuButton(owner, 0) && owner.getInventory().getItem(0).getCount() == 2, "Short delivery was charged");
            owner.getInventory().setItem(1, shell.copyWithCount(4));
            h.assertTrue(menu.clickMenuButton(owner, 0) && !menu.clickMenuButton(owner, 0)
                    && owner.getInventory().countItem(shell.getItem()) == 1, "Duplicate or split payment");
            owner.closeContainer();
            var partial = RaccoonStump.family(server, key);
            h.assertTrue(partial.getInt("RequestSeason") == (clock.getCurrentSeason() + 1) % 4
                    && partial.getInt("Submitted") == 1, "Partial request did not survive reopening");
            var serialized = farms.getFarm(key).save();
            var restored = com.stardew.craft.farm.FarmInstance.load(serialized);
            h.assertTrue(serialized.getCompound("AddonData").equals(restored.persistentData().toTag()),
                    "Switching through normal farm save/load changed the partial request");
            RaccoonMenu.open(helper, second);
            var next = (RaccoonMenu) helper.containerMenu;
            helper.getInventory().setItem(0, next.request.second().base());
            h.assertTrue(!next.clickMenuButton(helper, 1), "Raw fish passed for smoked fish");
            helper.getInventory().setItem(0, next.icons[1].copy());
            h.assertTrue(next.clickMenuButton(helper, 1) && !next.clickMenuButton(helper, 1), "Second delivery was lost or repeated");
            helper.closeContainer();
            var done = RaccoonStump.family(server, key);
            h.assertTrue(done.getInt("TimesFed") == 1 && !done.contains("RequestSeason") && !done.contains("Submitted")
                    && done.getInt("LastDeliveryDay") == clock.getAbsoluteDay(), "Bad completion state");
            h.assertTrue(!RaccoonMenu.claim(owner, key, done) && RaccoonMenu.claim(helper, key, done), "Reward offered to the wrong player");
            RaccoonDialogue.finish(owner, helper.dialogue);
            h.assertTrue(RaccoonStump.family(server, key).contains("Reward_" + helper.getUUID()), "Premature reward delivery");
            RaccoonDialogue.finish(helper, helper.dialogue);
            RaccoonDialogue.finish(helper, helper.dialogue);
            h.assertTrue(!RaccoonMenu.claim(helper, key, RaccoonStump.family(server, key))
                    && helper.getInventory().countItem(RaccoonRewards.seeds().getItem()) == 25, "Reward ownership or replay");
            RaccoonMenu.open(owner, first);
            h.assertTrue(owner.containerMenu == owner.inventoryMenu, "Cooldown skipped");
            h.assertTrue(!RaccoonStump.family(server, stranger.getUUID()).contains("TimesFed"), "Another farm advanced");
            var shop = com.stardew.craft.shop.ShopRegistry.get("Raccoon");
            h.assertTrue(shop != null && shop.items().size() == 12, "Raccoon barter list missing");
            var saved = RaccoonStump.family(server, key);
            saved.putInt("LastDeliveryDay", clock.getAbsoluteDay() - 6);
            StardewFarmPersistentData.write(server, key, RaccoonStump.FAMILY, saved);
            ForestRaccoon.showFor(owner);
            h.assertTrue(!ForestRaccoon.canTrade(owner), "Shop opened a day early");
            clock.setCurrentDay(23);
            ForestRaccoon.showFor(owner);
            owner.setPos(ForestRaccoon.MOTHER.add(0, 0, 1));
            var rows = com.stardew.craft.shop.ShopRegistry.getFilteredItemsForPlayer("Raccoon", shop, owner);
            h.assertTrue(ForestRaccoon.canTrade(owner) && !ForestRaccoon.canTrade(stranger) && rows.size() == 4,
                    "First shop must sell four seed types to members only");
            owner.getInventory().setItem(0, new net.minecraft.world.item.ItemStack(com.stardew.craft.item.ModItems.MAPLE_SEED.get()));
            var order = new com.stardew.craft.network.payload.ShopPurchasePayload("Raccoon", 0, com.stardew.craft.port.PortJava.getFirst(rows).itemId(), 1);
            com.stardew.craft.network.payload.ShopPurchasePayload.handle(order, context(owner));
            h.assertTrue(owner.getInventory().countItem(com.stardew.craft.item.ModItems.MAPLE_SEED.get()) == 0,
                    "Maple seed trade did not charge");
            var pickup = new com.stardew.craft.network.payload.ShopPickupPayload(com.stardew.craft.port.PortJava.getFirst(rows).itemId(), 1, 1);
            com.stardew.craft.network.payload.ShopPickupPayload.handle(pickup, context(owner));
            h.assertTrue(owner.getInventory().countItem(com.stardew.craft.item.ModItems.CARROT_SEEDS.get()) == 1,
                    "Redeemed maple seed did not deliver a carrot seed");
            com.stardew.craft.network.payload.ShopPickupPayload.handle(pickup, context(owner));
            h.assertTrue(owner.getInventory().countItem(com.stardew.craft.item.ModItems.CARROT_SEEDS.get()) == 1,
                    "Purchase result redeemed twice");
            stranger.getInventory().setItem(0, new net.minecraft.world.item.ItemStack(com.stardew.craft.item.ModItems.MAPLE_SEED.get()));
            com.stardew.craft.network.payload.ShopPurchasePayload.handle(order, context(stranger));
            h.assertTrue(stranger.getInventory().countItem(com.stardew.craft.item.ModItems.MAPLE_SEED.get()) == 1,
                    "Another farm used the shop");
            int[] sizes = {0, 4, 5, 6, 8, 9, 10};
            for (int count = 2; count <= 6; count++) {
                saved.putInt("TimesFed", count);
                StardewFarmPersistentData.write(server, key, RaccoonStump.FAMILY, saved);
                h.assertTrue(com.stardew.craft.shop.ShopRegistry.getFilteredItemsForPlayer("Raccoon", shop, owner).size() == sizes[count],
                        "Wrong inventory at delivery " + count);
            }
            var data = com.stardew.craft.player.PlayerDataManager.getPlayerData(owner);
            data.addMasteryExp(100000);
            data.claimMasteryReward(com.stardew.craft.player.SkillType.FORAGING);
            h.assertTrue(com.stardew.craft.shop.ShopRegistry.getFilteredItemsForPlayer("Raccoon", shop, owner).size() == 12
                    && com.stardew.craft.shop.ShopRegistry.getFilteredItemsForPlayer("Raccoon", shop, helper).size() == 10,
                    "Personal mastery leaked across the farm");
            verifySeedRewards(h, owner);
            verifyLastKit(h, owner, helper, stranger, key, saved, first);
            for (var actor : level.getEntitiesOfClass(ForestRaccoon.class, site.inflate(6))) actor.discard();
        } finally {
            clock.setCurrentDay(originalDay);
            farms.deleteFarm(key);
            farms.deleteFarm(stranger.getUUID());
        }
    }

    private static void verifyBush(GameTestHelper h, RaccoonStumpGameTests.Visitor owner,
                                   RaccoonStumpGameTests.Visitor helper, RaccoonStumpGameTests.Visitor other) {
        var root = RaccoonStumpView.BERRY_BUSH;
        var clock = StardewTimeManager.get();
        int day = clock.getCurrentDay(), season = clock.getCurrentSeason(), year = clock.getCurrentYear();
        try {
            clock.setCurrentSeason(0);
            clock.setCurrentDay(16);
            for (int y = year; y < year + 32; y++) {
                clock.setCurrentYear(y);
                if (com.stardew.craft.block.nature.BerryBushBlock.hasBerriesToday(root,
                        com.stardew.craft.block.nature.BerryBushBlock.BerryKind.SALMONBERRY, clock.getAbsoluteDay())) break;
            }
            for (var visitor : java.util.List.of(owner, helper, other)) visitor.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(root.south()));
            var extension = RaccoonStumpView.collision(owner, root.east(), owner.level().getBlockState(root.east()));
            h.assertTrue(!extension.getCollisionShape(owner.level(), root.east()).isEmpty(), "Approach lost its extension collision");
            h.assertTrue(RaccoonStumpView.gatherBerry(owner, root) && !RaccoonStumpView.gatherBerry(helper, root)
                    && RaccoonStumpView.gatherBerry(other, root), "Bush harvest must belong to the farm");
            h.assertTrue(RaccoonStumpLayout.REPAIRED.project(root, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState()).isAir(),
                    "Bush blocked the repaired house");
        } finally {
            clock.setCurrentYear(year);
            clock.setCurrentSeason(season);
            clock.setCurrentDay(day);
        }
    }

    private static void verifySeedRewards(GameTestHelper h, RaccoonStumpGameTests.Visitor owner) {
        var clock = StardewTimeManager.get();
        int season = clock.getCurrentSeason(), day = clock.getCurrentDay();
        var query = com.stardew.craft.port.PortDataResults.getOrThrow(com.stardew.craft.api.v1.query.StardewItemQueries.decode(
                new net.minecraft.resources.ResourceLocation("stardewcraft:raccoon_seeds"),
                new com.google.gson.JsonPrimitive(8)));
        try {
            for (int s = 0; s < 4; s++) {
                clock.setCurrentSeason(s);
                int cutoff = s == 0 ? 23 : 20;
                for (int d : new int[]{cutoff, cutoff + 1}) {
                    clock.setCurrentDay(d);
                    var expected = switch (d == cutoff ? s : (s+1)%4) {
                        case 0 -> com.stardew.craft.item.ModItems.CARROT_SEEDS.get();
                        case 1 -> com.stardew.craft.item.ModItems.SUMMER_SQUASH_SEEDS.get();
                        case 2 -> com.stardew.craft.item.ModItems.BROCCOLI_SEEDS.get();
                        default -> com.stardew.craft.item.ModItems.POWDER_MELON_SEEDS.get();
                    };
                    var context = com.stardew.craft.api.v1.query.StardewItemQueryContext.forPlayer(owner, new java.util.Random(43));
                    var chest = com.stardew.craft.port.PortJava.getFirst(com.stardew.craft.port.PortDataResults.getOrThrow(com.stardew.craft.api.v1.query.StardewItemQueries.resolve(query, context)));
                    var prize = com.stardew.craft.port.PortJava.getFirst(com.stardew.craft.shop.PrizeTicketRewardService.getPreviewRewards(owner, 0, 1));
                    var family = RaccoonRewards.seeds();
                    h.assertTrue(chest.is(expected) && chest.getCount() == 8 && family.is(expected) && family.getCount() == 25
                            && prize.count() == 12 && prize.itemId().equals(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(expected).toString()),
                            "Wrong seed on season " + s + " day " + d);
                }
            }
        } finally {
            clock.setCurrentSeason(season);
            clock.setCurrentDay(day);
        }
    }

    private static void verifyLastKit(GameTestHelper h, RaccoonStumpGameTests.Visitor owner,
                                      RaccoonStumpGameTests.Visitor helper, RaccoonStumpGameTests.Visitor stranger,
                                      java.util.UUID farm, CompoundTag family, ForestRaccoon father) {
        var clock = StardewTimeManager.get();
        int today = clock.getAbsoluteDay();
        for (int count = 1; count <= 12; count++) {
            family.putInt("TimesFed", count);
            for (int age : new int[]{0, 6, 7, 8}) {
                family.putInt("LastDeliveryDay", today - age);
                h.assertTrue(ForestRaccoon.kitCount(family, today) == com.stardew.craft.port.PortJava.clamp(count - (age < 7 ? 2 : 1), 0, 8),
                        "Wrong kit count at request " + count + ", age " + age);
            }
        }
        family.putInt("TimesFed", 9);
        family.putInt("LastDeliveryDay", today - 7);
        StardewFarmPersistentData.write(owner.server, farm, RaccoonStump.FAMILY, family);
        ForestRaccoon.showFor(owner);
        h.assertTrue(father.kits() == 8 && achievement(owner) && !achievement(helper) && !achievement(stranger),
                "Family achievement belongs to the visitor");
        var neighbors = owner.server.getAdvancements().getAdvancement(new net.minecraft.resources.ResourceLocation("stardewcraft:adventure/good_neighbors"));
        // MinecraftForge suppresses vanilla advancements for every FakePlayer. Enter the clearing with a
        // regular server player and a test connection to exercise the actual advancement award.
        var arrival = new net.minecraft.server.level.ServerPlayer(owner.server, owner.serverLevel(),
                new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "RaccoonNeighbor"));
        arrival.connection = owner.connection;
        FarmInstanceRegistry.get(owner.server).addMember(farm, arrival.getUUID());
        arrival.setPos(ForestRaccoon.FATHER.add(0, 0, 2));
        ForestRaccoon.showFor(arrival);
        h.assertTrue(neighbors != null && arrival.getAdvancements().getOrStartProgress(neighbors).isDone()
                && !helper.getAdvancements().getOrStartProgress(neighbors).isDone(), "Personal advancement notification");
        ForestRaccoon.showFor(helper);
        h.assertTrue(achievement(helper) && !achievement(stranger), "Second visitor missed the achievement");
        var level = owner.serverLevel();
        var weather = com.stardew.craft.weather.WeatherManager.getCurrentWeather(level);
        int originalTime = clock.getCurrentTime();
        try {
            clock.setCurrentTime(10 * 60);
            com.stardew.craft.weather.WeatherManager.setWeather(level, "Sun");
            var finale = com.stardew.craft.cutscene.data.EventRegistry.getById("raccoon_family_gathering");
            h.assertTrue(finale != null && com.stardew.craft.cutscene.server.ServerPreconditionEvaluator.evaluate(owner, level, finale.preconditions())
                    && !ForestRaccoon.readyForFinale(stranger), "Finale eligibility");
            for (var wet : java.util.List.of("Rain", "Snow")) {
                com.stardew.craft.weather.WeatherManager.setWeather(level, wet);
                h.assertTrue(!ForestRaccoon.readyForFinale(owner), "Finale played during " + wet);
            }
            com.stardew.craft.weather.WeatherManager.setWeather(level, "Sun");
            clock.setCurrentTime(18 * 60);
            h.assertTrue(!ForestRaccoon.readyForFinale(owner), "Finale played at dusk");
            clock.setCurrentTime(10 * 60);
            com.stardew.craft.player.PlayerDataManager.getPlayerData(owner).addMailFlag("seenRaccoonFinishEvent");
            h.assertTrue(!com.stardew.craft.cutscene.server.ServerPreconditionEvaluator.evaluate(owner, level, finale.preconditions())
                    && com.stardew.craft.cutscene.server.ServerPreconditionEvaluator.evaluate(helper, level, finale.preconditions()),
                    "Personal finale replay or another visitor locked out");
            // A pre-upgrade save may only have the personal mail from the start of the film.
            var registry = FarmInstanceRegistry.get(owner.server);
            var originalFarm = registry.getFarmForPlayer(owner.getUUID()).getInstanceId();
            var secondFarm = registry.createDebugFarm(owner.getUUID(), "RaccoonOwner", "Second Woods", com.stardew.craft.farm.FarmType.STANDARD);
            try {
                var seen = com.stardew.craft.cutscene.server.EventSeenData.get(level);
                var viewer = com.stardew.craft.player.PlayerDataManager.getPlayerData(owner);
                h.assertTrue(!viewer.hasMailFlag("seenRaccoonFinishEvent") && !seen.hasSeen(owner.getUUID(), finale.id()),
                        "Fresh farm inherited a previous town's song");
                registry.selectFarm(owner.getUUID(), originalFarm);
                h.assertTrue(viewer.hasMailFlag("seenRaccoonFinishEvent") && seen.hasSeen(owner.getUUID(), finale.id())
                        && !seen.hasSeen(helper.getUUID(), finale.id()), "Returning farmer lost legacy attendance or granted it to a farmhand");
            } finally {
                registry.deleteDebugFarm(owner.getUUID(), secondFarm.getInstanceId());
            }
        } finally {
            com.stardew.craft.weather.WeatherManager.setWeather(level, weather);
            clock.setCurrentTime(originalTime);
        }
    }

    private static boolean achievement(RaccoonStumpGameTests.Visitor visitor) {
        return com.stardew.craft.player.HatShopAchievements.earned(
                com.stardew.craft.player.PlayerDataManager.getPlayerData(visitor), 39);
    }

    private static com.stardew.craft.port.net.neoforged.neoforge.network.handling.IPayloadContext context(RaccoonStumpGameTests.Visitor player) {
        var type = com.stardew.craft.port.net.neoforged.neoforge.network.handling.IPayloadContext.class;
        return (com.stardew.craft.port.net.neoforged.neoforge.network.handling.IPayloadContext) java.lang.reflect.Proxy.newProxyInstance(
                type.getClassLoader(), new Class<?>[]{type}, (proxy, method, args) -> switch (method.getName()) {
                    case "player" -> player;
                    case "enqueueWork" -> {
                        ((Runnable) args[0]).run();
                        yield java.util.concurrent.CompletableFuture.completedFuture(null);
                    }
                    default -> throw new AssertionError(method.getName());
                });
    }

    @GameTest(templateNamespace = "stardewcraft_utility_facing", template = "ring_utilities")
    public static void seasonalRequestsCanBeFulfilled(GameTestHelper h) {
        for (int season = 0; season < 4; season++) {
            for (int completed = 0; completed < 15; completed++) {
                for (int seed = 0; seed < 12; seed++) {
                    var request = RaccoonRequest.generate(seed, completed, season);
                    for (var part : java.util.List.of(request.first(), request.second()))
                        h.assertTrue(part.matches(part.display()), "Unobtainable or mismatched request " + part);
                }
            }
        }
        h.succeed();
    }
}
