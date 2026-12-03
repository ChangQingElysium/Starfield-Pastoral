package com.stardew.craft.communitycenter;

import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.communitycenter.block.CinemaTicketWindowBlock;
import com.stardew.craft.communitycenter.state.FarmCinema.Site;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** South-facing frontages beside the two public entrances in the installed town. */
public enum CinemaBoxOfficeSite {
    STORE(Site.FORMER_STORE, new BlockPos(115, 65, -15), new BlockPos(108,65,-17)),
    COMMUNITY_CENTER(Site.FORMER_COMMUNITY_CENTER, new BlockPos(60, 66, -47), new BlockPos(53,67,-50));

    final Site site;
    final BlockPos frontRight;

    final BlockPos doorBase;

    CinemaBoxOfficeSite(Site site, BlockPos frontRight, BlockPos doorBase) {
        this.site = site;
        this.frontRight = frontRight;
        this.doorBase = doorBase;
    }

    public static CinemaBoxOfficeSite at(BlockPos pos) {
        if (COMMUNITY_CENTER.contains(pos)) return COMMUNITY_CENTER;
        return STORE.contains(pos) ? STORE : null;
    }

    private boolean contains(BlockPos p) {
        return isDoor(p) || p.getX() >= frontRight.getX() - 2 && p.getX() <= frontRight.getX()
                && p.getZ() >= frontRight.getZ() - 1 && p.getZ() <= frontRight.getZ()
                && p.getY() >= frontRight.getY() && p.getY() <= frontRight.getY() + 2;
    }

    public boolean isDoor(BlockPos p) {
        return p.getZ() == doorBase.getZ() && p.getY() >= doorBase.getY() && p.getY() <= doorBase.getY()+1
                && p.getX() >= doorBase.getX() && p.getX() <= doorBase.getX()+1;
    }

    public BlockState visible(Site openSite, BlockPos p, BlockState actual, boolean opened) {
        if (isDoor(p)) {
            if (site != openSite || !(actual.getBlock() instanceof DoorBlock
                    || (this == COMMUNITY_CENTER && actual.is(Blocks.STRIPPED_MANGROVE_WOOD)))) return actual;
            return ModBlocks.SHOP_GLASS_DOOR.get().defaultBlockState().setValue(DoorBlock.FACING, Direction.NORTH)
                    .setValue(DoorBlock.HALF, p.getY() == doorBase.getY() ? DoubleBlockHalf.LOWER : DoubleBlockHalf.UPPER)
                    .setValue(DoorBlock.HINGE, p.getX() == doorBase.getX() ? DoorHingeSide.LEFT : DoorHingeSide.RIGHT)
                    .setValue(DoorBlock.OPEN, opened);
        }
        if (site != openSite || !actual.isAir()) return actual;
        int x = frontRight.getX() - p.getX();
        int z = frontRight.getZ() - p.getZ();
        int y = p.getY() - frontRight.getY();
        return ModBlocks.CINEMA_TICKET_WINDOW.get().defaultBlockState()
                .setValue(CinemaTicketWindowBlock.PIECE, x + 3 * z + 6 * y)
                .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH);
    }
}
