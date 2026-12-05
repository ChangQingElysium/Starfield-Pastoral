package com.stardew.craft.block.decor;

import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class WizardFireplaceBlock extends PaintedFireplaceBlock {
    private static final VoxelShape BODY = buildShape();

    public WizardFireplaceBlock() {
        super("stardewcraft:block/decor/wizard_fireplace/body_0", 64);
    }

    private static VoxelShape buildShape() {
        VoxelShape hearth = Shapes.or(
                box(2, 0, 1, 30, 3, 15), box(5, 3, 1.5, 27, 4, 4.5),
                box(3, 3, 2, 7, 18, 12), box(25, 3, 2, 29, 18, 12),
                box(4.5, 3, 12, 27.5, 18, 14), box(9, 3, 5, 23, 7, 11),
                box(7, 15, 2, 10, 18, 12), box(22, 15, 2, 25, 18, 12),
                box(4, 18, 2, 28, 22, 14), box(14.5, 16.5, 1.25, 17.5, 21.5, 4.25),
                box(2.5, 22, 1, 29.5, 24, 15), box(5, 24, 2, 27, 25, 14),
                box(8, 25, 2, 24, 27, 14), box(13, 27, 4.5, 21, 29, 12.5));
        // Follow the three differently angled lengths without filling the
        // recesses on either side of the elbow or sealing the upper opening.
        for (int bottom = 28; bottom < 64; bottom += 2) {
            double y = bottom + 1;
            double x = y < 39 ? 17 - (y - 28) * .4142
                    : y < 54 ? 12.44 + (y - 39) * .4142 : 18.65 - (y - 54) * .4142;
            double radius = bottom == 38 || bottom == 52 || bottom == 62 ? 3.5 : 3;
            double top = Math.min(63.5, bottom + 2);
            if (bottom < 54) {
                hearth = Shapes.or(hearth, box(x-radius, bottom, 8.5-radius, x+radius, top, 8.5+radius));
            } else {
                hearth = Shapes.or(hearth,
                        box(x-radius, bottom, 8.5-radius, x+radius, top, 9.5-radius),
                        box(x-radius, bottom, 7.5+radius, x+radius, top, 8.5+radius),
                        box(x-radius, bottom, 9.5-radius, x-radius+1, top, 7.5+radius),
                        box(x+radius-1, bottom, 9.5-radius, x+radius, top, 7.5+radius));
            }
        }
        return hearth.optimize();
    }

    @Override protected VoxelShape canonicalShape() { return BODY; }
}
