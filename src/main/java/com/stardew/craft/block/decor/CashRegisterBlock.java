package com.stardew.craft.block.decor;

import net.minecraft.world.phys.shapes.Shapes;

/** The catalogue register occupies the worktop and keeps its painted casing when moved. */
public final class CashRegisterBlock extends PaintedCounterPropBlock {
    public CashRegisterBlock(Properties properties) {
        super(properties, "stardewcraft:block/cash_register/original", Shapes.or(
                box(1, 0, 3, 15, 4, 13), box(1, 4, 3, 15, 6, 8),
                box(6, 6, 4, 10, 7, 7), box(7, 7, 4, 9, 10, 6),
                box(4, 10, 4, 12, 14, 7), box(4, 11, 3, 12, 13, 4),
                box(5, 5, 8, 11, 6, 9), box(8, 4, 10, 12, 5, 11),
                box(4, 4, 9, 7, 5, 11), box(6, 1, 13, 10, 2, 14)));
    }
}
