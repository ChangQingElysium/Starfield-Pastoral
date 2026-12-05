package com.stardew.craft.gametest;

import com.stardew.craft.port.PortItemData;
import com.stardew.craft.port.PortGameTests;
import com.mojang.authlib.GameProfile;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.block.decor.BedDecorBlock;
import com.stardew.craft.block.decor.DesertPrizeFurniture;
import com.stardew.craft.block.decor.FurnitureCatalogueBlock;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.item.catalog.StardewItemCatalog;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import com.stardew.craft.port.PortBlockInteraction;

@GameTestHolder("stardewcraft_player_furniture")
@PrefixGameTestTemplate(false)
public final class PlayerFurnitureGameTests {
    @GameTest(templateNamespace = "stardewcraft_player_furniture", template = "empty")
    public static void bookshelfTrimLeavesAdjacentCellsBuildable(GameTestHelper h) {
        var level = h.getLevel();
        var root = h.absolutePos(new BlockPos(4, 2, 4));
        var player = FakePlayerFactory.getMinecraft(level);
        for (var facing : Direction.Plane.HORIZONTAL) {
            for (var entry : java.util.List.of(ModBlocks.BOOKSHELF_WALL, ModBlocks.BOOKSHELF_TALL_2)) {
                var shelf = (MapDecorStaticBlock) entry.get();
                boolean wall = shelf == ModBlocks.BOOKSHELF_WALL.get();
                var state = shelf.defaultBlockState().setValue(MapDecorStaticBlock.FACING, facing);
                var side = facing.getClockWise();
                var backing = root.relative(facing.getOpposite());
                level.setBlockAndUpdate(backing, Blocks.STONE.defaultBlockState());
                var expected = new java.util.HashSet<BlockPos>();
                for (int y = 0; y < (wall ? 1 : 3); y++) {
                    expected.add(root.above(y));
                    if (!wall) expected.add(root.above(y).relative(side.getOpposite()));
                }
                h.assertTrue(shelf.placementPositions(root, facing).equals(expected), "Shelf reserved the next column: " + facing);
                level.setBlock(root, state, 2);
                h.assertTrue(shelf.placeExtensions(level, root, state), "Shelf did not fit its footprint");
                var bounds = state.getCollisionShape(level, root).bounds().move(root);
                for (var edge : java.util.List.of(root.relative(side), root.relative(side.getOpposite(), wall ? 1 : 2))) {
                    h.assertFalse(bounds.intersects(new AABB(edge)), "Collision projects into a neighboring cell");
                    // Recreate one invisible extra cell from a pre-fix world, then build directly over it.
                    var stale = state.setValue(MapDecorStaticBlock.PART, MapDecorStaticBlock.Part.EXTENSION);
                    level.setBlock(edge, stale, 2 | 16);
                    h.assertTrue(stale.getCollisionShape(level, edge).isEmpty(), "Old trim still blocks walking");
                    var stone = new ItemStack(Blocks.STONE);
                    level.setBlock(edge.below(), Blocks.STONE.defaultBlockState(), 2 | 16);
                    var hit = new BlockHitResult(edge.below().getCenter().add(0,.5,0), Direction.UP, edge.below(), false);
                    var ctx = new net.minecraft.world.item.context.BlockPlaceContext(player, InteractionHand.MAIN_HAND, stone, hit);
                    h.assertTrue(stale.canBeReplaced(ctx), "Old trim still blocks placement");
                    level.setBlockAndUpdate(edge, Blocks.STONE.defaultBlockState());
                    h.assertTrue(expected.stream().allMatch(pos -> level.getBlockState(pos).is(shelf)), "Replacing trim removed the shelf");
                    level.removeBlock(edge, false);
                    level.removeBlock(edge.below(), false);
                }
                level.removeBlock(root, false);
                level.removeBlock(backing, false);
            }
        }
        h.succeed();
    }

    static ItemStack savedBlockStack(GameTestHelper h, net.minecraft.world.level.block.Block block, int count) {
        var old = new net.minecraft.nbt.CompoundTag();
        old.putString("id", BuiltInRegistries.BLOCK.getKey(block).toString());
        old.putByte("Count", (byte) count);
        return com.stardew.craft.port.PortDataResults.getOrThrow(ItemStack.CODEC.parse(net.minecraft.nbt.NbtOps.INSTANCE, old));
    }

    @GameTest(templateNamespace = "stardewcraft_player_furniture", template = "empty")
    public static void oldSeasonalWeedsLoadAsOnePlayerItem(GameTestHelper h) {
        var ops = net.minecraft.nbt.NbtOps.INSTANCE;
        var canonical = new ItemStack(ModItems.WILD_WEEDS.get(), 7);
        PortItemData.set(canonical, com.stardew.craft.port.net.minecraft.core.component.DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal("Garden"));
        for (String season : java.util.List.of("spring", "summer", "fall", "winter")) {
            for (int index = 0; index < (season.equals("winter") ? 1 : 3); index++) {
                var oldId = new net.minecraft.resources.ResourceLocation("stardewcraft", "wild_weeds_" + season + "_" + index);
                var old = (net.minecraft.nbt.CompoundTag) com.stardew.craft.port.PortDataResults.getOrThrow(ItemStack.CODEC.encodeStart(ops, canonical));
                old.putString("id", oldId.toString());
                var loaded = com.stardew.craft.port.PortDataResults.getOrThrow(ItemStack.CODEC.parse(ops, old));
                h.assertTrue(!BuiltInRegistries.ITEM.keySet().contains(oldId) && ItemStack.matches(canonical, loaded)
                        && loaded.getCount() == 7, "Seasonal weed lost its count or name: " + oldId);
            }
        }
        h.assertTrue(ModBlocks.WILD_WEEDS.get().asItem() == ModItems.WILD_WEEDS.get(), "Wrong default weed item");
        h.succeed();
    }

    @GameTest(templateNamespace = "stardewcraft_player_furniture", template = "empty")
    public static void removingOldBearPreservesNewBearInVacatedCells(GameTestHelper h) {
        var level = h.getLevel();
        var bear = (com.stardew.craft.block.decor.LargeBearBlock) ModBlocks.BLUE_BEAR_PLUSHIE.get();
        var oldRoot = h.absolutePos(new BlockPos(7, 2, 7));
        var plain = bear.defaultBlockState();
        for (var facing : Direction.Plane.HORIZONTAL) {
            var adjacent = oldRoot.relative(facing.getClockWise());
            var state = plain.setValue(DesertPrizeFurniture.FACING, facing);
            var compact = state.setValue(DesertPrizeFurniture.CELL, 1);
            level.setBlockAndUpdate(adjacent.below(), Blocks.STONE.defaultBlockState());
            level.setBlockAndUpdate(adjacent.relative(facing.getClockWise()).below(), Blocks.STONE.defaultBlockState());
            level.setBlock(oldRoot, state, 2);
            level.setBlock(adjacent, compact, 2);
            h.assertTrue(bear.placeExtensions(level, adjacent, compact), "Could not install compact bear");
            level.removeBlock(oldRoot, false);
            var cells = bear.placementPositions(adjacent, facing);
            h.assertTrue(cells.size() == 4, "Compact bear footprint " + facing);
            for (var cell : cells) {
                var part = level.getBlockState(cell);
                h.assertTrue(part.is(bear) && adjacent.equals(bear.findMainPos(level, cell, part)),
                        "Removing the old bear deleted or detached a neighboring part " + facing + " " + cell);
            }
            level.removeBlock(adjacent, false);
        }
        h.succeed();
    }

    @GameTest(templateNamespace = "stardewcraft_player_furniture", template = "empty")
    public static void floorPlushWaterLanternAndTableAccessories(GameTestHelper h) {
        var level = h.getLevel();
        var floor = h.absolutePos(new BlockPos(7, 1, 7));
        var player = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "FurnitureFitter"));
        player.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
        player.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(floor.south(4).above()));
        player.setYRot(180);
        var top = new BlockHitResult(floor.getCenter().add(0, .5, 0), Direction.UP, floor, false);
        for (var p : BlockPos.betweenClosed(floor.offset(-3, 0, -3), floor.offset(3, 0, 3)))
            level.setBlockAndUpdate(p, Blocks.STONE.defaultBlockState());
        var bear = new ItemStack(ModItems.BLUE_BEAR_PLUSHIE.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, bear);
        var result = player.gameMode.useItemOn(player, level, bear, InteractionHand.MAIN_HAND, top);
        h.assertTrue(bear.isEmpty() && level.getBlockState(floor.above()).is(ModBlocks.BLUE_BEAR_PLUSHIE.get())
                && level.getBlockState(floor).is(Blocks.STONE), "Floor placement of the blue bear: " + result + ", count=" + bear.getCount() + ", above=" + level.getBlockState(floor.above()) + ", floor=" + level.getBlockState(floor));
        level.removeBlock(floor.above(), false);
        level.setBlockAndUpdate(floor, ModBlocks.OAK_TABLE.get().defaultBlockState());
        var cloths = java.util.List.of(ModItems.PINK_TABLECLOTH, ModItems.SKY_BLUE_TABLECLOTH,
                ModItems.FLORAL_TABLECLOTH, ModItems.BLANK_TABLECLOTH);
        for (int style = 0; style < cloths.size(); style++) {
            var cloth = new ItemStack(cloths.get(style).get());
            player.setItemInHand(InteractionHand.MAIN_HAND, cloth);
            player.gameMode.useItemOn(player, level, cloth, InteractionHand.MAIN_HAND, top);
            var state = level.getBlockState(floor);
            h.assertTrue(cloth.isEmpty() && state.getValue(com.stardew.craft.block.utility.OakTableBlock.HAS_CLOTH)
                    && state.getValue(com.stardew.craft.block.utility.OakTableBlock.CLOTH_STYLE) == style,
                    "Tablecloth did not attach: " + style);
        }
        level.setBlockAndUpdate(floor, Blocks.WATER.defaultBlockState());
        var lantern = new ItemStack(ModItems.WATER_LANTERN.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, lantern);
        player.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(floor.above(2)));
        player.setXRot(90);
        player.gameMode.useItem(player, level, lantern, InteractionHand.MAIN_HAND);
        h.assertTrue(lantern.isEmpty() && level.getBlockState(floor.above()).is(ModBlocks.WATER_LANTERN.get()), "Place lantern on water");
        h.succeed();
    }

    @GameTest(templateNamespace = "stardewcraft_player_furniture", template = "empty")
    public static void chickenDecalFitsFromEveryWallCell(GameTestHelper h) {
        var level = h.getLevel();
        var root = h.absolutePos(new BlockPos(7, 3, 7));
        var player = PortGameTests.makeMockPlayer(h, GameType.SURVIVAL);
        var decal = (DesertPrizeFurniture) ModBlocks.CHICKEN_DECAL.get();
        for (Direction face : Direction.Plane.HORIZONTAL) {
            var cells = decal.placementPositions(root, face);
            h.assertTrue(cells.size() == 6, "The original wall sheet covers three by two cells");
            for (var cell : cells) level.setBlockAndUpdate(cell.relative(face.getOpposite()), Blocks.STONE.defaultBlockState());
            for (var clicked : cells) {
                var wall = clicked.relative(face.getOpposite());
                var stack = new ItemStack(decal, 2);
                player.setItemInHand(InteractionHand.MAIN_HAND, stack);
                var hit = new BlockHitResult(Vec3.atCenterOf(wall), face, wall, false);
                var result = stack.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit));
                h.assertTrue(result.consumesAction() && stack.getCount() == 1, "Failed clicking " + clicked.subtract(root) + " on " + face);
                for (var cell : cells) {
                    var state = level.getBlockState(cell);
                    h.assertTrue(state.is(decal) && state.getValue(DesertPrizeFurniture.FACING) == face
                            && state.getCollisionShape(level, cell).isEmpty(), "Wrong wall cell " + cell);
                }
                level.destroyBlock(clicked, true);
                h.assertTrue(cells.stream().allMatch(level::isEmptyBlock), "Decal fragments left behind");
                var drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(root).inflate(4),
                        entity -> entity.getItem().is(decal.asItem()));
                h.assertTrue(drops.stream().mapToInt(e -> e.getItem().getCount()).sum() == 1, "Expected one recovered decal");
                drops.forEach(ItemEntity::discard);
            }
            for (var cell : cells) level.removeBlock(cell.relative(face.getOpposite()), false);
        }
        h.succeed();
    }

    @GameTest(templateNamespace = "stardewcraft_player_furniture", template = "empty")
    public static void allBedsAcceptSleepAtThePillow(GameTestHelper h) {
        var level = h.getLevel();
        var player = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "BedReviewer"));
        var floor = h.absolutePos(new BlockPos(6, 2, 6));
        var guest = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "BedLaneGuest"));
        player.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(floor.above(4)));
        guest.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(floor.above(5)));
        level.addNewPlayer(player);
        level.addNewPlayer(guest);
        player.setGameMode(GameType.SURVIVAL);
        for (var pos : BlockPos.betweenClosed(floor.offset(-4, 0, -4), floor.offset(4, 0, 4)))
            level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
        long previousTime = level.getDayTime();
        int styles = 0;
        try {
            level.setDayTime(18000);
            level.updateSkyBrightness();
            for (var block : BuiltInRegistries.BLOCK) {
                if (!(block instanceof BedDecorBlock bed)) continue;
                styles++;
                ItemStack stack;
                boolean beachDouble = bed == ModBlocks.MIDNIGHT_BEACH_DOUBLE_BED.get();
                boolean beachBed = beachDouble || bed == ModBlocks.MIDNIGHT_BEACH_BED.get();
                if (beachBed) {
                    stack = TailoringGameTests.desertBarter(h, player, bed.asItem(), ModItems.IRIDIUM_BAR.toStack(beachDouble ? 30 : 15));
                    h.assertTrue(BedDecorBlock.itemColorIndex(stack) == -1 && !FurnitureCatalogueBlock.isListed(stack),
                            "Desert barter must deliver one original-finish bed");
                } else {
                    stack = new ItemStack(bed);
                }
                int previousColor = -1;
                var root = floor.above(1 + bed.placementAnchorYOffset());
                for (var face : Direction.Plane.HORIZONTAL) {
                    guest.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(root.above(5)));
                    player.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(root.above(3)));
                    player.setYRot(face.getOpposite().toYRot());
                    player.setItemInHand(InteractionHand.MAIN_HAND, stack);
                    var floorHit = new BlockHitResult(floor.getCenter(), Direction.UP, floor, false);
                    var place = new net.minecraft.world.item.context.BlockPlaceContext(player, InteractionHand.MAIN_HAND, stack, floorHit);
                    h.assertTrue(((net.minecraft.world.item.BlockItem) stack.getItem()).place(place).consumesAction(),
                            "Failed to place recovered bed " + bed + " facing " + face);
                    var cells = bed.placementPositions(root, face);
                    if (beachBed) {
                        h.assertTrue(cells.stream().filter(cell -> cell.getY() == root.getY()).count() == (beachDouble ? 9 : 6)
                                && bed.isDoubleBed() == beachDouble && bed.sleepYOffset() == 10.25 / 16.0,
                                "Midnight Beach bed footprint or sleeper height changed");
                    }
                    if (bed == ModBlocks.FISHER_DOUBLE_BED.get()) {
                        for (var pillow : java.util.List.of(bed.pillowCell(root, face, false), bed.pillowCell(root, face, true))) {
                            // The high end of the tilted pillow extends beyond local Z=44, past the mattress.
                            var corner = net.minecraft.world.phys.Vec3.atBottomCenterOf(pillow).relative(face.getOpposite(), 4.125 / 16.0);
                            var shape = level.getBlockState(pillow).getCollisionShape(level, pillow);
                            var hit = shape.clip(corner.add(0, 2, 0), corner, pillow);
                            h.assertTrue(hit != null && hit.getLocation().y > pillow.getY() + 12.0 / 16.0,
                                    "Missing collision at the raised tip of the fisher pillow " + face);
                        }
                    }
                    for (var clicked : cells) {
                        var part = level.getBlockState(clicked);
                        h.assertTrue(part.is(bed) && part.getValue(BedDecorBlock.FACING) == face
                                && part.getValue(BedDecorBlock.DYED) == (previousColor >= 0)
                                && (previousColor < 0 || part.getValue(BedDecorBlock.COLOR) == previousColor),
                                "Restored finish or direction differs at " + clicked + " for " + bed);
                        var shape = part.getCollisionShape(level, clicked);
                        h.assertTrue(!shape.isEmpty() && new net.minecraft.world.phys.AABB(0,0,0,1,1,1)
                                .intersect(shape.bounds()).equals(shape.bounds()), "Collision outside bed cell " + bed + " at " + clicked);
                        var pillow = bed.sleepAnchor(level, clicked, part);
                        player.setPos(Vec3.atBottomCenterOf(pillow.above()));
                        PortBlockInteraction.stateUseWithoutItem(part, level, player, new BlockHitResult(Vec3.atCenterOf(clicked), Direction.UP, clicked, false));
                        h.assertTrue(player.isSleeping() && player.getSleepingPos().filter(pillow::equals).isPresent(),
                                "Failed to lie down in " + bed + " facing " + face + " from " + clicked.subtract(root));
                        h.assertTrue(level.getBlockState(pillow).isBed(level, pillow, player), "Engine rejected pillow");
                        player.stopSleeping();
                    }
                    var first = bed.pillowCell(root, face, false);
                    var pillow = bed.pillowCell(root, face, bed.isDoubleBed());
                    var firstHit = new BlockHitResult(first.getCenter(), Direction.UP, first, false);
                    player.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(first.above()));
                    PortBlockInteraction.stateUseWithoutItem(level.getBlockState(first), level, player, firstHit);
                    guest.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(first.above()));
                    PortBlockInteraction.stateUseWithoutItem(level.getBlockState(first), level, guest, firstHit);
                    h.assertTrue(player.getSleepingPos().filter(first::equals).isPresent() && !guest.isSleeping(),
                            "Occupied pillow accepted another player: " + bed + " " + face);
                    if (bed.isDoubleBed()) {
                        guest.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(pillow.above()));
                        var secondHit = new BlockHitResult(pillow.getCenter(), Direction.UP, pillow, false);
                        PortBlockInteraction.stateUseWithoutItem(level.getBlockState(pillow), level, guest, secondHit);
                        h.assertTrue(!first.equals(pillow) && guest.getSleepingPos().filter(pillow::equals).isPresent()
                                && player.getSleepingPos().filter(first::equals).isPresent(),
                                "Free pillow is unavailable: " + bed + " " + face);
                        guest.stopSleeping();
                    }
                    player.stopSleeping();
                    h.assertTrue(!bed.pillowInUse(level, first) && !bed.pillowInUse(level, pillow),
                            "Pillow remained occupied after waking: " + bed);
                    guest.setGameMode(GameType.ADVENTURE);
                    int unauthorizedColor = previousColor == 3 ? 4 : 3;
                    bed.applyColor(guest, pillow, level.getBlockState(pillow), unauthorizedColor);
                    h.assertTrue(cells.stream().noneMatch(cell -> {
                        var state = level.getBlockState(cell);
                        return state.getValue(BedDecorBlock.DYED) && state.getValue(BedDecorBlock.COLOR) == unauthorizedColor;
                    }), "Guest without build permission changed bedding: " + bed);
                    previousColor = face == Direction.EAST ? -1 : face.get2DDataValue() + 1;
                    bed.applyColor(player, pillow, level.getBlockState(pillow), previousColor);
                    // Alternate a real survival break at the root and at the far pillow.
                    var broken = face.getAxis() == Direction.Axis.X ? root : pillow;
                    var tool = level.getBlockState(broken).is(net.minecraft.tags.BlockTags.MINEABLE_WITH_PICKAXE)
                            ? net.minecraft.world.item.Items.DIAMOND_PICKAXE : net.minecraft.world.item.Items.DIAMOND_AXE;
                    player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(tool));
                    player.gameMode.destroyBlock(broken);
                    var drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(root).inflate(4),
                            entity -> entity.getItem().is(bed.asItem()));
                    h.assertTrue(drops.size() == 1 && com.stardew.craft.port.PortJava.getFirst(drops).getItem().getCount() == 1
                            && BedDecorBlock.itemColorIndex(com.stardew.craft.port.PortJava.getFirst(drops).getItem()) == previousColor
                            && cells.stream().allMatch(level::isEmptyBlock), "Broken bed did not pack cleanly: " + bed);
                    stack = com.stardew.craft.port.PortJava.getFirst(drops).getItem().copy();
                    com.stardew.craft.port.PortJava.getFirst(drops).discard();
                }
            }
        } finally {
            player.discard();
            guest.discard();
            level.setDayTime(previousTime);
            level.updateSkyBrightness();
        }
        h.assertTrue(styles >= 10 && ModBlocks.CHILD_BED.get().defaultBlockState().isBed(level, floor, player),
                "Registered beds must include a usable child bed");
        h.succeed();
    }

    @GameTest(templateNamespace = "stardewcraft_player_furniture", template = "empty")
    public static void jojaBedKeepsBothPillowsAndPackedDye(GameTestHelper h) {
        checkCatalogueBed(h, ModBlocks.JOJA_BED.get(), ModBlocks.JOJA_CATALOGUE.get(), 1, 10.4 / 16.0);
    }

    @GameTest(templateNamespace = "stardewcraft_player_furniture", template = "empty")
    public static void wizardBedKeepsBothPillowsAndPackedDye(GameTestHelper h) {
        checkCatalogueBed(h, ModBlocks.WIZARD_BED.get(), ModBlocks.WIZARD_CATALOGUE.get(), 1, 10.15 / 16.0);
    }

    @GameTest(templateNamespace = "stardewcraft_player_furniture", template = "empty")
    public static void junimoBedSleepsTwoUnderTheLeafQuilt(GameTestHelper h) {
        checkCatalogueBed(h, ModBlocks.JUNIMO_BED.get(), ModBlocks.JUNIMO_CATALOGUE.get(), 2, 10.15 / 16.0);
    }

    @GameTest(templateNamespace = "stardewcraft_player_furniture", template = "empty")
    public static void retroBedKeepsItsWovenCoverAndBothSleepPositions(GameTestHelper h) {
        checkCatalogueBed(h, ModBlocks.RETRO_BED.get(), ModBlocks.RETRO_CATALOGUE.get(), 2, 14.0 / 16.0);
    }

    @GameTest(templateNamespace = "stardewcraft_player_furniture", template = "empty", timeoutTicks = 600)
    public static void retroBedInCabinUsesTheSelectedPillow(GameTestHelper h) {
        var server = h.getLevel().getServer();
        var level = server.getLevel(com.stardew.craft.core.ModDimensions.STARDEW_VALLEY);
        var farms = com.stardew.craft.farm.FarmInstanceRegistry.get(server);
        var owner = UUID.randomUUID();
        var resident = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "RetroResident"));
        var farm = farms.createFarm(owner, "CabinOwner", "Retro", com.stardew.craft.farm.FarmType.STANDARD);
        try {
            com.stardew.craft.farm.FarmhouseExteriorGameTests.furnishedLegacyCabin(h, level, farm, resident.getUUID());
            var home = com.stardew.craft.farm.SpouseResidence.ofResident(level, farm, resident.getUUID());
            level.destroyBlock(home.position(20, 1, 2), false);
            var root = home.position(24, 1, 4);
            var bed = ModBlocks.RETRO_BED.get();
            for (var facing : Direction.Plane.HORIZONTAL) {
                var state = bed.defaultBlockState().setValue(BedDecorBlock.FACING, facing);
                level.setBlock(root, state, 2);
                h.assertTrue(bed.placeExtensions(level, root, state), "Cabin bed placement " + facing);
                var across = facing.getClockWise();
                var second = bed.pillowCell(root, facing, true);
                var middle = second.relative(across.getOpposite());
                var hit = middle.getCenter().relative(across, 0.25).relative(facing, 2.25 / 16.0);
                resident.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(middle.above()));
                var click = new net.minecraftforge.event.entity.player.PlayerInteractEvent.RightClickBlock(
                        resident, InteractionHand.MAIN_HAND, middle, new BlockHitResult(hit, Direction.UP, middle, false));
                com.stardew.craft.event.SleepInteractionHandler.onRightClickBed(click);
                var expected = net.minecraft.world.phys.Vec3.atBottomCenterOf(second).relative(across, -7.0 / 16.0)
                        .relative(facing, 2.25 / 16.0).add(0, 14.0 / 16.0, 0);
                h.assertTrue(resident.getSleepingPos().filter(second::equals).isPresent()
                                && resident.position().distanceToSqr(expected) < 0.000001
                                && second.equals(com.stardew.craft.event.SleepInteractionHandler.consumePendingBedPos(resident)),
                        "Valley sleep confirmation selected the wrong pillow " + facing);
                resident.stopSleeping();
                var support = com.stardew.craft.farm.FarmhouseInterior.bedAt(level, home);
                h.assertTrue(support != null && root.equals(support.block())
                                && support.origin().distanceToSqr(expected.relative(facing, 1).add(0, -BedDecorBlock.SLEEP_Y_OFFSET, 0)) < 0.000001,
                        "Spouse sleep pose is offset from the pillow " + facing);
                level.destroyBlock(root, false);
            }
        } finally {
            if (resident.isSleeping()) resident.stopSleeping();
            com.stardew.craft.event.SleepInteractionHandler.consumePendingBedPos(resident);
            farms.deleteFarm(owner);
        }
        h.succeed();
    }

    private static void checkCatalogueBed(GameTestHelper h, BedDecorBlock bed, Block catalogue,
                                          int pillowSeparation, double expectedSleepHeight) {
        var level = h.getLevel();
        var root = h.absolutePos(new BlockPos(7, 2, 7));
        var item = bed.asItem();
        var player = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "BedSleeper"));
        var other = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "BedGuest"));
        var book = root.offset(-3, 0, -3);
        level.setBlockAndUpdate(book.below(), Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(book, catalogue.defaultBlockState());
        player.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(book.above()));
        var stack = new ItemStack(item);
        h.assertTrue(!FurnitureCatalogueBlock.isListed(stack), "Bed belongs to the themed catalogue");
        PortBlockInteraction.stateUseWithoutItem(level.getBlockState(book), level, player, new BlockHitResult(book.getCenter(), Direction.UP, book, false));
        h.assertTrue(FurnitureCatalogueBlock.take(player, item, 1) == 1, "Cannot claim " + bed + " from its catalogue");
        int slot = player.getInventory().findSlotMatchingItem(stack);
        h.assertTrue(slot >= 0, "Catalogue did not deliver the bed");
        stack = player.getInventory().removeItem(slot, 1);
        level.removeBlock(book, false);
        for (var pos : BlockPos.betweenClosed(root.offset(-3,-1,-3), root.offset(3,-1,3)))
            level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
        int color = -1;
        long previousTime = level.getDayTime();
        try {
            level.setDayTime(18000);
            level.updateSkyBrightness();
            for (var facing : Direction.Plane.HORIZONTAL) {
                player.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(root.above(3)));
                player.setYRot(facing.getOpposite().toYRot());
                player.setItemInHand(InteractionHand.MAIN_HAND, stack);
                var ctx = new net.minecraft.world.item.context.BlockPlaceContext(player, InteractionHand.MAIN_HAND,
                        stack, new BlockHitResult(net.minecraft.world.phys.Vec3.atBottomCenterOf(root), Direction.UP, root.below(), false));
                h.assertTrue(((net.minecraft.world.item.BlockItem)item).place(ctx).consumesAction(), "Placement " + facing);
                var main = level.getBlockState(root);
                h.assertTrue(main.getValue(BedDecorBlock.DYED) == (color >= 0)
                        && (color < 0 || bed.currentColor(level, root, main) == color), "Packed color " + facing);
                var first = bed.pillowCell(root, facing, false);
                var second = bed.pillowCell(root, facing, true);
                var across = facing.getClockWise();
                h.assertTrue(first.relative(across, pillowSeparation).equals(second) && first.equals(root.relative(facing.getOpposite(), 2)),
                        "Unexpected pillow spacing above the quilt " + facing);
                var farPost = first.relative(across, 2);
                h.assertTrue(bed.sleepAnchor(level, farPost, level.getBlockState(farPost)).equals(second), "Outer post selects wrong pillow");
                player.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(first.above()));
                other.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(second.above()));
                var leftHit = new BlockHitResult(first.getCenter(), Direction.UP, first, false);
                var rightHit = new BlockHitResult(second.getCenter(), Direction.UP, second, false);
                var expectedLeft = net.minecraft.world.phys.Vec3.atBottomCenterOf(first).add(0, expectedSleepHeight, 0);
                var expectedRight = net.minecraft.world.phys.Vec3.atBottomCenterOf(second).add(0, expectedSleepHeight, 0);
                if (bed == ModBlocks.RETRO_BED.get()) {
                    var middle = first.relative(across);
                    var center = net.minecraft.world.phys.Vec3.atBottomCenterOf(middle).relative(facing, 2.25 / 16.0);
                    var shape = level.getBlockState(middle).getShape(level, middle);
                    var left = center.relative(across, -4.0 / 16.0);
                    var right = center.relative(across, 4.0 / 16.0);
                    leftHit = shape.clip(left.add(0, 2, 0), left, middle);
                    rightHit = shape.clip(right.add(0, 2, 0), right, middle);
                    h.assertTrue(leftHit != null && rightHit != null
                                    && leftHit.getLocation().y - middle.getY() > 12.0 / 16.0
                                    && rightHit.getLocation().y - middle.getY() > 12.0 / 16.0,
                            "Cannot target the inside edges of the two retro pillows " + facing);
                    expectedLeft = expectedLeft.relative(across, 7.0 / 16.0).relative(facing, 2.25 / 16.0);
                    expectedRight = expectedRight.relative(across, -7.0 / 16.0).relative(facing, 2.25 / 16.0);
                }
                PortBlockInteraction.stateUseWithoutItem(level.getBlockState(leftHit.getBlockPos()), level, player, leftHit);
                PortBlockInteraction.stateUseWithoutItem(level.getBlockState(rightHit.getBlockPos()), level, other, rightHit);
                h.assertTrue(player.getSleepingPos().filter(first::equals).isPresent()
                        && other.getSleepingPos().filter(second::equals).isPresent()
                        && player.position().distanceToSqr(expectedLeft) < 0.000001
                        && other.position().distanceToSqr(expectedRight) < 0.000001,
                        "Both sleepers must lie on their chosen pillows " + facing);
                player.stopSleeping();
                other.stopSleeping();
                color += 2;
                bed.applyColor(player, farPost, level.getBlockState(farPost), color);
                for (var cell : bed.placementPositions(root, facing)) {
                    var state = level.getBlockState(cell);
                    h.assertTrue(state.getValue(BedDecorBlock.DYED) && state.getValue(BedDecorBlock.COLOR) == color,
                            "Unsynchronized color at " + cell);
                }
                level.destroyBlock(farPost, true);
                var drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(root).inflate(4), e -> e.getItem().is(item));
                h.assertTrue(drops.size() == 1 && com.stardew.craft.port.PortJava.getFirst(drops).getItem().getCount() == 1
                        && BedDecorBlock.itemColorIndex(com.stardew.craft.port.PortJava.getFirst(drops).getItem()) == color, "Wrong recovered catalogue bed");
                h.assertTrue(bed.placementPositions(root, facing).stream().allMatch(level::isEmptyBlock), "Orphan frame");
                stack = com.stardew.craft.port.PortJava.getFirst(drops).getItem().copy();
                com.stardew.craft.port.PortJava.getFirst(drops).discard();
            }
        } finally {
            level.setDayTime(previousTime);
            level.updateSkyBrightness();
        }
        h.succeed();
    }

    @GameTest(templateNamespace = "stardewcraft_player_furniture", template = "empty")
    public static void catalogueUsesPlayerFurnitureStock(GameTestHelper h) {
        var creative = StardewItemCatalog.visibleItems();
        var ops = net.minecraft.nbt.NbtOps.INSTANCE;
        for (String path : com.stardew.craft.item.LegacyMapFixtureItem.blockPaths()) {
            var id = new net.minecraft.resources.ResourceLocation("stardewcraft", path);
            h.assertTrue(!BuiltInRegistries.ITEM.keySet().contains(id) && BuiltInRegistries.BLOCK.containsKey(id),
                    "Scene block still registers a player item: " + path);
            var old = new net.minecraft.nbt.CompoundTag();
            old.putString("id", id.toString());
            old.putByte("Count", (byte) 3);
            var stack = com.stardew.craft.port.PortDataResults.getOrThrow(ItemStack.CODEC.parse(ops, old));
            h.assertTrue(stack.is(ModItems.LEGACY_MAP_FIXTURE.get()) && stack.getCount() == 3
                    && stack.getHoverName().equals(BuiltInRegistries.BLOCK.get(id).getName())
                    && !creative.contains(stack.getItem()) && !FurnitureCatalogueBlock.isListed(stack), "Lost old stack: " + path);
            var saved = com.stardew.craft.port.PortDataResults.getOrThrow(ItemStack.CODEC.encodeStart(ops, stack));
            h.assertTrue(ItemStack.matches(stack,com.stardew.craft.port.PortDataResults.getOrThrow(ItemStack.CODEC.parse(ops,saved))), "Map stack round trip: " + path);
        }
        for (var asset : com.stardew.craft.gingerisland.GingerIslandAssets.blocks()) {
            var type = com.stardew.craft.gingerisland.GingerIslandAssets.inventoryType(asset.id());
            var block = com.stardew.craft.gingerisland.GingerIslandBlocks.get(asset.id());
            if (type == null) {
                h.assertTrue(block.asItem() == net.minecraft.world.item.Items.AIR, "Scene block mints an item: " + asset.id());
            } else if (type.equals("hidden")) {
                h.assertTrue(!creative.contains(block.asItem()), "Compatibility item exposed: " + asset.id());
            } else {
                h.assertTrue(creative.contains(block.asItem()) && StardewItemCatalog.typeKey(block.asItem()).equals("stardewcraft.type." + type),
                        "Island item in wrong player category: " + asset.id());
            }
        }
        h.assertTrue(FurnitureCatalogueBlock.isListed(new ItemStack(ModItems.BED_1.get()))
                && creative.contains(ModItems.CHICKEN_DECAL.get())
                && !FurnitureCatalogueBlock.isListed(new ItemStack(ModItems.CHICKEN_DECAL.get())), "Catalogue or prize stock");
        h.succeed();
    }
}
