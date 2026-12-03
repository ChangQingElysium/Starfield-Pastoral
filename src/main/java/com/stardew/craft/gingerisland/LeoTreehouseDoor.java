package com.stardew.craft.gingerisland;

import com.stardew.craft.block.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import java.util.Optional;

public final class LeoTreehouseDoor {
    static final BlockPos OUTSIDE = new BlockPos(226, 75, 1825);
    static final BlockPos INSIDE = new BlockPos(229, 48, 1828);

    private LeoTreehouseDoor() {}

    static boolean intact(Level level, BlockPos lower) {
        for (var half : DoubleBlockHalf.values()) {
            var state = level.getBlockState(half == DoubleBlockHalf.LOWER ? lower : lower.above());
            if (!state.is(ModBlocks.RED_BROWN_DOOR.get()) || state.getValue(DoorBlock.HALF) != half
                    || state.getValue(DoorBlock.FACING) != Direction.SOUTH) return false;
        }
        return true;
    }

    static Optional<Vec3> landing(ServerLevel level, BlockPos target, ServerPlayer player) {
        if (!level.hasChunkAt(target) || !level.getWorldBorder().isWithinBounds(target)
                || !level.getBlockState(target.below()).isFaceSturdy(level, target.below(), Direction.UP)
                || !level.getFluidState(target).isEmpty() || !level.getFluidState(target.above()).isEmpty()) return Optional.empty();
        var state = level.getBlockState(target);
        if (!state.isAir() && !state.is(GingerIslandBlocks.get("ginger_bamboo_mat"))
                && !state.is(GingerIslandBlocks.get("ginger_gourmand_woven_mat"))) return Optional.empty();
        var shape = state.getCollisionShape(level, target);
        double height = shape.isEmpty() ? 0 : shape.max(Direction.Axis.Y);
        if (height > .5) return Optional.empty();
        var feet = Vec3.atBottomCenterOf(target).add(0, height, 0);
        var bounds = AABB.ofSize(feet.add(0,.9,0), .6, 1.8, .6);
        return level.noCollision(player, bounds) && level.getEntities(player, bounds, entity -> !entity.isSpectator() && entity.canBeCollidedWith()).isEmpty()
                ? Optional.of(feet) : Optional.empty();
    }

}
