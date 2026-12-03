package com.stardew.craft.gametest;

import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.decor.FloorDividerBlock;
import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.item.FloorDividerItem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("stardewcraft_surface_floor")
@PrefixGameTestTemplate(false)
public final class FloorDividerGameTests {
    @GameTest(templateNamespace="stardewcraft_surface_floor", template="ring_utilities")
    public static void positionUpdateKeepsBothHandedInteractionBounds(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(3, 2, 3));
        var rail = ModEntities.CARPET.get().create(level);
        helper.assertTrue(rail != null, "Missing carpet entity");
        for (var direction : Direction.Plane.HORIZONTAL) {
            for (int variant = 0; variant < 16; variant++) {
                var state = ModBlocks.FLOOR_DIVIDER.get().defaultBlockState()
                        .setValue(FloorDividerBlock.VARIANT, variant)
                        .setValue(FloorDividerBlock.FACING, direction);
                rail.setCarpetState(state);
                rail.setPos(pos.getX() + .5, pos.getY(), pos.getZ() + .5);
                var shape = state.getShape(level, pos).bounds().move(pos);
                var hit = rail.getBoundingBox();
                helper.assertTrue(shape.minX == hit.minX && shape.maxX == hit.maxX
                                && shape.minZ == hit.minZ && shape.maxZ == hit.maxZ,
                        "Position update lost the edge for variant " + variant + " facing " + direction);
                helper.assertTrue(rail.getPickResult().is(FloorDividerItem.stack(variant).getItem()),
                        "Pick block lost variant " + variant);
            }
        }
        helper.succeed();
    }
}
