package com.stardew.craft.gametest;

import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.crop.StardewCropBlock;
import com.stardew.craft.farming.SeasonLocationRules;
import com.stardew.craft.greenhouse.GreenhouseManager;
import com.stardew.craft.item.MixedSeedsItem;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.item.WildSeedsItem;
import com.stardew.craft.manager.CropGrowthManager;
import com.stardew.craft.mining.StructureLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.concurrent.atomic.AtomicBoolean;

@GameTestHolder("stardewcraft_greenhouse_planting")
@PrefixGameTestTemplate(false)
public final class GreenhousePlantingGameTests {
    private GreenhousePlantingGameTests() {}

    @GameTest(templateNamespace = "stardewcraft_greenhouse_planting", template = "construction_site")
    public static void pickaxeResetsOnlyEmptyGreenhouseBedsForRefertilizing(GameTestHelper h) {
        var level = java.util.Objects.requireNonNull(h.getLevel().getServer().getLevel(
                com.stardew.craft.core.ModDimensions.STARDEW_VALLEY));
        var farms = com.stardew.craft.farm.FarmInstanceRegistry.get(level.getServer());
        var owner = java.util.UUID.randomUUID();
        farms.createFarm(owner, "BedOwner", "BedOwner", com.stardew.craft.farm.FarmType.STANDARD).markInitialized();
        var allocator = com.stardew.craft.interior.PlayerInteriorAllocator.get(level);
        var farmer = FakePlayerFactory.get(level, new com.mojang.authlib.GameProfile(owner, "BedOwner"));
        var visitor = FakePlayerFactory.get(level, new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "BedVisitor"));
        var fertilizer = com.stardew.craft.manager.FertilizerManager.get(level);
        var bed = allocator.ensureGreenhouseLoaded(level, owner).offset(8, 0, 8);
        try {
            farmer.setPos(Vec3.atBottomCenterOf(bed.south().above()));
            visitor.setPos(farmer.position());
            var wet = ModBlocks.FARMLAND.get().defaultBlockState().setValue(BlockStateProperties.MOISTURE, 7);
            h.assertTrue(level.setBlockAndUpdate(bed, wet), "Greenhouse bed not tillable");
            farmer.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.QUALITY_RETAINING_SOIL.get()));
            h.assertTrue(ModItems.QUALITY_RETAINING_SOIL.get().useOn(context(farmer, bed)).consumesAction(),
                    "First fertilizer rejected");
            strikeBed(visitor, bed, ModItems.IRIDIUM_PICKAXE.get());
            strikeBed(farmer, bed, net.minecraft.world.item.Items.IRON_SHOVEL);
            h.assertTrue(level.getBlockState(bed).equals(wet) && fertilizer.getWaterRetention(level, bed) == 0.66f,
                    "Visitor or shovel removed the cultivated bed");
            level.setBlockAndUpdate(bed.above(), ModBlocks.PARSNIP_CROP.get().defaultBlockState());
            strikeBed(farmer, bed, ModItems.PICKAXE.get());
            h.assertTrue(level.getBlockState(bed.above()).is(ModBlocks.PARSNIP_CROP.get())
                    && level.getBlockState(bed).equals(wet) && fertilizer.hasFertilizer(level, bed),
                    "Pickaxe removed the soil underneath a crop");
            level.removeBlock(bed.above(), false);
            strikeBed(farmer, bed, ModItems.PICKAXE.get());
            h.assertTrue(level.getBlockState(bed).is(ModBlocks.DIRT.get()) && !fertilizer.hasFertilizer(level, bed),
                    "Pickaxe did not clear the old fertilizer and restore dirt");
            h.assertTrue(!farmer.gameMode.destroyBlock(bed) && level.getBlockState(bed).is(ModBlocks.DIRT.get()),
                    "Bed became breakable after resetting soil");
            farmer.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.HOE.get()));
            h.assertTrue(ModItems.HOE.get().useOn(context(farmer, bed)).consumesAction()
                    && level.getBlockState(bed).is(ModBlocks.FARMLAND.get())
                    && level.getBlockState(bed).getValue(BlockStateProperties.MOISTURE) == 0, "Could not re-till the bed");
            farmer.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.DELUXE_RETAINING_SOIL.get()));
            h.assertTrue(ModItems.DELUXE_RETAINING_SOIL.get().useOn(context(farmer, bed)).consumesAction()
                    && fertilizer.getWaterRetention(level, bed) == 1f, "Could not switch to deluxe retaining soil");
        } finally {
            fertilizer.removeFertilizer(level, bed);
            CropGrowthManager.get(level).removeCrop(level, bed.above());
            allocator.removeDebugOwner(level, owner);
            farms.deleteFarm(owner);
        }
        h.succeed();
    }

    private static void strikeBed(net.minecraft.server.level.ServerPlayer player, BlockPos bed, net.minecraft.world.item.Item tool) {
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(tool));
        player.gameMode.handleBlockBreakAction(bed,
                net.minecraft.network.protocol.game.ServerboundPlayerActionPacket.Action.START_DESTROY_BLOCK,
                Direction.UP, player.level().getMaxBuildHeight(), 0);
    }

    @GameTest(templateNamespace = "stardewcraft_greenhouse_planting", template = "construction_site", timeoutTicks = 600)
    public static void qualityRetainingSoilSurvivesGreenhouseNights(GameTestHelper h) throws Exception {
        var level = java.util.Objects.requireNonNull(h.getLevel().getServer().getLevel(
                com.stardew.craft.core.ModDimensions.STARDEW_VALLEY));
        var farms = com.stardew.craft.farm.FarmInstanceRegistry.get(level.getServer());
        var owner = java.util.UUID.randomUUID();
        var farm = farms.createFarm(owner, "GreenSoil", "GreenSoil", com.stardew.craft.farm.FarmType.STANDARD);
        farm.markInitialized();
        var allocator = com.stardew.craft.interior.PlayerInteriorAllocator.get(level);
        var player = FakePlayerFactory.get(level, new com.mojang.authlib.GameProfile(owner, "GreenSoil"));
        var clock = com.stardew.craft.time.StardewTimeManager.get();
        int initial = clock.getCurrentDay();
        var fertilizer = com.stardew.craft.manager.FertilizerManager.get(level);
        var growth = CropGrowthManager.get(level);
        // 16 quality plots, then watered deluxe, dry deluxe and watered unfertilized controls.
        var beds = new ArrayList<BlockPos>();
        try {
            var origin = allocator.ensureGreenhouseLoaded(level, owner);
            var cache = com.stardew.craft.greenhouse.GreenhouseInteriorCache.get();
            for (int z = 0; z < 20; z++) for (int x = 0; x < 19; x++) {
                if (cache.isPlantingBed(x, z) && beds.size() < 19) beds.add(origin.offset(x, 0, z));
            }
            h.assertTrue(beds.size() == 19, "Missing greenhouse beds");
            for (int i = 0; i < beds.size(); i++) {
                var soil = beds.get(i);
                level.setBlock(soil, ModBlocks.FARMLAND.get().defaultBlockState(), 18);
                var crop = ModBlocks.TOMATO_CROP.get().defaultBlockState();
                if (i % 2 == 0) level.setBlock(soil.above(), crop, 18);
                if (i == 18) continue;
                var item = i < 16 ? com.stardew.craft.item.ModItems.QUALITY_RETAINING_SOIL.get()
                        : com.stardew.craft.item.ModItems.DELUXE_RETAINING_SOIL.get();
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item));
                player.setPos(Vec3.atBottomCenterOf(soil.above().south()));
                var target = i % 2 == 0 ? soil.above() : soil;
                var hit = new BlockHitResult(Vec3.atCenterOf(target), Direction.UP, target, false);
                h.assertTrue(player.gameMode.useItemOn(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND, hit).consumesAction()
                        && player.getMainHandItem().isEmpty(), "Could not apply retaining soil at " + soil);
                if (i % 2 != 0) level.setBlock(soil.above(), crop, 18);
                if (i == 0) {
                    var other = new ItemStack(com.stardew.craft.item.ModItems.DELUXE_RETAINING_SOIL.get());
                    player.setItemInHand(InteractionHand.MAIN_HAND, other);
                    player.gameMode.useItemOn(player, level, other, InteractionHand.MAIN_HAND, hit);
                    h.assertTrue(other.getCount() == 1 && fertilizer.getWaterRetention(level, soil) == 0.66f,
                            "Second fertilizer replaced the first one or consumed an item");
                }
            }
            var water = com.stardew.craft.item.tool.WateringCanItem.class.getDeclaredMethod(
                    "waterTile", net.minecraft.world.level.Level.class, BlockPos.class);
            water.setAccessible(true);
            int retained = 0;
            for (int day = 1; day <= 22; day++) {
                clock.setCurrentDay(day);
                for (int i = 0; i < beds.size(); i++) {
                    if (i != 17) water.invoke(com.stardew.craft.item.ModItems.WATERING_CAN.get(), level, beds.get(i));
                }
                fertilizer.cleanupInvalidEntries(level.getServer());
                growth.growDaily(level);
                allocator.ensureGreenhouseLoaded(level, owner);
                for (int i = 0; i < beds.size(); i++) {
                    var soil = beds.get(i);
                    var state = level.getBlockState(soil);
                    state.randomTick(level, soil, level.random);
                    boolean wet = level.getBlockState(soil).getValue(BlockStateProperties.MOISTURE) > 0;
                    if (i < 16) {
                        h.assertTrue(fertilizer.getWaterRetention(level, soil) == 0.66f, "Fertilizer lost on day " + day);
                        if (wet) retained++;
                    } else h.assertTrue(wet == (i == 16), "Unexpected moisture at control " + i + " on day " + day);
                }
            }
            com.stardew.craft.StardewCraft.LOGGER.info("[GH-RETENTION] {} of 352 stayed wet", retained);
            h.assertTrue(retained > 0 && retained < 352, "Unexpected retention " + retained + "/352");
        } finally {
            clock.setCurrentDay(initial);
            for (var soil : beds) {
                fertilizer.removeFertilizer(level, soil);
                growth.removeCrop(level, soil.above());
            }
            allocator.removeDebugOwner(level, owner);
            farms.deleteFarm(owner);
        }
        h.succeed();
    }

    @GameTest(templateNamespace = "stardewcraft_greenhouse_planting", template = "construction_site")
    public static void rainWatersOutdoorSoilButNotGreenhouseBeds(GameTestHelper h) {
        var level = java.util.Objects.requireNonNull(h.getLevel().getServer().getLevel(
                com.stardew.craft.core.ModDimensions.STARDEW_VALLEY));
        var inside = GreenhouseManager.INTERIOR_ORIGIN.offset(8, 0, 8);
        var outside = inside.west(24);
        var dry = ModBlocks.FARMLAND.get().defaultBlockState();
        var wet = dry.setValue(BlockStateProperties.MOISTURE, 7);
        var previousInside = level.getBlockState(inside);
        var previousOutside = level.getBlockState(outside);
        var weather = com.stardew.craft.weather.WeatherManager.getCurrentWeather(level);
        try {
            for (String rain : java.util.List.of("Rain", "Storm", "GreenRain")) {
                com.stardew.craft.weather.WeatherManager.setWeather(level, rain);
                for (boolean randomTick : new boolean[]{false, true}) {
                    for (var soil : java.util.List.of(inside, outside)) {
                        level.setBlock(soil, dry, Block.UPDATE_CLIENTS);
                        h.assertTrue(level.getBlockState(soil).equals(dry), "Could not prepare dry soil at " + soil);
                        if (randomTick) dry.randomTick(level, soil, level.random);
                        else com.stardew.craft.event.FarmlandMoistureHandler.waterFromRain(level, soil, dry);
                    }
                    h.assertTrue(level.getBlockState(inside).equals(dry) && level.getBlockState(outside).equals(wet),
                            "Incorrect soil moisture at the greenhouse boundary in " + rain + ", randomTick=" + randomTick
                                    + ": inside=" + level.getBlockState(inside) + ", outside=" + level.getBlockState(outside)
                                    + ", outsideRain=" + com.stardew.craft.weather.WeatherManager.isRaining(level, outside)
                                    + ", outsideShelter=" + GreenhouseManager.sheltersFromRain(level, outside));
                    level.setBlock(inside, wet, Block.UPDATE_CLIENTS);
                    wet.randomTick(level, inside, level.random);
                    h.assertTrue(level.getBlockState(inside).equals(wet), "Rain protection undid irrigation");
                }
            }
        } finally {
            com.stardew.craft.weather.WeatherManager.setWeather(level, weather);
            level.setBlock(inside, previousInside, Block.UPDATE_CLIENTS);
            level.setBlock(outside, previousOutside, Block.UPDATE_CLIENTS);
        }
        h.succeed();
    }

    @GameTest(templateNamespace = "stardewcraft_greenhouse_planting", template = "construction_site", timeoutTicks = 400)
    public static void everySeedPlantsAcrossTheActualBedWithoutBreakingAdjacentCrops(GameTestHelper h) {
        var level = h.getLevel();
        var origin = h.absolutePos(new BlockPos(6, 0, 6));
        h.assertTrue(StructureLoader.loadAndPlaceWithResult(level, GreenhouseManager.INTERIOR_STRUCTURE_PATH, origin),
                "Shipped greenhouse did not load");
        var soils = new ArrayList<BlockPos>();
        for (int z = 0; z < 20; z++) for (int x = 0; x < 19; x++) {
            var soil = origin.offset(x, 0, z);
            if (level.getBlockState(soil).is(ModBlocks.DIRT.get())) {
                h.assertTrue(level.getBlockState(soil.above()).isAir() && level.getBlockState(soil.above(2)).isAir(),
                        "Authored bed has an invisible or solid obstruction at " + soil.subtract(origin));
                soils.add(soil);
                level.setBlock(soil, ModBlocks.FARMLAND.get().defaultBlockState(), Block.UPDATE_ALL);
            }
        }
        h.assertTrue(soils.size() == 120, "Expected the original 120 planting cells");
        var enabled = new AtomicBoolean(true);
        SeasonLocationRules.registerIgnoreSeasonsRule((world, pos) -> enabled.get() && world == level
                && pos.getX() >= origin.getX() && pos.getX() < origin.getX() + 19
                && pos.getZ() >= origin.getZ() && pos.getZ() < origin.getZ() + 20);
        var player = FakePlayerFactory.getMinecraft(level);
        var oldHand = player.getMainHandItem();
        String oldLocations = indoorFixture(level, origin);
        int species = 0;
        var clock = com.stardew.craft.time.StardewTimeManager.get();
        int oldSeason = clock.getCurrentSeason();
        try {
            for (int season = 0; season < 4; season++) {
                clock.setCurrentSeason(season);
                for (var seed : BuiltInRegistries.ITEM) {
                    if (!cropSeed(seed)
                            && !(seed instanceof MixedSeedsItem || seed instanceof WildSeedsItem
                                || seed instanceof com.stardew.craft.item.MixedFlowerSeedsItem)) continue;
                    for (var soil : soils) {
                        var stack = new ItemStack(seed, 2);
                        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
                        var planted = player.getMainHandItem().useOn(context(player, soil));
                        var root = level.getBlockState(soil.above());
                        h.assertTrue(planted.consumesAction() && stack.getCount() == 1
                                        && root.getBlock() instanceof StardewCropBlock && root.canSurvive(level, soil.above()),
                                "Planting failed or left an invalid root: " + BuiltInRegistries.ITEM.getKey(seed) + " at " + soil.subtract(origin));
                    }
                    // Full neighbor updates and breaking one column must not remove the next plant.
                    var first = com.stardew.craft.port.PortJava.getFirst(soils).above();
                    var next = first.east();
                    for (var soil : soils) {
                        var at = soil.above();
                        level.updateNeighborsAt(at, level.getBlockState(at).getBlock());
                        h.assertTrue(level.getBlockState(at).getBlock() instanceof StardewCropBlock,
                                "Neighbor planting removed " + seed + " at " + soil.subtract(origin));
                    }
                    var neighbor = level.getBlockState(next);
                    level.destroyBlock(first, false);
                    h.assertTrue(level.getBlockState(next).equals(neighbor), "Breaking one plant removed its horizontal neighbor: " + seed);
                    for (var soil : soils) {
                        level.setBlock(soil.above(), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                        level.setBlock(soil.above(2), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                        CropGrowthManager.get(level).removeCrop(level, soil.above());
                    }
                    species++;
                }
            }
            h.assertTrue(species >= 160, "Seed matrix coverage unexpectedly small: " + species);
            com.stardew.craft.StardewCraft.LOGGER.info("[GREENHOUSE-TEST] Verified {} seed/season combinations across 120 bed cells", species);
        } finally {
            clock.setCurrentSeason(oldSeason);
            com.stardew.craft.interior.InteriorRegionRegistry.applyFromJson(oldLocations);
            enabled.set(false);
            player.setItemInHand(InteractionHand.MAIN_HAND, oldHand);
        }
        h.succeed();
    }

    @GameTest(templateNamespace = "stardewcraft_greenhouse_planting", template = "construction_site")
    public static void upperObstructionsNeverConsumeSeedsOrLeaveInvalidPlants(GameTestHelper h) {
        var level = h.getLevel();
        var soil = h.absolutePos(new BlockPos(8, 1, 8));
        var enabled = new AtomicBoolean(true);
        SeasonLocationRules.registerIgnoreSeasonsRule((world, pos) -> enabled.get() && world == level && pos.equals(soil.above()));
        var player = FakePlayerFactory.getMinecraft(level);
        var oldHand = player.getMainHandItem();
        String oldLocations = indoorFixture(level, soil.below());
        int tall = 0;
        try {
            level.setBlock(soil, ModBlocks.FARMLAND.get().defaultBlockState(), Block.UPDATE_ALL);
            for (var seed : BuiltInRegistries.ITEM) {
                if (!cropSeed(seed)) continue;
                level.setBlock(soil.above(), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                level.setBlock(soil.above(2), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(seed, 2));
                h.assertTrue(player.getMainHandItem().useOn(context(player, soil)).consumesAction(), "Open fixture rejected " + seed);
                var root = level.getBlockState(soil.above());
                boolean twoCells = root.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF);
                level.setBlock(soil.above(), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                level.setBlock(soil.above(2), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                for (var obstacle : new Block[]{Blocks.STONE, Blocks.LIGHT}) {
                    var obstruction = obstacle.defaultBlockState();
                    level.setBlock(soil.above(2), obstruction, Block.UPDATE_ALL);
                    var stack = new ItemStack(seed, 2);
                    player.setItemInHand(InteractionHand.MAIN_HAND, stack);
                    var result = player.getMainHandItem().useOn(context(player, soil));
                    h.assertTrue(level.getBlockState(soil.above(2)).equals(obstruction), "Seed overwrote upper obstacle: " + seed);
                    if (twoCells) {
                        h.assertTrue(!result.consumesAction() && stack.getCount() == 2 && level.getBlockState(soil.above()).isAir(),
                                "Blocked tall crop consumed a seed or left a doomed root: " + seed);
                    } else {
                        h.assertTrue(result.consumesAction() && stack.getCount() == 1
                                        && level.getBlockState(soil.above()).canSurvive(level, soil.above()),
                                "One-cell crop incorrectly required two empty cells: " + seed);
                        level.setBlock(soil.above(), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                    }
                }
                if (twoCells) tall++;
            }
            h.assertTrue(tall >= 10, "Tall-crop coverage unexpectedly small: " + tall);
        } finally {
            com.stardew.craft.interior.InteriorRegionRegistry.applyFromJson(oldLocations);
            enabled.set(false);
            player.setItemInHand(InteractionHand.MAIN_HAND, oldHand);
            CropGrowthManager.get(level).removeCrop(level, soil.above());
        }
        h.succeed();
    }

    @GameTest(templateNamespace = "stardewcraft_greenhouse_planting", template = "construction_site")
    public static void legacyLightRepairPreservesCropsContainersAndPlayerEdits(GameTestHelper h) {
        var level = h.getLevel();
        var origin = h.absolutePos(new BlockPos(6, 0, 6));
        var light = Blocks.LIGHT.defaultBlockState().setValue(net.minecraft.world.level.block.LightBlock.LEVEL, 15);
        int quiet = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
        var cache = com.stardew.craft.greenhouse.GreenhouseInteriorCache.get();
        var columns = new ArrayList<BlockPos>();
        for (int z = 0; z < 20; z++) for (int x = 0; x < 19; x++) {
            if (!cache.isPlantingBed(x, z)) continue;
            var pos = origin.offset(x, 2, z);
            columns.add(pos);
            level.setBlock(pos.below(2), ModBlocks.FARMLAND.get().defaultBlockState(), quiet);
            level.setBlock(pos, light, quiet);
            level.setBlock(pos.above(), light, quiet);
        }
        var editedLight = columns.get(0);
        var dimLight = light.setValue(net.minecraft.world.level.block.LightBlock.LEVEL, 7);
        level.setBlock(editedLight, dimLight, quiet);
        var chestPos = columns.get(1);
        level.setBlock(chestPos, Blocks.CHEST.defaultBlockState(), quiet);
        var chest = (net.minecraft.world.level.block.entity.ChestBlockEntity) level.getBlockEntity(chestPos);
        chest.setItem(0, new ItemStack(net.minecraft.world.item.Items.DIAMOND, 17));
        var ceilingEdit = columns.get(2).above();
        level.setBlock(ceilingEdit, Blocks.STONE.defaultBlockState(), quiet);
        var outside = origin.offset(0, 2, 0);
        level.setBlock(outside, light, quiet);
        var cropPos = columns.get(3).below();
        var crop = ModBlocks.TOMATO_CROP.get().defaultBlockState().setValue(StardewCropBlock.AGE, 2);
        level.setBlock(cropPos, crop, quiet);
        var growth = CropGrowthManager.get(level).getState(level, cropPos);
        h.assertTrue(growth != null, "Legacy crop was not registered");
        growth.phase = 2;
        growth.dayInPhase = 1;
        try {
            h.assertTrue(com.stardew.craft.greenhouse.GreenhouseBuildings.migrateInteriorLighting(level, origin) == 118,
                    "Did not repair exactly the untouched historical bed lights");
            h.assertTrue(level.getBlockState(editedLight).equals(dimLight) && level.getBlockEntity(chestPos) == chest
                            && chest.getItem(0).getCount() == 17 && level.getBlockState(ceilingEdit).is(Blocks.STONE)
                            && level.getBlockState(outside).equals(light), "Light repair changed player edits or a container");
            h.assertTrue(level.getBlockState(cropPos).equals(crop) && crop.canSurvive(level, cropPos)
                            && level.getBlockState(cropPos.above()).equals(crop.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER))
                            && CropGrowthManager.get(level).getState(level, cropPos) == growth && growth.phase == 2 && growth.dayInPhase == 1,
                    "Light repair failed to retain and restore the old two-cell crop");
            h.assertTrue(com.stardew.craft.greenhouse.GreenhouseBuildings.migrateInteriorLighting(level, origin) == 0,
                    "Legacy repair was not idempotent");
        } finally { CropGrowthManager.get(level).removeCrop(level, cropPos); }
        h.succeed();
    }

    @GameTest(templateNamespace = "stardewcraft_greenhouse_planting", template = "construction_site")
    public static void authoredTemplateRetainsDecorationAndOwnSoil(GameTestHelper h) throws Exception {
        GreenhouseSoilGameTests.authoredInteriorContainsOwnPlantableDirtWithoutChangingDecoration(h);
    }

    @GameTest(templateNamespace = "stardewcraft_greenhouse_planting", template = "construction_site")
    public static void lightingUpgradeRetainsExistingSoilMigration(GameTestHelper h) {
        GreenhouseSoilGameTests.migratedLegacySoilWorksWithActualHoeAndSeedsWithoutAllowingForeignSoil(h);
    }

    private static boolean cropSeed(net.minecraft.world.item.Item item) {
        if (!item.getClass().getPackageName().startsWith("com.stardew.craft.item.crop")
                || !(item instanceof com.stardew.craft.item.IStardewItem typed)) return false;
        return typed.getItemTypeKey().equals("stardewcraft.type.seed")
                || typed.getItemTypeKey().equals("stardewcraft.type.crop_seed");
    }

    private static String indoorFixture(net.minecraft.server.level.ServerLevel level, BlockPos origin) {
        String old = com.stardew.craft.interior.InteriorRegionRegistry.getCachedJson();
        var root = com.google.gson.JsonParser.parseString(old).getAsJsonObject();
        var location = new com.google.gson.JsonObject();
        location.addProperty("dimension", level.dimension().location().toString());
        location.addProperty("ledger_id", "GreenhousePlantingTest");
        location.addProperty("priority", 1000000);
        location.addProperty("indoor", true);
        var min = new com.google.gson.JsonArray();
        var max = new com.google.gson.JsonArray();
        for (int v : new int[]{origin.getX(), origin.getY(), origin.getZ()}) min.add(v);
        for (int v : new int[]{origin.getX() + 19, origin.getY() + 11, origin.getZ() + 20}) max.add(v);
        location.add("min", min);
        location.add("max", max);
        root.add("stardewcraft:test_greenhouse_planting", location);
        com.stardew.craft.interior.InteriorRegionRegistry.applyFromJson(root.toString());
        return old;
    }

    private static UseOnContext context(net.minecraft.world.entity.player.Player player, BlockPos soil) {
        return new UseOnContext(player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(soil), Direction.UP, soil, false));
    }
}
