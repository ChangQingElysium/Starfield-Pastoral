package com.stardew.craft.shop;

import com.stardew.craft.core.ModDimensions;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;

/** The floor tiles on which a customer can be served. Staff and side aisles are outside. */
public record ShopCounterFront(int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
    public static ShopCounterFront southOf(BlockPos counter, int halfWidth, int depth) {
        return new ShopCounterFront(counter.getX() - halfWidth, counter.getY() - 1, counter.getZ() + 1,
                counter.getX() + halfWidth, counter.getY() + 1, counter.getZ() + depth);
    }

    public boolean contains(ServerPlayer player) {
        if (player == null || player.level().dimension() != ModDimensions.STARDEW_VALLEY) return false;
        BlockPos feet = player.blockPosition();
        return feet.getX() >= minX && feet.getX() <= maxX && feet.getY() >= minY && feet.getY() <= maxY
                && feet.getZ() >= minZ && feet.getZ() <= maxZ;
    }
}
