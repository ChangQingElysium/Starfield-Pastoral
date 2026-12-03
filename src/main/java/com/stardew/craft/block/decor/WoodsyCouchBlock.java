package com.stardew.craft.block.decor;

import net.minecraft.world.phys.shapes.Shapes;

public final class WoodsyCouchBlock extends FixedSeatFurnitureBlock {
    public WoodsyCouchBlock() {
        super("stardewcraft:block/decor/penny/woodsy_couch/0", 3, 13,
                Shapes.or(box(1,0,0,47,13,15),box(1,13,12,47,27,16),
                        box(1,13,1,4,16,12),box(44,13,1,47,16,12)));
    }
}
