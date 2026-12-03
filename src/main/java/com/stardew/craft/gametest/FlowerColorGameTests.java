package com.stardew.craft.gametest;

import com.stardew.craft.port.PortItemData;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.crop.StardewCropBlock;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.item.quality.QualityHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import com.stardew.craft.port.net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import com.stardew.craft.port.net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("stardewcraft_blue_jazz")
@PrefixGameTestTemplate(false)
public final class FlowerColorGameTests {
    private record Flower(StardewCropBlock crop, Item flower, int... sprites) {}

    @GameTest(templateNamespace = "stardewcraft_blue_jazz", template = "ring_utilities")
    public static void matureColorMatchesInventorySpriteAndReplantedFlower(GameTestHelper h) {
        var level = h.getLevel();
        var player = FakePlayerFactory.getMinecraft(level);
        var previous = player.getMainHandItem();
        var soil = h.absolutePos(new BlockPos(3, 1, 3));
        var plant = soil.above();
        var hand = InteractionHand.MAIN_HAND;
        level.setBlockAndUpdate(soil, ModBlocks.DIRT.get().defaultBlockState());
        var flowers = new Flower[]{
                new Flower((StardewCropBlock) ModBlocks.FAIRY_ROSE_CROP.get(), ModItems.FAIRY_ROSE.get(), 1, 2, 0, 5, 4, 3),
                new Flower((StardewCropBlock) ModBlocks.TULIP_CROP.get(), ModItems.TULIP.get(), 2, 1, 0, 4, 3),
                new Flower((StardewCropBlock) ModBlocks.BLUE_JAZZ_CROP.get(), ModItems.BLUE_JAZZ.get(), 3, 4, 1, 0, 5, 2),
                new Flower((StardewCropBlock) ModBlocks.POPPY_CROP.get(), ModItems.POPPY.get(), 2, 0, 1),
                new Flower((StardewCropBlock) ModBlocks.SUMMER_SPANGLE_CROP.get(), ModItems.SUMMER_SPANGLE.get(), 1, 2, 3, 4, 5, 0)
        };
        try {
            for (var flower : flowers) {
                var color = (IntegerProperty) flower.crop.getStateDefinition().getProperty("color");
                for (int index = 0; index < flower.sprites.length; index++) {
                    int sprite = flower.sprites[index];
                    var state = flower.crop.defaultBlockState().setValue(StardewCropBlock.AGE, 3).setValue(color, index);
                    var preview = flower.crop.getAutomationHarvestPreview(state);
                    var sample = flower.crop.getCloneItemStack(level, plant, state);
                    h.assertTrue(ItemStack.isSameItemSameTags(preview, sample), "Pick block differs from harvest preview");
                    h.assertTrue(preview.is(flower.flower) && PortItemData.get(preview, DataComponents.CUSTOM_DATA).copyTag().getInt("FlowerColor") == sprite,
                            "Wrong icon for " + flower.flower + " plant " + index);
                    for (int quality : new int[]{0, 1, 2, 3}) {
                        QualityHelper.setQuality(preview, quality);
                        h.assertTrue(PortItemData.get(preview, DataComponents.CUSTOM_MODEL_DATA).value() == 100 + quality * 10 + sprite,
                                "Quality changed flower hue");
                    }
                    // Older stacks may only have the model override. Bare stacks show inventory sprite zero.
                    var old = new ItemStack(flower.flower);
                    if (sprite != 0) PortItemData.set(old, DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(120 + sprite));
                    player.setItemInHand(hand, old);
                    old.useOn(new UseOnContext(player, hand, new BlockHitResult(Vec3.atCenterOf(soil), Direction.UP, soil, false)));
                    h.assertTrue(level.getBlockState(plant).is(flower.crop) && level.getBlockState(plant).getValue(color) == index,
                            "Replant changed hue of saved sprite " + sprite + " for " + flower.flower);
                    level.removeBlock(plant, false);
                }
            }
            h.succeed();
        } finally {
            player.setItemInHand(hand, previous);
        }
    }
}
