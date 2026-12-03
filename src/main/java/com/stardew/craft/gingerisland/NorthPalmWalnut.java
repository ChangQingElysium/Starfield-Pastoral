package com.stardew.craft.gingerisland;

import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.mining.GoldenWalnutData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** IslandNorth.isCollidingPosition: a four-tile band in the palm crown and one farm reward. */
public final class NorthPalmWalnut {
    static final BlockPos NUT = new BlockPos(189, 73, 1787);
    private static final AABB CROWN = new AABB(187.75, 73, 1787, 191.75, 74, 1788);
    private static final String SOURCE = "TreeNutShot";

    private NorthPalmWalnut() {}

    public static BlockHitResult clip(Level level, Vec3 from, Vec3 to, BlockHitResult worldHit) {
        if (!(level instanceof ServerLevel server) || level.dimension() != ModDimensions.STARDEW_VALLEY) return worldHit;
        Vec3 end = worldHit.getType() == HitResult.Type.MISS ? to : worldHit.getLocation();
        var contact = CROWN.clip(from, end);
        if (contact.isEmpty() || !level.hasChunkAt(NUT)) return worldHit;
        if (!level.getBlockState(NUT).is(GingerIslandBlocks.get("ginger_slingshot_walnut_target"))) {
            // The source keeps its projectile collision even after the fruit is gone.
            var farm = IslandWeather.host(server, NUT);
            if (farm.isEmpty() || !GoldenWalnutData.get(server.getServer(), farm.get()).isCollected(SOURCE)) return worldHit;
        }
        Vec3 travel = from.subtract(to);
        return new BlockHitResult(contact.get(), Direction.getNearest(travel.x, travel.y, travel.z), NUT, false);
    }

    public static void onHit(ServerLevel level, BlockHitResult hit, ServerPlayer shooter) {
        if (level.dimension() != ModDimensions.STARDEW_VALLEY || !NUT.equals(hit.getBlockPos())
                || !level.getBlockState(NUT).is(GingerIslandBlocks.get("ginger_slingshot_walnut_target"))) return;
        var farm = IslandWeather.host(level, NUT);
        if (farm.isEmpty() || shooter.isSpectator() || !IslandContext.canModify(shooter, farm.get())) return;
        var ledger = GoldenWalnutData.get(level.getServer(), farm.get());
        if (!NorthTurtlePassage.open(ledger, level.getGameTime())) return;
        // Land in front of the tree, clear of the authored platform underneath it.
        if (!ledger.isCollected(SOURCE)) {
            if (!WalnutDebris.tossToShore(level, NUT.south(), NUT.south(3), farm.get())) return;
            ledger.markCollectedNut(SOURCE);
        }
        level.removeBlock(NUT, false);
    }
}
