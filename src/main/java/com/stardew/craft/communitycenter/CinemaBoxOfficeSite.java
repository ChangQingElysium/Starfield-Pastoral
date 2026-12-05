package com.stardew.craft.communitycenter;

import com.stardew.craft.communitycenter.state.FarmCinema.Site;
import net.minecraft.core.BlockPos;

/** The actual glass and wooden counter below each builder's ticket sign. */
public enum CinemaBoxOfficeSite {
    STORE(Site.FORMER_STORE, new BlockPos(113, 65, -20), new BlockPos(108, 65, -21)),
    COMMUNITY_CENTER(Site.FORMER_COMMUNITY_CENTER, new BlockPos(57, 66, -51), new BlockPos(53, 66, -52));

    public final Site site;
    final BlockPos counter;
    final BlockPos doorBase;
    CinemaBoxOfficeSite(Site site, BlockPos counter, BlockPos doorBase) {
        this.site = site; this.counter = counter; this.doorBase = doorBase;
    }
    public static CinemaBoxOfficeSite at(BlockPos p) {
        for (var porch : values()) if (porch.isCounter(p) || porch.isDoor(p)) return porch;
        return null;
    }
    public boolean isCounter(BlockPos p) {
        return Math.abs(p.getX()-counter.getX()) <= 1 && p.getZ() == counter.getZ()
                && p.getY() >= counter.getY() && p.getY() <= counter.getY()+2;
    }
    public boolean isDoor(BlockPos p) {
        return p.getZ() == doorBase.getZ() && p.getY() >= doorBase.getY() && p.getY() <= doorBase.getY()+1
                && p.getX() >= doorBase.getX() && p.getX() <= doorBase.getX()+1;
    }
}
