package com.stardew.craft.festival;

import java.util.HashSet;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.AABB;

/** summer11 warpFarmers, adjusted to the free sand cells in each year's overlay. */
final class LuauFarmerSeats {
    record Seat(int x, int y, int z, float yaw) {
        private Seat(int x, int z, float yaw) { this(x, 60, z, yaw); }
    }

    private static final List<Seat> ODD = List.of(new Seat(58, 120, 180), new Seat(57, 120, 180),
            new Seat(65, 120, 180), new Seat(53, 105, -90), new Seat(67, 105, 90), new Seat(62, 120, 180),
            new Seat(63, 120, 180), new Seat(59, 120, 180));
    private static final List<Seat> EVEN = List.of(new Seat(49, 118, 180), new Seat(53, 118, 180),
            new Seat(57, 114, 90), new Seat(51, 120, 180), new Seat(45, 120, 180), new Seat(40, 106, -90),
            new Seat(40, 111, -90), new Seat(59, 108, 90));

    static Seat get(ServerLevel level, boolean even, int index) {
        var seats = even ? EVEN : ODD;
        if (index < seats.size()) return seats.get(index);
        var reserved = new HashSet<BlockPos>();
        for (var seat : seats) reserved.add(new BlockPos(seat.x, seat.y, seat.z));
        for (var npc : LuauLayout.mainEvent(even)) reserved.add(BlockPos.containing(npc.x(), npc.y(), npc.z()));
        var gov = LuauLayout.governorMain(even);
        reserved.add(BlockPos.containing(gov.x(), gov.y(), gov.z()));
        // Original "right" overflow advances east of the first eight, facing the crowd.
        int remaining = index - seats.size();
        for (int z = even ? 99 : 101; z <= 122; z++) {
            for (int x = even ? 54 : 61; x <= 82; x++) {
                var pos = new BlockPos(x, 60, z);
                if (reserved.contains(pos) || !level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP)) continue;
                var body = new AABB(x + 0.2, 60, z + 0.2, x + 0.8, 61.8, z + 0.8);
                if (!level.getBlockCollisions(null, body).iterator().hasNext() && remaining-- == 0) return new Seat(x, z, 0);
            }
        }
        return null;
    }
}
