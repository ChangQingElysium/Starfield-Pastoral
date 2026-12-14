package com.stardew.craft.gametest;

import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.building.runtime.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.UUID;

/** Targeted regression suite: embedded ground is support, not building contents. */
@GameTestHolder("stardewcraft_prefab_ground")
@PrefixGameTestTemplate(false)
public final class PrefabGroundGameTests {
    @GameTest(templateNamespace = "stardewcraft_buildings", template = "construction_site")
    public static void solidFloorIsAcceptedInEveryRotationAndAirStartsAboveIt(GameTestHelper h) {
        var level = h.getLevel();
        var anchor = h.absolutePos(new BlockPos(20, 1, 20));
        for (var rotation : Rotation.values()) {
            var claim = PrefabDefinitions.transform(new BuildingBounds(BlockPos.ZERO, new BlockPos(3, 4, 4)), anchor, rotation);
            for (var pos : BlockPos.betweenClosed(claim.min(), claim.maxInclusive()))
                level.setBlock(pos, (pos.getY() == anchor.getY() ? ModBlocks.GRASS_BLOCK.get() : Blocks.AIR).defaultBlockState(), 3);
            h.assertTrue(BuildingPlacementService.checkSpace(level, claim) == null, "Embedded grass floor rejected: " + rotation);
            var passableCover = claim.min().above();
            level.setBlock(passableCover, ModBlocks.PASTURE_GRASS.get().defaultBlockState(), 3);
            h.assertTrue(BuildingPlacementService.checkSpace(level, claim) == null,
                    "Passable pasture cover rejected: " + rotation);
            level.removeBlock(passableCover, false);
            var obstacle = claim.min().above();
            level.setBlock(obstacle, Blocks.STONE.defaultBlockState(), 3);
            var secondObstacle = obstacle.east();
            level.setBlock(secondObstacle, Blocks.OAK_LOG.defaultBlockState(), 3);
            var issue = BuildingPlacementService.checkSpace(level, claim);
            h.assertTrue(issue != null && issue.issue().equals("air") && issue.pos().equals(obstacle)
                            && issue.positions().contains(obstacle) && issue.positions().contains(secondObstacle),
                    "Above-ground obstructions were not all located");
            level.removeBlock(obstacle, false);
            level.removeBlock(secondObstacle, false);
            level.removeBlock(claim.min(), false);
            issue = BuildingPlacementService.checkSpace(level, claim);
            h.assertTrue(issue != null && issue.issue().equals("ground"), "Missing support accepted");
        }
        h.succeed();
    }

    @GameTest(templateNamespace = "stardewcraft_buildings", template = "empty")
    public static void onlyBottomSoilIsOmittedIncludingBuildingGrassVariants(GameTestHelper h) {
        var authored = new java.util.ArrayList<PrefabDefinitions.Cell>();
        var soils = List.of(Blocks.GRASS_BLOCK, Blocks.DIRT, ModBlocks.GRASS_BLOCK.get(),
                ModBlocks.DARK_GRASS_BLOCK.get(), ModBlocks.DIRT.get());
        for (int i = 0; i < soils.size(); i++) {
            authored.add(new PrefabDefinitions.Cell(new BlockPos(i, 0, 0), soils.get(i).defaultBlockState(), null));
            authored.add(new PrefabDefinitions.Cell(new BlockPos(i, 1, 0), soils.get(i).defaultBlockState(), null));
        }
        authored.add(new PrefabDefinitions.Cell(new BlockPos(0, 0, 1), Blocks.OAK_PLANKS.defaultBlockState(), null));
        authored.add(new PrefabDefinitions.Cell(new BlockPos(1, 0, 1), Blocks.STONE_BRICKS.defaultBlockState(), null));
        var template = new PrefabDefinitions.Template(new BlockPos(5, 2, 2), authored);
        h.assertTrue(template.retainedGround().size() == 5 && template.cells().size() == 7, "Soil filtering removed floors or upper blocks");
        h.assertTrue(template.cells().stream().filter(c -> c.pos().getY() == 0).allMatch(c -> c.state().is(Blocks.OAK_PLANKS) || c.state().is(Blocks.STONE_BRICKS)), "Bottom soil remained in projection");
        h.succeed();
    }

    @GameTest(templateNamespace = "stardewcraft_buildings", template = "construction_site")
    public static void shippedTemplatesPreviewAndMoveLeaveTerrainBehind(GameTestHelper h) {
        var level = h.getLevel();
        var anchor = h.absolutePos(new BlockPos(18, 1, 22));
        for (var familyId : List.of(PrefabDefinitions.COOP, PrefabDefinitions.BARN)) {
            PrefabDefinitions.validateAssets(level,familyId);
            var family = PrefabDefinitions.get(familyId);
            for (var tier : family.tiers()) {
                var template = PrefabDefinitions.template(level, tier);
                h.assertTrue(!template.retainedGround().isEmpty(), "Expected authored bottom terrain: " + tier.structure());
                var preview = PrefabDefinitions.previewTag(level, familyId, tier.level());
                for (var raw : preview.getList("Blocks", 10)) {
                    int[] xyz = ((CompoundTag) raw).getIntArray("Pos");
                    h.assertTrue(!template.retainedGround().contains(new BlockPos(xyz[0], xyz[1], xyz[2])), "Preview renders omitted terrain");
                }
                var record = new BuildingRecord(UUID.randomUUID(), UUID.randomUUID(), 0, familyId, BuildingRecord.Mode.PREFAB,
                        level.dimension().location(), anchor, PrefabDefinitions.world(tier.manager(), tier.anchor(), anchor, Rotation.NONE),
                        Direction.SOUTH, PrefabDefinitions.transform(family.reservation(), anchor, Rotation.NONE),
                        BuildingRecord.Phase.READY, tier.level(), BuildingRecord.Residence.VALID, 0, "Ground test");
                var nativeCells = BuildingTransfer.nativeCells(level, record, tier.level());
                var terrain = PrefabDefinitions.retainedGround(level, record);
                for (var pos : terrain) level.setBlock(pos, Blocks.STONE.defaultBlockState(), 3);
                var source = BuildingTransfer.sourcePositions(level, record);
                h.assertTrue(terrain.stream().noneMatch(nativeCells::containsKey), "Retained terrain counted as native structure");
                h.assertTrue(terrain.stream().noneMatch(source::contains), "Move would remove existing terrain");
            }
        }
        h.succeed();
    }

    @GameTest(templateNamespace = "stardewcraft_buildings", template = "empty", timeoutTicks = 600)
    public static void repairSelectedLegacyBarnAndCoopPits(GameTestHelper h) throws Exception {
        var server = h.getLevel().getServer();
        var level = server.getLevel(com.stardew.craft.core.ModDimensions.STARDEW_VALLEY);
        var farms = com.stardew.craft.farm.FarmInstanceRegistry.get(server);
        var owner = UUID.randomUUID();
        var farm = farms.createFarm(owner, "Ground", "Ground", com.stardew.craft.farm.FarmType.STANDARD);
        try {
            h.assertTrue(com.stardew.craft.mining.StructureLoader.loadAndPlaceFarmSchematicWithResult(
                    level, farm.getFarmLayout().schematic(), farm.getOrigin()), "Load actual farm terrain");
            farm.markInitialized();
            var player = net.neoforged.neoforge.common.util.FakePlayerFactory.get(level, new com.mojang.authlib.GameProfile(owner, "Ground"));
            var barn = dig(level, farm.getOrigin().offset(143, 24, 110), PrefabDefinitions.BARN, 2, Rotation.NONE);
            var coop = dig(level, farm.getOrigin().offset(190, 24, 114), PrefabDefinitions.COOP, 3, Rotation.CLOCKWISE_90);
            h.assertTrue(barn.size() == 197 && coop.size() == 91, "Unexpected old floor outlines");
            var first = barn.keySet().stream().min(BlockPos::compareTo).orElseThrow();
            var inside = first.offset(4, 0, 4);
            var separate = first.west(4);
            level.setBlock(separate, Blocks.AIR.defaultBlockState(), 18);
            level.setBlock(inside, Blocks.CHEST.defaultBlockState(), 18);
            h.assertTrue(BuildingGroundRepair.repair(player, first) == 0 && level.isEmptyBlock(first)
                    && level.getBlockState(inside).is(Blocks.CHEST), "Changed an obstructed site");
            level.setBlock(inside, Blocks.AIR.defaultBlockState(), 18);
            player.moveTo(first.getX() + .5, first.getY() + 1, first.getZ() - .5, 0, 0);
            player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES,
                    net.minecraft.world.phys.Vec3.atBottomCenterOf(first));
            var hit = player.pick(8, 1, false);
            h.assertTrue(hit instanceof net.minecraft.world.phys.BlockHitResult block
                    && block.getBlockPos().equals(first.below()) && block.getDirection() == Direction.UP,
                    "Test view missed the bottom of the pit: " + hit.getLocation() + " expected " + first.below());
            int restored = server.getCommands().getDispatcher().execute("stardew repairground", player.createCommandSourceStack());
            h.assertTrue(restored == barn.size() && barn.entrySet().stream().allMatch(e -> level.getBlockState(e.getKey()) == e.getValue()),
                    "Command failed to restore original barn soil variants: " + restored);
            h.assertTrue(coop.keySet().stream().allMatch(level::isEmptyBlock) && level.isEmptyBlock(separate),
                    "Repair touched another pit");
            h.assertTrue(BuildingGroundRepair.repair(player, first) == 0 && BuildingGroundRepair.repair(player, separate) == 0,
                    "Repeated repair or unrelated excavation accepted");
            h.assertTrue(BuildingGroundRepair.repair(player, coop.keySet().iterator().next()) == coop.size()
                    && coop.entrySet().stream().allMatch(e -> level.getBlockState(e.getKey()) == e.getValue()),
                    "Rotated coop terrain mismatch");
        } finally {
            farms.deleteFarm(owner);
        }
        h.succeed();
    }

    private static java.util.Map<BlockPos, net.minecraft.world.level.block.state.BlockState> dig(
            net.minecraft.server.level.ServerLevel level, BlockPos anchor, net.minecraft.resources.ResourceLocation family,
            int number, Rotation rotation) {
        var tier = PrefabDefinitions.get(family).tier(number);
        var original = new java.util.HashMap<BlockPos, net.minecraft.world.level.block.state.BlockState>();
        for (var cell : PrefabDefinitions.template(level, tier).cells()) {
            if (cell.pos().getY() != 0 || cell.state().isAir()) continue;
            var pos = PrefabDefinitions.world(cell.pos(), tier.anchor(), anchor, rotation);
            original.put(pos, level.getBlockState(pos));
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 18);
        }
        return original;
    }
}
