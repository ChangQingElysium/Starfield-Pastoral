package com.stardew.craft.gametest;

import com.stardew.craft.port.PortGameTests;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.decor.WallDecalBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("stardewcraft_utility_facing")
@PrefixGameTestTemplate(false)
public final class WallDecalGameTests {
    private WallDecalGameTests() {}

    @GameTest(templateNamespace = "stardewcraft_utility_facing", template = "ring_utilities")
    public static void decalNeedsASolidDryWallAndDropsOnce(GameTestHelper helper) {
        var root = helper.absolutePos(new BlockPos(8, 3, 8));
        var player = PortGameTests.makeMockPlayer(helper, GameType.SURVIVAL);
        verifyDecal(helper, root, player, (WallDecalBlock) ModBlocks.FIRST_PAINTING.get(), 4);
        verifyDecal(helper, root, player, (WallDecalBlock) ModBlocks.STRAWBERRY_DECAL.get(), 4);
        verifyDecal(helper, root, player, (WallDecalBlock) ModBlocks.NIGHT_SKY_DECAL_1.get(), 2);
        verifyDecal(helper, root, player, (WallDecalBlock) ModBlocks.NIGHT_SKY_DECAL_2.get(), 2);
        verifyDecal(helper, root, player, (WallDecalBlock) ModBlocks.NIGHT_SKY_DECAL_3.get(), 2);
        verifyDecal(helper, root, player, (WallDecalBlock) ModBlocks.PIRATE_FLAG.get(), 4);
        verifyDecal(helper, root, player, (WallDecalBlock) ModBlocks.MOONLIGHT_JELLIES_BANNER.get(), 3);
        verifyDecal(helper, root, player, (WallDecalBlock) ModBlocks.CLOUD_DECAL_1687.get(), 4);
        verifyDecal(helper, root, player, (WallDecalBlock) ModBlocks.CLOUD_DECAL_1692.get(), 4);
        verifyDecal(helper, root, player, (WallDecalBlock) ModBlocks.STARPORT_DECAL.get(), 3);
        helper.succeed();
    }

    private static void verifyDecal(GameTestHelper helper, BlockPos root, Player player,
                                    WallDecalBlock decal, int expectedCells) {
        var level = helper.getLevel();
        level.getEntitiesOfClass(ItemEntity.class, new AABB(root).inflate(4),
                item -> item.getItem().is(decal.asItem())).forEach(Entity::discard);
        for (Direction face : Direction.Plane.HORIZONTAL) {
            Direction back = face.getOpposite();
            var footprint = decal.placementPositions(root, face);
            helper.assertTrue(footprint.size() == expectedCells, "Unexpected decal footprint: " + decal);
            for (BlockPos cell : footprint) {
                level.setBlockAndUpdate(cell, Blocks.AIR.defaultBlockState());
                level.setBlockAndUpdate(cell.relative(back), Blocks.STONE.defaultBlockState());
            }
            var remote = footprint.stream().filter(cell -> cell.getY() > root.getY()).findFirst().orElseThrow();
            var stack = new ItemStack(decal, 2);
            player.setItemInHand(InteractionHand.MAIN_HAND, stack);
            level.removeBlock(remote.relative(back), false);
            helper.assertTrue(!place(player, root, face) && stack.getCount() == 2,
                    "Unsupported placement used an item");
            level.setBlockAndUpdate(remote.relative(back), Blocks.STONE.defaultBlockState());
            level.setBlockAndUpdate(remote, Blocks.WATER.defaultBlockState());
            helper.assertTrue(!place(player, root, face) && stack.getCount() == 2,
                    "Placement swallowed water");
            level.setBlockAndUpdate(remote, Blocks.STONE.defaultBlockState());
            helper.assertTrue(!place(player, root, face) && level.getBlockState(remote).is(Blocks.STONE),
                    "Placement replaced an obstruction");
            level.setBlockAndUpdate(remote, Blocks.AIR.defaultBlockState());
            helper.assertTrue(place(player, root, face) && stack.getCount() == 1,
                    "Wall placement failed or used more than one item");
            for (BlockPos cell : footprint) {
                var state = level.getBlockState(cell);
                helper.assertTrue(state.is(decal) && state.getValue(WallDecalBlock.FACING) == face,
                        "Wrong decal state at " + cell);
                helper.assertTrue(state.getCollisionShape(level, cell).isEmpty()
                                && !state.getShape(level, cell).isEmpty(),
                        "The decal must be selectable and passable");
            }
            level.destroyBlock(remote, true);
            requireOneDrop(helper, decal, root, "extension " + face);
            helper.assertTrue(footprint.stream().allMatch(cell -> level.getBlockState(cell).isAir()),
                    "Breaking an extension left a fragment");
            helper.assertTrue(place(player, root, face), "Could not place the decal again");
            level.removeBlock(remote.relative(back), false);
            requireOneDrop(helper, decal, root, "support " + face);
            helper.assertTrue(footprint.stream().allMatch(cell -> level.getBlockState(cell).isAir()),
                    "Breaking a remote support left a fragment");
            for (BlockPos cell : footprint) level.removeBlock(cell.relative(back), false);
        }
    }

    private static boolean place(Player player, BlockPos root, Direction face) {
        BlockPos support = root.relative(face.getOpposite());
        Vec3 hit = Vec3.atCenterOf(support).add(Vec3.atLowerCornerOf(face.getNormal()).scale(.5));
        var context = new BlockPlaceContext(new UseOnContext(player, InteractionHand.MAIN_HAND,
                new BlockHitResult(hit, face, support, false)));
        return ((BlockItem) player.getMainHandItem().getItem()).place(context).consumesAction();
    }

    private static void requireOneDrop(GameTestHelper helper, WallDecalBlock decal, BlockPos root, String step) {
        var items = helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(root).inflate(4),
                item -> item.getItem().is(decal.asItem()));
        int count = items.stream().mapToInt(item -> item.getItem().getCount()).sum();
        helper.assertTrue(count == 1, decal.getDescriptionId() + " dropped " + count + " items from " + step);
        items.forEach(Entity::discard);
    }
}
