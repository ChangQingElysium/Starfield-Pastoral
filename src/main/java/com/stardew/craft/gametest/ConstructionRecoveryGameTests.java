package com.stardew.craft.gametest;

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
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("stardewcraft_construction_recovery")
@PrefixGameTestTemplate(false)
public final class ConstructionRecoveryGameTests {
    @GameTest(template = "construction_site", timeoutTicks = 240)
    public static void festivalPausesWorkWithoutStrandingTheUpgrade(GameTestHelper h) {
        try (var f = new Fixture(h)) {
            f.beginUpgrade(); f.clock.setCurrentDay(12); BuildingRuntimeEvents.onNewDay(f.level);
            h.assertTrue(f.data.order(f.id).remainingDays() == 1, "First work day did not advance");
            f.clock.setCurrentDay(13); BuildingRuntimeEvents.onNewDay(f.level);
            h.assertTrue(f.data.order(f.id).remainingDays() == 1, "Egg Festival consumed a work day");
            var loaded = BuildingWorldData.load(f.data.save(new CompoundTag(), f.level.registryAccess()), f.level.registryAccess());
            h.assertTrue(loaded.order(f.id).remainingDays() == 1 && loaded.hasActiveConstruction(f.farm.getInstanceId()), "Holiday save lost the pending order");
            f.clock.setCurrentDay(14); BuildingRuntimeEvents.onNewDay(f.level); f.assertCompleted(h);
            BuildingRuntimeEvents.onNewDay(f.level);
            h.assertTrue(f.data.find(f.id).tier() == 2, "Repeated polling completed the upgrade twice");
            h.succeed();
        }
    }

    @GameTest(batch = "construction_reload", template = "construction_site", timeoutTicks = 240)
    public static void aPersistedZeroDayOrderCanCompleteEvenOnAHoliday(GameTestHelper h) {
        try (var f = new Fixture(h)) {
            f.beginUpgrade(); f.data.constructionDay(12, true); f.data.constructionDay(13, true);
            var loaded = BuildingWorldData.load(f.data.save(new CompoundTag(), f.level.registryAccess()), f.level.registryAccess());
            h.assertTrue(loaded.order(f.id).remainingDays() == 0, "Zero-day recovery fixture did not persist");
            f.level.getServer().overworld().getDataStorage().set("stardew_buildings", loaded);
            BuildingWorldData.unload(f.level.getServer());
            f.data = BuildingWorldData.get(f.level.getServer()); BuildingProtection.clearMasks();
            f.clock.setCurrentDay(13); BuildingRuntimeEvents.onNewDay(f.level); f.assertCompleted(h);
            h.succeed();
        }
    }

    @GameTest(batch = "construction_after_ticks", template = "construction_site", timeoutTicks = 240)
    public static void anUpgradeStillCompletesAfterItsBlocksAndScaffoldHaveTicked(GameTestHelper h) {
        var f = new Fixture(h); f.beginUpgrade();
        h.startSequence().thenIdle(40).thenExecute(() -> {
            try (f) {
                f.clock.setCurrentDay(14); BuildingRuntimeEvents.onNewDay(f.level); f.assertCompleted(h);
            }
        }).thenSucceed();
    }

    @GameTest(template = "construction_site", timeoutTicks = 240)
    public static void aCompletionObstacleCanBeRemovedWithoutUnlockingTheCoopWalls(GameTestHelper h) {
        try (var f = new Fixture(h)) {
            f.beginUpgrade();
            var before = f.data.find(f.id); var oldCells = BuildingTransfer.nativeCells(f.level, before, 1);
            var nextCells = BuildingTransfer.nativeCells(f.level, before, 2);
            var obstacle = nextCells.keySet().stream().filter(pos -> !oldCells.containsKey(pos) && f.level.getBlockState(pos).isAir()).findFirst().orElseThrow();
            // Reproduce an old saved obstacle / another mod's write, which bypassed placement events.
            BuildingProtection.internal(() -> f.level.setBlock(obstacle, Blocks.CHEST.defaultBlockState(), 18));
            var chest = (net.minecraft.world.level.block.entity.ChestBlockEntity) f.level.getBlockEntity(obstacle);
            chest.setItem(0, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND, 9));
            f.clock.setCurrentDay(14); BuildingRuntimeEvents.onNewDay(f.level);
            h.assertTrue(f.data.order(f.id).remainingDays() == 0 && f.data.hasActiveConstruction(f.farm.getInstanceId()), "Blocked order fixture did not reproduce the zero-day state");
            h.assertTrue(chest.getItem(0).getCount() == 9, "Completion discarded a player's container");
            var owner = net.neoforged.neoforge.common.util.FakePlayerFactory.get(f.level, new com.mojang.authlib.GameProfile(f.owner, "Recovery"));
            var event = new net.neoforged.neoforge.event.level.BlockEvent.BreakEvent(f.level, obstacle, f.level.getBlockState(obstacle), owner);
            com.stardew.craft.event.FarmAreaProtectionEvents.onBlockBreak(event);
            h.assertTrue(!event.isCanceled(), "Owner cannot remove the very obstacle that blocks completion");
            var stranger = net.neoforged.neoforge.common.util.FakePlayerFactory.get(f.level, new com.mojang.authlib.GameProfile(UUID.randomUUID(), "Stranger"));
            var strangerEvent = new net.neoforged.neoforge.event.level.BlockEvent.BreakEvent(f.level, obstacle, f.level.getBlockState(obstacle), stranger);
            com.stardew.craft.event.FarmAreaProtectionEvents.onBlockBreak(strangerEvent);
            h.assertTrue(strangerEvent.isCanceled(), "Cleanup granted a visitor permission to take the owner's container");
            var wall = oldCells.keySet().stream().filter(pos -> !f.level.getBlockState(pos).isAir()).findFirst().orElseThrow();
            var wallEvent = new net.neoforged.neoforge.event.level.BlockEvent.BreakEvent(f.level, wall, f.level.getBlockState(wall), owner);
            com.stardew.craft.event.FarmAreaProtectionEvents.onBlockBreak(wallEvent);
            h.assertTrue(wallEvent.isCanceled(), "Recovery unlocked the original building walls");
            h.assertTrue(f.level.destroyBlock(obstacle, true, owner), "World protection still prevents removing the completion obstacle");
            BuildingRuntimeEvents.onNewDay(f.level); f.assertCompleted(h);
            h.succeed();
        }
    }

    @GameTest(template = "construction_site", timeoutTicks = 240)
    public static void nonCollidingPlayerContentSurvivesAutomaticCompletion(GameTestHelper h) {
        try (var f = new Fixture(h)) {
            f.beginUpgrade(); var record = f.data.find(f.id);
            var oldCells = BuildingTransfer.nativeCells(f.level, record, 1);
            var nextCells = BuildingTransfer.nativeCells(f.level, record, 2);
            var bounds = BuildingTransfer.contentBounds(record);
            BlockPos content = null;
            for (var pos : BlockPos.betweenClosed(bounds.min().above(), bounds.maxInclusive()))
                if (!oldCells.containsKey(pos) && !nextCells.containsKey(pos) && f.level.getBlockState(pos).isAir()
                        && f.level.getBlockState(pos.below()).isFaceSturdy(f.level, pos.below(), Direction.UP)) { content = pos.immutable(); break; }
            h.assertTrue(content != null, "No safe interior content cell in the real coop template");
            var chestPos = content;
            BuildingProtection.internal(() -> f.level.setBlock(chestPos, Blocks.CHEST.defaultBlockState(), 18));
            ((net.minecraft.world.level.block.entity.ChestBlockEntity) f.level.getBlockEntity(chestPos)).setItem(0,
                    new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND, 9));
            f.clock.setCurrentDay(14); BuildingRuntimeEvents.onNewDay(f.level); f.assertCompleted(h);
            h.assertTrue(f.level.getBlockEntity(chestPos) instanceof net.minecraft.world.level.block.entity.ChestBlockEntity chest && chest.getItem(0).getCount() == 9,
                    "Upgrade lost or relocated content which already fits the next layout");
            h.succeed();
        }
    }

    @GameTest(template = "construction_site", timeoutTicks = 240)
    public static void cleanupDoesNotPermitNewObstaclesOrBypassTheWorkDays(GameTestHelper h) {
        try (var f = new Fixture(h)) {
            f.beginUpgrade(); var record = f.data.find(f.id);
            var oldCells = BuildingTransfer.nativeCells(f.level, record, 1);
            var pos = BuildingTransfer.nativeCells(f.level, record, 2).keySet().stream()
                    .filter(cell -> !oldCells.containsKey(cell) && f.level.getBlockState(cell).isAir()).findFirst().orElseThrow();
            BuildingProtection.internal(() -> f.level.setBlock(pos, Blocks.STONE.defaultBlockState(), 18));
            h.assertTrue(BuildingProtection.protects(f.level, pos) && BuildingProtection.deniesReplacement(f.level, pos, Blocks.AIR.defaultBlockState()),
                    "Cleanup bypassed the work-day lock");
            f.data.constructionDay(12, true); f.data.constructionDay(14, true);
            h.assertTrue(!BuildingProtection.protects(f.level, pos), "Finished work still locks a foreign obstacle");
            h.assertTrue(f.level.removeBlock(pos, false), "Could not clear the foreign obstacle");
            h.assertTrue(BuildingProtection.deniesReplacement(f.level, pos, Blocks.CHEST.defaultBlockState()), "Cleanup allowed placing a new obstacle in the reserved work space");
            f.clock.setCurrentDay(14); BuildingRuntimeEvents.onNewDay(f.level); f.assertCompleted(h);
            h.succeed();
        }
    }

    private static final class Fixture implements AutoCloseable {
        final ServerLevel level;
        final StardewTimeManager clock = StardewTimeManager.get();
        final int oldDay = clock.getCurrentDay(), oldSeason = clock.getCurrentSeason(), oldYear = clock.getCurrentYear();
        final String oldWeather;
        final FarmInstanceRegistry farms;
        final UUID owner = UUID.randomUUID();
        final FarmInstance farm;
        BuildingWorldData data;
        final UUID id;

        Fixture(GameTestHelper h) {
            level = h.getLevel(); oldWeather = WeatherManager.getCurrentWeather(level);
            clock.setCurrentYear(1); clock.setCurrentSeason(0); clock.setCurrentDay(11); WeatherManager.setWeather(level, "Sun");
            farms = FarmInstanceRegistry.get(level.getServer()); farm = farms.createFarm(owner, "Recovery", "Recovery", FarmType.STANDARD); farm.markInitialized();
            data = BuildingWorldData.get(level.getServer());
            var family = PrefabDefinitions.get(PrefabDefinitions.COOP); var tier = family.tier(1);
            var anchor = h.absolutePos(new BlockPos(16, 3, 16)); var rotation = PrefabDefinitions.rotation(Direction.SOUTH);
            var manager = PrefabDefinitions.world(tier.manager(), tier.anchor(), anchor, rotation);
            var claim = PrefabDefinitions.transform(family.reservation(), anchor, rotation);
            BuildingProtection.transfer(() -> {
                for (var pos : BlockPos.betweenClosed(claim.min(), claim.maxInclusive())) {
                    level.removeBlockEntity(pos);
                    level.setBlock(pos, pos.getY() <= anchor.getY() ? Blocks.STONE.defaultBlockState() : Blocks.AIR.defaultBlockState(), 18);
                }
            });
            var record = BuildingRecord.waiting(farm.getInstanceId(), farm.getSlotIndex(), PrefabDefinitions.COOP, BuildingRecord.Mode.PREFAB,
                    level.dimension().location(), anchor, manager, Direction.SOUTH, claim); id = record.id();
            var permit = UUID.randomUUID(); data.recordPurchase(permit, farm.getInstanceId(), true, record.family());
            h.assertTrue(data.beginPrefab(record, permit, 1) == BuildingWorldData.Result.SUCCESS, "Could not create the construction fixture");
            BuildingPlacementService.scaffold(level, data.find(id)); data.markScaffold(id);
            data.constructionDay(2, true); data.constructionDay(3, true); data.constructionDay(4, true);
            BuildingPlacementService.finish(level, data.find(id));
            h.assertTrue(data.find(id).phase() == BuildingRecord.Phase.READY, "Initial construction did not finish");
        }

        void beginUpgrade() {
            var record = data.find(id);
            if (data.beginUpgrade(id, record.revision(), 11) != BuildingWorldData.Result.SUCCESS) throw new IllegalStateException("Could not begin upgrade");
            BuildingLifecycleService.upgradeScaffold(level, data.find(id));
        }

        void assertCompleted(GameTestHelper h) {
            h.assertTrue(data.find(id).phase() == BuildingRecord.Phase.READY && data.find(id).tier() == 2,
                    "Upgrade is stuck at " + data.find(id).phase() + ", order=" + data.order(id));
            h.assertTrue(data.order(id) == null && !data.hasActiveConstruction(farm.getInstanceId()), "Completed upgrade still occupies Robin");
        }

        @Override public void close() {
            RisingConstruction.clear(level, id);
            var record = data.find(id);
            if (record != null) level.getEntitiesOfClass(RobinConstructionEntity.class, BuildingPlacementService.aabb(record.claim()), worker -> id.equals(worker.buildingId())).forEach(RobinConstructionEntity::discard);
            farms.deleteFarm(owner);
            clock.setCurrentYear(oldYear); clock.setCurrentSeason(oldSeason); clock.setCurrentDay(oldDay); WeatherManager.setWeather(level, oldWeather);
        }
    }
}
