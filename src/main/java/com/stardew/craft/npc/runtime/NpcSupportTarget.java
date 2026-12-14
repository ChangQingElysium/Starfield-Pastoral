package com.stardew.craft.npc.runtime;

import com.google.gson.JsonObject;
import com.stardew.craft.block.decor.BedDecorBlock;
import com.stardew.craft.block.decor.HaleyHouseBlock;
import com.stardew.craft.block.decor.ParkBenchBlock;
import com.stardew.craft.block.utility.CushionBlock;
import com.stardew.craft.block.utility.DyeableChairBlock;
import com.stardew.craft.block.utility.SofaBlock;
import com.stardew.craft.entity.seat.CushionEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;

/** Furniture coordinates identify a block; pathfinding ends beside it, never inside it. */
public record NpcSupportTarget(BlockPos block, Vec3 origin, Vec3 approach, float yaw, float approachYaw) {
    public static JsonObject point(String id) {
        return com.stardew.craft.npc.data.NpcRoutePoints.get(id);
    }

    /** Read-only view of a named point; see NpcRoutePoints#view. */
    static JsonObject view(String id) {
        return com.stardew.craft.npc.data.NpcRoutePoints.view(id);
    }

    public static NpcSupportTarget resolve(ServerLevel level, String id) {
        return resolve(level, id, "");
    }

    public static NpcSupportTarget resolve(ServerLevel level, String id, String npcId) {
        if (com.stardew.craft.farm.FarmhouseInterior.BED.equals(id)) {
            if (npcId.isEmpty()) return null;
            return com.stardew.craft.farm.FarmhouseInterior.bedAt(level,
                    com.stardew.craft.farm.SpouseResidence.of(level, npcId));
        }
        id = com.stardew.craft.npc.data.NpcRoutePoints.activeId(level, id);
        var point = view(id);
        if (point == null || !point.has("furniture")) return null;
        var anchor = com.stardew.craft.api.v1.world.StardewWorldAnchors.resolve(id);
        if (anchor.isPresent() && !anchor.get().dimension().equals(level.dimension().location())) return null;
        if(anchor.isEmpty() && (!point.has("x") || !point.has("y") || !point.has("z"))) return null;
        var pos = anchor.isPresent() ? BlockPos.containing(anchor.get().position())
                : BlockPos.containing(point.get("x").getAsDouble(),point.get("y").getAsDouble(),point.get("z").getAsDouble());
        if (anchor.isEmpty() && point.has("relative_to")) {
            var world = NpcRoutePlanner.pointFromConfig(level,id,null);
            if (world == null) return null;
            pos = BlockPos.containing(world);
        }
        if (!level.hasChunkAt(pos)) return null;
        var provided=com.stardew.craft.api.v1.internal.npc.StardewNpcExecutionRegistry.support(
                new com.stardew.craft.api.v1.npc.StardewNpcExecution.SupportContext(level,id,pos,point.get("furniture").getAsString()));
        if (provided.isPresent()) {
            var p=provided.get();
            return new NpcSupportTarget(p.block(),p.origin(),p.approach(),p.yaw(),p.approachYaw());
        }
        var state = level.getBlockState(pos);
        if ("cushion".equals(point.get("furniture").getAsString())) {
            var cushion = CushionEntity.findAt(level, pos);
            if (!(state.getBlock() instanceof CushionBlock) && cushion == null) return null;
            // Both the legacy block and entity renderer draw the same three-pixel-high pillow.
            Vec3 base = cushion == null ? Vec3.atBottomCenterOf(pos) : cushion.position();
            float yaw = point.get("seat_yaw").getAsFloat();
            Vec3 approach = base.add(rotate(vector(point, "approach_offset", new Vec3(0, 0, 1)), yaw));
            return new NpcSupportTarget(pos, base.add(0, 3 / 16.0, 0), approach, yaw, yaw);
        }
        boolean sleepingMat = "bed".equals(point.get("furniture").getAsString()) && point.has("mat_block");
        if (sleepingMat || "ledge".equals(point.get("furniture").getAsString())) {
            String material = point.get(sleepingMat ? "mat_block" : "ledge_block").getAsString();
            if (!BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString().equals(material)
                    || !state.getFluidState().isEmpty()) return null;
            float yaw = point.get("seat_yaw").getAsFloat();
            if (sleepingMat) {
                var head = pos.relative(net.minecraft.core.Direction.fromYRot(yaw).getOpposite());
                if (!level.getBlockState(head).is(state.getBlock())) return null;
            }
            Vec3 offset = rotate(vector(point, "origin_offset", Vec3.ZERO), yaw);
            double x = .5 + offset.x;
            double z = .5 + offset.z;
            double top = Double.NEGATIVE_INFINITY;
            for (var box : state.getCollisionShape(level, pos).toAabbs()) {
                if (box.minX <= x && box.maxX >= x && box.minZ <= z && box.maxZ >= z)
                    top = Math.max(top, box.maxY);
            }
            if (!Double.isFinite(top)) return null;
            Vec3 origin = Vec3.atBottomCenterOf(pos).add(0, top, 0).add(offset);
            Vec3 approach = origin.add(rotate(vector(point, "approach_offset", new Vec3(0, -top, -1)), yaw));
            return new NpcSupportTarget(pos, origin, approach, yaw, yaw);
        }
        var selected=pos;
        boolean bed = point.get("furniture").getAsString().equals("bed");
        if (point.get("furniture").getAsString().equals("chair") && state.getBlock() instanceof SofaBlock) {
            var facing=state.getValue(SofaBlock.FACING);
            Vec3 center=Vec3.atBottomCenterOf(pos);
            if (point.has("seat_span")) {
                var step=span(point);
                if (step==null || step.getX()*facing.getStepX()+step.getZ()*facing.getStepZ()!=0) return null;
                var other=pos.offset(step);
                if (!level.hasChunkAt(other)) return null;
                var neighbor=level.getBlockState(other);
                if (!(neighbor.getBlock() instanceof SofaBlock) || neighbor.getValue(SofaBlock.FACING)!=facing) return null;
                center=center.add(Vec3.atLowerCornerOf(step).scale(.5));
            }
            float yaw=facing.toYRot();
            var origin=center.add(rotate(vector(point,"origin_offset",Vec3.ZERO),yaw));
            return new NpcSupportTarget(pos,origin,
                    origin.add(rotate(vector(point,"approach_offset",new Vec3(0,0,-1)),yaw)),yaw,yaw);
        }
        if (state.getBlock() instanceof HaleyHouseBlock) {
            var seat = HaleyHouseBlock.seat(pos);
            if (bed ? !(id.equals("emily_haleyhouse_sleep") || id.equals("haley_haleyhouse_sleep"))
                    : seat == null || !point.has("seat_yaw")) return null;
            float yaw = bed ? 0 : seat.facing().toYRot();
            var origin = Vec3.atBottomCenterOf(pos).add(rotate(vector(point, "origin_offset", Vec3.ZERO), yaw));
            var approach = origin.add(rotate(vector(point, "approach_offset", Vec3.ZERO), yaw));
            return new NpcSupportTarget(pos, origin, approach, yaw,
                    yaw + (point.has("approach_yaw_offset") ? point.get("approach_yaw_offset").getAsFloat() : 0));
        }
        if (bed && state.getBlock() instanceof BedDecorBlock block) pos = block.resolveMainPos(level,pos,state);
        else if (point.get("furniture").getAsString().equals("chair") && state.getBlock() instanceof DyeableChairBlock block) pos = block.resolveMainPos(level,pos,state);
        else if (point.get("furniture").getAsString().equals("chair") && state.getBlock() instanceof com.stardew.craft.block.utility.ChairBlock block) pos = block.resolveMainPos(level,pos,state);
        else if ("chair".equals(point.get("furniture").getAsString()) && state.getBlock() instanceof com.stardew.craft.block.decor.FixedSeatFurnitureBlock block)
            pos = block.seatAt(level, pos, state);
        else if ("chair".equals(point.get("furniture").getAsString()) && state.getBlock() instanceof ParkBenchBlock block)
            pos = block.findMainPos(level, pos, state);
        else return null;
        if (pos == null) return null;
        state = level.getBlockState(pos);
        float yaw = !bed && point.has("seat_yaw") ? point.get("seat_yaw").getAsFloat()
                : state.getValue(BlockStateProperties.HORIZONTAL_FACING).toYRot();
        Vec3 origin = Vec3.atBottomCenterOf(pos).add(rotate(vector(point,"origin_offset",new Vec3(0,0,bed ? -.5 : 0)),yaw));
        if (!bed && state.getBlock() instanceof com.stardew.craft.block.decor.FixedSeatFurnitureBlock fixed) origin = origin.add(fixed.riderOffset(state));
        if (bed && point.has("second_bed_lane") && point.get("second_bed_lane").getAsBoolean()) {
            var side = pos.relative(state.getValue(BlockStateProperties.HORIZONTAL_FACING).getCounterClockWise());
            var lane = level.getBlockState(side);
            if (lane.getBlock() instanceof BedDecorBlock other && other.resolveMainPos(level,side,lane).equals(pos))
                origin = origin.add(Vec3.atLowerCornerOf(side.subtract(pos)));
        }
        if(bed && point.has("preserve_bed_side") && point.get("preserve_bed_side").getAsBoolean()) {
            var side=Vec3.atLowerCornerOf(selected.subtract(pos)).yRot((float)Math.toRadians(yaw-180));
            origin=origin.add(rotate(new Vec3(side.x,0,0),yaw));
        }
        Vec3 approach = origin.add(rotate(vector(point,"approach_offset",bed ? new Vec3(-14/16.0,0,10/16.0) : new Vec3(0,0,-13/16.0)),yaw));
        float approachYaw=point.has("approach_yaw_offset")?point.get("approach_yaw_offset").getAsFloat():bed?-90:0;
        return new NpcSupportTarget(pos,origin,approach,yaw,yaw+approachYaw);
    }

    // Authored relative block offset, in world axes: exactly one adjacent sofa seat.
    private static BlockPos span(JsonObject point) {
        var v=vector(point,"seat_span",Vec3.ZERO);
        var p=BlockPos.containing(v);
        return v.x==p.getX() && v.y==0 && v.z==p.getZ() && Math.abs(p.getX())+Math.abs(p.getZ())==1 ? p : null;
    }

    public static net.minecraft.world.phys.AABB occupiedArea(NpcSupportTarget target,String pointId) {
        if (com.stardew.craft.farm.FarmhouseInterior.BED.equals(pointId)) {
            var body=BlockPos.containing(target.origin());
            var pillow=body.relative(net.minecraft.core.Direction.fromYRot(target.yaw()).getOpposite());
            return net.minecraft.world.phys.AABB.of(net.minecraft.world.level.levelgen.structure.BoundingBox.fromCorners(body, pillow)).inflate(0,.5,0);
        }
        var area=new net.minecraft.world.phys.AABB(target.block());
        var point=point(pointId);
        if (point!=null && point.has("seat_span")) {
            var step=span(point);
            if(step!=null) area=area.minmax(new net.minecraft.world.phys.AABB(target.block().offset(step)));
        }
        return area.inflate(.7,1.5,.7);
    }

    /** Pillow to foot of the selected lane, including three-row and rotated beds. */
    public net.minecraft.world.phys.AABB bedLaneArea(ServerLevel level, BedDecorBlock bed) {
        var facing = level.getBlockState(block).getValue(BedDecorBlock.FACING);
        var first = bed.pillowCell(block, facing, false);
        var pillow = first;
        if (bed.isDoubleBed()) {
            var second = bed.pillowCell(block, facing, true);
            if (origin.distanceToSqr(net.minecraft.world.phys.Vec3.atBottomCenterOf(second)) < origin.distanceToSqr(net.minecraft.world.phys.Vec3.atBottomCenterOf(first)))
                pillow = second;
        }
        var foot = pillow.relative(facing, block.distManhattan(first));
        return net.minecraft.world.phys.AABB.of(net.minecraft.world.level.levelgen.structure.BoundingBox.fromCorners(foot, pillow)).inflate(0, .5, 0);
    }

    /** Separate seats can share an interaction area without reserving each other's support cells. */
    public boolean isSeparateSeat(String pointId, CompoundTag event) {
        String otherSupport = event.getString("support");
        var seat = point(pointId);
        if (seat == null || !seat.has("furniture") || !isSeat(seat.get("furniture").getAsString())
                || !isSeat(otherSupport) || !event.contains("block")) return false;
        BlockPos other = BlockPos.of(event.getLong("block"));
        var otherSeat = point(event.getString("point"));
        BlockPos span = seat.has("seat_span") ? span(seat) : null;
        BlockPos otherSpan = otherSeat != null && otherSeat.has("seat_span") ? span(otherSeat) : null;
        BlockPos extension = span == null ? block : block.offset(span);
        BlockPos otherExtension = otherSpan == null ? other : other.offset(otherSpan);
        return !block.equals(other) && !block.equals(otherExtension)
                && !extension.equals(other) && !extension.equals(otherExtension);
    }

    private static boolean isSeat(String support) {
        return "chair".equals(support) || "cushion".equals(support) || "ledge".equals(support);
    }

    private static Vec3 vector(JsonObject point,String name,Vec3 fallback) {
        if (!point.has(name)) return fallback;
        var v=point.getAsJsonArray(name);
        if (v.size()!=3) throw new IllegalArgumentException("Support offset requires three coordinates");
        var value=new Vec3(v.get(0).getAsDouble(),v.get(1).getAsDouble(),v.get(2).getAsDouble());
        if (!Double.isFinite(value.lengthSqr()) || value.lengthSqr()>16) throw new IllegalArgumentException("Invalid support offset");
        return value;
    }

    public static Vec3 rotate(Vec3 local, float yaw) {
        return local.yRot((float)Math.toRadians(180-yaw));
    }

    public static boolean occupied(ServerLevel level, BlockPos main) {
        return !level.getEntitiesOfClass(com.stardew.craft.entity.npc.StardewNpcEntity.class,
                new net.minecraft.world.phys.AABB(main).inflate(3), npc -> {
                    var event = npc.getScheduleActivityEvent();
                    if (!event.contains("block")) return false;
                    var block=BlockPos.of(event.getLong("block"));
                    if(block.equals(main))return true;
                    var point=point(event.getString("point"));
                    var step=point!=null && point.has("seat_span") ? span(point) : null;
                    return step!=null && block.offset(step).equals(main);
                }).isEmpty();
    }

    /** Both halves of a double bed share its saved main block and have separate sleeper lanes. */
    public boolean isOtherBedLane(ServerLevel level, CompoundTag event) {
        if (!"bed".equals(event.getString("support")) || !event.contains("block")
                || event.getLong("block") != block.asLong()) return false;
        var state = level.getBlockState(block);
        if (!(state.getBlock() instanceof BedDecorBlock bed) || !bed.isDoubleBed()) return false;
        var facing=state.getValue(BedDecorBlock.FACING);
        var first=bed.pillowCell(block,facing,false);
        var second=bed.pillowCell(block,facing,true);
        if (!level.hasChunkAt(second)) return false;
        var head=level.getBlockState(second);
        if (!head.is(bed) || !block.equals(bed.findMainPos(level,second,head))) return false;
        var across=net.minecraft.core.Direction.getNearest(second.getX()-first.getX(),0,second.getZ()-first.getZ());
        double separation = (event.getDouble("x") - origin.x) * across.getStepX()
                + (event.getDouble("z") - origin.z) * across.getStepZ();
        return Math.abs(separation) >= .75;
    }

    public static Vec3 routePosition(ServerLevel level, String id, Vec3 fallback) {
        var support = resolve(level,id);
        // Missing furniture has no validated approach. The executor waits with a loading ticket.
        var point = point(id);
        return support != null ? support.approach() : point != null && point.has("furniture")
                ? null : fallback;
    }

    public static Vec3 pendingFurniturePosition(ServerLevel level,String id) {
        var point=point(id);
        if(point==null || !point.has("furniture") || resolve(level,id)!=null) return null;
        return NpcRoutePlanner.pointFromConfig(level,id,null);
    }
}
