package com.stardew.craft.item.crop;

import com.stardew.craft.port.PortItemData;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.item.catalog.StardewItemDisplayStacks;
import com.stardew.craft.port.net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;

/** Mature model order follows Data/Crops.TintColors. The shipped inventory sprites have their own order. */
public enum FlowerColorPalette {
    FAIRY_ROSE(new int[]{1, 2, 0, 5, 4, 3}, new int[]{0xBB00FF, 0x7789FF, 0x47E3FF, 0xFF7F90, 0xCDB2FF, 0x8C77FF}),
    TULIP(new int[]{2, 1, 0, 4, 3}, new int[]{0xFFBAFF, 0xDFBFFF, 0xFFF600, 0xFF5000, 0xFF9EC1}),
    BLUE_JAZZ(new int[]{3, 4, 1, 0, 5, 2}, new int[]{0x237FFF, 0x6D83FF, 0x70CFFF, 0xBFE4FF, 0x5E79FF, 0x2896FF}),
    POPPY(new int[]{2, 0, 1}, new int[]{0xFF0000, 0xFEFEFE, 0xFFAA00}),
    SUMMER_SPANGLE(new int[]{1, 2, 3, 4, 5, 0}, new int[]{0x00D0FF, 0x63FFD2, 0xFFD400, 0xFF907A, 0xFF00EE, 0xCE5BFF});

    private final int[] itemByBlock;
    private final int[] tintByBlock;
    private final int[] blockByItem;

    FlowerColorPalette(int[] itemByBlock, int[] tintByBlock) {
        this.itemByBlock = itemByBlock;
        this.tintByBlock = tintByBlock;
        this.blockByItem = new int[itemByBlock.length];
        for (int i = 0; i < itemByBlock.length; i++) blockByItem[itemByBlock[i]] = i;
    }

    @Nullable
    public static FlowerColorPalette forItem(Item item) {
        if (item == ModItems.FAIRY_ROSE.get()) return FAIRY_ROSE;
        if (item == ModItems.TULIP.get()) return TULIP;
        if (item == ModItems.BLUE_JAZZ.get()) return BLUE_JAZZ;
        if (item == ModItems.POPPY.get()) return POPPY;
        if (item == ModItems.SUMMER_SPANGLE.get()) return SUMMER_SPANGLE;
        return null;
    }

    public int itemColor(int blockColor) {
        return itemByBlock[blockColor];
    }

    public int blockColor(int itemColor) {
        return blockByItem[itemColor >= 0 && itemColor < blockByItem.length ? itemColor : 0];
    }

    @Nullable
    public Integer storedColor(ItemStack stack) {
        Integer color = StardewItemDisplayStacks.getFlowerColor(stack);
        if (color == null) {
            var model = PortItemData.get(stack, DataComponents.CUSTOM_MODEL_DATA);
            if (model != null && model.value() >= 100 && model.value() < 200) color = model.value() % 10;
        }
        return color != null && color >= 0 && color < itemByBlock.length ? color : null;
    }

    public int tint(int itemColor) {
        return tintByBlock[blockColor(itemColor)];
    }
}
