package com.stardew.craft.item.cosmetic;

import com.stardew.craft.port.PortItemData;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.port.net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import com.stardew.craft.port.net.minecraft.world.item.component.DyedItemColor;

public class StardewShirtItem extends StardewCosmeticItem {
    private final ResourceLocation wornTexture;
    private final ResourceLocation dyeMask;
    public enum ShirtCut { SHORT_SLEEVES, OPEN_JACKET, SAILOR, SLEEVELESS, TURTLENECK, FIELD_SATCHEL, LONG_SLEEVES, BIN_SHELL, PONCHO, BREASTPLATE, HOODIE, WAISTCOAT, PENDANT, LONG_PENDANT, LONG_WAISTCOAT }

    private final ShirtCut cut;

    public StardewShirtItem(String vanillaId, int sellPrice, Properties properties) {
        super(StardewCosmeticSlot.SHIRT, vanillaId, sellPrice, properties);
        this.cut = ShirtCut.SHORT_SLEEVES;
        this.wornTexture = null;
        this.dyeMask = null;
    }

    public StardewShirtItem(String name, String vanillaId, int sellPrice, ShirtCut cut, Properties properties) {
        this(name, vanillaId, sellPrice, cut, false, properties);
    }

    public StardewShirtItem(String name, String vanillaId, int sellPrice, ShirtCut cut,
                            boolean hasDyeMask, Properties properties) {
        super(StardewCosmeticSlot.SHIRT, vanillaId, sellPrice, properties);
        this.cut = cut;
        dyeMask = hasDyeMask ? new ResourceLocation(
                StardewCraft.MODID, "textures/entity/player/" + name + "_dye.png") : null;
        wornTexture = new ResourceLocation(
                StardewCraft.MODID, "textures/entity/player/" + name + ".png");
    }

    public boolean isPrismatic() {
        return switch (getVanillaId()) {
            case "1223", "1997", "1998", "1999" -> true;
            default -> false;
        };
    }

    public int fabricColor(ItemStack stack) {
        // The cowboy poncho accepts dye, but its original dye sprite is entirely transparent.
        if (cut == ShirtCut.PONCHO) return 0xFFFFFFFF;
        var defaultDye = PortItemData.get(getDefaultInstance(), DataComponents.DYED_COLOR);
        if (defaultDye == null) return 0xFFFFFFFF;
        return 0xFF000000 | DyedItemColor.getOrDefault(stack, defaultDye.rgb());
    }

    @javax.annotation.Nullable
    public ResourceLocation dyeMask() { return dyeMask; }

    public int itemLayerColor(ItemStack stack, int layer) {
        return dyeMask != null && layer == 0 ? 0xFFFFFFFF : fabricColor(stack);
    }

    public ShirtCut cut() { return cut; }

    @javax.annotation.Nullable
    public ResourceLocation wornTexture() {
        return wornTexture;
    }
}
