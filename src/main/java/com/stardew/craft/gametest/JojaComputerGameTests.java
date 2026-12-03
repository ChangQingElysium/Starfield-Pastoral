package com.stardew.craft.gametest;

import com.mojang.authlib.GameProfile;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.decor.DesktopComputerBlock;
import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.blockentity.TableDisplayBlockEntity;
import com.stardew.craft.item.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import java.util.UUID;

@GameTestHolder("stardewcraft_joja_counter")
@PrefixGameTestTemplate(false)
public final class JojaComputerGameTests {
    private JojaComputerGameTests() {}
    private static BlockHitResult top(BlockPos pos) {
        return new BlockHitResult(Vec3.atCenterOf(pos).add(0, .5, 0), Direction.UP, pos, false);
    }
    private static int drops(GameTestHelper h, BlockPos pos, Item item) {
        return h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(3)).stream()
                .filter(e -> e.getItem().is(item)).mapToInt(e -> e.getItem().getCount()).sum();
    }
    private static void clearDrops(GameTestHelper h, BlockPos pos) {
        for (var entity : h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(3))) entity.discard();
    }

    @GameTest(templateNamespace = "stardewcraft_joja_counter", template = "ring_utilities", timeoutTicks = 100)
    public static void attachmentRoundTripAndLegacyStates(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos floor = h.absolutePos(new BlockPos(8, 2, 8)), pos = floor.above();
        var player = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "Computer attach"));
        player.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
        player.setPos(Vec3.atCenterOf(floor.north(3)));
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(floor, ModBlocks.JOJA_COUNTER.get().defaultBlockState(), 3);
            player.setShiftKeyDown(false);
            player.setYRot(facing.getOpposite().toYRot());
            var computer = new ItemStack(ModItems.COMPUTER.get(), 2);
            player.setItemInHand(InteractionHand.MAIN_HAND, computer);
            h.assertTrue(player.gameMode.useItemOn(player, level, computer, InteractionHand.MAIN_HAND, top(floor)).consumesAction(), "Computer placement failed");
            var state = level.getBlockState(pos);
            h.assertTrue(state.is(ModBlocks.COMPUTER.get()) && state.getValue(MapDecorStaticBlock.FACING) == facing && !state.getValue(DesktopComputerBlock.MOUSEPAD) && computer.getCount() == 1, "Computer facing/default/consumption wrong");
            h.assertTrue(!((TableDisplayBlockEntity) level.getBlockEntity(floor)).hasDisplayItem(), "Counter swallowed computer into its miniature slot");
            h.assertTrue(((MapDecorStaticBlock) state.getBlock()).placementPositions(pos, facing).size() == 1, "Computer reserved extra cells");
            var box = state.getCollisionShape(level, pos).bounds();
            h.assertTrue(box.minX >= 0 && box.minZ >= 0 && box.maxX <= 1 && box.maxZ <= 1 && box.maxY == 11.0 / 16 && state.getCollisionShape(level, pos).toAabbs().size() == 1, "Collision is not a single in-cell box");
            var pads = new ItemStack(ModItems.DESK_MOUSEPAD.get(), 3);
            player.setItemInHand(InteractionHand.MAIN_HAND, pads);
            player.gameMode.useItemOn(player, level, pads, InteractionHand.MAIN_HAND, top(pos));
            player.gameMode.useItemOn(player, level, pads, InteractionHand.MAIN_HAND, top(pos));
            state = level.getBlockState(pos);
            h.assertTrue(state.getValue(DesktopComputerBlock.MOUSEPAD) && pads.getCount() == 2, "Attach twice consumed or installed extra pads");
            var tag = NbtUtils.writeBlockState(state);
            h.assertTrue(NbtUtils.readBlockState(level.holderLookup(Registries.BLOCK), tag) == state, "Saved attachment/facing lost");
            tag.getCompound("Properties").remove("mousepad");
            var legacy = NbtUtils.readBlockState(level.holderLookup(Registries.BLOCK), tag);
            h.assertTrue(legacy.getValue(MapDecorStaticBlock.FACING) == facing && !legacy.getValue(DesktopComputerBlock.MOUSEPAD), "Old computer state does not load without pad");
            h.assertTrue(state.rotate(Rotation.CLOCKWISE_90).getValue(DesktopComputerBlock.MOUSEPAD), "Rotating stripped accessory");
            player.getInventory().clearContent();
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            player.setShiftKeyDown(true);
            player.gameMode.useItemOn(player, level, ItemStack.EMPTY, InteractionHand.MAIN_HAND, top(pos));
            h.assertTrue(!level.getBlockState(pos).getValue(DesktopComputerBlock.MOUSEPAD) && player.getInventory().countItem(ModItems.DESK_MOUSEPAD.get()) == 1, "Empty-hand sneak click did not return one pad");
            h.assertTrue(drops(h, pos, ModItems.DESK_MOUSEPAD.get()) == 0, "Removing pad also spawned a duplicate");
        }
        h.succeed();
    }

    @GameTest(templateNamespace = "stardewcraft_joja_counter", template = "ring_utilities", timeoutTicks = 100)
    public static void survivalCreativeAndSupportDrops(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos pos = h.absolutePos(new BlockPos(8, 3, 8));
        var player = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "Computer remove"));
        player.setPos(Vec3.atCenterOf(pos.north(3)));
        var attached = ModBlocks.COMPUTER.get().defaultBlockState().setValue(DesktopComputerBlock.MOUSEPAD, true);
        for (int scenario = 0; scenario < 3; scenario++) {
            level.setBlock(pos.below(), Blocks.STONE.defaultBlockState(), 3);
            level.setBlock(pos, attached, 3);
            clearDrops(h, pos);
            player.gameMode.changeGameModeForPlayer(scenario == 1 ? GameType.CREATIVE : GameType.SURVIVAL);
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            if (scenario == 2) level.destroyBlock(pos.below(), true);
            else {
                h.assertTrue(player.hasCorrectToolForDrops(attached) && attached.getDestroyProgress(player, level, pos) > 0, "Bare hand cannot recover computer");
                h.assertTrue(player.gameMode.destroyBlock(pos), "Real player removal failed");
            }
            h.assertTrue(level.isEmptyBlock(pos), "Computer remained after removal");
            h.assertTrue(drops(h, pos, ModItems.COMPUTER.get()) == (scenario == 1 ? 0 : 1) && drops(h, pos, ModItems.DESK_MOUSEPAD.get()) == 1, "Wrong computer/pad drops in scenario " + scenario);
        }
        level.setBlock(pos.below(), Blocks.STONE.defaultBlockState(), 3);
        level.setBlock(pos, ModBlocks.COMPUTER.get().defaultBlockState(), 3);
        clearDrops(h, pos);
        player.gameMode.changeGameModeForPlayer(GameType.CREATIVE);
        var pads = new ItemStack(ModItems.DESK_MOUSEPAD.get(), 2);
        player.setItemInHand(InteractionHand.MAIN_HAND, pads);
        player.gameMode.useItemOn(player, level, pads, InteractionHand.MAIN_HAND, top(pos));
        h.assertTrue(pads.getCount() == 2 && level.getBlockState(pos).getValue(DesktopComputerBlock.MOUSEPAD), "Creative installation consumed a pad");
        h.succeed();
    }

    @GameTest(templateNamespace = "stardewcraft_joja_counter", template = "ring_utilities", timeoutTicks = 100)
    public static void blockedWetAndOccupiedTablePlacement(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos floor = h.absolutePos(new BlockPos(8, 2, 8)), pos = floor.above();
        var player = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "Computer reject"));
        player.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
        player.setPos(Vec3.atCenterOf(floor.north(3)));
        for (int scenario = 0; scenario < 4; scenario++) {
            level.setBlock(floor, scenario == 0 ? Blocks.AIR.defaultBlockState() : ModBlocks.JOJA_COUNTER.get().defaultBlockState(), 3);
            level.setBlock(pos, scenario == 1 ? Blocks.WATER.defaultBlockState() : scenario == 2 ? Blocks.STONE.defaultBlockState() : Blocks.AIR.defaultBlockState(), 3);
            if (scenario == 3) ((TableDisplayBlockEntity) level.getBlockEntity(floor)).setDisplayItem(new ItemStack(net.minecraft.world.item.Items.DIAMOND));
            var before = level.getBlockState(pos);
            var computer = new ItemStack(ModItems.COMPUTER.get());
            player.setItemInHand(InteractionHand.MAIN_HAND, computer);
            player.gameMode.useItemOn(player, level, computer, InteractionHand.MAIN_HAND, top(floor));
            h.assertTrue(computer.getCount() == 1 && level.getBlockState(pos) == before, "Invalid placement consumed computer or changed cell: " + scenario);
        }
        h.succeed();
    }

    @GameTest(templateNamespace = "stardewcraft_joja_counter", template = "ring_utilities", timeoutTicks = 100)
    public static void flowingWaterPreservesComputerAndPad(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos pos = h.absolutePos(new BlockPos(8, 3, 8));
        for (BlockPos base : BlockPos.betweenClosed(pos.offset(-2, -1, -2), pos.offset(2, -1, 2))) level.setBlock(base, Blocks.STONE.defaultBlockState(), 3);
        var state = ModBlocks.COMPUTER.get().defaultBlockState().setValue(DesktopComputerBlock.MOUSEPAD, true);
        level.setBlock(pos, state, 3);
        var source = pos.west();
        for (Direction d : new Direction[]{Direction.NORTH, Direction.SOUTH, Direction.WEST}) level.setBlock(source.relative(d), Blocks.STONE.defaultBlockState(), 3);
        level.setBlock(source, Blocks.WATER.defaultBlockState(), 3);
        level.scheduleTick(source, Fluids.WATER, 1);
        h.runAfterDelay(25, () -> {
            h.assertTrue(level.getBlockState(pos) == state && level.getFluidState(pos).isEmpty(), "Flow washed away computer or pad");
            h.succeed();
        });
    }
}
