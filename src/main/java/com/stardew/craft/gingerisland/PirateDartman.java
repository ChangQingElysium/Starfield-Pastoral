package com.stardew.craft.gingerisland;

import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.entity.ModEntities;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** IslandSouthEastCave_pirates, actor and DartsGame action at tile (30,8). */
public final class PirateDartman extends PirateGuest {
    private static final Vec3 STAND = new Vec3(263.5, 51, 1893.5);

    public PirateDartman(EntityType<? extends PirateDartman> type, Level level) { super(type, level); }

    static void update(ServerLevel level, boolean party) {
        update(level, net.minecraft.core.BlockPos.ZERO, party);
    }

    static void update(ServerLevel level, net.minecraft.core.BlockPos offset, boolean party) {
        populate(level, party && level.getBlockState(PirateCoveDartboard.MOUNT.offset(offset)).is(ModBlocks.PIRATE_COVE_DARTBOARD.get()),
                ModEntities.PIRATE_DARTMAN.get(), STAND.add(Vec3.atLowerCornerOf(offset)));
    }

    @Override protected void talk(ServerPlayer player) { PirateDarts.offer(player, this); }
}
