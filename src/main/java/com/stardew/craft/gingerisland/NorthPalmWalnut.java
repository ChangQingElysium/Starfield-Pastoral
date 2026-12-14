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
        if (!(level instanceof ServerLevel server) || !island(level)) return worldHit;
        var offset = IslandInstanceSlots.translation(level, BlockPos.containing(from));
        var nut = NUT.offset(offset);
        Vec3 end = worldHit.getType() == HitResult.Type.MISS ? to : worldHit.getLocation();
        var contact = CROWN.move(offset.getX(), offset.getY(), offset.getZ()).clip(from, end);
        if (contact.isEmpty() || !level.hasChunkAt(nut)) return worldHit;
        if (!level.getBlockState(nut).is(GingerIslandBlocks.get("ginger_slingshot_walnut_target"))) {
            // The source keeps its projectile collision even after the fruit is gone.
            var farm = IslandWeather.host(server, nut);
            if (farm.isEmpty() || !GoldenWalnutData.get(server.getServer(), farm.get()).isCollected(SOURCE)) return worldHit;
        }
        Vec3 travel = from.subtract(to);
        return new BlockHitResult(contact.get(), Direction.getNearest(travel.x, travel.y, travel.z), nut, false);
    }

    private static boolean island(Level level) {
        return level.dimension() == ModDimensions.STARDEW_VALLEY || level.dimension() == IslandInstanceSlots.DIMENSION;
    }

    public static void onHit(ServerLevel level, BlockHitResult hit, ServerPlayer shooter) {
        var nut = hit.getBlockPos();
        if (!island(level) || !NUT.equals(nut.subtract(IslandInstanceSlots.translation(level, nut)))
                || !level.getBlockState(nut).is(GingerIslandBlocks.get("ginger_slingshot_walnut_target"))) return;
        var farm = IslandWeather.host(level, nut);
        if (farm.isEmpty() || shooter.isSpectator() || !IslandContext.canModify(shooter, farm.get())) return;
        var ledger = GoldenWalnutData.get(level.getServer(), farm.get());
        if (!NorthTurtlePassage.open(ledger, level.getGameTime())) return;
        // Land in front of the tree, clear of the authored platform underneath it.
        if (!ledger.isCollected(SOURCE)) {
            if (!WalnutDebris.tossToShore(level, nut.south(), nut.south(3), farm.get())) return;
            ledger.markCollectedNut(SOURCE);
        }
        level.removeBlock(nut, false);
    }
}
