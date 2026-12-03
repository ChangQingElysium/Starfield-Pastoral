package com.stardew.craft.gametest;

import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.blockentity.PortalTriggerBlockEntity;
import com.stardew.craft.farm.*;
import com.stardew.craft.api.v1.farm.StardewFarmLayoutMigrations;
import com.stardew.craft.api.v1.internal.farm.StardewFarmSnapshots;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import java.util.UUID;

@GameTestHolder("stardewcraft_bug_collection")
@PrefixGameTestTemplate(false)
public final class BugCollectionGameTests {
    @GameTest(batch = "public_fence_repair", template = "empty")
    public static void publicRailingMigrationPreservesEditsAndConnectsNativeFenceCells(GameTestHelper h) {
        var level = h.getLevel(); var pos = h.absolutePos(new BlockPos(1, 3, 1));
        var old = Blocks.SPRUCE_FENCE.defaultBlockState();
        var cells = java.util.List.of(new com.stardew.craft.block.decor.PublicFenceMigration.Cell(pos, old, Blocks.AIR.defaultBlockState()),
                new com.stardew.craft.block.decor.PublicFenceMigration.Cell(pos.east(), old, Blocks.AIR.defaultBlockState()));
        level.setBlock(pos, old, 18); level.setBlock(pos.east(), old, 18);
        level.setBlock(pos.above(), Blocks.AIR.defaultBlockState(), 18);
        level.setBlock(pos.east().above(), Blocks.AIR.defaultBlockState(), 18);
        level.setBlock(pos.above(), Blocks.CHEST.defaultBlockState(), 18);
        h.assertTrue(!com.stardew.craft.block.decor.PublicFenceMigration.repair(level, cells) && level.getBlockState(pos.east()).is(Blocks.SPRUCE_FENCE),
                "Railing migration erased a player's upper container or changed half a segment");
        level.removeBlockEntity(pos.above()); level.setBlock(pos.above(), Blocks.AIR.defaultBlockState(), 18);
        h.assertTrue(com.stardew.craft.block.decor.PublicFenceMigration.repair(level, cells),
                "Public railing migration failed: " + level.getBlockState(pos) + " / " + level.getBlockState(pos.above())
                        + " / " + level.getBlockState(pos.east()) + " / " + level.getBlockState(pos.east().above()));
        h.assertTrue(com.stardew.craft.block.decor.PublicFenceMigration.repair(level, cells), "Public railing migration is not idempotent");
        h.startSequence().thenIdle(2).thenExecute(() -> {
            h.assertTrue(level.getBlockState(pos).getValue(com.stardew.craft.block.decor.RuralFenceBlock.CONNECTIONS.get(net.minecraft.core.Direction.EAST))
                    && level.getBlockState(pos.east()).getValue(com.stardew.craft.block.decor.RuralFenceBlock.CONNECTIONS.get(net.minecraft.core.Direction.WEST)),
                    "Replaced native railing sections do not connect");
        }).thenSucceed();
    }

    @GameTest(template = "empty")
    public static void publicRailingDefinitionsMatchTheShippedMapAndPreserveDoorways(GameTestHelper h) throws Exception {
        try (var stream = BugCollectionGameTests.class.getResourceAsStream("/data/stardewcraft/map_repairs/public_fences.json")) {
            var root = com.google.gson.JsonParser.parseReader(new java.io.InputStreamReader(stream, java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
            var positions = new java.util.HashSet<BlockPos>();
            for (var segment : root.getAsJsonArray("segments")) for (var element : segment.getAsJsonObject().getAsJsonArray("cells")) {
                var cell = element.getAsJsonObject(); var coordinates = cell.getAsJsonArray("pos");
                var pos = new BlockPos(coordinates.get(0).getAsInt(), coordinates.get(1).getAsInt(), coordinates.get(2).getAsInt());
                h.assertTrue(positions.add(pos) && shippedBlock(pos).equals(cell.getAsJsonObject("base").get("Name").getAsString())
                        && shippedBlock(pos.above()).equals(cell.getAsJsonObject("upper").get("Name").getAsString()), "Public railing migration claims a non-authored column: " + pos);
            }
            h.assertTrue(!positions.contains(new BlockPos(19, 81, -115)) && !positions.contains(new BlockPos(20, 81, -115))
                    && !positions.contains(new BlockPos(-82, 64, -57)), "Public railing replacement blocks an existing doorway gap");
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void sweetGemBerryDoesNotAdvertiseFruitProcessing(GameTestHelper h) {
        var berry = new net.minecraft.world.item.ItemStack(com.stardew.craft.item.ModItems.SWEET_GEM_BERRY.get(), 5);
        var strawberry = new net.minecraft.world.item.ItemStack(com.stardew.craft.item.ModItems.STRAWBERRY.get(), 5);
        h.assertTrue(com.stardew.craft.item.artisan.ArtisanRecipeDataManager.getRecipe("preserves_jar", berry).isEmpty()
                && com.stardew.craft.item.artisan.ArtisanRecipeDataManager.getRecipe("dehydrator", berry).isEmpty(),
                "Sweet Gem Berry still receives invalid jelly/dried fruit recipes");
        h.assertTrue(com.stardew.craft.item.artisan.ArtisanRecipeDataManager.getRecipe("preserves_jar", strawberry).isPresent()
                && com.stardew.craft.item.artisan.ArtisanRecipeDataManager.getRecipe("dehydrator", strawberry).isPresent(),
                "Removing Sweet Gem Berry processing disabled normal fruit processing");
        h.succeed();
    }

    @GameTest(batch = "junimo_work_hours", template = "empty")
    public static void junimoWorkStopsAtNineteenAndRespectsRainAndWinter(GameTestHelper h) throws Exception {
        var level = h.getLevel(); var pos = h.absolutePos(new BlockPos(2, 3, 2));
        var hut = new com.stardew.craft.blockentity.WizardBuildingBlockEntity(pos, ModBlocks.JUNIMO_HUT.get().defaultBlockState());
        hut.setLevel(level);
        var check = hut.getClass().getDeclaredMethod("canHarvestNow");check.setAccessible(true);
        var clock = com.stardew.craft.time.StardewTimeManager.get(); int season = clock.getCurrentSeason(), time = clock.getCurrentTime();
        var weather = com.stardew.craft.weather.WeatherManager.getCurrentWeather(level);
        try {
            clock.setCurrentSeason(0); com.stardew.craft.weather.WeatherManager.setWeather(level, "Sun");
            clock.setCurrentTime(18 * 60 + 50);
            h.assertTrue((boolean) check.invoke(hut), "Junimos stopped before the original 19:00 boundary");
            clock.setCurrentTime(19 * 60);
            h.assertTrue(!(boolean) check.invoke(hut), "Junimos kept harvesting after 19:00");
            clock.setCurrentTime(12 * 60); clock.setCurrentSeason(3);
            h.assertTrue(!(boolean) check.invoke(hut), "Junimos worked during winter");
            clock.setCurrentSeason(0); com.stardew.craft.weather.WeatherManager.setWeather(level, "Rain");
            h.assertTrue(!(boolean) check.invoke(hut), "Junimos worked in rain");
        } finally { clock.setCurrentSeason(season); clock.setCurrentTime(time); com.stardew.craft.weather.WeatherManager.setWeather(level, weather); }
        h.succeed();
    }

    @GameTest(batch = "heater_registry", template = "empty")
    public static void winterHeaterUsesTheCurrentAnimalBuildingRegistry(GameTestHelper h) throws Exception {
        var level = h.getLevel(); var pos = h.absolutePos(new BlockPos(2, 3, 2));
        var buildings = com.stardew.craft.building.runtime.BuildingWorldData.get(level.getServer());
        var home = com.stardew.craft.building.runtime.BuildingRecord.waiting(UUID.randomUUID(), 0,
                com.stardew.craft.building.runtime.PrefabDefinitions.COOP,
                com.stardew.craft.building.runtime.BuildingRecord.Mode.SELF_BUILT, level.dimension().location(), pos, pos,
                net.minecraft.core.Direction.NORTH, new com.stardew.craft.building.runtime.BuildingBounds(pos.offset(-1, -1, -1), pos.offset(2, 3, 2)));
        h.assertTrue(buildings.register(home) == com.stardew.craft.building.runtime.BuildingWorldData.Result.SUCCESS
                && buildings.acceptSelf(home.id(), home.revision(), 1) == com.stardew.craft.building.runtime.BuildingWorldData.Result.SUCCESS,
                "Cannot register current livestock home");
        var clock = com.stardew.craft.time.StardewTimeManager.get(); int season = clock.getCurrentSeason();
        try {
            level.setBlock(pos, ModBlocks.HEATER.get().defaultBlockState(), 2);
            var heater = (com.stardew.craft.blockentity.HeaterBlockEntity) level.getBlockEntity(pos);
            var refresh = heater.getClass().getDeclaredMethod("refreshWorkingState", net.minecraft.server.level.ServerLevel.class, BlockPos.class, net.minecraft.world.level.block.state.BlockState.class);
            refresh.setAccessible(true); clock.setCurrentSeason(3);
            refresh.invoke(heater, level, pos, level.getBlockState(pos));
            h.assertTrue(heater.isWorking() && level.getBlockState(pos).getValue(com.stardew.craft.block.utility.HeaterBlock.WORKING), "Winter heater cannot find the current coop");
            clock.setCurrentSeason(0); refresh.invoke(heater, level, pos, level.getBlockState(pos));
            h.assertTrue(!heater.isWorking(), "Heater stayed active outside winter");
            clock.setCurrentSeason(3); buildings.demolish(home.id());
            refresh.invoke(heater, level, pos, level.getBlockState(pos));
            h.assertTrue(!heater.isWorking(), "Demolished home left a stale working heater");
        } finally { clock.setCurrentSeason(season); buildings.demolish(home.id()); }
        h.succeed();
    }

    @GameTest(batch = "berry_transplant", template = "empty")
    public static void replantingABerryBushCannotGiveAnotherSameDayHarvest(GameTestHelper h) {
        var level = h.getLevel(); var clock = com.stardew.craft.time.StardewTimeManager.get();
        int day = clock.getCurrentDay(), season = clock.getCurrentSeason();
        try {
            clock.setCurrentSeason(0); clock.setCurrentDay(15);
            var block = (com.stardew.craft.block.nature.BerryBushBlock) ModBlocks.BERRY_BUSH.get();
            var player = net.neoforged.neoforge.common.util.FakePlayerFactory.get(level,
                    new com.mojang.authlib.GameProfile(UUID.randomUUID(), "BerryTransplant"));
            BlockPos pos = null;
            for (int x = 2; x < 40 && pos == null; x++) {
                var candidate = h.absolutePos(new BlockPos(x, 3, 3));
                if (com.stardew.craft.block.nature.BerryBushBlock.hasBerriesToday(candidate,
                        com.stardew.craft.block.nature.BerryBushBlock.BerryKind.SALMONBERRY, clock.getAbsoluteDay())) pos = candidate;
            }
            h.assertTrue(pos != null, "No deterministic ripe bush cell for transplant regression");
            level.setBlock(pos, block.defaultBlockState(), 2);
            block.setPlacedBy(level, pos, level.getBlockState(pos), player, new net.minecraft.world.item.ItemStack(block));
            var bush = (com.stardew.craft.blockentity.BushBlockEntity) level.getBlockEntity(pos);
            h.assertTrue(bush.getLastHarvestAbsoluteDay() == clock.getAbsoluteDay(), "Replanting reset the daily harvest stamp");
            var result = level.getBlockState(pos).useWithoutItem(level, player,
                    new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(pos), net.minecraft.core.Direction.NORTH, pos, false));
            h.assertTrue(!result.consumesAction(), "A replanted ripe bush produced another same-day harvest");
        } finally { clock.setCurrentSeason(season); clock.setCurrentDay(day); }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void forestPondAndRiverResolveToSeparateOriginalFishAreas(GameTestHelper h) throws Exception {
        var registry = h.getLevel().registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.BIOME);
        var pond = registry.getHolderOrThrow(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.BIOME,
                net.minecraft.resources.ResourceLocation.parse("stardewcraft:forest_pond")));
        var river = registry.getHolderOrThrow(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.BIOME,
                net.minecraft.resources.ResourceLocation.parse("stardewcraft:forest_river")));
        var manager = com.stardew.craft.fishing.data.FishingDataManager.get();
        var area = manager.getClass().getDeclaredMethod("resolveVanillaFishAreaId", net.minecraft.core.Holder.class);
        area.setAccessible(true);
        h.assertTrue(java.util.List.of("Forest").equals(com.stardew.craft.fishing.data.FishingDataManager.resolveVanillaAlignedLocationKeysStatic(h.getLevel(), pond)) && "Lake".equals(area.invoke(manager, pond)),
                "Forest pond does not use the original Forest/Lake fish pool");
        h.assertTrue(java.util.List.of("Forest").equals(com.stardew.craft.fishing.data.FishingDataManager.resolveVanillaAlignedLocationKeysStatic(h.getLevel(), river)) && "River".equals(area.invoke(manager, river)),
                "Forest river was merged into the lake pool");
        h.succeed();
    }

    @GameTest(batch = "aquarium_facing", template = "empty")
    public static void aquariumPlacementChecksAllFourCorrectlyRotatedFootprints(GameTestHelper h) {
        var level = h.getLevel(); var origin = h.absolutePos(new BlockPos(7, 3, 7));
        var block = (com.stardew.craft.block.decor.LargeFishTankBlock) ModBlocks.LARGE_FISH_TANK.get();
        var player = net.neoforged.neoforge.common.util.FakePlayerFactory.get(level,
                new com.mojang.authlib.GameProfile(UUID.randomUUID(), "AquariumFacing"));
        player.moveTo(origin.getX() + 12, origin.getY(), origin.getZ() + 12, 0, 0);
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(block));
        for (var pos : BlockPos.betweenClosed(origin.offset(-5, -1, -5), origin.offset(5, 3, 5)))
            level.setBlock(pos, pos.getY() == origin.getY() - 1 ? Blocks.STONE.defaultBlockState() : Blocks.AIR.defaultBlockState(), 2);
        for (var direction : net.minecraft.core.Direction.Plane.HORIZONTAL) {
            player.setYRot(direction.toYRot());
            var hit = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(origin.below()).add(0, .5, 0),
                    net.minecraft.core.Direction.UP, origin.below(), false);
            var context = new net.minecraft.world.item.context.BlockPlaceContext(player, net.minecraft.world.InteractionHand.MAIN_HAND, player.getMainHandItem(), hit);
            var placed = block.getStateForPlacement(context);
            h.assertTrue(placed != null && placed.getValue(com.stardew.craft.block.decor.MapDecorStaticBlock.FACING) == direction,
                    "Aquarium viewing pane is reversed, or the wrong rotated footprint was validated: " + direction);
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void quarryPowerUnitUpgradesOnlyOwnedLegacyBlocks(GameTestHelper h) {
        var level = h.getLevel(); var pos = h.absolutePos(new BlockPos(1, 2, 1));
        level.setBlock(pos, Blocks.POLISHED_TUFF.defaultBlockState(), 2);
        level.setBlock(pos.above(), Blocks.LEVER.defaultBlockState().setValue(net.minecraft.world.level.block.LeverBlock.FACE,
                net.minecraft.world.level.block.state.properties.AttachFace.FLOOR), 2);
        level.setBlock(pos.east(), Blocks.CHEST.defaultBlockState(), 2);
        h.assertTrue(!com.stardew.craft.minecart.MinecartStationManager.repairQuarryPowerUnit(level, pos)
                && level.getBlockState(pos).is(Blocks.POLISHED_TUFF), "Quarry replacement overwrote a player's container or partially removed the legacy unit");
        level.removeBlockEntity(pos.east());
        level.setBlock(pos.east(), Blocks.LIGHTNING_ROD.defaultBlockState().setValue(net.minecraft.world.level.block.LightningRodBlock.FACING, net.minecraft.core.Direction.EAST), 2);
        level.setBlock(pos.east(2), Blocks.POLISHED_TUFF_STAIRS.defaultBlockState().setValue(net.minecraft.world.level.block.StairBlock.FACING, net.minecraft.core.Direction.WEST), 2);
        h.assertTrue(com.stardew.craft.minecart.MinecartStationManager.repairQuarryPowerUnit(level, pos)
                && com.stardew.craft.minecart.MinecartStationManager.repairQuarryPowerUnit(level, pos), "Quarry power unit migration failed or is not idempotent");
        h.assertTrue(level.getBlockState(pos).is(ModBlocks.MINECART_POWER_UNIT.get())
                && level.getBlockState(pos.above()).isAir() && level.getBlockState(pos.east(2)).isAir(), "Old lever/tail blocks remain around the native model");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void linusFourHeartActorsStandAboveTheShippedGround(GameTestHelper h) throws Exception {
        try (var stream = BugCollectionGameTests.class.getResourceAsStream("/data/stardewcraft/cutscene_events/linus_4heart.json")) {
            var event = com.google.gson.JsonParser.parseReader(new java.io.InputStreamReader(stream, java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
            for (var element : event.getAsJsonArray("commands")) {
                var command = element.getAsJsonObject(); var kind = command.get("cmd").getAsString();
                if ((!kind.equals("spawn_actor") && !kind.equals("navigate_actor")) || !command.has("x")) continue;
                var feet = BlockPos.containing(command.get("x").getAsDouble(), command.get("y").getAsDouble(), command.get("z").getAsDouble());
                h.assertTrue(shippedPassable(h, feet) && shippedPassable(h, feet.above()),
                        "Linus four-heart actor or walk target is inside the shipped terrain at " + feet);
            }
        }
        var seen = new com.stardew.craft.cutscene.server.EventSeenData(); var viewer = UUID.randomUUID();
        seen.markSeen(viewer, "26");
        h.assertTrue(seen.hasSeen(viewer, "linus_4heart"), "Original Linus event ID does not block its canonical trigger");
        var restored = com.stardew.craft.cutscene.server.EventSeenData.load(seen.save(new net.minecraft.nbt.CompoundTag(), h.getLevel().registryAccess()), h.getLevel().registryAccess());
        h.assertTrue(restored.hasSeen(viewer, "linus_4heart"), "Reload lost Linus completion history");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void linusDumpsterFollowsTheGreenBinAndExcludesTheQiBox(GameTestHelper h) throws Exception {
        var bin = com.stardew.craft.specialorder.SpecialOrderDropBoxAnchor.RAILROAD_DUMPSTER;
        for (var pos : BlockPos.betweenClosed(bin.min(), bin.max())) {
            String expected = pos.getY() == bin.min().getY() ? "minecraft:lime_terracotta" : "minecraft:polished_deepslate_slab";
            h.assertTrue(shippedBlock(pos).equals(expected), "Linus donation bounds do not follow the actual green dumpster at " + pos);
        }
        h.assertTrue(!bin.contains(new BlockPos(28, 86, -209)), "Linus donation still overlaps Mr. Qi's railroad box");
        h.succeed();
    }

    private static boolean shippedPassable(GameTestHelper h, BlockPos pos) throws Exception {
        var state = net.minecraft.nbt.NbtUtils.readBlockState(h.getLevel().holderLookup(net.minecraft.core.registries.Registries.BLOCK), shippedState(pos));
        return state.getCollisionShape(h.getLevel(), pos).isEmpty();
    }

    private static String shippedBlock(BlockPos pos) throws Exception {
        return shippedState(pos).getString("Name");
    }

    private static net.minecraft.nbt.CompoundTag shippedState(BlockPos pos) throws Exception {
        int cx = pos.getX() >> 4, cz = pos.getZ() >> 4;
        byte[] region;
        try (var stream = BugCollectionGameTests.class.getResourceAsStream("/pregen/stardew_valley/region/r." + (cx >> 5) + "." + (cz >> 5) + ".mca")) {
            if (stream == null) throw new IllegalStateException("Missing shipped region");
            region = stream.readAllBytes();
        }
        var bytes = java.nio.ByteBuffer.wrap(region);
        int offset = (bytes.getInt(4 * ((cx & 31) + (cz & 31) * 32)) >>> 8) * 4096;
        if (offset == 0 || region[offset + 4] != 2) throw new IllegalStateException("Missing/zlib-incompatible shipped chunk");
        net.minecraft.nbt.CompoundTag chunk;
        try (var input = new java.io.DataInputStream(new java.util.zip.InflaterInputStream(
                new java.io.ByteArrayInputStream(region, offset + 5, bytes.getInt(offset) - 1)))) {
            chunk = net.minecraft.nbt.NbtIo.read(input, net.minecraft.nbt.NbtAccounter.unlimitedHeap());
        }
        for (var entry : chunk.getList("sections", 10)) {
            var section = (net.minecraft.nbt.CompoundTag) entry;
            if (section.getByte("Y") != pos.getY() >> 4) continue;
            var states = section.getCompound("block_states"); var palette = states.getList("palette", 10);
            int bits = Math.max(4, 32 - Integer.numberOfLeadingZeros(palette.size() - 1)), per = 64 / bits;
            int index = (pos.getY() & 15) * 256 + (pos.getZ() & 15) * 16 + (pos.getX() & 15);
            var data = states.getLongArray("data");
            int selected = data.length == 0 ? 0 : (int) ((data[index / per] >>> ((index % per) * bits)) & ((1L << bits) - 1));
            return palette.getCompound(selected);
        }
        return net.minecraft.nbt.NbtUtils.writeBlockState(net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
    }

    @GameTest(template = "empty")
    public static void orderCompletionGrantsTicketsImmediatelyAndOnlyMoneyWaitsForClaim(GameTestHelper h) {
        var level = h.getLevel();
        var player = net.neoforged.neoforge.common.util.FakePlayerFactory.get(level,
                new com.mojang.authlib.GameProfile(UUID.randomUUID(), "OrderReward"));
        var world = com.stardew.craft.specialorder.SpecialOrderWorldData.get(level);
        var definition = com.stardew.craft.specialorder.SpecialOrderDefinitions.get("Linus");
        h.assertTrue(definition != null, "Missing shipped Linus special order");
        var data = com.stardew.craft.player.PlayerDataManager.getPlayerData(player);
        data.addMailFlag(com.stardew.craft.specialorder.SpecialOrderManager.BOARD_UNLOCK_FLAG);
        var order = com.stardew.craft.specialorder.SpecialOrderInstance.create(definition, 1, 99999);
        order.setAccepted(true); order.addParticipant(player.getUUID()); world.active().add(order);
        int tickets = data.getSpecialOrderPrizeTickets();
        int money = com.stardew.craft.player.PlayerStardewDataAPI.getMoney(player);
        try {
            com.stardew.craft.specialorder.SpecialOrderManager.recordItemReceived(player,
                    new net.minecraft.world.item.ItemStack(com.stardew.craft.item.ModItems.TRASH.get(), 20), 20);
            var donation = new net.minecraft.world.SimpleContainer(new net.minecraft.world.item.ItemStack(com.stardew.craft.item.ModItems.TRASH.get(), 20));
            com.stardew.craft.specialorder.SpecialOrderManager.confirmDropBoxDonations(player,
                    com.stardew.craft.specialorder.SpecialOrderDropBoxAnchor.RAILROAD_DUMPSTER, donation);
            h.assertTrue(order.complete() && data.getSpecialOrderPrizeTickets() == tickets + 1,
                    "Finishing the order did not immediately make a prize ticket available");
            h.assertTrue(com.stardew.craft.player.PlayerStardewDataAPI.getMoney(player) == money
                    && data.getMailForTomorrow().contains("linusTrashCleanup"), "Completion must queue the original next-day letter but leave money for manual collection");
            var restored = com.stardew.craft.specialorder.SpecialOrderInstance.load(order.save());
            world.active().remove(order); world.active().add(restored);
            com.stardew.craft.specialorder.SpecialOrderManager.syncState(player);
            com.stardew.craft.specialorder.SpecialOrderManager.claimReward(player, restored.orderId());
            com.stardew.craft.specialorder.SpecialOrderManager.claimReward(player, restored.orderId());
            h.assertTrue(data.getSpecialOrderPrizeTickets() == tickets + 1
                    && com.stardew.craft.player.PlayerStardewDataAPI.getMoney(player) == money + 500,
                    "Reloading or collecting the money duplicated completion rewards");
        } finally { world.active().removeIf(active -> active.participants().contains(player.getUUID())); }
        h.succeed();
    }

    @GameTest(batch = "beach_exit_repair", template = "empty", timeoutTicks = 240)
    public static void beachExitMigrationRetriesWithoutOverwritingPlayerBlocks(GameTestHelper h) throws Exception {
        var level = h.getLevel(); var origin = h.absolutePos(new BlockPos(0, 3, 0));
        var legacy = new FarmInstance(UUID.randomUUID(), "Beach", "Beach", 0, origin, FarmType.BEACH);
        var saved = legacy.save(); saved.putInt("FarmLayoutVersion", 1); legacy = FarmInstance.load(saved);
        var context = new StardewFarmLayoutMigrations.Context(level, StardewFarmSnapshots.from(legacy),
                legacy.getFarmLayoutConfiguration(), 1, 2);
        var repair = FarmInstanceInitializer.class.getDeclaredMethod("migrateBeachNorthExit", StardewFarmLayoutMigrations.Context.class);
        repair.setAccessible(true);
        var oldPos = origin.offset(148, 25, 33);
        level.setBlock(oldPos, ModBlocks.PORTAL_TRIGGER.get().defaultBlockState(), 2);
        ((PortalTriggerBlockEntity) level.getBlockEntity(oldPos)).configure("farm_exit_south", "sdv_portal_marker:farm_exit");
        var newPos = origin.offset(120, 29, 33);
        for (var pos : BlockPos.betweenClosed(origin.offset(119, 29, 33), origin.offset(121, 31, 33)))
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
        level.setBlock(newPos, Blocks.CHEST.defaultBlockState(), 2);
        var chest = (net.minecraft.world.level.block.entity.ChestBlockEntity) level.getBlockEntity(newPos);
        chest.setItem(0, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND, 9));
        boolean blocked = false;
        try { repair.invoke(null, context); }
        catch (java.lang.reflect.InvocationTargetException ex) {
            if (!(ex.getCause() instanceof IllegalStateException)) throw ex;
            blocked = true;
        }
        h.assertTrue(blocked && chest.getItem(0).getCount() == 9 && level.getBlockState(oldPos).is(ModBlocks.PORTAL_TRIGGER.get()),
                "Obstructed exit migration overwrote a player container or removed the working legacy exit");
        level.removeBlockEntity(newPos); level.setBlock(newPos, Blocks.AIR.defaultBlockState(), 2);
        repair.invoke(null, context); repair.invoke(null, context);
        h.assertTrue(level.getBlockState(oldPos).isAir(), "Legacy coastal portal was not retired");
        for (var pos : BlockPos.betweenClosed(origin.offset(119, 29, 33), origin.offset(121, 31, 33)))
            h.assertTrue(level.getBlockEntity(pos) instanceof PortalTriggerBlockEntity portal
                    && "farm_exit_south".equals(portal.getTargetId()), "Corrected elevated road is missing its portal");
        h.succeed();
    }
}
