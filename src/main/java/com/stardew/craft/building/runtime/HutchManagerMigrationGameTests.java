package com.stardew.craft.building.runtime;

import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.farm.FarmInstanceRegistry;
import com.stardew.craft.farm.FarmType;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("stardewcraft_slime_corner")
@PrefixGameTestTemplate(false)
public final class HutchManagerMigrationGameTests {
    @GameTest(template = "flight_room")
    public static void wallCabinetMovesSafelyInEveryOrientation(GameTestHelper h) {
        var level = h.getLevel();
        var data = BuildingWorldData.get(level.getServer());
        var family = UtilityBuildings.SLIME_HUTCH;
        var prefab = PrefabDefinitions.get(family);
        var tier = prefab.tier(1);
        var wall = h.absolutePos(new BlockPos(8, 3, 8));
        for (var facing : Direction.Plane.HORIZONTAL) {
            var rotation = PrefabDefinitions.rotation(facing);
            var anchor = wall.subtract(PrefabDefinitions.rotateCell(new BlockPos(10, 2, 9), rotation));
            var target = PrefabDefinitions.world(tier.manager(), tier.anchor(), anchor, rotation);
            h.assertTrue(target.equals(wall.relative(facing)), "Manager must face the approach");
            var id = UUID.randomUUID();
            var farms = FarmInstanceRegistry.get(level.getServer());
            var owner = UUID.randomUUID();
            var farm = farms.createFarm(owner, "Manager", "Migration", FarmType.STANDARD);
            var home = new BuildingRecord(id, farm.getInstanceId(), farm.getSlotIndex(), family, BuildingRecord.Mode.PREFAB,
                    level.dimension().location(), anchor, wall, facing, PrefabDefinitions.transform(prefab.reservation(), anchor, rotation),
                    BuildingRecord.Phase.READY, 1, BuildingRecord.Residence.VALID, 1, "Fern");
            try {
                var manager = PrefabDefinitions.managerState(family, facing);
                level.setBlock(wall, manager, 2);
                level.setBlock(target, Blocks.BARREL.defaultBlockState(), 2);
                h.assertTrue(data.importCompletedPrefab(id.toString(), home) == BuildingWorldData.Result.SUCCESS, "Cannot register legacy hutch");
                var room = data.reserveHutch(id, anchor.below(100));
                h.assertTrue(!HutchManagerPlacement.migrate(level, data, home)
                        && level.getBlockState(target).is(Blocks.BARREL) && data.find(id).equals(home),
                        "Occupied cabinet site must be preserved");
                h.assertTrue(level.removeBlock(target, false), "Player cannot clear obstruction");
                if (facing.getAxis() == Direction.Axis.X) {
                    BuildingProtection.transfer(() -> {
                        level.setBlock(target.below(), ModBlocks.VIOLET_ASHLAR.get().defaultBlockState(), 2);
                        level.setBlock(target, manager, 2);
                    });
                }
                h.assertTrue(HutchManagerPlacement.migrate(level, data, home), "Cannot resume migration " + facing);
                var moved = data.find(id);
                h.assertTrue(moved.manager().equals(target) && moved.displayName().equals("Fern")
                        && data.hutch(id).equals(room) && !HutchManagerPlacement.legacy(moved)
                        && level.getBlockState(target).equals(manager)
                        && level.getBlockState(wall).is(ModBlocks.VIOLET_ASHLAR.get())
                        && level.getBlockState(target.below()).is(ModBlocks.VIOLET_ASHLAR.get()), "Wrong migrated hutch");
            } finally {
                data.demolish(id);
                farms.deleteFarm(owner);
                level.removeBlock(wall, false);
                level.removeBlock(target, false);
                level.removeBlock(target.below(), false);
            }
        }
        h.succeed();
    }
}
