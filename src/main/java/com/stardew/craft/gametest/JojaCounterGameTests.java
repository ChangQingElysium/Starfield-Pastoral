package com.stardew.craft.gametest;

import com.stardew.craft.port.PortItemData;
import com.stardew.craft.port.PortGameTests;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.utility.JojaCounterBlock;
import com.stardew.craft.blockentity.TableDisplayBlockEntity;
import com.stardew.craft.item.ModItems;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import com.stardew.craft.port.net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.common.util.FakePlayerFactory;

import java.util.UUID;
import com.stardew.craft.port.PortBlockInteraction;

@GameTestHolder("stardewcraft_joja_counter")
@PrefixGameTestTemplate(false)
public final class JojaCounterGameTests {
    private JojaCounterGameTests() {}

    private static BlockPos prepare(GameTestHelper helper) {
        BlockPos center = helper.absolutePos(new BlockPos(8, 2, 8));
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-3, -1, -3), center.offset(3, 3, 3))) {
            helper.getLevel().setBlock(pos, pos.getY() == center.getY() - 1
                    ? Blocks.STONE.defaultBlockState() : Blocks.AIR.defaultBlockState(), 3);
        }
        return center;
    }

    private static BlockHitResult top(BlockPos pos) {
        return new BlockHitResult(Vec3.atCenterOf(pos).add(0, .5, 0), Direction.UP, pos, false);
    }

    @GameTest(templateNamespace = "stardewcraft_joja_counter", template = "ring_utilities", timeoutTicks = 100)
    public static void allConnectionsKeepContentsAndRotate(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos pos = prepare(helper);
        var block = ModBlocks.JOJA_COUNTER.get();
        level.setBlock(pos, block.defaultBlockState(), 3);
        var display = (TableDisplayBlockEntity) level.getBlockEntity(pos);
        display.setDisplayItem(new ItemStack(Items.DIAMOND));
        Direction[] directions = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};
        for (int mask = 0; mask < 16; mask++) {
            for (int bit = 0; bit < 4; bit++) {
                level.setBlock(pos.relative(directions[bit]), (mask & (1 << bit)) != 0
                        ? block.defaultBlockState() : Blocks.AIR.defaultBlockState(), 3);
            }
            var state = level.getBlockState(pos);
            helper.assertTrue(state.getValue(JojaCounterBlock.CONNECTIONS) == mask, "Wrong connected shape " + mask);
            helper.assertTrue(level.getBlockEntity(pos) == display && display.getDisplayItem().is(Items.DIAMOND),
                    "Connection change discarded contents " + mask);
            helper.assertTrue(state.getCollisionShape(level, pos).bounds().equals(new AABB(0, 0, 0, 1, 1, 1)),
                    "Counter must occupy one full collision cell");
            helper.assertTrue(state.rotate(Rotation.CLOCKWISE_90).getValue(JojaCounterBlock.CONNECTIONS)
                    == ((mask << 1) & 15 | mask >> 3), "Rotated connection mask is wrong");
            helper.assertTrue(state.mirror(Mirror.LEFT_RIGHT).getValue(JojaCounterBlock.CONNECTIONS)
                    == ((mask & 10) | (mask & 1) << 2 | (mask & 4) >> 2), "Mirrored connection mask is wrong");
        }
        level.setBlock(pos.above(), block.defaultBlockState(), 3);
        helper.assertTrue(level.getBlockState(pos).getValue(JojaCounterBlock.CONNECTIONS) == 15, "Vertical neighbor changed horizontal connections");
        level.setBlock(pos.east(), ModBlocks.KITCHEN_COUNTER.get().defaultBlockState(), 3);
        helper.assertTrue(level.getBlockState(pos).getValue(JojaCounterBlock.CONNECTIONS) == 13, "Different furniture must not join");
        helper.succeed();
    }

    @GameTest(templateNamespace = "stardewcraft_joja_counter", template = "ring_utilities", timeoutTicks = 100)
    public static void survivalPlacementRejectsObstructionAndConsumesOne(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos pos = prepare(helper);
        var player = PortGameTests.makeMockPlayer(helper, GameType.SURVIVAL);
        player.setPos(Vec3.atCenterOf(pos.north(3)));
        var block = ModBlocks.JOJA_COUNTER.get();
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            level.setBlock(pos.relative(direction), block.defaultBlockState(), 3);
            player.setYRot(direction.toYRot());
            var stack = new ItemStack(ModItems.JOJA_COUNTER.get(), 2);
            player.setItemInHand(InteractionHand.MAIN_HAND, stack);
            var context = new BlockPlaceContext(player, InteractionHand.MAIN_HAND, stack, top(pos.below()));
            helper.assertTrue(((BlockItem) stack.getItem()).place(context).consumesAction(), "Survival placement failed");
            helper.assertTrue(stack.getCount() == 1, "Placement must consume one counter");
            helper.assertTrue(level.getBlockState(pos).getValue(JojaCounterBlock.CONNECTIONS) == JojaCounterBlock.connectionBit(direction), "Placement ignored neighbor");
            helper.assertTrue(level.getBlockEntity(pos) instanceof TableDisplayBlockEntity, "Missing display data");
            level.removeBlock(pos, false);
            level.removeBlock(pos.relative(direction), false);
        }
        level.setBlock(pos, Blocks.STONE.defaultBlockState(), 3);
        var stack = new ItemStack(ModItems.JOJA_COUNTER.get(), 2);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        var blocked = new BlockPlaceContext(player, InteractionHand.MAIN_HAND, stack, top(pos.below()));
        helper.assertTrue(!((BlockItem) stack.getItem()).place(blocked).consumesAction(), "Obstructed placement succeeded");
        helper.assertTrue(stack.getCount() == 2 && level.getBlockState(pos).is(Blocks.STONE), "Obstruction was overwritten or charged");
        helper.succeed();
    }

    @GameTest(templateNamespace = "stardewcraft_joja_counter", template = "ring_utilities", timeoutTicks = 100)
    public static void displayRoundTripsAndDropsExactlyOnce(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos pos = prepare(helper);
        var block = ModBlocks.JOJA_COUNTER.get();
        level.setBlock(pos, block.defaultBlockState(), 3);
        var player = PortGameTests.makeMockPlayer(helper, GameType.SURVIVAL);
        player.setPos(Vec3.atCenterOf(pos.north(3)));
        var stack = new ItemStack(Items.DIAMOND, 3);
        PortItemData.set(stack, DataComponents.CUSTOM_NAME, Component.literal("Counter test"));
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        PortBlockInteraction.stateUseItemOn(level.getBlockState(pos), stack, level, player, InteractionHand.MAIN_HAND, top(pos));
        var display = (TableDisplayBlockEntity) level.getBlockEntity(pos);
        helper.assertTrue(stack.getCount() == 2 && display.getDisplayItem().getCount() == 1, "Display must consume exactly one item");
        PortBlockInteraction.stateUseItemOn(level.getBlockState(pos), stack, level, player, InteractionHand.MAIN_HAND, top(pos));
        helper.assertTrue(stack.getCount() == 2, "Occupied display consumed another item");
        var saved = display.saveWithFullMetadata();
        var restored = new TableDisplayBlockEntity(pos, level.getBlockState(pos));
        restored.load(saved);
        helper.assertTrue(ItemStack.isSameItemSameTags(display.getDisplayItem(), restored.getDisplayItem()), "Reload lost display components");
        var secondPlayer = PortGameTests.makeMockPlayer(helper, GameType.SURVIVAL);
        PortBlockInteraction.stateUseItemOn(level.getBlockState(pos), new ItemStack(Items.EMERALD), level, secondPlayer, InteractionHand.MAIN_HAND, top(pos));
        helper.assertTrue(display.getDisplayItem().is(Items.DIAMOND), "Second player overwrote occupied display");
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        PortBlockInteraction.stateUseWithoutItem(level.getBlockState(pos), level, player, top(pos));
        helper.assertTrue(!display.hasDisplayItem() && player.getInventory().countItem(Items.DIAMOND) == 1, "Retrieval lost or duplicated item");
        display.setDisplayItem(new ItemStack(Items.EMERALD));
        level.setBlock(pos.east(), block.defaultBlockState(), 3);
        for (var entity : level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(3))) entity.discard();
        level.destroyBlock(pos, true);
        var drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(3));
        helper.assertTrue(drops.stream().filter(e -> e.getItem().is(Items.EMERALD)).mapToInt(e -> e.getItem().getCount()).sum() == 1, "Display contents must drop once");
        helper.assertTrue(drops.stream().filter(e -> e.getItem().is(block.asItem())).mapToInt(e -> e.getItem().getCount()).sum() == 1, "Counter must drop once");
        helper.assertTrue(level.getBlockEntity(pos) == null && level.getBlockState(pos).isAir(), "Removal left invisible data or collision");
        helper.assertTrue(level.getBlockState(pos.east()).getValue(JojaCounterBlock.CONNECTIONS) == 0, "Removal left neighbor connected to air");
        helper.succeed();
    }

    @GameTest(templateNamespace = "stardewcraft_joja_counter", template = "ring_utilities", timeoutTicks = 100)
    public static void flowCannotWashCounterOrContentsAway(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos pos = prepare(helper);
        var block = ModBlocks.JOJA_COUNTER.get();
        level.setBlock(pos, block.defaultBlockState(), 3);
        var display = (TableDisplayBlockEntity) level.getBlockEntity(pos);
        display.setDisplayItem(new ItemStack(Items.EMERALD));
        BlockPos source = pos.west();
        for (Direction direction : new Direction[]{Direction.NORTH, Direction.SOUTH, Direction.WEST}) {
            level.setBlock(source.relative(direction), Blocks.STONE.defaultBlockState(), 3);
        }
        level.setBlock(source, Blocks.WATER.defaultBlockState(), 3);
        level.scheduleTick(source, Fluids.WATER, 1);
        var player = PortGameTests.makeMockPlayer(helper, GameType.SURVIVAL);
        var state = level.getBlockState(pos);
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        float handSpeed = state.getDestroyProgress(player, level, pos);
        helper.assertTrue(handSpeed > 0 && player.hasCorrectToolForDrops(state), "Bare hand cannot recover counter");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.WOODEN_PICKAXE));
        helper.assertTrue(state.getDestroyProgress(player, level, pos) > handSpeed, "Pickaxe is not effective");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.WOODEN_AXE));
        helper.assertTrue(player.hasCorrectToolForDrops(state), "Wrong tool must still recover furniture");
        helper.assertTrue(state.getPistonPushReaction() == PushReaction.BLOCK, "Piston can move counter contents unsafely");
        helper.runAfterDelay(30, () -> {
            helper.assertTrue(level.getBlockState(pos).is(block) && level.getBlockEntity(pos) == display
                    && display.getDisplayItem().is(Items.EMERALD), "Water removed counter or contents");
            helper.assertTrue(level.getFluidState(pos).isEmpty(), "Counter unexpectedly holds water");
            helper.succeed();
        });
    }

    @GameTest(templateNamespace = "stardewcraft_joja_counter", template = "ring_utilities", timeoutTicks = 100)
    public static void realClicksAndSurvivalCreativeRemoval(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos pos = prepare(helper);
        var block = ModBlocks.JOJA_COUNTER.get();
        var player = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "Counter clicks"));
        player.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
        player.setPos(Vec3.atCenterOf(pos.north(3)));
        level.setBlock(pos, block.defaultBlockState(), 3);
        var diamonds = new ItemStack(Items.DIAMOND, 3);
        player.setItemInHand(InteractionHand.MAIN_HAND, diamonds);
        player.gameMode.useItemOn(player, level, diamonds, InteractionHand.MAIN_HAND, top(pos));
        var display = (TableDisplayBlockEntity) level.getBlockEntity(pos);
        helper.assertTrue(diamonds.getCount() == 2 && display.getDisplayItem().is(Items.DIAMOND), "Real click did not place one item");
        var emeralds = new ItemStack(Items.EMERALD, 2);
        player.setItemInHand(InteractionHand.MAIN_HAND, emeralds);
        player.gameMode.useItemOn(player, level, emeralds, InteractionHand.MAIN_HAND, top(pos));
        helper.assertTrue(emeralds.getCount() == 2 && display.getDisplayItem().is(Items.DIAMOND), "Held item click removed occupied display");
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        player.gameMode.useItemOn(player, level, ItemStack.EMPTY, InteractionHand.MAIN_HAND, top(pos));
        helper.assertTrue(!display.hasDisplayItem() && player.getInventory().countItem(Items.DIAMOND) == 1, "Real empty-hand retrieval failed");
        player.setShiftKeyDown(true);
        var counters = new ItemStack(ModItems.JOJA_COUNTER.get(), 2);
        player.setItemInHand(InteractionHand.MAIN_HAND, counters);
        player.gameMode.useItemOn(player, level, counters, InteractionHand.MAIN_HAND, top(pos));
        helper.assertTrue(level.getBlockState(pos.above()).is(block) && counters.getCount() == 1 && !display.hasDisplayItem(), "Sneak click should place block, not display it");
        player.setShiftKeyDown(false);
        level.removeBlock(pos.above(), false);
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        display.setDisplayItem(new ItemStack(Items.EMERALD));
        for (var entity : level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(3))) entity.discard();
        helper.assertTrue(player.gameMode.destroyBlock(pos), "Survival player cannot break counter");
        var drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(3));
        helper.assertTrue(drops.stream().filter(e -> e.getItem().is(block.asItem())).mapToInt(e -> e.getItem().getCount()).sum() == 1, "Bare-hand survival removal lost counter");
        helper.assertTrue(drops.stream().filter(e -> e.getItem().is(Items.EMERALD)).mapToInt(e -> e.getItem().getCount()).sum() == 1, "Survival removal lost or duplicated contents");
        drops.forEach(ItemEntity::discard);
        level.setBlock(pos, block.defaultBlockState(), 3);
        ((TableDisplayBlockEntity) level.getBlockEntity(pos)).setDisplayItem(new ItemStack(Items.EMERALD));
        player.gameMode.changeGameModeForPlayer(GameType.CREATIVE);
        helper.assertTrue(player.gameMode.destroyBlock(pos), "Creative removal failed");
        drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(3));
        helper.assertTrue(drops.stream().noneMatch(e -> e.getItem().is(block.asItem())), "Creative removal should not drop counter body");
        helper.assertTrue(drops.stream().filter(e -> e.getItem().is(Items.EMERALD)).mapToInt(e -> e.getItem().getCount()).sum() == 1, "Creative removal lost contents");
        helper.succeed();
    }
}
