package com.stardew.craft.festival;

import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.floor.SurfaceFloorData;
import com.stardew.craft.floor.SurfaceFloorType;
import com.stardew.craft.block.decor.MapDecorStaticBlock;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import com.stardew.craft.blockentity.PortalTriggerBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.List;

@GameTestHolder("stardewcraft_festival_dialogue")
@PrefixGameTestTemplate(false)
public final class FestivalOverlayRecoveryGameTests {
    private FestivalOverlayRecoveryGameTests() {}

    @GameTest(templateNamespace = "stardewcraft_festival_dialogue", template = "ring_utilities")
    public static void winterStarCarpetsBelongToTheirSupports(GameTestHelper h) {
        var definition = FestivalMapOverlayRegistry.get("Town-Christmas").orElseThrow();
        var rug = SurfaceFloorType.WINTER_STAR_WOVEN_RUG;
        for (int year : List.of(1, 2)) {
            var map = SchematicSnapshot.load(definition.festivalSchematicPath(year));
            var variants = new java.util.HashSet<Integer>();
            int panels = 0;
            int furnished = 0;
            for (int z = 0; z < map.length(); z++) for (int x = 0; x < map.width(); x++) {
                for (int y = 0; y < map.height(); y++) {
                    h.assertFalse(WinterStarSceneryBlock.isRetiredCarpet(map.block(x,y,z)), "Carpet occupies a block");
                    var cover = map.floor(x,y,z);
                    if (cover == null || cover.type() != rug) continue;
                    panels++;
                    variants.add(cover.variant());
                    h.assertTrue(map.block(x,y,z).is(Blocks.STRUCTURE_VOID), "Rug replaces existing paving");
                    if (!map.block(x,y+1,z).is(Blocks.STRUCTURE_VOID) && !map.block(x,y+1,z).isAir()) furnished++;
                }
            }
            h.assertTrue(panels == (year == 1 ? 131 : 117) && furnished > 0, "Incomplete furnished rug layout in year " + year);
            for (int variant : variants) h.assertTrue(rug.atlasIndex(0,0,variant) == variant, "Wrong woven panel");
        }
        // An interrupted older venue must restore only the block replacements it actually applied.
        var floorBlock = ModBlocks.WINTER_STAR_SCENERY.get().defaultBlockState().setValue(WinterStarSceneryBlock.PART,87);
        var old = new FestivalMapOverlayState("Town-Christmas");
        old.begin("winter25", 1, 3, 25, FestivalMapOverlayPhase.APPLYING);
        old.setRuntimePatch(new FestivalMapPatch("Town-Christmas",BlockPos.ZERO,1,1,1,List.of(
                new FestivalMapPatchEntry(BlockPos.ZERO,Blocks.AIR.defaultBlockState(),floorBlock,null,null))));
        var reload = FestivalMapOverlayState.load(old.save());
        h.assertTrue(reload.phase() == FestivalMapOverlayPhase.RESTORING && reload.entryLimit(1) == 0
                && FestivalMapOverlayState.load(reload.save()).takeWinterCarpetRefresh(), "Lost old visit recovery");
        h.succeed();
    }

    @GameTest(templateNamespace = "stardewcraft_festival_dialogue", template = "ring_utilities")
    public static void annualQuiltLeavesTheCornerAndFurnitureFree(GameTestHelper h) {
        var definition = FestivalMapOverlayRegistry.get("Town-EggFestival").orElseThrow();
        var northwest = new BlockPos(-1, 63, 1).subtract(definition.origin());
        var quilt = SurfaceFloorType.EGG_FESTIVAL_QUILT;
        for (int year : List.of(1, 2)) {
            var map = SchematicSnapshot.load(definition.festivalSchematicPath(year));
            var crc = new java.util.zip.CRC32();
            for (int z = 0; z < 11; z++) for (int x = 0; x < 14; x++) {
                var p = northwest.offset(x, 0, z);
                var floor = map.floor(p.getX(), p.getY(), p.getZ());
                if (x == 0 && z == 0) {
                    h.assertTrue(floor == null, "Northwest corner leaves the town lamp clear");
                    crc.update(255);
                } else {
                    h.assertTrue(floor != null && floor.type() == quilt && map.block(p.getX(), p.getY(), p.getZ())
                            .is(Blocks.STRUCTURE_VOID), "Quilt must keep the existing paving at " + p);
                    crc.update(floor.variant());
                }
            }
            // Row-major indices from the original festival Back layer.
            h.assertTrue(crc.getValue() == (year == 1 ? 26706562L : 946536096L), "Wrong annual patchwork");
        }
        h.assertTrue(!quilt.hasItem() && quilt.atlasCells() == 204 && quilt.atlasIndex(255, 0, 15) == 203
                && quilt.atlasIndex(0, 0, -1) == 0 && quilt.atlasIndex(255, 3, -1) == 187,
                "Annual panels and freely connected edges must use their respective atlas cells");
        var level = h.getLevel();
        var p = h.absolutePos(new BlockPos(1, 1, 1));
        var stone = Blocks.STONE_BRICKS.defaultBlockState();
        level.setBlockAndUpdate(p, stone);
        level.setBlockAndUpdate(p.above(), ModBlocks.BIRCH_TABLE.get().defaultBlockState());
        var table = level.getBlockState(p.above());
        var tableEntity = level.getBlockEntity(p.above());
        var floors = SurfaceFloorData.get(level);
        var previous = new SurfaceFloorData.Cover(SurfaceFloorType.STEPPING_STONE_PATH, 13);
        var panel = new SurfaceFloorData.Cover(quilt, 8);
        floors.restore(level, p, previous);
        var patch = new FestivalMapPatch("quilt", p, 1, 1, 1, List.of(
                new FestivalMapPatchEntry(BlockPos.ZERO, stone, stone, null, null, panel)));
        var state = new FestivalMapOverlayState(patch.overlayId());
        state.begin("quilt", 1, 0, 13, FestivalMapOverlayPhase.APPLYING);
        state.setRuntimePatch(patch);
        FestivalMapOverlayManager.applyBatch(level, state, patch, 1);
        h.assertTrue(panel.equals(floors.at(p)) && level.getBlockState(p) == stone, "Failed to overlay solid ground");
        state = FestivalMapOverlayState.load(state.save());
        state.beginRestore();
        FestivalMapOverlayManager.applyBatch(level, state, state.runtimePatch(), 1);
        h.assertTrue(previous.equals(floors.at(p)) && table == level.getBlockState(p.above())
                && tableEntity == level.getBlockEntity(p.above()), "Lost old floor pattern or overlying table");
        floors.remove(level, p, false);
        h.succeed();
    }

    @GameTest(templateNamespace = "stardewcraft_festival_dialogue", template = "ring_utilities")
    public static void temporaryUnsupportedFloorsReturnWithTheirOriginalPattern(GameTestHelper h) {
        var level = h.getLevel();
        var pos = h.absolutePos(new BlockPos(1, 1, 1));
        var floors = SurfaceFloorData.get(level);
        var original = new SurfaceFloorData.Cover(SurfaceFloorType.STEPPING_STONE_PATH, 11);
        var other = new SurfaceFloorData.Cover(SurfaceFloorType.WOOD, 0);
        for (var support : List.of(pos, pos.east(), pos.south())) {
            level.setBlockAndUpdate(support, Blocks.STONE.defaultBlockState());
        }
        floors.restore(level, pos, original);
        floors.restore(level, pos.east(), other);
        floors.restore(level, pos.south(), other);
        var stone = Blocks.STONE.defaultBlockState();
        var patch = new FestivalMapPatch("floor-recovery", pos, 2, 1, 2, List.of(
                new FestivalMapPatchEntry(BlockPos.ZERO, stone, Blocks.AIR.defaultBlockState(), null, null),
                new FestivalMapPatchEntry(BlockPos.ZERO.east(), stone, Blocks.OAK_PLANKS.defaultBlockState(), null, null),
                new FestivalMapPatchEntry(BlockPos.ZERO.south(), stone, Blocks.AIR.defaultBlockState(), null, null)));
        var state = new FestivalMapOverlayState(patch.overlayId());
        state.begin("test-recovery", 2, 0, 13, FestivalMapOverlayPhase.APPLYING);
        state.setRuntimePatch(patch);
        FestivalMapOverlayManager.applyBatch(level, state, patch, 2);
        h.assertTrue(floors.at(pos) == null && other.equals(floors.at(pos.east()))
                && other.equals(floors.at(pos.south())), "Changed a supported or unprocessed surface");
        var drops = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                new net.minecraft.world.phys.AABB(pos).inflate(1), e -> e.getItem().is(original.type().item()));
        h.assertTrue(drops.isEmpty(), "Venue swap spawned a copy of the surface");
        state = FestivalMapOverlayState.load(state.save());
        state.beginRestore();
        FestivalMapOverlayManager.applyBatch(level, state, state.runtimePatch(), 1);
        h.assertTrue(original.equals(floors.at(pos)), "Lost the original floor type or pattern across reload");
        floors.remove(level, pos, false);
        state = FestivalMapOverlayState.load(state.save());
        FestivalMapOverlayManager.applyBatch(level, state, state.runtimePatch(), 2);
        h.assertTrue(floors.at(pos) == null && other.equals(floors.at(pos.south())), "Replayed a restored floor");
        floors.remove(level, pos.east(), false);
        floors.remove(level, pos.south(), false);
        h.succeed();
    }

    @GameTest(templateNamespace = "stardewcraft_festival_dialogue", template = "ring_utilities")
    public static void eggFestivalUsesTheCurrentYearsCounterApproach(GameTestHelper h) {
        var definition = FestivalMapOverlayRegistry.get("Town-EggFestival").orElseThrow();
        var odd = SchematicSnapshot.load(definition.festivalSchematicPath(1));
        var even = SchematicSnapshot.load(definition.festivalSchematicPath(2));
        // Town (23,53) is immediately east of the four-cell counter.
        var passage = new BlockPos(-2, 64, -9).subtract(definition.origin());
        int x = passage.getX(), y = passage.getY(), z = passage.getZ();
        h.assertTrue(odd.block(x, y, z).is(ModBlocks.BARREL.get()) && even.block(x, y, z).is(Blocks.STRUCTURE_VOID),
                "The two years must give different access to the back of the counter");
        for (var venue : List.of(odd, even)) {
            h.assertTrue(venue.block(x + 1, y, z).is(Blocks.STRUCTURE_VOID), "Festival restored the old lamp position");
            h.assertTrue(venue.block(x + 5, y, z).is(Blocks.STRUCTURE_VOID), "Festival replaced the town tree");
            // The festival snapshot used to include the clinic wall one block above its foundation.
            h.assertTrue(venue.block(x + 10, y + 1, z - 5).is(Blocks.STRUCTURE_VOID), "Festival replaced the renovated facade");
        }
        var wide = even.block(x + 7, y, z - 5);
        var end = even.block(x + 7, y, z - 6);
        h.assertTrue(wide.is(ModBlocks.FESTIVAL_BARREL_WIDE.get()) && end.is(wide.getBlock())
                && wide.getValue(MapDecorStaticBlock.FACING) == Direction.WEST
                && end.getValue(MapDecorStaticBlock.PART) == MapDecorStaticBlock.Part.EXTENSION,
                "Wide barrel at east facade must occupy both cells along the wall");
        h.succeed();
    }

    @GameTest(templateNamespace = "stardewcraft_festival_dialogue", template = "ring_utilities")
    public static void bunnyBoardHasAnOpenFaceAndStandingRoom(GameTestHelper h) {
        var level = h.getLevel();
        var base = h.absolutePos(new BlockPos(3, 1, 3));
        var board = (MapDecorStaticBlock) ModBlocks.FESTIVAL_BUNNY_PHOTO_BOARD.get();
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            h.assertTrue(board.placementPositions(base, facing).equals(java.util.Set.of(base, base.above())),
                    "Photo board must occupy one ground cell and one head cell");
            var main = board.defaultBlockState().setValue(MapDecorStaticBlock.FACING, facing);
            var top = main.setValue(MapDecorStaticBlock.PART, MapDecorStaticBlock.Part.EXTENSION);
            int flags = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
            MapDecorStaticBlock.replaceStructureCell(level, base, main, flags);
            MapDecorStaticBlock.replaceStructureCell(level, base.above(), top, flags);
            var eye = net.minecraft.world.phys.Vec3.atBottomCenterOf(base).add(0, 1.62, 0);
            var front = eye.relative(facing, 1.3);
            var back = eye.relative(facing.getOpposite(), .56);
            var cheek = facing.getClockWise();
            var outline = top.getShape(level, base.above());
            h.assertTrue(outline.clip(front, back, base.above()) == null
                    && outline.clip(front.relative(cheek, .25), back.relative(cheek, .25), base.above()) != null,
                    "Eye line should pass through the opening, with a solid cheek on its side");
            var feet = net.minecraft.world.phys.Vec3.atBottomCenterOf(base).relative(facing.getOpposite(), .56);
            h.assertTrue(level.noCollision(new net.minecraft.world.phys.AABB(feet.x - .3, feet.y, feet.z - .3,
                    feet.x + .3, feet.y + 1.8, feet.z + .3)), "Standing room behind board obstructed");
        }
        h.succeed();
    }

    @GameTest(templateNamespace = "stardewcraft_festival_dialogue", template = "ring_utilities")
    public static void restoringPairedBedsDoesNotRemoveTheOtherHalf(GameTestHelper h) {
        var level = h.getLevel();
        var foot = h.absolutePos(new BlockPos(1, 1, 1));
        var head = foot.east();
        int flags = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
        var vanillaFoot = Blocks.WHITE_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.EAST)
                .setValue(BedBlock.PART, BedPart.FOOT);
        var vanillaHead = vanillaFoot.setValue(BedBlock.PART, BedPart.HEAD);
        level.setBlock(foot, vanillaFoot, flags);
        level.setBlock(head, vanillaHead, flags);
        var decorMain = ModBlocks.BED_1.get().defaultBlockState().setValue(MapDecorStaticBlock.FACING, Direction.WEST);
        var decorEnd = decorMain.setValue(MapDecorStaticBlock.PART, MapDecorStaticBlock.Part.EXTENSION);
        var patch = new FestivalMapPatch("bed-recovery", foot, 2, 1, 1, List.of(
                new FestivalMapPatchEntry(BlockPos.ZERO, vanillaFoot, decorMain, null, null),
                new FestivalMapPatchEntry(BlockPos.ZERO.east(), vanillaHead, decorEnd, null, null))).captureBase(level);
        var state = new FestivalMapOverlayState(patch.overlayId());
        state.begin("test-recovery", 1, 0, 13, FestivalMapOverlayPhase.APPLYING);
        state.setRuntimePatch(patch);
        FestivalMapOverlayManager.applyBatch(level, state, patch, 2);
        h.assertTrue(level.getBlockState(head).equals(decorEnd), "Missing festival bed extension");
        state.beginRestore();
        FestivalMapOverlayManager.applyBatch(level, state, patch, 1);
        h.assertTrue(level.getBlockState(foot).equals(vanillaFoot) && level.getBlockState(head).equals(decorEnd),
                "Replacing one part cascaded removal into the other cell");
        state = FestivalMapOverlayState.load(state.save());
        FestivalMapOverlayManager.applyBatch(level, state, state.runtimePatch(), 1);
        h.assertTrue(level.getBlockState(foot).equals(vanillaFoot) && level.getBlockState(head).equals(vanillaHead)
                && level.getBlockEntity(foot) != null && level.getBlockEntity(head) != null,
                "Both oriented bed halves and their block entities must survive restoration");
        h.succeed();
    }

    @GameTest(templateNamespace = "stardewcraft_festival_dialogue", template = "ring_utilities")
    public static void temporaryInteractionsRespectExistingBlocksAndOwners(GameTestHelper h) {
        var level = h.getLevel();
        var pos = h.absolutePos(new BlockPos(1, 1, 1));
        var previous = Blocks.OAK_LOG.defaultBlockState().setValue(
            RotatedPillarBlock.AXIS, Direction.Axis.Z);
        level.setBlockAndUpdate(pos, previous);
        FestivalInteractionBlocks.install(level, pos, "boat", "venue_marker");
        var trigger = (PortalTriggerBlockEntity) level.getBlockEntity(pos);
        var saved = trigger.saveWithFullMetadata();
        level.removeBlockEntity(pos);
        level.setBlockEntity(BlockEntity.loadStatic(
            pos, level.getBlockState(pos), saved));
        FestivalInteractionBlocks.install(level, pos, "other", "unrelated");
        FestivalInteractionBlocks.remove(level, pos, "other");
        h.assertTrue(level.getBlockEntity(pos) instanceof PortalTriggerBlockEntity remaining
            && remaining.getTargetId().equals("boat") && remaining.getMarkerTag().equals("venue_marker"), "Lost first owner");
        FestivalInteractionBlocks.remove(level, pos, "boat");
        h.assertTrue(previous.equals(level.getBlockState(pos)), "Lost original block axis after reload");
        level.setBlockAndUpdate(pos, Blocks.CHEST.defaultBlockState());
        var chest = (ChestBlockEntity) level.getBlockEntity(pos);
        chest.setItem(3, new ItemStack(Items.EMERALD, 4));
        FestivalInteractionBlocks.install(level, pos, "boat", "venue_marker");
        FestivalInteractionBlocks.remove(level, pos, "boat");
        h.assertTrue(level.getBlockEntity(pos) == chest && chest.getItem(3).getCount() == 4, "Replaced inventory");
        h.succeed();
    }

    @GameTest(templateNamespace = "stardewcraft_festival_dialogue", template = "ring_utilities")
    public static void interruptedVenueRestoresOnlyPlacedCellsAfterReload(GameTestHelper h) {
        var level = h.getLevel();
        var origin = h.absolutePos(new BlockPos(1, 1, 1));
        var chunk = new ChunkPos(origin);
        boolean wasForced = level.getForcedChunks().contains(chunk.toLong());
        level.setChunkForced(chunk.x, chunk.z, true);
        try {
            level.setBlockAndUpdate(origin, Blocks.CHEST.defaultBlockState());
            ((ChestBlockEntity) level.getBlockEntity(origin)).setItem(0, new ItemStack(Items.EMERALD, 7));
            level.setBlockAndUpdate(origin.above(), Blocks.AMETHYST_BLOCK.defaultBlockState());
            var entries = List.of(
                new FestivalMapPatchEntry(BlockPos.ZERO, Blocks.STONE.defaultBlockState(), Blocks.GOLD_BLOCK.defaultBlockState(), null, null),
                new FestivalMapPatchEntry(BlockPos.ZERO.above(), Blocks.STONE.defaultBlockState(), Blocks.CHEST.defaultBlockState(), null, null),
                new FestivalMapPatchEntry(BlockPos.ZERO.above(2), Blocks.STONE.defaultBlockState(), Blocks.WHITE_WOOL.defaultBlockState(), null, null)
            );
            var patch = new FestivalMapPatch("test-recovery", origin, 1, 3, 1, entries).captureBase(level);
            var state = new FestivalMapOverlayState(patch.overlayId());
            state.begin("test-recovery", 1, 0, 13, FestivalMapOverlayPhase.APPLYING);
            state.setRuntimePatch(patch);
            FestivalMapOverlayManager.applyBatch(level, state, patch, 2);
            h.assertTrue(state.phase() == FestivalMapOverlayPhase.APPLYING && state.cursor() == 2
                && level.getBlockState(origin).is(Blocks.GOLD_BLOCK)
                && level.getBlockEntity(origin.above()) instanceof ChestBlockEntity, "Partial venue or empty container missing");
            state = FestivalMapOverlayState.load(state.save());
            state.beginRestore();
            level.setBlockAndUpdate(origin.above(2), Blocks.DIAMOND_BLOCK.defaultBlockState());
            FestivalMapOverlayManager.applyBatch(level, state, state.runtimePatch(), 1);
            var chest = (ChestBlockEntity) level.getBlockEntity(origin);
            h.assertTrue(chest != null && chest.getItem(0).is(Items.EMERALD) && chest.getItem(0).getCount() == 7,
                "Original chest and contents did not survive the saved overlay");
            chest.setItem(0, new ItemStack(Items.EMERALD, 5));
            state = FestivalMapOverlayState.load(state.save());
            FestivalMapOverlayManager.applyBatch(level, state, state.runtimePatch(), 2);
            h.assertTrue(state.phase() == FestivalMapOverlayPhase.RESTORED && state.runtimePatch() == null,
                "Restoration did not finish");
            h.assertTrue(((ChestBlockEntity) level.getBlockEntity(origin)).getItem(0).getCount() == 5
                && level.getBlockState(origin.above()).is(Blocks.AMETHYST_BLOCK)
                && level.getBlockState(origin.above(2)).is(Blocks.DIAMOND_BLOCK),
                "Reload replayed a restored cell or overwrote an untouched cell");
            h.assertTrue(level.getForcedChunks().contains(chunk.toLong()), "Venue removed a pre-existing forced chunk");
        } finally {
            if (!wasForced) {
                level.setChunkForced(chunk.x, chunk.z, false);
            }
        }
        h.succeed();
    }
}
