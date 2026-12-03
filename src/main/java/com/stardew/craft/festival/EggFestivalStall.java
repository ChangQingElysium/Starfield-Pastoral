package com.stardew.craft.festival;

import com.stardew.craft.port.PortEntities;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.festival.EggFestivalStallBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;

/** Town (19,53) is the west end of this four-cell counter, facing the square. */
final class EggFestivalStall {
    private static final BlockPos WEST = new BlockPos(-6, 64, -9);
    private static final BlockPos LEFT_SHOP = WEST.east(), RIGHT_SHOP = LEFT_SHOP.east();

    private static final com.stardew.craft.shop.ShopCounterFront CUSTOMERS = new com.stardew.craft.shop.ShopCounterFront(
            WEST.getX(), WEST.getY()-1, WEST.getZ()+1, WEST.getX()+3, WEST.getY()+1, WEST.getZ()+3);

    private EggFestivalStall() {}

    static FestivalNpcActorRuntime.Waypoint vendor(boolean evenYear) {
        var pos = (evenYear ? LEFT_SHOP : RIGHT_SHOP).north();
        return FestivalNpcActorRuntime.point(pos.getX(), pos.getY(), pos.getZ(), 'S');
    }

    private static boolean canReach(ServerPlayer guest, BlockPos pos) {
        int part = pos.equals(LEFT_SHOP) ? 1 : pos.equals(RIGHT_SHOP) ? 2 : 0;
        if (part == 0 || !CUSTOMERS.contains(guest) || !PortEntities.canInteractWithBlock(guest, pos, 0)) return false;
        var state = guest.level().getBlockState(pos);
        if (state.is(ModBlocks.EGG_FESTIVAL_STALL.get())) {
            return state.getValue(EggFestivalStallBlock.PART) == part && state.getValue(EggFestivalStallBlock.FACING) == Direction.SOUTH;
        }
        // A save made during the previous overlay keeps its original counter until teardown.
        return state.is(Blocks.STRIPPED_OAK_WOOD) && guest.level().getBlockState(LEFT_SHOP.south()).is(Blocks.WARPED_WALL_SIGN);
    }

    static boolean atCounter(ServerPlayer guest) {
        return canReach(guest, LEFT_SHOP) || canReach(guest, RIGHT_SHOP);
    }

    static boolean openAt(ServerPlayer guest, BlockPos pos) {
        return canReach(guest, pos) && EggFestivalService.tryOpenPierreFestivalShop(guest);
    }
}
