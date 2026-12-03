package com.stardew.craft.npc.runtime;

import com.stardew.craft.client.ClientPlayerDataCache;
import com.stardew.craft.core.ModDimensions;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

import java.util.Arrays;

/** Footprint of the surface tidal beach, its bridge mouth, and the planked pier with its wider tip. */
public final class TidepoolShore {
    private static final int FIRST_Z = 77;
    private static final int LAST_Z = 160;
    private static final int LOWEST_Y = 48;
    private record Span(int west, int east) {}
    private static final Span[] ROWS = new Span[LAST_Z - FIRST_Z + 1];

    static {
        // Northern sand meets the public grass on a different grid cell on each row.
        span(77, 77, 108, 116);
        span(78, 78, 106, 118);
        span(79, 79, 105, 121);
        span(80, 80, 103, 122);
        span(81, 81, 102, 123);
        span(82, 82, 101, 124);
        span(83, 83, 100, 125);
        span(84, 84, 99, 127);
        span(85, 85, 98, 128);
        span(86, 86, 98, 157);
        span(87, 87, 98, 154);
        // Include the creek-side lip and the approaches to the bridge.
        span(88, 88, 97, 139);
        span(89, 91, 97, 138);
        span(92, 104, 97, 137);
        span(105, 107, 92, 137);
        span(108, 117, 97, 137);
        span(118, 122, 97, 136);
        span(123, 126, 97, 135);
        span(127, 128, 97, 134);
        span(129, 130, 97, 133);
        span(131, 131, 99, 132);
        span(132, 132, 101, 130);
        span(133, 133, 105, 127);
        span(134, 155, 121, 125);
        span(156, 160, 117, 127);
    }

    private TidepoolShore() {}

    private static void span(int first, int last, int west, int east) {
        Arrays.fill(ROWS, first - FIRST_Z, last - FIRST_Z + 1, new Span(west, east));
    }

    static boolean contains(int x, int z) {
        if (z < FIRST_Z || z > LAST_Z) return false;
        var row = ROWS[z - FIRST_Z];
        return x >= row.west && x <= row.east;
    }

    private static boolean edge(int x, int z) {
        return contains(x, z) && !(contains(x - 1, z) && contains(x + 1, z)
                && contains(x, z - 1) && contains(x, z + 1));
    }

    /** Same movement collision on the controlling client and on the server. Never writes a world block. */
    public static boolean blocksMovement(Entity mover, BlockPos pos) {
        int z = pos.getZ();
        if (z < FIRST_Z || z > LAST_Z || pos.getX() < 92 || pos.getX() > 157 || pos.getY() < LOWEST_Y
                || mover == null || mover.level().dimension() != ModDimensions.STARDEW_VALLEY) return false;
        if (!(mover instanceof Player) && mover.getControllingPassenger() == null) return false;
        if (!edge(pos.getX(), z) && !(pos.getY() == LOWEST_Y && contains(pos.getX(), z))) return false;
        Entity rider = mover instanceof Player ? mover : mover.getControllingPassenger();
        if (rider instanceof ServerPlayer player) return !EastBeachBridge.repaired(player);
        return rider instanceof Player player && player.isLocalPlayer()
                && !ClientPlayerDataCache.hasMailFlag(EastBeachBridge.REPAIRED);
    }

    static void enforce(ServerPlayer player) {
        var here = player.blockPosition();
        if (player.level().dimension() != ModDimensions.STARDEW_VALLEY || here.getY() < LOWEST_Y
                || here.getX() < 89 || here.getX() > 160 || here.getZ() < FIRST_Z - 3 || here.getZ() > LAST_Z + 3
                || EastBeachBridge.repaired(player)) return;
        if (!contains(here.getX(), here.getZ())) {
            if (player.horizontalCollision && player.tickCount % 30 == 0
                    && (edge(here.getX() + 1, here.getZ()) || edge(here.getX() - 1, here.getZ())
                    || edge(here.getX(), here.getZ() + 1) || edge(here.getX(), here.getZ() - 1))) hint(player);
            return;
        }
        // Portals, commands or a login can put a player beyond movement collision.
        // Return to the closest exterior cell on the actual outline, including the sides of the pier.
        var exit = nearestOutside(player.position());
        var level = player.serverLevel();
        int ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING, exit.getX(), exit.getZ());
        if (player.isPassenger()) player.stopRiding();
        if (player.isFallFlying()) player.stopFallFlying();
        player.teleportTo(level, exit.getX() + .5, ground, exit.getZ() + .5, player.getYRot(), player.getXRot());
        player.setDeltaMovement(Vec3.ZERO);
        player.fallDistance = 0;
        player.hurtMarked = true;
        hint(player);
    }

    private static void hint(ServerPlayer player) {
        player.displayClientMessage(Component.translatable("beach.bridge.hint"), true);
    }

    private static BlockPos nearestOutside(Vec3 position) {
        int centerX = Mth.floor(position.x);
        BlockPos nearest = null;
        double best = Double.POSITIVE_INFINITY;
        for (int z = FIRST_Z - 1; z <= LAST_Z + 1; z++) {
            var row = z < FIRST_Z || z > LAST_Z ? null : ROWS[z - FIRST_Z];
            int x = centerX;
            if (row != null && x >= row.west && x <= row.east) {
                int west = row.west - 1;
                int east = row.east + 1;
                x = position.x - (west + .5) <= east + .5 - position.x ? west : east;
            }
            double dx = x + .5 - position.x;
            double dz = z + .5 - position.z;
            double distance = dx * dx + dz * dz;
            if (distance < best) {
                best = distance;
                nearest = new BlockPos(x, 0, z);
            }
        }
        return nearest;
    }
}
