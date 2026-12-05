package com.stardew.craft.block.utility;

import com.stardew.craft.item.ModItems;
import java.util.List;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.Item;

/** Pattern and source swatches are independent of the shared dye indices in old saves. */
public enum CushionStyle implements StringRepresentable {
    PLAIN("plain", new Swatch("color.minecraft.blue", 0x3481DB),
            new Swatch("color.minecraft.yellow", 0xE8881B), new Swatch("color.minecraft.green", 0x18B423),
            new Swatch("color.minecraft.red", 0xB63D3C), new Swatch("color.minecraft.brown", 0x904A27),
            new Swatch("color.minecraft.black", 0x3E3C56)),
    JOJA("joja", new Swatch("item.stardewcraft.joja_cushion", 0x1680D5),
            new Swatch("item.stardewcraft.gray_joja_cushion", 0xA09CA8)),
    WIZARD("wizard", new Swatch("item.stardewcraft.wizard_cushion", 0x774D2D),
            new Swatch("item.stardewcraft.dark_wizard_cushion", 0x633424)),
    JUNIMO("junimo", new Swatch("item.stardewcraft.junimo_cushion", 0x185423),
            new Swatch("item.stardewcraft.dark_junimo_cushion", 0x755834)),
    RETRO("retro", new Swatch("item.stardewcraft.retro_cushion", 0xD35227),
            new Swatch("item.stardewcraft.dark_retro_cushion", 0xB9341C));

    public record Swatch(String label, int rgb) {}

    private final String id;
    public final List<Swatch> swatches;

    CushionStyle(String id, Swatch... swatches) {
        this.id = id;
        this.swatches = List.of(swatches);
    }

    @Override
    public String getSerializedName() { return id; }

    public static CushionStyle byId(String id) {
        for (CushionStyle style : values()) if (style.id.equals(id)) return style;
        return PLAIN;
    }

    public Item item() {
        return switch (this) {
            case PLAIN -> ModItems.CUSHION.get();
            case JOJA -> ModItems.JOJA_CUSHION.get();
            case RETRO -> ModItems.RETRO_CUSHION.get();
            case JUNIMO -> ModItems.JUNIMO_CUSHION.get();
            case WIZARD -> ModItems.WIZARD_CUSHION.get();
        };
    }

    public int finish(int selection) {
        return selection >= 0 && selection < CushionBlock.ORIGINAL + swatches.size()
                ? selection : CushionBlock.ORIGINAL;
    }

    public int tint(int color) {
        // Themed source textures already contain their own highlights and coloured shadows.
        if (this != PLAIN && color >= CushionBlock.ORIGINAL) return 0xFFFFFFFF;
        return 0xFF000000 | WoodenChestColorPalette.tintRgbAt(color, WoodenChestColorPalette.TintMaterial.CUSHION);
    }
}
