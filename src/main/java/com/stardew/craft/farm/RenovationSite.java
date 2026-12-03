package com.stardew.craft.farm;

import com.stardew.craft.building.runtime.BuildingBounds;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** A view from the inhabited side of the wall. Both adding and removing a wing use its entrance. */
public record RenovationSite(BlockPos lens, BlockPos first, BlockPos last, BuildingBounds preview) {
    private static Selection local(int x, int y, int z, BlockPos first, BlockPos last) {
        return new Selection(new BlockPos(x,y,z),first,last);
    }

    private record Selection(BlockPos lens, BlockPos first, BlockPos last) {}

    public static RenovationSite forHome(FarmInstance farm, CabinRoom cabin, FarmhouseRenovation kind,int tier,int flags) {
        var local = switch (kind) {
            case CRIB -> local(29,6,-5, new BlockPos(28,4,-9), new BlockPos(30,5,-8));
            case BEDROOM -> local(12,3,4, new BlockPos(17,1,1), new BlockPos(17,3,7));
            case SOUTHERN -> local(23,3,3, new BlockPos(23,1,8), new BlockPos(24,3,8));
            case CUBBY -> local(14,3,3, new BlockPos(12,1,8), new BlockPos(16,3,8));
            case ATTIC -> local(24,6,-5, new BlockPos(24,4,-10), new BlockPos(25,6,-10));
            case CORNER -> local(33,6,-7, new BlockPos(38,4,-7), new BlockPos(38,6,-6));
            case EXTENDED -> local(44,6,-7, new BlockPos(49,4,-7), new BlockPos(49,6,-6));
            case DINING -> local(5,3,6, new BlockPos(0,1,6), new BlockPos(1,3,7));
            case DINING_WALL -> local(5,3,4, new BlockPos(0,1,2), new BlockPos(1,4,7));
        };
        var home = CabinRoom.bounds(BlockPos.ZERO,tier,flags,true);
        var low = world(farm,cabin,home.min());
        var high = world(farm,cabin,home.maxInclusive());
        var lens = world(farm,cabin,local.lens());
        // Include the lens beside an opening even if that wing is currently absent.
        var bounds = new BuildingBounds(
                new BlockPos(Math.min(lens.getX(),Math.min(low.getX(),high.getX())),Math.min(low.getY(),high.getY()),Math.min(lens.getZ(),Math.min(low.getZ(),high.getZ()))),
                new BlockPos(Math.max(lens.getX(),Math.max(low.getX(),high.getX()))+1,Math.max(low.getY(),high.getY())+1,Math.max(lens.getZ(),Math.max(low.getZ(),high.getZ()))+1));
        return new RenovationSite(lens,world(farm,cabin,local.first()),world(farm,cabin,local.last()),bounds);
    }

    private static BlockPos world(FarmInstance farm, CabinRoom cabin, BlockPos local) {
        return cabin == null ? FarmhouseInterior.position(farm,local) : cabin.origin().offset(local);
    }

    public AABB selection() { return net.minecraft.world.phys.AABB.of(net.minecraft.world.level.levelgen.structure.BoundingBox.fromCorners(first, last)); }
    public Vec3 eye() { return Vec3.atCenterOf(lens); }
    public AABB previewBox() { return net.minecraft.world.phys.AABB.of(net.minecraft.world.level.levelgen.structure.BoundingBox.fromCorners(preview.min(), preview.maxInclusive())); }
    public Vec3 watchCenter() { return previewBox().getCenter(); }
    public int watchDistance() {
        var center = new ChunkPos(BlockPos.containing(watchCenter()));
        var start = new ChunkPos(preview.min());
        var end = new ChunkPos(preview.maxInclusive());
        int dx = Math.max(center.x-start.x,end.x-center.x);
        int dz = Math.max(center.z-start.z,end.z-center.z);
        return Math.max(2,(int)Math.ceil(Math.hypot(dx,dz))+1);
    }
}
