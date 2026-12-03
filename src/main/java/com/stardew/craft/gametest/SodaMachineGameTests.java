package com.stardew.craft.gametest;

import com.stardew.craft.port.PortGameTests;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.blockentity.CoffeeMakerBlockEntity;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.time.StardewTimeManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import com.stardew.craft.port.PortBlockInteraction;

@GameTestHolder("stardewcraft_joja_membership")
@PrefixGameTestTemplate(false)
public final class SodaMachineGameTests {
    private SodaMachineGameTests() {}

    private static BlockHitResult hit(BlockPos pos) {
        return new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
    }

    private static void collect(GameTestHelper h, BlockPos pos, Player player) {
        PortBlockInteraction.stateUseWithoutItem(h.getLevel().getBlockState(pos), h.getLevel(), player, hit(pos));
    }

    @GameTest(templateNamespace = "stardewcraft_joja_membership", template = "ring_utilities")
    public static void dailyColaIsSharedAndSurvivesReload(GameTestHelper h) {
        var level = h.getLevel();
        var clock = StardewTimeManager.get();
        int savedDay = clock.getCurrentDay();
        var cola = ModItems.JOJA_COLA.get();
        var floor = h.absolutePos(new BlockPos(6, 2, 6));
        var main = floor.above();
        var player = PortGameTests.makeMockPlayer(h, GameType.SURVIVAL);
        var other = PortGameTests.makeMockPlayer(h, GameType.SURVIVAL);
        try {
            clock.setCurrentDay(5);
            level.setBlockAndUpdate(floor, Blocks.STONE.defaultBlockState());
            var stack = ModItems.SODA_MACHINE.toStack();
            player.setItemInHand(InteractionHand.MAIN_HAND, stack);
            var context = new BlockPlaceContext(player, InteractionHand.MAIN_HAND, stack, hit(floor));
            h.assertTrue(((BlockItem) stack.getItem()).place(context).consumesAction(), "Could not place reward machine");
            h.assertTrue(level.getBlockState(main.above()).is(ModBlocks.SODA_MACHINE.get()), "Missing upper cell");
            var machine = (CoffeeMakerBlockEntity) level.getBlockEntity(main);
            collect(h, main, player);
            h.assertTrue(player.getInventory().countItem(cola) == 0, "Placement dispensed a free can");

            clock.setCurrentDay(6);
            for (int i = 0; i < other.getInventory().items.size(); i++) {
                other.getInventory().setItem(i, new ItemStack(Items.STONE, 64));
            }
            collect(h, main.above(), other);
            h.assertTrue(machine.isReady(), "A full backpack consumed the can");
            clock.setCurrentDay(9);
            collect(h, main.above(), player);
            h.assertTrue(player.getInventory().countItem(cola) == 1 && !machine.isReady(), "Missed days accumulated or upper click failed");

            var registry = level.registryAccess();
            var saved = machine.saveWithFullMetadata();
            level.removeBlockEntity(main);
            var loaded = net.minecraft.world.level.block.entity.BlockEntity.loadStatic(main, level.getBlockState(main), saved);
            level.setBlockEntity(loaded);
            other.getInventory().clearContent();
            collect(h, main, other);
            h.assertTrue(other.getInventory().countItem(cola) == 0, "Second player got another can after reload");
            clock.setCurrentDay(10);
            collect(h, main, other);
            collect(h, main.above(), other);
            h.assertTrue(other.getInventory().countItem(cola) == 1, "Following morning did not produce exactly one can");
        } finally {
            clock.setCurrentDay(savedDay);
        }
        h.succeed();
    }
}
