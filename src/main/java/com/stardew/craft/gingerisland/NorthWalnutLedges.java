package com.stardew.craft.gingerisland;

import com.stardew.craft.core.ModDimensions;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** The mud-brick steps lead onto the common ridge. Each campfire suspension bridge has one landing. */
@EventBusSubscriber(modid = "stardewcraft")
final class NorthWalnutLedges {
    private static final String VISIT = "StardewNorthLedgeWalk";
    private static final int STEPS = 1, RIDGE = 2;
    private static final BlockPos EAST_FRUIT = new BlockPos(180,66,1816);
    private static final BlockPos EAST_SECOND = new BlockPos(183,66,1817);
    private static final BlockPos WEST_FRUIT = new BlockPos(135,66,1822);

    private enum Bridge {
        EAST(171, 177, 1817, 177, 187, 1813, 1821, 3, 4),
        WEST(149, 143, 1818, 132, 143, 1815, 1824, 5, 6);
        final int start, end, z, minX, maxX, minZ, maxZ, crossing, arrived;
        Bridge(int start, int end, int z, int minX, int maxX, int minZ, int maxZ, int crossing, int arrived) {
            this.start=start; this.end=end; this.z=z;
            this.minX=minX; this.maxX=maxX; this.minZ=minZ; this.maxZ=maxZ;
            this.crossing=crossing; this.arrived=arrived;
        }
        boolean landing(BlockPos p) {
            return p.getX() >= minX && p.getX() <= maxX && p.getZ() >= minZ && p.getZ() <= maxZ
                    && p.getY() >= 65 && p.getY() < 72;
        }
        boolean deck(BlockPos p) {
            return p.getZ() == z && p.getY() >= 66 && p.getY() <= 68
                    && p.getX() >= Math.min(start,end) && p.getX() <= Math.max(start,end);
        }
        // Close the cliff sides, underside and overhead approach. Keep the deck and both bridgeheads free.
        void fit(ServerLevel level, BlockPos offset) {
            for (int x=Math.min(minX-1,start); x<=Math.max(maxX+1,start); x++) {
                for (int z0=minZ-1; z0<=maxZ+1; z0++) {
                    boolean outside = x < minX-1 || x > maxX+1;
                    boolean onBridge = x >= Math.min(start,end) && x <= Math.max(start,end);
                    boolean corridor = onBridge && Math.abs(z0-z)<=1;
                    if (outside && !corridor) continue;
                    boolean edge = x==minX-1 || x==maxX+1 || z0==minZ-1 || z0==maxZ+1;
                    for (int y=65; y<=71; y++) {
                        boolean wall = corridor ? z0!=z : edge;
                        if (!wall && y!=71 && y!=65) continue;
                        var pos=offset.offset(x,y,z0);
                        if (level.isEmptyBlock(pos)) level.setBlock(pos, Blocks.BARRIER.defaultBlockState(), Block.UPDATE_CLIENTS);
                    }
                }
            }
        }
    }

    private NorthWalnutLedges() {}

    private static void fit(ServerLevel level, BlockPos offset) {
        var key=new net.minecraft.resources.ResourceLocation("stardewcraft:north_walnut_bridges/"+offset.getX()+"_"+offset.getZ());
        var storage=level.getServer().getCommandStorage();
        if (storage.get(key).getBoolean("fitted")) return;
        if (!level.hasChunksAt(offset.offset(131,65,1812), offset.offset(188,71,1825))) return;
        for (var bridge : Bridge.values()) {
            if (!level.getBlockState(offset.offset(bridge.start,66,bridge.z)).is(Blocks.CAMPFIRE)) return;
        }
        for (var bridge : Bridge.values()) bridge.fit(level,offset);
        var marker=new net.minecraft.nbt.CompoundTag();
        marker.putBoolean("fitted",true);
        storage.set(key,marker);
    }

    @SubscribeEvent public static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        var level=player.serverLevel();
        var state=player.getPersistentData();
        if (level.dimension()!=ModDimensions.STARDEW_VALLEY && level.dimension()!=IslandInstanceSlots.DIMENSION) {
            state.remove(VISIT);
            return;
        }
        var offset=IslandInstanceSlots.translation(level,player.blockPosition());
        var p=player.blockPosition().subtract(offset);
        if (p.getX()<130 || p.getX()>189 || p.getZ()<1800 || p.getZ()>1826 || p.getY()<61 || p.getY()>72) {
            state.remove(VISIT);
            return;
        }
        var farm=IslandContext.farm(level,EAST_FRUIT.offset(offset));
        if (farm.isEmpty()) return;
        if (level.getGameTime()%20==0) fit(level,offset);

        var visit=state.getCompound(VISIT);
        int stage=visit.getInt("stage");
        // Keep a normal save/rejoin on the path, but never carry permission across a warp or to a different island.
        if (stage!=0 && (!level.dimension().location().toString().equals(visit.getString("dimension"))
                || player.position().distanceToSqr(visit.getDouble("x"),visit.getDouble("y"),visit.getDouble("z"))>4)) stage=0;
        boolean walking=!player.isFallFlying() && !player.getAbilities().flying && !player.isPassenger();
        if (!walking || !IslandParrotWorks.DIG_SITE.completed(farm.get())) stage=0;
        else if (p.getX()>=151 && p.getX()<=153 && p.getZ()>=1823 && p.getZ()<=1825 && p.getY()<=63) stage=STEPS;
        else if (stage==STEPS && p.getX()>=151 && p.getX()<=153 && p.getZ()==1820 && p.getY()>=65) stage=RIDGE;
        else if (p.getY()<65 && stage!=STEPS) stage=0;

        for (var b : Bridge.values()) {
            if (b.deck(p)) {
                if (p.getX()==b.start && stage>=RIDGE) stage=b.crossing;
                if (p.getX()==b.end && stage==b.crossing) stage=b.arrived;
            } else if (stage==b.crossing || stage==b.arrived && !b.landing(p)) {
                stage=RIDGE;
            }
            if (b.landing(p) && stage!=b.arrived) {
                player.stopFallFlying();
                player.stopRiding();
                var exit=Vec3.atBottomCenterOf(offset.offset(184,62,1827));
                player.teleportTo(level,exit.x,exit.y,exit.z,player.getYRot(),player.getXRot());
                player.setDeltaMovement(Vec3.ZERO);
                player.fallDistance=0;
                state.remove(VISIT);
                return;
            }
        }
        if (stage==0) {
            state.remove(VISIT);
            return;
        }
        visit.putInt("stage",stage);
        visit.putString("dimension",level.dimension().location().toString());
        visit.putDouble("x",player.getX()); visit.putDouble("y",player.getY()); visit.putDouble("z",player.getZ());
        state.put(VISIT,visit);
    }

    static boolean canReach(ServerPlayer player, BlockPos fruit) {
        var offset=IslandInstanceSlots.translation(player.level(),fruit);
        var p=fruit.subtract(offset);
        Bridge b=p.equals(WEST_FRUIT) ? Bridge.WEST : p.equals(EAST_FRUIT) || p.equals(EAST_SECOND) ? Bridge.EAST : null;
        if (b==null) return true;
        var visit=player.getPersistentData().getCompound(VISIT);
        return visit.getInt("stage")==b.arrived && b.landing(player.blockPosition().subtract(offset))
                && player.level().dimension().location().toString().equals(visit.getString("dimension"))
                && player.position().distanceToSqr(visit.getDouble("x"),visit.getDouble("y"),visit.getDouble("z"))<=4;
    }
}
