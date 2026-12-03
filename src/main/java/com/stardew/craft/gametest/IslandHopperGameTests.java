package com.stardew.craft.gametest;

import com.mojang.authlib.GameProfile;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.blockentity.HeavyFurnaceBlockEntity;
import com.stardew.craft.blockentity.IslandHopperBlockEntity;
import com.stardew.craft.gingerisland.GingerIslandBlocks;
import com.stardew.craft.gingerisland.IslandHopperBlock;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.menu.WoodenChestMenu;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("stardewcraft_qi_props")
@PrefixGameTestTemplate(false)
public final class IslandHopperGameTests {
    @GameTest(templateNamespace="stardewcraft_qi_props", template="empty")
    public static void heavyFurnaceConsumesSupplementaryCoalOnlyWithAFullBatch(GameTestHelper test) {
        var level = test.getLevel();
        var root = test.absolutePos(new BlockPos(7, 2, 7));
        var player = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "Hopper recipe"));
        var block = GingerIslandBlocks.get(IslandHopperBlock.ID);
        level.setBlockAndUpdate(root, block.defaultBlockState().setValue(MapDecorStaticBlock.FACING, Direction.EAST));
        level.setBlockAndUpdate(root.east(), ModBlocks.HEAVY_FURNACE.get().defaultBlockState());
        var hopper = (IslandHopperBlockEntity) level.getBlockEntity(root);
        var furnace = (HeavyFurnaceBlockEntity) level.getBlockEntity(root.east());
        var menu = (WoodenChestMenu) hopper.createMenu(1, player.getInventory(), player);
        menu.getSlot(0).set(new ItemStack(ModItems.COAL.get(), 2));
        menu.getSlot(1).set(new ItemStack(ModItems.COPPER_ORE.get(), 25));
        player.getInventory().setItem(0, new ItemStack(ModItems.COAL.get(), 8));
        menu.removed(player);
        test.assertTrue(!furnace.isWorking() && menu.getSlot(1).getItem().getCount() == 25
                && menu.getSlot(0).getItem().getCount() == 2, "Missing coal moved part of a recipe");
        menu = (WoodenChestMenu) hopper.createMenu(2, player.getInventory(), player);
        menu.getSlot(2).set(new ItemStack(ModItems.COAL.get(), 2));
        menu.getSlot(3).set(new ItemStack(Items.FLINT));
        menu.removed(player);
        test.assertTrue(furnace.isWorking() && menu.getSlot(0).getItem().isEmpty() && menu.getSlot(1).getItem().isEmpty()
                && menu.getSlot(2).getItem().getCount() == 1 && menu.getSlot(3).getItem().is(Items.FLINT),
                "Heavy furnace failed to consume exactly one multi-slot recipe");
        test.assertTrue(player.getInventory().getItem(0).getCount() == 8 && furnace.getAutomationExtraDrop().isEmpty(),
                "Hopper borrowed from player or preloaded the separate pipe buffer");
        var recovered = com.stardew.craft.item.artisan.DeconstructorRecipes.output(new ItemStack(block));
        test.assertTrue(recovered.is(ModItems.RADIOACTIVE_BAR.get()) && recovered.getCount() == 1, "Deconstructor material");
        test.assertTrue(furnace.applyFairyDust(), "Expected working furnace");
        for (int i = 0; i < player.getInventory().items.size(); i++)
            player.getInventory().setItem(i, new ItemStack(Items.COBBLESTONE, 64));
        com.stardew.craft.blockentity.UtilityDropHelper.tryHarvest(level, root.east(), player, furnace::isReady, furnace::harvestOne);
        test.assertTrue(furnace.isReady(), "A full backpack must leave finished goods in a hopper-fed machine");
        test.succeed();
    }

    @GameTest(templateNamespace="stardewcraft_qi_props", template="empty")
    public static void onlyMachineAtTheOutletCanRequestAnotherBatch(GameTestHelper test) {
        var level = test.getLevel();
        var root = test.absolutePos(new BlockPos(8, 2, 8));
        var player = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "Hopper facing"));
        level.setBlockAndUpdate(root, GingerIslandBlocks.get(IslandHopperBlock.ID).defaultBlockState()
                .setValue(MapDecorStaticBlock.FACING, Direction.WEST));
        level.setBlockAndUpdate(root.west(), ModBlocks.KEG.get().defaultBlockState());
        var hopper = (IslandHopperBlockEntity) level.getBlockEntity(root);
        var menu = (WoodenChestMenu) hopper.createMenu(1, player.getInventory(), player);
        menu.removed(player);
        menu.getSlot(0).set(new ItemStack(ModItems.COFFEE_BEAN.get(), 10));
        IslandHopperBlockEntity.afterHarvest(level, root.east(), player);
        test.assertTrue(menu.getSlot(0).getItem().getCount() == 10, "Opposite machine stole a batch");
        IslandHopperBlockEntity.afterHarvest(level, root.west(), player);
        IslandHopperBlockEntity.afterHarvest(level, root.west(), player);
        test.assertTrue(menu.getSlot(0).getItem().getCount() == 5, "Repeated requests must start at most one keg batch");
        test.succeed();
    }
    @GameTest(templateNamespace="stardewcraft_qi_props", template="empty")
    public static void bothBakedCellsTrackTheMovingLid(GameTestHelper test) {
        var level = test.getLevel();
        var root = test.absolutePos(new BlockPos(8, 2, 8));
        var player = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "Hopper lid"));
        var state = GingerIslandBlocks.get(IslandHopperBlock.ID).defaultBlockState();
        var open = net.minecraft.world.level.block.state.properties.BlockStateProperties.OPEN;
        level.setBlockAndUpdate(root, state);
        level.setBlockAndUpdate(root.above(), state.setValue(MapDecorStaticBlock.PART, MapDecorStaticBlock.Part.EXTENSION));
        var hopper = (IslandHopperBlockEntity)level.getBlockEntity(root);
        var menu = hopper.createMenu(1, player.getInventory(), player);
        test.assertTrue(level.getBlockState(root).getValue(open) && level.getBlockState(root.above()).getValue(open),
                "Upper cell still draws the closed lid during opening");
        menu.removed(player);
        test.runAfterDelay(6, () -> {
            test.assertTrue(!level.getBlockState(root).getValue(open) && !level.getBlockState(root.above()).getValue(open),
                    "Closed machine must return to both baked cells after the animation");
            test.succeed();
        });
    }
    private IslandHopperGameTests() {}
}
