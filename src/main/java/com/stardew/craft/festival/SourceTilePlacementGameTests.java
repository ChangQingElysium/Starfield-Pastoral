package com.stardew.craft.festival;

import com.google.gson.JsonParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceProvider;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.block.mine.MineRailBlock;
import net.minecraft.world.level.block.BaseRailBlock;
import net.minecraft.core.Direction;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;

@GameTestHolder("stardewcraft_source_tiles")
@PrefixGameTestTemplate(false)
public final class SourceTilePlacementGameTests {
    @GameTest(template = "ring_utilities")
    public static void squidPrizeBoothHasCompleteSignsAndClearCounter(GameTestHelper h) {
        var definition = FestivalMapOverlayRegistry.get("Beach-SquidFest").orElseThrow();
        var map = SchematicSnapshot.loadFestival(definition, 1, h.getLevel().getServer().getResourceManager());
        int signs = 0;
        for (int x = 0; x < map.width(); x++) for (int z = 0; z < map.length(); z++) {
            h.assertTrue(map.block(x, 0, z).is(Blocks.STRUCTURE_VOID), "Booth overwrites the pregen shoreline");
            var state = map.block(x, 1, z);
            if (!state.is(ModBlocks.SQUID_FEST_REQUIREMENT_POSTER.get())
                    && !state.is(ModBlocks.SQUID_FEST_PROMO_POSTER.get())) continue;
            if (state.getValue(MapDecorStaticBlock.PART) != MapDecorStaticBlock.Part.MAIN) continue;
            var main = new BlockPos(x, 1, z);
            var decor = (MapDecorStaticBlock) state.getBlock();
            h.assertTrue(map.blockEntity(x, 1, z) != null, "Poster has no renderer block entity");
            for (var pos : decor.placementPositions(main, state.getValue(MapDecorStaticBlock.FACING))) {
                if (!pos.equals(main)) h.assertTrue(map.block(pos.getX(), pos.getY(), pos.getZ())
                        .equals(state.setValue(MapDecorStaticBlock.PART, MapDecorStaticBlock.Part.EXTENSION)),
                        "Missing squid festival poster part at " + pos.offset(definition.origin()));
            }
            signs++;
        }
        h.assertTrue(signs == 2, "Expected both the target board and event poster");
        for (var world : new BlockPos[]{new BlockPos(30, 61, 121), new BlockPos(48, 60, 124)}) {
            var local = world.subtract(definition.origin());
            var lamp = map.block(local.getX(), local.getY(), local.getZ());
            h.assertTrue(lamp.is(Blocks.LIGHT) && lamp.getLightEmission() == 13, "Missing shoreline light at " + world);
        }
        var west = FishingFestivalBooths.SQUID.westEnd().subtract(definition.origin());
        for (int i = 0; i < 4; i++) {
            int x = west.getX() + i;
            h.assertTrue(map.block(x, west.getY(), west.getZ()).is(ModBlocks.BIRCH_TABLE.get()),
                    "Missing counter section");
            for (int y = west.getY(); y <= west.getY() + 1; y++) {
                for (int z : new int[]{west.getZ() - 1, west.getZ() + 1}) {
                    var cell = map.block(x, y, z);
                    // A post or tabletop detail may share the cell edge. Test the player's width.
                    var shape = cell.getCollisionShape(h.getLevel(), h.absolutePos(BlockPos.ZERO));
                    h.assertTrue(shape.toAabbs().stream().noneMatch(box -> box.intersects(
                            new net.minecraft.world.phys.AABB(.2, 0, .2, .8, 1, .8))), "Blocked counter at " + x + "," + y + "," + z);
                }
            }
        }
        h.succeed();
    }

    @GameTest(template = "ring_utilities")
    public static void spiritEveKeepsBoundaryAndShortcut(GameTestHelper h) {
        var definition = FestivalMapOverlayRegistry.get("Town-Halloween").orElseThrow();
        var resources = h.getLevel().getServer().getResourceManager();
        for (int year = 1; year <= 2; year++) {
            var map = SchematicSnapshot.loadFestival(definition, year, resources);
            var hidden = (year == 1 ? new BlockPos(23, 66, -47) : new BlockPos(10, 66, -62))
                    .subtract(definition.origin());
            var leaves = map.block(hidden.getX(), hidden.getY(), hidden.getZ());
            h.assertTrue(leaves.is(ModBlocks.OAK_LEAVES_QUESTION.get())
                            && leaves.getCollisionShape(h.getLevel(), h.absolutePos(BlockPos.ZERO)).isEmpty(),
                    "The designed hidden passage must remain passable");

            var track = SpiritEveMinecartShortcut.track(year);
            assertStraightRails(h, map, track.boarding().subtract(definition.origin()),
                    track.intoTunnel(), track.boardingRailCount());
            var exit = track.exit().subtract(definition.origin());
            assertStraightRails(h, map, exit, track.outOfTunnel(), 3);
            var mouth = exit.relative(track.outOfTunnel().getOpposite());
            h.assertTrue(map.block(mouth.getX(), mouth.getY(), mouth.getZ()).is(Blocks.BLACK_CONCRETE)
                            && map.block(mouth.getX(), mouth.getY() + 1, mouth.getZ()).is(Blocks.BLACK_CONCRETE),
                    "The new exit rails must lead out of the marked tunnel");
            var newHedge = (year == 1 ? new BlockPos(-25, 64, -11) : new BlockPos(-26, 64, -5))
                    .subtract(definition.origin());
            for (int dy = 0; dy < 5; dy++) {
                var hedge = map.block(newHedge.getX(), newHedge.getY() + dy, newHedge.getZ());
                h.assertTrue(hedge.is(ModBlocks.OAK_LEAVES.get())
                                && !hedge.getCollisionShape(h.getLevel(), h.absolutePos(BlockPos.ZERO)).isEmpty(),
                        "The edited west perimeter must be five solid hedge blocks high");
            }
            var floatingTree = (year == 1 ? new BlockPos(18, 72, -27) : new BlockPos(39, 72, -36))
                    .subtract(definition.origin());
            h.assertTrue(map.block(floatingTree.getX(), floatingTree.getY(), floatingTree.getZ()).isAir(),
                    "The overlay must clear the detached town tree");
            var plaque = (year == 1 ? new BlockPos(-3, 64, -11) : new BlockPos(-4, 64, -10))
                    .subtract(definition.origin());
            h.assertTrue(map.block(plaque.getX(), plaque.getY(), plaque.getZ()).isAir(),
                    "The obsolete text marker must not cover the painted sign");

            h.assertTrue(SpiritEveFestivalService.isInsideVenue(new Vec3(-38.5, 64, -8.5), year)
                    && SpiritEveFestivalService.isInsideVenue(Vec3.atBottomCenterOf(track.dismount()), year)
                    && SpiritEveFestivalService.isInsideVenue(Vec3.atBottomCenterOf(track.boarding()), year),
                    "The west entrance and both ends of the cart must be inside the venue");
            h.assertFalse(SpiritEveFestivalService.isInsideVenue(new Vec3(-14.5, 69, -29.5), year)
                    || SpiritEveFestivalService.isInsideVenue(new Vec3(-18.5, 68, -28.5), year)
                    || SpiritEveFestivalService.isInsideVenue(new Vec3(33.5, 70, -51.5), year),
                    "The hillside and maze canopy must be outside the playable venue");
            var slope = new BlockPos(-15, 71, -33).subtract(definition.origin());
            h.assertTrue(map.block(slope.getX(), slope.getY(), slope.getZ()).is(ModBlocks.OAK_LEAVES.get()),
                    "The hedge must stand above the pregen terrace");

            for (int y = 0; y < map.height(); y++) for (int z = 0; z < map.length(); z++) for (int x = 0; x < map.width(); x++) {
                var main = map.block(x, y, z);
                if (!(main.getBlock() instanceof MapDecorStaticBlock decor)
                        || main.getValue(MapDecorStaticBlock.PART) != MapDecorStaticBlock.Part.MAIN) continue;
                var anchor = new BlockPos(x, y, z);
                var cells = decor.placementPositions(anchor, main.getValue(MapDecorStaticBlock.FACING));
                for (var part : cells) {
                    if (!part.equals(anchor)) {
                        h.assertTrue(map.block(part.getX(), part.getY(), part.getZ())
                                .equals(decor.displayStateAt(main, part.subtract(anchor))),
                                "Incomplete " + main + " at " + anchor.offset(definition.origin()));
                    }
                }
            }
            int wideBarrels = 0;
            for (int z = 0; z < map.length(); z++) {
                for (int x = 0; x < map.width(); x++) {
                    var barrel = map.block(x, 1, z);
                    if (!barrel.is(ModBlocks.FESTIVAL_BARREL_WIDE.get())) continue;
                    boolean main = barrel.getValue(MapDecorStaticBlock.PART) == MapDecorStaticBlock.Part.MAIN;
                    var offset = barrel.getValue(MapDecorStaticBlock.FACING).getClockWise();
                    if (!main) offset = offset.getOpposite();
                    var other = map.block(x + offset.getStepX(), 1, z + offset.getStepZ());
                    var part = main ? MapDecorStaticBlock.Part.EXTENSION : MapDecorStaticBlock.Part.MAIN;
                    h.assertTrue(other.equals(barrel.setValue(MapDecorStaticBlock.PART, part)), "Incomplete wide barrel");
                    if (main) wideBarrels++;
                }
            }
            h.assertTrue(wideBarrels == (year == 1 ? 3 : 10), "Wrong number of wide barrels");
        }
        h.succeed();
    }

    @GameTest(template = "ring_utilities", timeoutTicks = 120)
    public static void readAllVenueTemplates(GameTestHelper h) throws Exception {
        var resources = h.getLevel().getServer().getResourceManager();
        var ids = BuiltInRegistries.BLOCK.keySet().stream().map(ResourceLocation::toString).sorted().toList();
        // Local map auditors use the registry of the running mod to identify stale references.
        java.nio.file.Files.write(h.getLevel().getServer().getServerDirectory().resolve("source-tile-block-ids.txt"), ids);
        for (var definition : FestivalMapOverlayRegistry.all()) {
            for (int year = 1; year <= 2; year++) {
                var snapshot = SchematicSnapshot.loadFestival(definition, year, resources);
                h.assertTrue(!snapshot.isEmpty(), "Unable to resolve " + definition.festivalSchematicPath(year));
            }
        }
        h.succeed();
    }

    @GameTest(template = "ring_utilities", timeoutTicks = 120)
    public static void sourceObjectsControlActualVenueStates(GameTestHelper h) throws Exception {
        var definition = FestivalMapOverlayRegistry.get("Town-Halloween").orElseThrow();
        var manager = h.getLevel().getServer().getResourceManager();
        var catalog = ResourceLocation.fromNamespaceAndPath("stardewcraft", "source_tiles/catalog.json");
        var resource = manager.getResourceOrThrow(catalog);
        byte[] altered;
        try (var reader = resource.openAsReader()) {
            var json = JsonParser.parseReader(reader).getAsJsonObject();
            json.getAsJsonObject("objects").getAsJsonObject("grave_stone").getAsJsonObject("target")
                    .addProperty("block", "stardewcraft:spirit_eve_tv");
            json.getAsJsonObject("generated_objects").getAsJsonObject("desert_sand_1026").getAsJsonObject("target")
                    .addProperty("state", "minecraft:gold_block");
            altered = json.toString().getBytes(StandardCharsets.UTF_8);
        }
        ResourceProvider override = id -> manager.getResource(id).map(r -> id.equals(catalog)
                ? new Resource(r.source(), () -> new ByteArrayInputStream(altered)) : r);
        var first = SchematicSnapshot.loadFestival(definition, 1, manager);
        var second = SchematicSnapshot.loadFestival(definition, 2, manager);
        var remapped = SchematicSnapshot.loadFestival(definition, 1, override);
        var tv = BuiltInRegistries.BLOCK.get(ResourceLocation.parse("stardewcraft:spirit_eve_tv"));
        var grave = BuiltInRegistries.BLOCK.get(ResourceLocation.parse("stardewcraft:fair_grave_stone"));
        h.assertTrue(first.block(16, 3, 27).is(tv)
                && first.block(16, 3, 27).getValue(HorizontalDirectionalBlock.FACING) == Direction.SOUTH && second.block(16, 3, 27).isAir(), "Wrong annual TV placement");
        int graves = 0;
        for (int y = 0; y < first.height(); y++) for (int z = 0; z < first.length(); z++) for (int x = 0; x < first.width(); x++) {
            var before = first.block(x,y,z);
            var after = remapped.block(x,y,z);
            if (before.is(grave)) {
                h.assertTrue(after.is(tv) && before.getValues().equals(after.getValues()), "Lost mapped state or orientation");
                graves++;
            } else {
                h.assertTrue(before.equals(after), "Changed an unrelated schematic cell");
            }
        }
        h.assertTrue(graves > 0, "The real schematic must contain the bound object");
        var patch = FestivalMapPatch.buildFromRuntimeBase(h.getLevel(), definition, 1);
        var local = new BlockPos(-20,66,-50).subtract(patch.origin());
        h.assertTrue(patch.entries().stream().anyMatch(e -> e.relativePos().equals(local) && e.festivalState().is(tv)),
                "The venue patch must contain the mapped TV");
        var desert = FestivalMapOverlayRegistry.get("DesertFestival").orElseThrow();
        var beforeDesert = SchematicSnapshot.loadFestival(desert, 1, manager);
        var afterDesert = SchematicSnapshot.loadFestival(desert, 1, override);
        var sand = com.stardew.craft.world.mapping.SourceTileMappings.load(manager).resolve("desert_sand_1026", "");
        int sandCells = 0;
        for (int y = 0; y < beforeDesert.height(); y++) for (int z = 0; z < beforeDesert.length(); z++) {
            for (int x = 0; x < beforeDesert.width(); x++) {
                var before = beforeDesert.block(x, y, z);
                var after = afterDesert.block(x, y, z);
                if (before.equals(sand)) {
                    sandCells++;
                    h.assertTrue(after.is(net.minecraft.world.level.block.Blocks.GOLD_BLOCK), "Packed surface was not remapped");
                } else {
                    h.assertTrue(before.equals(after), "Remap changed another function of the packed scenery block");
                }
            }
        }
        h.assertTrue(sandCells > 0, "Expected authored sand cells in the Desert Festival");
        h.succeed();
    }
    private static void assertStraightRails(GameTestHelper h, SchematicSnapshot map, BlockPos start,
                                            Direction direction, int cells) {
        for (int i = 0; i < cells; i++) {
            BlockPos p = start.relative(direction, i);
            var state = map.block(p.getX(), p.getY(), p.getZ());
            h.assertTrue(state.getBlock() instanceof BaseRailBlock rail
                            && MineRailBlock.exits(rail.getRailDirection(state, h.getLevel(),
                                            h.absolutePos(BlockPos.ZERO), null), direction),
                    "Shortcut rails must follow the tunnel axis at " + p);
        }
    }

}
