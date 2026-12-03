package com.stardew.craft.animal.runtime;

import com.mojang.authlib.GameProfile;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.blockentity.FeedTroughBlockEntity;
import com.stardew.craft.building.runtime.*;
import com.stardew.craft.farm.*;
import com.stardew.craft.time.StardewTimeManager;
import com.stardew.craft.weather.WeatherManager;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Real ledger, block, navigation and building-transfer regressions; no extra game client. */
@GameTestHolder("stardewcraft_animal_care_regressions")
@PrefixGameTestTemplate(false)
public final class LivestockCareRegressionGameTests {
    private static final String TEMPLATE = "construction_site";

    @GameTest(template = TEMPLATE)
    public static void sheepSpeedBonusUsesFriendshipBeforeMissedPetPenalty(GameTestHelper h) {
        try (var f = new Fixture(h, PrefabDefinitions.BARN)) {
            var animal = f.animal(f.center).species(LivestockSpecies.SHEEP)
                    .withCare(f.clock.getAbsoluteDay() - 1, new LivestockCare(10, 10, 900, 255, 255, 1, 0, false));
            var products = new java.util.ArrayList<LivestockWorldData.Product>();
            var settled = LivestockDayState.settle(f.level, f.home, animal, f.clock.getAbsoluteDay(), false, false, false, false,
                    com.stardew.craft.util.StardewDeterministicRandom.create(2, 3, 4), products, 0);
            h.assertTrue(settled.care().friendship() == 894, "Missed pet penalty changed");
            h.assertTrue(!settled.produce().isEmpty(), "Sheep lost today's speed bonus when missed pet penalty crossed 900 friendship");
            h.succeed();
        }
    }

    @GameTest(batch = "animal_care_follow", template = TEMPLATE, timeoutTicks = 240)
    public static void ducklingActuallyWalksTowardAnAdult(GameTestHelper h) {
        var f = new Fixture(h); f.force(); var projections = new LivestockEntity[2];
        h.startSequence().thenWaitUntil(() -> f.ready(h)).thenExecute(() -> {
            var baby = f.animal(f.outside()).species(LivestockSpecies.DUCK).withCare(f.clock.getAbsoluteDay(), LivestockCare.purchased());
            var adult = f.animal(f.outside().east(4)).species(LivestockSpecies.DUCK).withCare(f.clock.getAbsoluteDay(), new LivestockCare(10, 10, 500, 255, 255, 0, 0, true));
            f.data.put(baby); f.data.put(adult);
            projections[0] = f.projection(baby); projections[0].getRandom().setSeed(7);
            projections[1] = f.projection(adult); projections[1].setNoAi(true);
            h.assertTrue(f.level.addFreshEntity(projections[0]) && f.level.addFreshEntity(projections[1]), "Duck projections insertion failed");
        }).thenIdle(80).thenExecute(() -> {
            try (f) {
                h.assertTrue(!projections[0].isRemoved() && projections[0].distanceToSqr(projections[1]) < 15, "Duckling did not physically approach the adult");
                h.assertTrue(projections[0].position().distanceToSqr(net.minecraft.world.phys.Vec3.atBottomCenterOf(f.outside())) > .25, "Duckling only planned a path without walking");
            }
        }).thenSucceed();
    }

    @GameTest(template = TEMPLATE)
    public static void nineteenIsPetBedtimeButNotSleepTime(GameTestHelper h) {
        try (var f = new Fixture(h)) {
            var animal = f.animal(f.center.south(2)); f.data.put(animal);
            var entity = f.projection(animal);
            h.assertTrue(entity.getNavigation().moveTo(f.center.getX() + 3.5, f.center.getY(), f.center.getZ() + 2.5, 1), "Evening path fixture failed");
            f.clock.setCurrentTime(19 * 60 + 10);
            entity.tickCount = 20; new LivestockBrain(entity).tick();
            h.assertTrue(!entity.getNavigation().isDone(), "Animal stopped walking an hour before source sleep time");
            var player = FakePlayerFactory.get(f.level, new GameProfile(f.owner, "EveningFarmer"));
            entity.setDeltaMovement(.1, 0, 0); LivestockService.pet(player, entity);
            h.assertTrue(f.data.find(animal.id()).care().friendship() == 500, "Already-petted animal gained friendship twice");
            var c = animal.care();
            f.data.put(animal.withCare(animal.settledDay(), new LivestockCare(c.age(), c.ownedDays(), c.friendship(), c.happiness(), c.fullness(), c.daysSinceLay(), c.quality(), false)));
            entity.setDeltaMovement(.1, 0, 0);
            LivestockService.pet(player, entity);
            h.assertTrue(f.data.find(animal.id()).care().friendship() == 515, "Moving animal refused petting before 20:00");
            entity.getNavigation().stop(); entity.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
            f.data.put(animal.withCare(animal.settledDay(), new LivestockCare(c.age(), c.ownedDays(), c.friendship(), c.happiness(), c.fullness(), c.daysSinceLay(), c.quality(), false)));
            LivestockService.pet(player, entity);
            h.assertTrue(f.data.find(animal.id()).care().friendship() == 500, "Stationary animal accepted petting after 19:00");
            entity.discard(); h.succeed();
        }
    }

    @GameTest(template = TEMPLATE)
    public static void twentyStopsOutdoorReturnAndEating(GameTestHelper h) {
        try (var f = new Fixture(h)) {
            var animal = f.animal(f.outside()); f.data.put(animal);
            var entity = f.projection(animal); entity.setEating(true);
            h.assertTrue(entity.getNavigation().moveTo(f.outside().getX() + 3.5, f.outside().getY(), f.outside().getZ() + .5, 1), "Sleeping path fixture failed");
            f.clock.setCurrentTime(20 * 60); WeatherManager.setWeather(f.level, "Rain");
            entity.tickCount = 20; new LivestockBrain(entity).tick();
            h.assertTrue(entity.getNavigation().isDone(), "Sleeping animal kept walking home");
            h.assertTrue(entity.modelAnimation(false, 0).clip().equals("idle"), "Sleeping animal kept eating");
            LivestockOutdoors.simulateUnloaded(f.level.getServer());
            h.assertTrue(f.data.find(animal.id()).location().position().equals(f.outside()), "Offscreen sleeping animal kept walking home");
            entity.discard(); h.succeed();
        }
    }

    @GameTest(template = TEMPLATE)
    public static void grazingFeedsButDoesNotEraseDistress(GameTestHelper h) {
        try (var f = new Fixture(h)) {
            for (int mood : new int[]{1, 5, 6}) for (boolean blue : new boolean[]{false, true}) {
                var animal = f.animal(f.outside()); var extra = animal.extra(); extra.putInt("MoodMessage", mood); animal = animal.extra(extra);
                var grass = (blue ? ModBlocks.BLUE_PASTURE_GRASS.get() : ModBlocks.PASTURE_GRASS.get()).defaultBlockState().setValue(com.stardew.craft.block.nature.PastureGrassBlock.CLUMPS, 4);
                f.level.setBlock(f.outside(), grass, 3);
                var fed = LivestockOutdoors.graze(f.level, animal, f.outside());
                h.assertTrue(fed.care().fullness() == 255, "Distressed animal failed to eat");
                h.assertTrue(fed.care().friendship() == 500 + (mood == 1 ? blue ? 16 : 8 : 0), "Grass incorrectly changed distressed friendship");
                h.assertTrue(fed.care().happiness() == (mood == 1 ? 255 : 200), "Grass erased distress mood " + mood);
                h.assertTrue(f.level.getBlockState(f.outside()).getValue(com.stardew.craft.block.nature.PastureGrassBlock.CLUMPS) == (blue ? 3 : 2), "Wrong pasture consumption");
                h.assertTrue(f.level.getBlockState(f.outside().below()).is(Blocks.STONE), "Grazing changed the ground block");
            }
            h.succeed();
        }
    }

    @GameTest(batch = "animal_care_follow", template = TEMPLATE, timeoutTicks = 240)
    public static void ducklingsFollowOnlyMatchingOutdoorAdultsAndReplan(GameTestHelper h) {
        var f = new Fixture(h); f.force();
        h.startSequence().thenWaitUntil(() -> f.ready(h)).thenExecute(() -> {
            try (f) {
                var baby = f.animal(f.outside()).species(LivestockSpecies.DUCK).withCare(f.clock.getAbsoluteDay(), LivestockCare.purchased());
                var adult = f.animal(f.outside().east(4)).species(LivestockSpecies.DUCK);
                f.data.put(baby); f.data.put(adult);
                var adultEntity = f.projection(adult); adultEntity.setNoAi(true); h.assertTrue(f.level.addFreshEntity(adultEntity), "Adult insertion failed");
                var entity = f.projection(baby); var brain = new LivestockBrain(entity);
                entity.getRandom().setSeed(7); entity.tickCount = 20; brain.tick();
                var path = entity.getNavigation().getPath();
                h.assertTrue(path != null && path.getEndNode() != null, "Duckling never followed the nearby adult");
                var end = path.getEndNode().asBlockPos();
                h.assertTrue(Math.abs(end.getX() - adultEntity.blockPosition().getX()) <= 2 && Math.abs(end.getZ() - adultEntity.blockPosition().getZ()) <= 2, "Duckling followed a random distant point");
                adultEntity.teleportTo(f.outside().getX() + 4.5, f.outside().getY(), f.outside().getZ() + 5.5);
                entity.tickCount = 100; brain.tick(); path = entity.getNavigation().getPath();
                h.assertTrue(path != null && path.getEndNode() != null && path.getEndNode().asBlockPos().getZ() >= f.outside().getZ() + 3, "Duckling did not replan after adult moved");
                entity.getNavigation().stop();
                var wrong = adult.species(LivestockSpecies.WHITE_CHICKEN); f.data.put(wrong);
                LivestockProjection.refresh(adultEntity, wrong);
                entity.tickCount = 180; brain.tick();
                h.assertTrue(entity.getNavigation().isDone(), "Duckling followed a different species");
                entity.discard(); adultEntity.discard();
            }
        }).thenSucceed();
    }

    @GameTest(template = TEMPLATE, timeoutTicks = 240)
    public static void rainAndWinterRecallOffscreenAnimalsDuringTheDay(GameTestHelper h) {
        try (var f = new Fixture(h)) {
            for (String weather : new String[]{"Rain", "Storm", "GreenRain", "Snow"}) {
                f.clock.setCurrentSeason(weather.equals("Snow") ? 3 : 0);
                WeatherManager.setWeather(f.level, weather);
                var animal = f.animal(f.outside());
                f.data.put(animal);
                LivestockOutdoors.simulateUnloaded(f.level.getServer());
                h.assertTrue(!f.data.find(animal.id()).location().outside(), "Offscreen animal stayed out in " + weather);
                f.data.remove(animal.id());
            }
            h.succeed();
        }
    }

    @GameTest(template = TEMPLATE, timeoutTicks = 240)
    public static void aFarmerElsewhereOnTheFarmDoesNotDisableOffscreenCare(GameTestHelper h) {
        try (var f = new Fixture(h)) {
            var player = FakePlayerFactory.get(f.level, new GameProfile(f.owner, "DistantFarmer"));
            var position = f.center.east(100); player.moveTo(position.getCenter());
            h.assertTrue(f.farm.contains(position), "Distant farmer fixture is outside the farm");
            f.level.players().add(player);
            try {
                var animal = f.animal(f.outside()); f.data.put(animal);
                WeatherManager.setWeather(f.level, "Rain"); LivestockOutdoors.simulateUnloaded(f.level.getServer());
                h.assertTrue(!f.data.find(animal.id()).location().outside(), "Farmer elsewhere on the farm disabled offscreen return");
            } finally { f.level.players().remove(player); player.discard(); }
            h.succeed();
        }
    }

    @GameTest(template = TEMPLATE, timeoutTicks = 240)
    public static void rainCancelsAnOutdoorPathAndNavigatesThroughTheOpenEntrance(GameTestHelper h) {
        try (var f = new Fixture(h)) {
            var animal = f.animal(f.outside()); f.data.put(animal);
            var entity = f.projection(animal);
            h.assertTrue(entity.getNavigation().moveTo(f.outside().getX() + 4.5, f.outside().getY(), f.outside().getZ() + .5, 1), "Outdoor path fixture failed");
            WeatherManager.setWeather(f.level, "Rain");
            entity.tickCount = 20; new LivestockBrain(entity).tick();
            var path = entity.getNavigation().getPath();
            h.assertTrue(path != null && path.getEndNode() != null && LivestockHomes.bounds(f.home).contains(path.getEndNode().asBlockPos()), "Rain kept the old outdoor path");
            entity.discard(); h.succeed();
        }
    }

    @GameTest(batch = "animal_care_arrival", template = TEMPLATE, timeoutTicks = 240)
    public static void anAdultCowActuallyWalksBackInsideInRain(GameTestHelper h) {
        var f = new Fixture(h, PrefabDefinitions.BARN); f.force();
        LivestockEntity[] projection = new LivestockEntity[1];
        h.startSequence().thenWaitUntil(() -> f.ready(h)).thenExecute(() -> {
            var animal = f.animal(f.outside()).species(LivestockSpecies.WHITE_COW); f.data.put(animal);
            var entity = f.projection(animal); projection[0] = entity;
            h.assertTrue(f.level.addFreshEntity(entity), "Cow projection insertion failed");
            WeatherManager.setWeather(f.level, "Rain");
        }).thenIdle(100).thenExecute(() -> {
            try (f) {
                h.assertTrue(!projection[0].isRemoved() && LivestockHomes.bounds(f.home).contains(projection[0].blockPosition()), "Adult cow did not physically return to the barn in rain");
                h.assertTrue(!f.data.find(projection[0].getUUID()).location().outside(), "Cow arrival was not recorded");
            }
        }).thenSucceed();
    }

    @GameTest(template = TEMPLATE, timeoutTicks = 240)
    public static void blockedEntranceAndClosedAnimalDoorDoNotTeleportAnimalsThroughWalls(GameTestHelper h) {
        try (var f = new Fixture(h)) {
            var animal = f.animal(f.outside()); f.data.put(animal);
            WeatherManager.setWeather(f.level, "Rain");
            f.data.outdoorsAllowed(f.home.id(), false);
            LivestockOutdoors.simulateUnloaded(f.level.getServer());
            h.assertTrue(f.data.find(animal.id()).location().outside(), "Closed animal door recalled an outside animal");
            f.data.outdoorsAllowed(f.home.id(), true);
            var bounds = LivestockHomes.bounds(f.home);
            for (int x = bounds.min().getX() - 1; x <= bounds.maxExclusive().getX(); x++)
                for (int z = bounds.min().getZ() - 1; z <= bounds.maxExclusive().getZ(); z++)
                    if (x == bounds.min().getX() - 1 || x == bounds.maxExclusive().getX() || z == bounds.min().getZ() - 1 || z == bounds.maxExclusive().getZ())
                        for (int y = 0; y < 4; y++) f.level.setBlock(new BlockPos(x, f.center.getY() + y, z), Blocks.STONE.defaultBlockState(), 3);
            LivestockOutdoors.simulateUnloaded(f.level.getServer());
            h.assertTrue(f.data.find(animal.id()).location().outside(), "Rain recall crossed a solid enclosure");
            h.succeed();
        }
    }

    @GameTest(template = TEMPLATE, timeoutTicks = 240)
    public static void overnightRecallMovesTheProjectionAndConsumesOneMeal(GameTestHelper h) {
        var f = new Fixture(h); f.force();
        h.startSequence().thenWaitUntil(() -> f.ready(h)).thenExecute(() -> {
            try (f) {
                var animal = f.animal(f.outside()); f.data.put(animal);
                var entity = f.projection(animal); h.assertTrue(f.level.addFreshEntity(entity), "Animal projection insertion failed");
                f.fill(); LivestockService.onNewDay(f.level, 1020);
                var settled = f.data.find(animal.id());
                h.assertTrue(!settled.location().outside() && LivestockHomes.bounds(f.home).contains(entity.blockPosition()), "Night recall changed only the ledger, leaving the animal outside");
                h.assertTrue(settled.care().age() == animal.care().age() + 1 && settled.care().friendship() == 500, "Fed animal was treated as hungry or unpetted");
                h.assertTrue(!LivestockService.hasHay(f.level, f.trough(), false), "Meal was not consumed");
                f.fill(); LivestockService.onNewDay(f.level, 1020);
                h.assertTrue(LivestockService.hasHay(f.level, f.trough(), false) && f.data.find(animal.id()).equals(settled), "Same day ate or settled twice");
                entity.discard();
            }
        }).thenSucceed();
    }

    @GameTest(template = TEMPLATE, timeoutTicks = 240)
    public static void aLiveIndoorPositionOverridesAStaleOutsideSnapshot(GameTestHelper h) {
        var f = new Fixture(h); f.force();
        h.startSequence().thenWaitUntil(() -> f.ready(h)).thenExecute(() -> {
            try (f) {
                var animal = f.animal(f.outside()); f.data.put(animal);
                var entity = f.projection(animal); entity.moveTo(f.center.getX() + .5, f.center.getY(), f.center.getZ() + .5);
                h.assertTrue(f.level.addFreshEntity(entity), "Animal projection insertion failed");
                f.fill(); LivestockService.onNewDay(f.level, 1200);
                h.assertTrue(f.data.find(animal.id()).care().happiness() == 200 + animal.species().drain() * 2, "An animal already indoors received the outside late-return mood penalty");
                entity.discard();
            }
        }).thenSucceed();
    }

    @GameTest(template = TEMPLATE, timeoutTicks = 240)
    public static void movePreviewPausesFoodCareAndProductCollectionUntilRestored(GameTestHelper h) {
        try (var f = new Fixture(h)) {
            var animal = f.animal(f.center); f.data.put(animal); f.fill();
            var egg = new LivestockWorldData.Product(UUID.randomUUID(), animal.id(), f.home.id(), false, 0);
            f.data.product(egg);
            var snapshot = BuildingTransfer.move(f.level, f.home, f.home.anchor());
            var owner = UUID.randomUUID(); var document = UUID.randomUUID();
            h.assertTrue(f.buildings.beginMoveLift(new BuildingMoveLift(owner, document, snapshot, new CompoundTag())) == BuildingWorldData.Result.SUCCESS, "Move-lift fixture failed");
            snapshot.lift(f.level);
            f.clock.setCurrentDay(f.day + 2);
            LivestockService.onNewDay(f.level);
            h.assertTrue(f.data.find(animal.id()).care().equals(animal.care()), "Hidden food troughs caused starvation/care settlement");
            LivestockService.project(f.level.getServer());
            h.assertTrue(f.level.getEntity(animal.id()) == null, "Hidden building projected its livestock");
            var product = new LivestockProductEntity(com.stardew.craft.entity.ModEntities.LIVESTOCK_PRODUCT.get(), f.level);
            product.setUUID(egg.id()); product.setItem(LivestockProductEntity.stack(egg, f.level));
            product.playerTouch(FakePlayerFactory.get(f.level, new GameProfile(f.owner, "CareOwner")));
            h.assertTrue(f.data.egg(egg.id()) != null, "Move-preview product snapshot could be collected and then restored");
            snapshot.restoreLift(f.level); f.buildings.finishMoveLift(f.home.id(), owner, document);
            f.clock.setCurrentDay(f.day + 3); LivestockService.onNewDay(f.level);
            h.assertTrue(f.data.find(animal.id()).care().age() == animal.care().age() + 1, "Restoring a preview backfilled paused starvation days");
            h.succeed();
        }
    }

    @GameTest(template = TEMPLATE, timeoutTicks = 240)
    public static void aMissingManagerKeepsRecordsAndPausesCare(GameTestHelper h) {
        try (var f = new Fixture(h)) {
            var animal = f.animal(f.center); f.data.put(animal);
            var entity = f.projection(animal);
            f.buildings.detachSelf(f.home.id());
            entity.tickCount = 20; new LivestockBrain(entity).tick();
            h.assertTrue(entity.isRemoved(), "Missing manager left a live animal projection");
            f.clock.setCurrentDay(f.day + 2); LivestockService.onNewDay(f.level);
            var paused = f.data.find(animal.id());
            h.assertTrue(animal.equals(paused), "Missing home changed the paused animal record");
            var restored = LivestockWorldData.load(f.data.save(new CompoundTag(), f.level.registryAccess()), f.level.registryAccess());
            h.assertTrue(restored.find(animal.id()).equals(paused), "Paused state was lost on save/reload");
            restored.resumeHome(f.home.id(), f.clock.getAbsoluteDay() * 144 + 60);
            h.assertTrue(restored.find(animal.id()).settledDay() == f.clock.getAbsoluteDay()
                    && restored.find(animal.id()).care().equals(animal.care()), "Saved pause receipt did not prevent catch-up care loss");
            h.succeed();
        }
    }

    @GameTest(template = TEMPLATE, timeoutTicks = 240)
    public static void restoringAManagerElsewhereRelocatesAnimalsAndTheirUncollectedProducts(GameTestHelper h) {
        try (var f = new Fixture(h)) {
            var animal = f.animal(f.center); f.data.put(animal);
            var egg = new LivestockWorldData.Product(UUID.randomUUID(), animal.id(), f.home.id(), false, 0, "egg_white", 1, f.center);
            f.data.product(egg); f.buildings.detachSelf(f.home.id());
            var missing = f.buildings.find(f.home.id()); var target = f.center.east(20); var claim = Fixture.bounds(target);
            f.floor(target);
            h.assertTrue(f.buildings.restoreSelf(missing, target, Direction.EAST, claim) == BuildingWorldData.Result.SUCCESS, "Manager restore failed");
            LivestockService.project(f.level.getServer());
            var moved = f.data.find(animal.id());
            h.assertTrue(moved.location() != null && moved.location().homeAnchor().equals(target) && claim.contains(moved.location().position()), "Restored manager kept the old animal position/home anchor");
            var product = f.data.egg(egg.id());
            h.assertTrue(product != null && (product.position() == null || claim.contains(product.position())), "Product remained stranded at the removed manager");
            h.assertTrue(moved.id().equals(animal.id()) && moved.care().equals(animal.care()), "Rehousing changed animal identity or care");
            h.succeed();
        }
    }

    @GameTest(template = TEMPLATE, timeoutTicks = 240)
    public static void movingAHomeKeepsOutdoorProductsAndRechecksIndoorClassification(GameTestHelper h) {
        try (var f = new Fixture(h)) {
            var animal = f.animal(f.outside()); f.data.put(animal);
            var egg = new LivestockWorldData.Product(UUID.randomUUID(), animal.id(), f.home.id(), false, 0, "truffle", 1, f.outside()); f.data.product(egg);
            var after = new BuildingRecord(f.home.id(), f.home.farmId(), f.home.farmSlot(), f.home.family(), f.home.mode(), f.home.dimension(),
                    f.center.east(7), f.center.east(7), Direction.SOUTH, Fixture.bounds(f.center.east(7)), BuildingRecord.Phase.READY, 1, BuildingRecord.Residence.VALID, f.home.revision() + 1, "");
            var extras = BuildingTransferExtras.capture(f.level, f.home, after);
            BuildingTransferExtras.project(f.level, f.home, after, extras);
            h.assertTrue(!f.data.find(animal.id()).location().outside(), "An animal now inside the moved building was still marked outside");
            h.assertTrue(f.data.egg(egg.id()).position().equals(egg.position()), "An outdoor truffle moved with the building");
            h.succeed();
        }
    }

    private static final class Fixture implements AutoCloseable {
        final ServerLevel level;
        final StardewTimeManager clock = StardewTimeManager.get();
        final int oldDay = clock.getCurrentDay(), oldTime = clock.getCurrentTime(), oldSeason = clock.getCurrentSeason();
        final String weather;
        final UUID owner = UUID.randomUUID();
        final FarmInstanceRegistry farms;
        final FarmInstance farm;
        final BuildingWorldData buildings;
        final LivestockWorldData data;
        final BlockPos center;
        final BuildingRecord home;
        final int day = 10;

        Fixture(GameTestHelper h) { this(h, PrefabDefinitions.COOP); }
        Fixture(GameTestHelper h, net.minecraft.resources.ResourceLocation family) {
            level = h.getLevel(); weather = WeatherManager.getCurrentWeather(level);
            clock.setCurrentSeason(0); clock.setCurrentDay(day); clock.setCurrentTime(600); WeatherManager.setWeather(level, "Sun");
            farms = FarmInstanceRegistry.get(level.getServer()); farm = farms.createFarm(owner, "Care", "Care", FarmType.STANDARD); farm.markInitialized();
            center = farm.getFarmBoundsMin().offset(20, 4, 20); floor(center);
            buildings = BuildingWorldData.get(level.getServer()); data = LivestockWorldData.get(level.getServer());
            level.setBlock(center, PrefabDefinitions.managerBlock(family).defaultBlockState(), 3);
            for (int i = 0; i < 4; i++) level.setBlock(center.offset(i - 3, 0, -3), ModBlocks.FEED_TROUGH.get().defaultBlockState(), 3);
            level.setBlock(center.offset(3, 0, -3), ModBlocks.HAY_HOPPER.get().defaultBlockState(), 3);
            var record = BuildingRecord.waiting(farm.getInstanceId(), farm.getSlotIndex(), family, BuildingRecord.Mode.SELF_BUILT,
                    level.dimension().location(), center, center, Direction.SOUTH, bounds(center));
            buildings.register(record); buildings.acceptSelf(record.id(), record.revision(), 1);
            BuildingResidence.refresh(level, buildings.find(record.id())); home = buildings.find(record.id());
        }
        static BuildingBounds bounds(BlockPos pos) { return new BuildingBounds(pos.offset(-4, 0, -4), pos.offset(5, 4, 5)); }
        void floor(BlockPos pos) {
            for (int x = -13; x <= 13; x++) for (int z = -13; z <= 13; z++) {
                var p = pos.offset(x, 0, z); level.setBlock(p.below(), Blocks.STONE.defaultBlockState(), 3);
                for (int y = 0; y < 4; y++) level.setBlock(p.above(y), Blocks.AIR.defaultBlockState(), 3);
            }
        }
        BlockPos outside() { return center.east(7); }
        BlockPos trough() { return center.offset(-3, 0, -3); }
        void fill() { ((FeedTroughBlockEntity) level.getBlockEntity(trough())).setHayPresent(true); }
        LivestockRecord animal(BlockPos pos) {
            return new LivestockRecord(UUID.randomUUID(), owner, farm.getInstanceId(), home.id(), "Care", data.allocateRandomId(), clock.getAbsoluteDay() - 1,
                    new LivestockCare(5, 5, 500, 200, 0, 0, 0, true),
                    new LivestockLocation(pos, home.anchor(), !bounds(center).contains(pos), clock.getAbsoluteDay() * 144 + 60, false), LivestockSpecies.WHITE_CHICKEN, "", false, true);
        }
        LivestockEntity projection(LivestockRecord animal) {
            var entity = (LivestockEntity) LivestockProjection.create(level, animal); entity.setUUID(animal.id()); LivestockProjection.refresh(entity, animal);
            var p = animal.location().position(); entity.moveTo(p.getX() + .5, p.getY(), p.getZ() + .5); entity.setOnGround(true); return entity;
        }
        void force() { for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) { var c = new ChunkPos(center); level.setChunkForced(c.x + x, c.z + z, true); } }
        void ready(GameTestHelper h) { h.assertTrue(level.isPositionEntityTicking(center) && level.areEntitiesLoaded(new ChunkPos(center).toLong()), "Waiting for the test farm's entity chunk"); }
        @Override public void close() {
            for (var animal : data.all()) if (animal.farm().equals(farm.getInstanceId())) { var entity = level.getEntity(animal.id()); if (entity != null) entity.discard(); }
            for (var egg : data.eggs()) if (egg.home().equals(home.id())) { var entity = level.getEntity(egg.id()); if (entity != null) entity.discard(); }
            farms.deleteFarm(owner);
            for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) { var c = new ChunkPos(center); level.setChunkForced(c.x + x, c.z + z, false); }
            clock.setCurrentDay(oldDay); clock.setCurrentTime(oldTime); clock.setCurrentSeason(oldSeason); WeatherManager.setWeather(level, weather);
        }
    }
}
