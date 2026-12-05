package com.stardew.craft.fishing;

import com.stardew.craft.gingerisland.VolcanoPassages;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;

/** Shared surface checks for the rod, its float and the line shown to spectators. */
public final class FishingSurface {
    private FishingSurface() {}

    public static boolean isCalderaLava(Level level, BlockPos pos, FluidState fluid) {
        return fluid.is(FluidTags.LAVA) && VolcanoPassages.calderaAt(level, pos);
    }

    public static boolean belowFloat(Level level, Vec3 position) {
        var pos = BlockPos.containing(position.add(0, -.08, 0));
        var fluid = level.getFluidState(pos);
        return fluid.is(FluidTags.WATER) || isCalderaLava(level, pos, fluid) || TownFountainFishing.afloat(level, position);
    }

    public static boolean isAfloat(Entity hook) {
        return hook.isInWater() || TownFountainFishing.afloat(hook.level(), hook.position())
                || VolcanoPassages.calderaAt(hook.level(), hook.blockPosition())
                && belowFloat(hook.level(), hook.position());
    }
}
