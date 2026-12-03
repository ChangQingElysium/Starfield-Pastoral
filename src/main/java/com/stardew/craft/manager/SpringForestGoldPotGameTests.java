package com.stardew.craft.manager;

import com.mojang.authlib.GameProfile;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.time.StardewTimeManager;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;
import com.stardew.craft.port.PortBlockInteraction;

@GameTestHolder("stardewcraft_utility_facing")
@PrefixGameTestTemplate(false)
public final class SpringForestGoldPotGameTests {
    @GameTest(templateNamespace = "stardewcraft_utility_facing", template = "ring_utilities")
    public static void springPotMatchesTheAnnualCalendarAndFitsItsBank(GameTestHelper h) {
        for (int season = 0; season < 4; season++) {
            for (int day = 1; day <= 28; day++) {
                h.assertTrue(SpringForestGoldPot.isPotDay(season, day) == (season == 0 && day == 17), "Wrong pot day");
            }
        }
        var logical = com.stardew.craft.api.v1.world.StardewLocations.find(
                ModDimensions.STARDEW_VALLEY.location(), SpringForestGoldPot.BANK);
        h.assertTrue(logical.filter(loc -> loc.id().getPath().equals("forest")).isPresent(), "Bank is outside the forest");
        h.succeed();
    }

    // The headless GameTestServer only loads vanilla dimensions. Run the shared bank, pickup
    // and wallet route on a dedicated server that loaded the actual valley and its region.
    @net.minecraft.gametest.framework.GameTestGenerator
    public static java.util.List<net.minecraft.gametest.framework.TestFunction> forestRoutes() {
        if (net.minecraftforge.gametest.ForgeGameTestHooks.isGametestServer()) return java.util.List.of();
        return java.util.List.of(new net.minecraft.gametest.framework.TestFunction(
                "spring_forest", "springbankgoldpot", "stardewcraft_utility_facing:ring_utilities", 160, 0,
                true, SpringForestGoldPotGameTests::springBankGivesOneHatAndPaysEachCoinIntoAFullInventory));
    }

    private static void springBankGivesOneHatAndPaysEachCoinIntoAFullInventory(GameTestHelper h) {
        var level = h.getLevel().getServer().getLevel(ModDimensions.STARDEW_VALLEY);
        var pos = SpringForestGoldPot.BANK;
        var ground = level.getBlockState(pos.below());
        var original = level.getBlockState(pos);
        var clock = StardewTimeManager.get();
        int year = clock.getCurrentYear(), season = clock.getCurrentSeason(), day = clock.getCurrentDay();
        var receipt = level.getDataStorage().computeIfAbsent(com.stardew.craft.port.PortSavedData.loader(SpringForestGoldPot.Visit.FACTORY), com.stardew.craft.port.PortSavedData.constructor(SpringForestGoldPot.Visit.FACTORY), "stardewcraft_forest_gold_pot");
        int oldReceipt = receipt.year;
        var collector = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "CoinCollector"));
        var second = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "CoinGuest"));
        var box = new AABB(pos).inflate(2);
        var before = level.getEntitiesOfClass(ItemEntity.class, box);
        try {
            clock.setCurrentYear(1); clock.setCurrentSeason(0); clock.setCurrentDay(17);
            receipt.year = -1;
            level.setBlockAndUpdate(pos.below(), Blocks.GRASS_BLOCK.defaultBlockState());
            level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
            SpringForestGoldPot.reconcile(level, pos, 0, 17, 1);
            h.assertTrue(level.getBlockState(pos).is(Blocks.STONE), "Replaced an occupied bank");
            level.removeBlock(pos, false);
            SpringForestGoldPot.reconcile(level, pos, 0, 17, 1);
            h.assertTrue(level.isEmptyBlock(pos), "Retried an occupied bank on the same day");
            clock.setCurrentYear(2);
            SpringForestGoldPot.reconcile(level, pos, 0, 17, 2);
            var pot = level.getBlockState(pos);
            h.assertTrue(pot.is(ModBlocks.SPRING_FOREST_GOLD_POT.get()), "No annual pot");
            collector.setPos(pos.getCenter()); second.setPos(pos.getCenter());
            var hit = new BlockHitResult(pos.getCenter(), Direction.UP, pos, false);
            PortBlockInteraction.stateUseWithoutItem(pot, level, collector, hit);
            PortBlockInteraction.stateUseWithoutItem(pot, level, second, hit);
            SpringForestGoldPot.reconcile(level, pos, 0, 17, 2);
            var drops = level.getEntitiesOfClass(ItemEntity.class, box, e -> !before.contains(e));
            var coins = drops.stream().filter(e -> e.getItem().is(ModItems.FOREST_GOLD_COIN.get())).toList();
            var hats = drops.stream().filter(e -> e.getItem().is(ModItems.LEPRECHAUN_HAT.get())).toList();
            h.assertTrue(level.isEmptyBlock(pos) && coins.size() == 9 && hats.size() == 1, "Duplicated or lost the annual reward");
            var data = PlayerDataManager.getPlayerData(collector);
            int initialMoney = data.getMoney();
            for (int i = 0; i < 36; i++) collector.getInventory().setItem(i, new ItemStack(Items.STONE,64));
            for (var coin : coins) {
                coin.setNoPickUpDelay(); coin.playerTouch(collector);
                h.assertTrue(!coin.isAlive(), "Full inventory blocked wallet pickup");
            }
            h.assertTrue(data.getMoney() == initialMoney + 225, "Wrong seasonal coin payment");
            com.stardew.craft.port.PortJava.getFirst(hats).setNoPickUpDelay();
            com.stardew.craft.port.PortJava.getFirst(hats).playerTouch(collector);
            h.assertTrue(com.stardew.craft.port.PortJava.getFirst(hats).isAlive(), "Full inventory lost the hat");
            com.stardew.craft.port.PortJava.getFirst(hats).playerTouch(second);
            h.assertTrue(second.getInventory().countItem(ModItems.LEPRECHAUN_HAT.get()) == 1, "Other player could not pick up the hat");
            var restored = SpringForestGoldPot.Visit.FACTORY.deserializer().apply(
                    receipt.save(new CompoundTag()), level.registryAccess());
            h.assertTrue(restored.year == 2, "Annual receipt lost on reload");
            SpringForestGoldPot.reconcile(level, pos, 0, 17, 3);
            SpringForestGoldPot.reconcile(level, pos, 0, 18, 3);
            h.assertTrue(level.isEmptyBlock(pos), "Unclaimed pot persisted after spring 17");
        } finally {
            level.getEntitiesOfClass(ItemEntity.class, box, e -> !before.contains(e)).forEach(ItemEntity::discard);
            level.setBlockAndUpdate(pos.below(), ground); level.setBlockAndUpdate(pos, original);
            receipt.year = oldReceipt; receipt.setDirty();
            clock.setCurrentYear(year); clock.setCurrentSeason(season); clock.setCurrentDay(day);
        }
        h.succeed();
    }
}
