package com.stardew.craft.menu;

import com.stardew.craft.port.PortItemData;
import com.stardew.craft.item.crop.FlowerColorPalette;
import com.stardew.craft.item.SpecificBaitItem;
import com.stardew.craft.item.artisan.FlavoredArtisanDrinkItem;
import com.stardew.craft.item.artisan.PreservesItem;
import com.stardew.craft.item.artisan.SmokedFishItem;
import com.stardew.craft.item.cosmetic.StardewCosmeticItem;
import com.stardew.craft.port.net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import com.stardew.craft.port.net.minecraft.world.item.component.DyedItemColor;

record TailoringDye(int color, float strength) {
    static boolean accepts(ItemStack clothing) {
        return clothing.getItem() instanceof StardewCosmeticItem && com.stardew.craft.port.PortItemProperties.has(clothing.getItem(), DataComponents.DYED_COLOR);
    }

    static boolean opensPicker(ItemStack spool) {
        return !spool.isEmpty() && TailoringRecipes.tags(spool).contains("color_prismatic");
    }

    static boolean isSpool(ItemStack spool) {
        return opensPicker(spool) || from(spool) != null;
    }

    static TailoringDye from(ItemStack spool) {
        if (spool.isEmpty()) return null;
        var tags = TailoringRecipes.tags(spool);
        if (tags.contains("color_prismatic")) return null;
        float strength = tags.contains("dye_strong") ? 1F : tags.contains("dye_medium") ? .5F : .25F;
        var palette = FlowerColorPalette.forItem(spool.getItem());
        if (palette != null) {
            Integer variant = palette.storedColor(spool);
            if (variant != null) return new TailoringDye(palette.tint(variant), strength);
        }
        int color = -1;
        if (spool.getItem() instanceof PreservesItem item) color = item.getColor(spool);
        else if (spool.getItem() instanceof FlavoredArtisanDrinkItem item) color = item.getColor(spool);
        else if (spool.getItem() instanceof SpecificBaitItem item) color = item.getColor(spool);
        else if (spool.getItem() instanceof SmokedFishItem fish) {
            var sourceDye = from(new ItemStack(fish.getSourceItem()));
            color = sourceDye == null ? 0xFFA500 : sourceDye.color();
        }
        if (color >= 0) return new TailoringDye(color, strength);
        for (String tag : tags) {
            color = switch (tag) {
                case "color_black" -> 0x2D2D2D;
                case "color_gray" -> 0x808080;
                case "color_white" -> 0xFFFFFF;
                case "color_pink" -> 0xFFA3BA;
                case "color_red" -> 0xDC0000;
                case "color_orange" -> 0xFF8000;
                case "color_yellow" -> 0xFFE600;
                case "color_green" -> 0x0A8F00;
                case "color_blue" -> 0x2E55B7;
                case "color_purple" -> 0x7329B5;
                case "color_brown" -> 0x824925;
                case "color_light_cyan" -> 0xB4FFFF;
                case "color_cyan" -> 0x00FFFF;
                case "color_aquamarine" -> 0x7FFFD4;
                case "color_sea_green" -> 0x2E8B57;
                case "color_lime" -> 0x00FF00;
                case "color_yellow_green" -> 0xADFF2F;
                case "color_pale_violet_red" -> 0xDB7093;
                case "color_salmon" -> 0xFF555F;
                case "color_jade" -> 0x829E5D;
                case "color_sand" -> 0xFFDEAD;
                case "color_poppyseed" -> 0x522F99;
                case "color_dark_red" -> 0x8B0000;
                case "color_dark_orange" -> 0xFF8C00;
                case "color_dark_yellow" -> 0xB8860B;
                case "color_dark_green" -> 0x006400;
                case "color_dark_blue" -> 0x00008B;
                case "color_dark_purple" -> 0x9400D3;
                case "color_dark_pink" -> 0xFF1493;
                case "color_dark_cyan" -> 0x008B8B;
                case "color_dark_gray" -> 0xA9A9A9;
                case "color_dark_brown" -> 0x8B4513;
                case "color_gold" -> 0xFFD700;
                case "color_copper" -> 0xB35500;
                case "color_iron" -> 0xC5D5E0;
                case "color_iridium" -> 0x690FFF;
                default -> -1;
            };
            if (color >= 0) return new TailoringDye(color, strength);
        }
        return null;
    }

    ItemStack apply(ItemStack garment, boolean freshlySewn) {
        ItemStack result = garment.copyWithCount(1);
        int old = DyedItemColor.getOrDefault(result, 0xFFFFFF);
        int rgb = color;
        if (!freshlySewn && strength < 1F) {
            rgb = 0;
            for (int shift = 0; shift <= 16; shift += 8) {
                int start = old >> shift & 255;
                int target = color >> shift & 255;
                float step = strength * 255;
                rgb |= (int)(start + com.stardew.craft.port.PortJava.clamp(target - start, -step, step)) << shift;
            }
        }
        PortItemData.set(result, DataComponents.DYED_COLOR, new DyedItemColor(rgb, true));
        return result;
    }
}
