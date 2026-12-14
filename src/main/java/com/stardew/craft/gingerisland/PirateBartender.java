package com.stardew.craft.gingerisland;

import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.block.ModBlocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.core.BlockPos;
import com.stardew.craft.weather.ModParticles;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class PirateBartender extends PirateGuest {
    static final BlockPos COUNTER = new BlockPos(266, 51, 1893);
    private static final Vec3 STAND = new Vec3(267.5, 51, 1893.5);
    private static final AABB STATION = AABB.ofSize(STAND.add(0, 1, 0), 1, 2, 1);

    public PirateBartender(EntityType<? extends PirateBartender> type, Level level) { super(type, level); }

    static boolean isCounter(BlockState state) {
        return state.is(ModBlocks.PIRATE_PARTY_BAR.get()) || state.is(GingerIslandBlocks.get("ginger_pirate_bar_assembly"));
    }

    static void update(ServerLevel level, boolean party) {
        update(level, BlockPos.ZERO, party);
    }

    static void update(ServerLevel level, BlockPos offset, boolean party) {
        populate(level, party && isCounter(level.getBlockState(COUNTER.offset(offset))),
                ModEntities.PIRATE_BARTENDER.get(), STAND.add(Vec3.atLowerCornerOf(offset)));
    }

    static PirateBartender atCounter(ServerLevel level) {
        return atCounter(level, BlockPos.ZERO);
    }

    static PirateBartender atCounter(ServerLevel level, BlockPos offset) {
        return level.getEntities(ModEntities.PIRATE_BARTENDER.get(), STATION.move(Vec3.atLowerCornerOf(offset)), PirateBartender::isAlive)
                .stream().findFirst().orElse(null);
    }

    @Override public void tick() {
        super.tick();
        if (level().isClientSide && tickCount % 20 == 0) {
            level().addParticle(ModParticles.COVE_SMOKE_PUFF.get(), getX() - .26, getY() + 1.68, getZ() - .37, 0, 0, 0);
        }
    }

    @Override protected void talk(ServerPlayer player) { PirateBar.serve(player, this); }
}
