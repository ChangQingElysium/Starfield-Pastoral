package com.stardew.craft.gametest;

import com.stardew.craft.port.PortGameTests;
import com.mojang.authlib.GameProfile;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.decor.StationeryBlock;
import com.stardew.craft.blockentity.TableDisplayBlockEntity;
import com.stardew.craft.item.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import java.util.UUID;

@GameTestHolder("stardewcraft_joja_counter")
@PrefixGameTestTemplate(false)
public final class JojaStationeryGameTests {
    private JojaStationeryGameTests() {}

    private static BlockHitResult top(BlockPos pos) {
        return new BlockHitResult(Vec3.atCenterOf(pos).add(0, .5, 0), Direction.UP, pos, false);
    }

    @GameTest(templateNamespace = "stardewcraft_joja_counter", template = "ring_utilities", timeoutTicks = 100)
    public static void realTablePlacementAndSupportRemoval(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos desk = helper.absolutePos(new BlockPos(8, 2, 8));
        BlockPos pos = desk.above();
        var player = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "Stationery place"));
        player.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
        player.setShiftKeyDown(false);
        player.setPos(Vec3.atCenterOf(desk.north(3)));
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            level.setBlock(desk, ModBlocks.JOJA_COUNTER.get().defaultBlockState(), 3);
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            player.setYRot(direction.getOpposite().toYRot());
            var stack = new ItemStack(ModItems.DESK_STATIONERY.get(), 2);
            player.setItemInHand(InteractionHand.MAIN_HAND, stack);
            helper.assertTrue(player.gameMode.useItemOn(player, level, stack, InteractionHand.MAIN_HAND, top(desk)).consumesAction(), "Actual counter placement failed");
            var state = level.getBlockState(pos);
            helper.assertTrue(state.is(ModBlocks.DESK_STATIONERY.get()) && state.getValue(StationeryBlock.FACING) == direction && stack.getCount() == 1, "Wrong facing or consumed count");
            helper.assertTrue(!((TableDisplayBlockEntity) level.getBlockEntity(desk)).hasDisplayItem(), "Normal click stored a miniature instead of placing stationery");
            helper.assertTrue(state.getCollisionShape(level, pos).isEmpty(), "Stationery blocks walking");
            var selection = state.getShape(level, pos).bounds();
            helper.assertTrue(selection.minX >= 0 && selection.minZ >= 0 && selection.maxX <= 1 && selection.maxZ <= 1 && selection.maxY == 1.0 / 16, "Selection exceeds paper and pencil footprint");
            for (var item : level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(3))) item.discard();
            level.destroyBlock(desk, true);
            helper.assertTrue(level.getBlockState(pos).isAir(), "Paper remained floating after removing table");
            var drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(3));
            helper.assertTrue(drops.stream().filter(e -> e.getItem().is(ModItems.DESK_STATIONERY.get())).mapToInt(e -> e.getItem().getCount()).sum() == 1, "Unsupported stationery must return once");
        }
        level.setBlock(desk, ModBlocks.JOJA_COUNTER.get().defaultBlockState(), 3);
        var display = (TableDisplayBlockEntity) level.getBlockEntity(desk);
        display.setDisplayItem(new ItemStack(net.minecraft.world.item.Items.DIAMOND));
        var held = new ItemStack(ModItems.DESK_STATIONERY.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, held);
        helper.assertTrue(!player.gameMode.useItemOn(player, level, held, InteractionHand.MAIN_HAND, top(desk)).consumesAction(), "Paper overlapped occupied display");
        helper.assertTrue(held.getCount() == 1 && display.hasDisplayItem() && level.isEmptyBlock(pos), "Rejected overlap lost contents");
        display.removeDisplayItem();
        player.gameMode.useItemOn(player, level, held, InteractionHand.MAIN_HAND, top(desk));
        var other = new ItemStack(net.minecraft.world.item.Items.EMERALD);
        player.setItemInHand(InteractionHand.MAIN_HAND, other);
        player.gameMode.useItemOn(player, level, other, InteractionHand.MAIN_HAND, top(desk));
        helper.assertTrue(!display.hasDisplayItem() && other.getCount() == 1, "Display item overlapped placed paper");
        helper.succeed();
    }

    @GameTest(templateNamespace = "stardewcraft_joja_counter", template = "ring_utilities", timeoutTicks = 100)
    public static void unsupportedWetAndBlockedPlacementAreRejected(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos floor = helper.absolutePos(new BlockPos(7, 2, 7));
        BlockPos pos = floor.above();
        var player = PortGameTests.makeMockPlayer(helper, GameType.SURVIVAL);
        player.setPos(Vec3.atCenterOf(floor.north(3)));
        var stack = new ItemStack(ModItems.DESK_STATIONERY.get(), 3);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        for (int scenario = 0; scenario < 3; scenario++) {
            level.setBlock(floor, scenario == 0 ? Blocks.AIR.defaultBlockState() : Blocks.STONE.defaultBlockState(), 3);
            level.setBlock(pos, scenario == 1 ? Blocks.WATER.defaultBlockState() : scenario == 2 ? Blocks.STONE.defaultBlockState() : Blocks.AIR.defaultBlockState(), 3);
            var before = level.getBlockState(pos);
            var context = new BlockPlaceContext(player, InteractionHand.MAIN_HAND, stack, top(floor));
            helper.assertTrue(!((BlockItem) stack.getItem()).place(context).consumesAction(), "Invalid stationery placement succeeded: " + scenario);
            helper.assertTrue(stack.getCount() == 3 && level.getBlockState(pos) == before, "Rejected placement changed contents");
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = "stardewcraft_joja_counter", template = "ring_utilities", timeoutTicks = 100)
    public static void flowingWaterAndSurvivalRemoval(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(8, 3, 8));
        for (BlockPos base : BlockPos.betweenClosed(pos.offset(-2, -1, -2), pos.offset(2, -1, 2))) level.setBlock(base, Blocks.STONE.defaultBlockState(), 3);
        level.setBlock(pos, ModBlocks.DESK_STATIONERY.get().defaultBlockState(), 3);
        BlockPos source = pos.west();
        for (Direction direction : new Direction[]{Direction.NORTH, Direction.SOUTH, Direction.WEST}) level.setBlock(source.relative(direction), Blocks.STONE.defaultBlockState(), 3);
        level.setBlock(source, Blocks.WATER.defaultBlockState(), 3);
        level.scheduleTick(source, Fluids.WATER, 1);
        helper.runAfterDelay(25, () -> {
            var state = level.getBlockState(pos);
            helper.assertTrue(state.is(ModBlocks.DESK_STATIONERY.get()) && state.getFluidState().isEmpty(), "Water washed away or waterlogged stationery");
            var player = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "Stationery break"));
            player.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
            player.setPos(Vec3.atCenterOf(pos.north(3)));
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            helper.assertTrue(state.getDestroyProgress(player, level, pos) > 0 && player.hasCorrectToolForDrops(state), "Bare hand cannot recover stationery");
            for (var item : level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(3))) item.discard();
            helper.assertTrue(player.gameMode.destroyBlock(pos), "Survival removal failed");
            var drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(3));
            helper.assertTrue(drops.stream().filter(e -> e.getItem().is(ModItems.DESK_STATIONERY.get())).mapToInt(e -> e.getItem().getCount()).sum() == 1, "Survival removal must drop one stationery");
            helper.succeed();
        });
    }
}
