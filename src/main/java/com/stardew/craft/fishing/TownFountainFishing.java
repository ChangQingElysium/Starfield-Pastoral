package com.stardew.craft.fishing;

import com.stardew.craft.api.v1.world.StardewLocations;
import com.stardew.craft.block.decor.ParkFountainBlock;
import com.stardew.craft.block.decor.ParkFountainSeasons;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.time.StardewTimeManager;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** The park basin renders animated water without placing a fluid in its stone cells. */
public final class TownFountainFishing {
    private static final ResourceLocation TOWN = ResourceLocation.parse("stardewcraft:town");
    private static final double SURFACE = 12.0 / 16;

    private TownFountainFishing() {}

    private static boolean basin(Level level, BlockPos pos, double x, double z) {
        if (level.dimension() != ModDimensions.STARDEW_VALLEY) return false;
        var state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof ParkFountainBlock fountain)
                || state.getValue(ParkFountainBlock.CELL) >= 25) return false;
        int season = level.isClientSide ? ParkFountainSeasons.clientSeason() : StardewTimeManager.get().getCurrentSeason();
        if (!ParkFountainSeasons.flows(season)) return false;
        var root = fountain.findMainPos(level, pos, state);
        if (root == null || Math.abs(x - root.getX() - .5) > 34.0 / 16
                || Math.abs(z - root.getZ() - .5) > 34.0 / 16) return false;
        if (!level.isClientSide && !StardewLocations.get(TOWN)
                .map(town -> town.contains(level.dimension().location(), root)).orElse(false)) return false;
        // A vertical ray must meet the basin floor below the water. This excludes the
        // clipped corners, projecting stone rim and central pedestal in every rotation.
        var hit = state.getCollisionShape(level, pos).clip(
                new Vec3(x, pos.getY() + 1, z), new Vec3(x, pos.getY() - .01, z), pos);
        return hit != null && hit.getLocation().y < pos.getY() + SURFACE;
    }

    public static boolean afloat(Level level, Vec3 point) {
        BlockPos pos = BlockPos.containing(point);
        return Math.abs(point.y - pos.getY() - SURFACE) < .01 && basin(level, pos, point.x, point.z);
    }

    public static void settle(Entity hook) {
        BlockPos pos = hook.blockPosition();
        double y = pos.getY() + SURFACE;
        if (hook.getY() > y || hook.yo < y - .01 || !basin(hook.level(), pos, hook.getX(), hook.getZ())) return;
        hook.setPos(hook.getX(), y, hook.getZ());
        hook.setDeltaMovement(Vec3.ZERO);
    }

    /** Data/Locations Town, Fountain priorities -20 and -10. Both catches are repeatable. */
    public static ItemStack roll(RandomSource random) {
        if (random.nextDouble() < .1) return ModItems.DECORATIVE_TRASH_CAN.toStack();
        return random.nextBoolean() ? ModItems.WOOD_NORMAL.toStack() : ModItems.STONE.toStack();
    }
}
