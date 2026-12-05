package com.stardew.craft.gametest;

import com.mojang.authlib.GameProfile;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.decor.DesertPrizeFurniture.Light;
import com.stardew.craft.block.decor.FurnitureCatalogueBlock;
import com.stardew.craft.block.decor.PaintedFireplaceBlock;
import com.stardew.craft.block.utility.UpholsteredChairBlock;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import com.stardew.craft.port.PortBlockInteraction;

import static com.stardew.craft.block.utility.UpholsteredChairBlock.UPHOLSTERY;

@GameTestHolder("stardewcraft_player_furniture")
@PrefixGameTestTemplate(false)
public class JojaFireplaceGameTests {
    @GameTest(templateNamespace = "stardewcraft_player_furniture", template = "empty", timeoutTicks = 300)
    public static void claimAndPlaceJojaFireplace(GameTestHelper h) {
        checkCatalogueHearth(h, (PaintedFireplaceBlock) ModBlocks.JOJA_FIREPLACE.get(), ModBlocks.JOJA_CATALOGUE.get(), 4);
    }

    @GameTest(templateNamespace = "stardewcraft_player_furniture", template = "empty", timeoutTicks = 300)
    public static void claimAndPlaceWizardFireplace(GameTestHelper h) {
        checkCatalogueHearth(h, (PaintedFireplaceBlock) ModBlocks.WIZARD_FIREPLACE.get(), ModBlocks.WIZARD_CATALOGUE.get(), 4);
    }

    @GameTest(templateNamespace = "stardewcraft_player_furniture", template = "empty", timeoutTicks = 300)
    public static void claimAndPlaceJunimoFireplace(GameTestHelper h) {
        checkCatalogueHearth(h, (PaintedFireplaceBlock) ModBlocks.JUNIMO_FIREPLACE.get(), ModBlocks.JUNIMO_CATALOGUE.get(), 3);
    }

    @GameTest(templateNamespace = "stardewcraft_player_furniture", template = "empty", timeoutTicks = 300)
    public static void claimAndPlaceRetroFireplace(GameTestHelper h) {
        checkCatalogueHearth(h, (PaintedFireplaceBlock) ModBlocks.RETRO_FIREPLACE.get(), ModBlocks.RETRO_CATALOGUE.get(), 3);
    }

    private static void checkCatalogueHearth(GameTestHelper h, PaintedFireplaceBlock hearth, Block catalogue, int height) {
        var level = h.getLevel();
        var buyer = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "JojaHearth"));
        buyer.setGameMode(GameType.SURVIVAL);
        var guest = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "JojaGuest"));
        guest.setGameMode(GameType.SURVIVAL);
        var root = h.absolutePos(new BlockPos(3, 1, 3));
        var book = root.west(3);
        level.setBlockAndUpdate(book.below(), Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(book, ModBlocks.FURNITURE_CATALOGUE.get().defaultBlockState());
        buyer.setPos(book.south().getCenter());
        PortBlockInteraction.stateUseWithoutItem(level.getBlockState(book), level, buyer, new BlockHitResult(book.getCenter(), Direction.UP, book, false));
        h.assertTrue(FurnitureCatalogueBlock.take(buyer, hearth.asItem(), 1) == 0, "Ordinary catalogue excludes catalogue-exclusive furniture");
        level.setBlockAndUpdate(book, catalogue.defaultBlockState());
        PortBlockInteraction.stateUseWithoutItem(level.getBlockState(book), level, buyer, new BlockHitResult(book.getCenter(), Direction.UP, book, false));
        h.assertTrue(FurnitureCatalogueBlock.openedItems(buyer).stream().filter(row ->
                row.itemId().equals(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(hearth).toString()) && row.price() == 0).count() == 1, "One free themed listing");
        h.assertTrue(FurnitureCatalogueBlock.take(buyer, hearth.asItem(), 1) == 1, "Claim one fireplace from the catalogue");
        int finish = 0;
        var floor = root.below();
        var hit = new BlockHitResult(floor.getCenter().add(0, .5, 0), Direction.UP, floor, false);
        for (var facing : Direction.Plane.HORIZONTAL) {
            buyer.setYRot(facing.getOpposite().toYRot());
            buyer.setPos(root.relative(facing, 3).getCenter());
            var foot = root.relative(facing.getClockWise());
            var rim = root.above(height - 1);
            var cells = hearth.placementPositions(root, facing);
            level.setBlockAndUpdate(floor, Blocks.STONE.defaultBlockState());
            level.setBlockAndUpdate(foot.below(), Blocks.AIR.defaultBlockState());
            var use = new UseOnContext(buyer, InteractionHand.MAIN_HAND, hit);
            h.assertFalse(buyer.getMainHandItem().useOn(use).consumesAction(), "Two supported feet required");
            level.setBlockAndUpdate(foot.below(), Blocks.STONE.defaultBlockState());
            level.setBlockAndUpdate(rim, Blocks.WATER.defaultBlockState());
            h.assertFalse(buyer.getMainHandItem().useOn(use).consumesAction(), "Submerged chimney cannot be placed");
            level.setBlockAndUpdate(rim, Blocks.AIR.defaultBlockState());
            h.assertTrue(buyer.getMainHandItem().useOn(use).consumesAction() && cells.size() == height * 2
                    && cells.stream().allMatch(p -> level.getBlockState(p).is(hearth)), "Connected hearth cells facing " + facing);
            final int placedFinish = finish;
            h.assertTrue(cells.stream().allMatch(p -> level.getBlockState(p).getValue(UPHOLSTERY) == placedFinish),
                    "Replacement restores the finish on every cell");
            if (facing == Direction.NORTH) {
                var mouth = level.getBlockState(root).getCollisionShape(level, root).toAabbs();
                var chimney = level.getBlockState(rim).getShape(level, rim).toAabbs();
                h.assertTrue(mouth.stream().noneMatch(b -> b.contains(.92, .87, .45))
                        && mouth.stream().anyMatch(b -> b.contains(.34, .87, .45)), "Open firebox, solid cheek");
                if (hearth == ModBlocks.RETRO_FIREPLACE.get()) {
                    h.assertTrue(chimney.stream().noneMatch(b -> b.contains(.94, .35, .5))
                            && chimney.stream().anyMatch(b -> b.contains(.48, .18, .5)), "Open mantel beside the plant");
                    var boat = level.getBlockState(foot.above(2)).getShape(level, foot.above(2)).toAabbs();
                    h.assertTrue(boat.stream().noneMatch(b -> b.contains(.45, .25, .2))
                            && boat.stream().anyMatch(b -> b.contains(.47, .25, .52)), "Slender mast above the boat stand");
                } else if (hearth == ModBlocks.JUNIMO_FIREPLACE.get()) {
                    h.assertTrue(chimney.stream().noneMatch(b -> b.contains(.98, .21, .53) || b.contains(.15, .1, .4))
                            && chimney.stream().anyMatch(b -> b.contains(.98, .21, .32)), "Open kiln collar and solid front stone");
                } else if (hearth == ModBlocks.WIZARD_FIREPLACE.get()) {
                    h.assertTrue(chimney.stream().noneMatch(b -> b.contains(.96, .85, .53) || b.contains(.25, .1, .4))
                            && chimney.stream().anyMatch(b -> b.contains(.96, .85, .36)), "Bent flue has a hollow mouth and solid lip");
                } else h.assertTrue(chimney.stream().noneMatch(b -> b.contains(.95, .84, .5) || b.contains(.25, .1, .4))
                        && chimney.stream().anyMatch(b -> b.contains(.95, .84, .33)), "Hollow rim and space beside the collar");
            }
            PortBlockInteraction.stateUseWithoutItem(level.getBlockState(rim), level, buyer, new BlockHitResult(rim.getCenter(), facing, rim, false));
            guest.setPos(rim.relative(facing, 2).getCenter());
            finish = facing.get2DDataValue() + 1;
            hearth.paint(guest, rim, level.getBlockState(rim), finish - 1);
            final int dyedFinish = finish;
            for (int frame = 1; frame <= 4; frame++) {
                int expected = frame;
                h.assertTrue(cells.stream().allMatch(p -> level.getBlockState(p).getValue(Light.FLAME) == expected
                        && level.getBlockState(p).getValue(UPHOLSTERY) == dyedFinish)
                        && level.getBlockState(foot).getLightEmission(level, foot) == 13, "Four fire frames synchronised across the hearth");
                level.getBlockState(root).tick(level, root, level.random);
            }
            PortBlockInteraction.stateUseWithoutItem(level.getBlockState(foot), level, guest, new BlockHitResult(foot.getCenter(), facing, foot, false));
            h.assertTrue(cells.stream().allMatch(p -> level.getBlockState(p).getValue(Light.FLAME) == 0), "Guest extinguishes the hearth");
            buyer.gameMode.destroyBlock(rim);
            var drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(root).inflate(5), e -> e.getItem().is(hearth.asItem()));
            h.assertTrue(cells.stream().allMatch(level::isEmptyBlock) && drops.size() == 1 && com.stardew.craft.port.PortJava.getFirst(drops).getItem().getCount() == 1,
                    "Breaking the rim recovers a single hearth");
            h.assertTrue(UpholsteredChairBlock.itemFinish(com.stardew.craft.port.PortJava.getFirst(drops).getItem()) == dyedFinish, "Drop retains the kiln wash");
            buyer.setItemInHand(InteractionHand.MAIN_HAND, com.stardew.craft.port.PortJava.getFirst(drops).getItem().copy());
            com.stardew.craft.port.PortJava.getFirst(drops).discard();
        }
        h.succeed();
    }
}
