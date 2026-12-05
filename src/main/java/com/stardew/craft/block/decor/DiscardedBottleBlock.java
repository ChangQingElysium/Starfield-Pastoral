package com.stardew.craft.block.decor;

import com.stardew.craft.block.utility.UpholsteredChairBlock;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** The sky swatch restores the original blue glass and its green paper label. */
public final class DiscardedBottleBlock extends PaintedFloorClutterBlock {
    private static final int BLUE = 3;
    private static final VoxelShape OUTLINE = Shapes.or(
            box(2.5, 0.5, 2.5, 6, 3.5, 6), box(4, 1, 4, 8, 3, 8),
            box(6, 0, 6, 10.5, 4, 10.5), box(8, 0, 8, 12, 4, 12),
            box(10, 0, 10, 14, 4, 14));

    public DiscardedBottleBlock(Properties properties) {
        super(properties, "stardewcraft:block/trash/discarded_bottle", OUTLINE);
    }

    public static float itemModel(ItemStack stack) {
        return switch (UpholsteredChairBlock.itemFinish(stack)) {
            case 0 -> 0;
            case BLUE -> 0.5F;
            default -> 1;
        };
    }

    public static String itemName(ItemStack stack) {
        return switch (UpholsteredChairBlock.itemFinish(stack)) {
            case 0 -> "block.stardewcraft.discarded_bottle";
            case BLUE -> "item.stardewcraft.discarded_bottle_blue";
            default -> "item.minecraft.glass_bottle";
        };
    }
}
