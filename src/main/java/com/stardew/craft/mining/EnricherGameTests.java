package com.stardew.craft.mining;

import com.stardew.craft.block.FertilizerType;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.utility.SprinklerBlock;
import com.stardew.craft.blockentity.EnricherBlockEntity;
import com.stardew.craft.fishpond.service.FishPondQualifiedItemService;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.manager.FertilizerManager;
import com.stardew.craft.manager.SprinklerManager;
import com.stardew.craft.util.StardewDeterministicRandom;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("stardewcraft_hard_soil")
@PrefixGameTestTemplate(false)
public final class EnricherGameTests {
    @GameTest(templateNamespace = "stardewcraft_hard_soil", template = "ring_utilities")
    public static void overlappingHoppersUseOneStackInPlacementOrder(GameTestHelper helper) {
        var level = helper.getLevel();
        var player = FakePlayerFactory.getMinecraft(level);
        var left = helper.absolutePos(new BlockPos(3, 3, 3));
        var middle = left.east().below();
        var right = left.east(2);
        var put = ModBlocks.QUALITY_SPRINKLER.get().defaultBlockState().setValue(SprinklerBlock.ENRICHER, true);
        level.setBlockAndUpdate(left, put);
        level.setBlockAndUpdate(right, put);
        level.setBlockAndUpdate(middle, ModBlocks.FARMLAND.get().defaultBlockState());
        var first = (EnricherBlockEntity)level.getBlockEntity(left);
        var second = (EnricherBlockEntity)level.getBlockEntity(right);
        var firstMenu = first.createMenu(1, player.getInventory(), player);
        var secondMenu = second.createMenu(2, player.getInventory(), player);
        firstMenu.getSlot(0).set(new ItemStack(ModItems.TREE_FERTILIZER.get()));
        secondMenu.getSlot(0).set(new ItemStack(ModItems.QUALITY_FERTILIZER.get(), 2));
        firstMenu.removed(player);
        secondMenu.removed(player);
        var manager = SprinklerManager.get(level);
        var soil = FertilizerManager.get(level);
        manager.fertilizeNewSeed(level, player, middle);
        helper.assertTrue(first.contents().isEmpty() && second.contents().getCount() == 2
                && soil.getFertilizer(level, middle) == FertilizerType.TREE_FERTILIZER, "Overlap applied wrong fertilizer");
        soil.removeFertilizer(level, middle);
        manager.fertilizeNewSeed(level, player, middle);
        helper.assertTrue(second.contents().getCount() == 1 && soil.getFertilizer(level, middle) == FertilizerType.QUALITY_FERTILIZER,
                "Empty first hopper masked a usable second hopper");
        soil.removeFertilizer(level, middle);
        helper.succeed();
    }

    @GameTest(templateNamespace = "stardewcraft_hard_soil", template = "ring_utilities")
    public static void dangerousSpecialsUseAllOriginalSlots(GameTestHelper helper) {
        var level = helper.getLevel();
        var slots = List.of(ModItems.IRIDIUM_NEEDLE, ModItems.RADIOACTIVE_BAR, ModItems.ENRICHER,
                ModItems.PRESSURE_NOZZLE, ModItems.IRIDIUM_BAND, ModItems.QI_GEM);
        var seen = new HashSet<Integer>();
        for (int x = 0; x < 2000 && seen.size() < 8; x++) {
            var oracle = StardewDeterministicRandom.create(18, 24, x);
            int index = oracle.nextDouble() < 0.02 ? -1 : oracle.nextInt(7);
            if (!seen.add(index)) continue;
            var result = OrdinaryMineSpecialLoot.dangerous(level, null, StardewDeterministicRandom.create(18, 24, x));
            helper.assertTrue(result.getCount() == 1, "Dangerous special stack size, slot " + index);
            if (index < 6) helper.assertTrue(result.is(index < 0 ? ModItems.AUTO_PETTER.get() : slots.get(index).get()), "Wrong slot " + index);
        }
        helper.assertTrue(seen.size() == 8, "Incomplete source branches");
        var expected = Map.of("235", "autumn_s_bounty", "240", "farmer_s_lunch", "243", "miner_s_treat",
                "437", "red_slime_egg", "439", "purple_slime_egg", "473", "green_bean_seeds", "482", "hot_pepper_seeds");
        expected.forEach((object, path) -> {
            var stack = FishPondQualifiedItemService.createItemStack("(O)" + object, 1);
            helper.assertTrue(!stack.isEmpty() && BuiltInRegistries.ITEM.getKey(stack.getItem()).toString().equals("stardewcraft:" + path),
                    "Wrong treasure item for source object " + object);
        });
        for (int slot = 0; slot < 26; slot++) {
            for (int seed = 0; seed < 32; seed++) {
                var reward = SkullCavernTreasurePool.rollSlot(slot, RandomSource.create(seed), null);
                helper.assertTrue(!reward.isEmpty(), "Empty skull treasure slot " + slot + " at seed " + seed);
            }
        }
        helper.succeed();
    }
}
