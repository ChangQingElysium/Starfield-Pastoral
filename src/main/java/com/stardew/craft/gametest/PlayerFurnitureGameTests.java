package com.stardew.craft.gametest;

import com.stardew.craft.port.PortItemData;
import com.stardew.craft.port.PortGameTests;
import com.mojang.authlib.GameProfile;
import com.stardew.craft.block.ModBlocks;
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
                var root = floor.above(1 + bed.placementAnchorYOffset());
                for (var face : Direction.Plane.HORIZONTAL) {
                    var state = bed.defaultBlockState().setValue(BedDecorBlock.FACING, face);
                    var cells = bed.placementPositions(root, face);
                    level.setBlockAndUpdate(root, state);
                    h.assertTrue(bed.placeExtensions(level, root, state), "Cannot assemble " + bed);
                    for (var clicked : cells) {
                        var part = level.getBlockState(clicked);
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
                    level.removeBlock(root, false);
                }
            }
        } finally {
            level.setDayTime(previousTime);
            level.updateSkyBrightness();
        }
        h.assertTrue(styles >= 10 && ModBlocks.CHILD_BED.get().defaultBlockState().isBed(level, floor, player),
                "Registered beds must include a usable child bed");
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
