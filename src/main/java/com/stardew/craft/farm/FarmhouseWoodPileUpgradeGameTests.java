package com.stardew.craft.farm;

import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.mining.StructureLoader;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.core.Direction;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The starter wood pile in the future west wall becomes wall on the first upgrade, lit or turned. */
@GameTestHolder("stardewcraft_farmhouse_exterior")
@PrefixGameTestTemplate(false)
public final class FarmhouseWoodPileUpgradeGameTests {
    @GameTest(batch = "wood_pile_upgrade", timeoutTicks = 1800, templateNamespace = "stardewcraft_farmhouse_exterior", template = "empty")
    public static void litOrTurnedWoodPileBecomesTheStageOneWall(GameTestHelper h) {
        var level = h.getLevel().getServer().getLevel(ModDimensions.STARDEW_VALLEY);
        var registry = FarmInstanceRegistry.get(level.getServer());
        var owner = UUID.randomUUID();
        var farm = registry.createFarm(owner, "Wood pile test", "Wood pile", FarmType.STANDARD);
        var chunks = java.util.Set.copyOf(FarmhouseExterior.siteChunks(farm));
        FarmhouseRenovation.prepareSite(level, chunks);
        h.startSequence().thenWaitUntil(() -> h.assertTrue(FarmhouseRenovation.prepareSite(level, chunks),
                "Wait for the exterior site")).thenExecute(() -> {
            h.assertTrue(StructureLoader.loadAndPlaceFarmSchematicWithResult(level,
                    farm.getFarmLayout().schematic(), farm.getOrigin()), "Load the generated farm");
            farm.markInitialized();
            var door = FarmhousePlans.frontDoor(farm);
            var shed = door.offset(-12, 1, -7);
            var stock = level.getBlockState(shed);
            h.assertTrue(stock.is(Blocks.CAMPFIRE), "The starter wood pile is a campfire, found " + stock);
            com.stardew.craft.building.runtime.BuildingProtection.internal(() -> level.setBlockAndUpdate(shed,
                    stock.setValue(CampfireBlock.LIT, true).setValue(CampfireBlock.FACING, Direction.EAST)));
            h.assertTrue(FarmhouseExterior.update(level, farm, 0, 1, true), "Install stage one");
            h.assertTrue(level.getBlockState(shed).is(Blocks.SPRUCE_LOG),
                    "A lit or turned wood pile stayed in the stage-one wall: " + level.getBlockState(shed));
            // A pile an older pass left behind: taking it out puts the wall back.
            com.stardew.craft.building.runtime.BuildingProtection.internal(() -> level.setBlockAndUpdate(shed, stock));
            FarmhouseUpgrades.get(level.getServer()).recordExteriorForTest(farm.getInstanceId(), 1);
            level.destroyBlock(shed, true);
            h.assertTrue(level.getBlockState(shed).is(Blocks.SPRUCE_LOG),
                    "Breaking a stray wood pile left a hole: " + level.getBlockState(shed));
        }).thenExecute(() -> registry.deleteFarm(owner)).thenSucceed();
    }
}
