package com.stardew.craft.block.decor;

import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class JunimoFireplaceBlock extends PaintedFireplaceBlock {
    private static final VoxelShape BODY = kilnShape();

    public JunimoFireplaceBlock() {
        super("stardewcraft:block/decor/junimo_fireplace/body_0", 37);
    }

    private static VoxelShape kilnShape() {
        VoxelShape hearth = Shapes.or(
                box(3, 0, 4, 29, 4, 15), box(6, 0, 1, 26, 4, 4),
                box(3.5, .25, 2.5, 7.5, 4.25, 6.5), box(24.5, .25, 2.5, 28.5, 4.25, 6.5),
                box(2, 4, 3, 7, 15, 14), box(25, 4, 3, 30, 15, 14), box(6, 4, 12, 26, 17, 15),
                box(9, 4, 5, 23, 8, 11), box(6, 11, 2.75, 10, 17, 6.75), box(22, 11, 2.75, 26, 17, 6.75),
                box(10, 15, 3.5, 22, 18, 6.5), box(14, 14.5, 3, 18, 19.5, 6),
                box(7, 14, 5, 25, 20, 14), box(9, 20, 5.5, 23, 26, 13.5), box(12, 26, 6, 20, 32, 13),
                box(10.5, 32.5, 3.25, 21.5, 36.5, 6.25), box(10.5, 32.5, 10.25, 21.5, 36.5, 13.25),
                box(10.5, 32.5, 6.25, 13.5, 36.5, 10.25), box(18.5, 32.5, 6.25, 21.5, 36.5, 10.25));
        // Short horizontal slices follow the two 22.5-degree shoulders.
        for (int y = 13; y < 35; y += 3) {
            double center = 4 + (y + 1.5 - 14) * Math.tan(Math.PI / 8);
            int top = Math.min(y + 3, 35);
            hearth = Shapes.or(hearth,
                    box(center - 2.7, y, 1.75, center + 2.7, top, 13.75),
                    box(32 - center - 2.7, y, 2.25, 32 - center + 2.7, top, 14.25));
        }
        return hearth.optimize();
    }

    @Override protected VoxelShape canonicalShape() { return BODY; }
}
