package com.stardew.craft.mining;

import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.mine.MineStoneBlock;
import com.stardew.craft.block.mine.MineRockClumpBlock;
import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.mining.OrdinaryMinePopulation.Node;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;

/** Own only today's generated nodes. A thin paving tile shares the node's block space. */
final class QuarryStones {
    private record Cell(BlockState node, BlockState surface) {}
    private final Map<BlockPos,Cell> placed=new LinkedHashMap<>();

    void load(CompoundTag tag, net.minecraft.core.HolderLookup.Provider provider) {
        var blocks=provider.lookupOrThrow(Registries.BLOCK);
        for (var value:tag.getList("nodes",Tag.TAG_COMPOUND)) {
            var cell=(CompoundTag)value;
            var node=NbtUtils.readBlockState(blocks,cell.getCompound("node"));
            if (node.getBlock() instanceof MineStoneBlock || node.getBlock() instanceof MineRockClumpBlock)
                placed.put(BlockPos.of(cell.getLong("pos")),new Cell(node,NbtUtils.readBlockState(blocks,cell.getCompound("surface"))));
        }
    }

    void save(CompoundTag tag) {
        var cells=new ListTag();
        placed.forEach((pos,cell)->{
            var entry=new CompoundTag();
            entry.putLong("pos",pos.asLong());
            entry.put("node",NbtUtils.writeBlockState(cell.node));
            entry.put("surface",NbtUtils.writeBlockState(cell.surface));
            cells.add(entry);
        });
        tag.put("nodes",cells);
    }

    boolean owns(ServerLevel level,BlockPos pos) {
        var cell=placed.get(pos);
        return cell!=null && level.getBlockState(pos)==cell.node;
    }

    void clear(ServerLevel level) {
        var previous=Map.copyOf(placed);
        placed.clear();
        // Dismantle the complete multi-block structure before restoring any paving.
        previous.forEach((pos,cell)->{
            if (cell.node.getBlock() instanceof MineRockClumpBlock && level.getBlockState(pos)==cell.node)
                level.removeBlock(pos,false);
        });
        previous.forEach((pos,cell)->{
            var state=level.getBlockState(pos);
            if (state==cell.node || state.isAir()) level.setBlockAndUpdate(pos,cell.surface);
        });
    }

    boolean removed(ServerLevel level,BlockPos pos) {
        var cell=placed.get(pos);
        // A floor tick queued during yesterday's cleanup can run after repopulation.
        if (cell==null || level.getBlockState(pos)==cell.node) return false;
        placed.remove(pos);
        if (!cell.surface.isAir() && level.isEmptyBlock(pos)) level.setBlockAndUpdate(pos,cell.surface);
        return true;
    }

    static boolean free(ServerLevel level,BlockPos pos) {
        if (pos.equals(QuarryMine.ENTRY) || !QuarryMineGround.stoneTile(pos.below())
                || !level.getBlockState(pos.below()).is(ModBlocks.MINE_QUARRY_FLOOR.get())) return false;
        var surface=level.getBlockState(pos);
        return (surface.isAir() || surface.is(ModBlocks.MINE_MASONRY.get()))
                && level.isEmptyBlock(pos.above())
                && level.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class,new net.minecraft.world.phys.AABB(pos)).isEmpty();
    }

    boolean clump(ServerLevel level,BlockPos anchor,boolean alternate) {
        var block=alternate ? ModBlocks.MINE_ROCK_CLUMP_754.get() : ModBlocks.MINE_ROCK_CLUMP_752.get();
        var state=block.defaultBlockState().setValue(MapDecorStaticBlock.FACING,Direction.NORTH);
        var surfaces=new LinkedHashMap<BlockPos,BlockState>();
        for (var pos:block.placementPositions(anchor,Direction.NORTH)) {
            if (pos.getY()==anchor.getY()) {
                if (!free(level,pos)) return false;
                surfaces.put(pos,level.getBlockState(pos));
            } else if (!level.isEmptyBlock(pos)) return false;
        }
        surfaces.forEach((pos,old)->{ if (!old.isAir()) level.removeBlock(pos,false); });
        if (!state.canSurvive(level,anchor) || !level.setBlock(anchor,state,2)
                || !block.placeExtensions(level,anchor,state)) {
            if (level.getBlockState(anchor).is(block)) level.removeBlock(anchor,false);
            surfaces.forEach(level::setBlockAndUpdate);
            return false;
        }
        surfaces.forEach((pos,old)->placed.put(pos,new Cell(level.getBlockState(pos),old)));
        return true;
    }

    void place(ServerLevel level,BlockPos pos,Node node) {
        var state=MineStoneMining.stateForSource(node.source(),node.health()).orElseThrow()
                .setValue(MineStoneBlock.FACING,Direction.from2DDataValue(Math.floorMod(pos.getX()*31+pos.getZ()*17,4)));
        var surface=level.getBlockState(pos);
        if (level.setBlock(pos,state,2)) placed.put(pos,new Cell(state,surface));
    }

    // MineShaft.createLitterObject checks spots in generation order. The first
    // six-tile halo wins, even if a later spot would put this tile inside its core.
    static Node select(BlockPos tile,BlockPos[] spots,boolean adjacent,double luck,RandomSource rng) {
        if (!adjacent && rng.nextDouble()<.45) return null;
        boolean copper=false;
        for (var spot:spots) {
            double d=spot.distSqr(tile);
            if (d<16) { copper=true; break; }
            if (d<36) return null;
        }
        if (tile.getX()>50) {
            if (rng.nextDouble()<.09+luck/2) return new Node("BasicCoalNode"+rng.nextInt(2),5);
            if (rng.nextDouble()<.25) return null;
            return new Node(rng.nextBoolean()?"668":"670",5);
        }
        if (rng.nextDouble()<.01) return new Node(copper?"751":"290",3);
        return new Node(copper ? (rng.nextBoolean()?"32":"38") : (rng.nextBoolean()?"34":"36"),5);
    }

    void clusters(ServerLevel level,double luck,RandomSource rng) {
        if (rng.nextDouble()>=.55+luck) return;
        do {
            var pos=new BlockPos(125+rng.nextInt(80),71,-253+rng.nextInt(105));
            if (free(level,pos)) grow(level,pos,rng.nextDouble()<.25,.95,rng);
        } while (rng.nextDouble()<.25+luck);
    }

    private void grow(ServerLevel level,BlockPos pos,boolean grey,double growth,RandomSource rng) {
        if (!free(level,pos)) return;
        if (rng.nextDouble()>=.1) place(level,pos,grey ? new Node(rng.nextBoolean()?"668":"670",2) : new Node("751",3));
        for (var dir:Direction.Plane.HORIZONTAL)
            if (rng.nextDouble()<growth-.3) grow(level,pos.relative(dir),grey,growth-.3,rng);
    }
}
