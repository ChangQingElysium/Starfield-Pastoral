package com.stardew.craft.mining;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.block.ModBlocks;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.NbtAccounter;
import com.stardew.craft.port.PortNbtIo;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** Apply only the surveyed valley cells. Bumping the region manifest would replace player builds. */
public final class QuarryInstallation {
    private QuarryInstallation() {}

    record Cell(BlockPos pos, BlockState before, BlockState after, boolean retired) {}

    static List<Cell> read(ServerLevel level) {
        return read(level,"cells");
    }

    private static List<Cell> read(ServerLevel level, String table) {
        String path="/data/stardewcraft/mine_layouts/quarry_valley.nbt";
        try (var stream=Objects.requireNonNull(QuarryInstallation.class.getResourceAsStream(path),path)) {
            var root=PortNbtIo.readCompressed(stream, new NbtAccounter(16L << 20));
            var tags=root.getList("palette",Tag.TAG_COMPOUND);
            var palette=new BlockState[tags.size()];
            var registry=level.holderLookup(Registries.BLOCK);
            for (int i=0;i<palette.length;i++) {
                var tag=tags.getCompound(i);
                var state=NbtUtils.readBlockState(registry,tag);
                var actual=NbtUtils.writeBlockState(state);
                var props=tag.getCompound("Properties");
                if (!actual.getString("Name").equals(tag.getString("Name"))
                        || props.getAllKeys().stream().anyMatch(k -> !props.getString(k).equals(actual.getCompound("Properties").getString(k))))
                    throw new IllegalStateException("Invalid quarry palette entry "+tag+" resolved as "+actual);
                palette[i]=state;
            }
            int[] cells=root.getIntArray(table);
            if (cells.length==0 || cells.length%6!=0) throw new IllegalStateException("Incomplete quarry map");
            var result=new ArrayList<Cell>(cells.length/6);
            for (int i=0;i<cells.length;i+=6)
                result.add(new Cell(new BlockPos(cells[i],cells[i+1],cells[i+2]),
                        palette[cells[i+3]],palette[cells[i+4]],cells[i+5]!=0));
            return result;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public static void install(ServerLevel level, boolean replacedRegion) {
        if (!QuarryMine.valley(level)) return;
        var mine=QuarryMine.get(level);
        if (mine.installed() && !replacedRegion && level.getBlockState(QuarryMine.DOWN).is(ModBlocks.MINE_LADDER.get())) {
            if (mine.clearanceVersion()<2) {
                boolean shifted=level.getBlockState(new BlockPos(153,80,-124)).is(ModBlocks.DIRT_STAIRS.get());
                String table=mine.clearanceVersion()==1 ? "raised" : shifted ? "later" : "early";
                if (apply(level,read(level,table))) mine.markClearanceUpdated();
            }
            return;
        }
        if (apply(level,read(level))) mine.finishInstallation();
    }

    private static boolean original(ServerLevel level, Cell cell, BlockState actual) {
        // The valley chunk reader upgrades legacy ground variants deterministically on first load.
        return actual==cell.before || actual==com.stardew.craft.block.terrain.TerrainWorldUpgrade.varied(
                cell.before,level.getSeed(),cell.pos);
    }

    static void recoverLogin(net.minecraft.server.level.ServerPlayer player) {
        var level=player.serverLevel();
        var feet=player.blockPosition();
        if (!QuarryMine.valley(level) || feet.getX()<125 || feet.getX()>204
                || feet.getZ()<-256 || feet.getZ()>-125 || feet.getY()<70 || feet.getY()>84
                || !QuarryMine.get(level).installed() || level.noCollision(player,player.getBoundingBox())) return;
        // A farmer may have logged out in the old passage. Only rescue from a surveyed replacement.
        for (var cell:read(level)) {
            if (!cell.before.isAir() && !cell.before.is(net.minecraft.world.level.block.Blocks.LADDER)) continue;
            if (!player.getBoundingBox().intersects(new net.minecraft.world.phys.AABB(cell.pos))
                    || level.getBlockState(cell.pos)!=cell.after
                    || cell.after.getCollisionShape(level,cell.pos).isEmpty()) continue;
            QuarryMine.travel(player,new BlockPos(153,81,-123),180);
            return;
        }
    }

    static boolean apply(ServerLevel level, List<Cell> cells) {
        var changes=new ArrayList<Cell>();
        int conflicts=0;
        boolean preserveOldRooms=false;
        // Check the entire required shell before opening the mountain. Never carve a partial route.
        for (var cell:cells) {
            var actual=level.getBlockState(cell.pos);
            if (actual==cell.after) continue;
            if (original(level,cell,actual) && !actual.hasBlockEntity()) {
                changes.add(cell);
            } else if (cell.retired) {
                if (!preserveOldRooms) StardewCraft.LOGGER.info("Keeping edited legacy quarry rooms at {}",cell.pos);
                preserveOldRooms=true;
            } else {
                if (++conflicts<=8) StardewCraft.LOGGER.warn("Quarry conflict at {} expected {} found {}",cell.pos,cell.before,actual);
            }
        }
        if (conflicts!=0) {
            StardewCraft.LOGGER.warn("Quarry installation deferred, {} edited route cells preserved",conflicts);
            return false;
        }
        // All multi-block parts and neighbor masks are authored. Avoid transient support loss and drops.
        int flags=Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;
        int written=0;
        for (var cell:changes) {
            if (cell.retired && preserveOldRooms) continue;
            var actual=level.getBlockState(cell.pos);
            if (actual==cell.after) continue;
            if (!original(level,cell,actual) || !level.setBlock(cell.pos,cell.after,flags))
                throw new IllegalStateException("Quarry cell changed during installation at "+cell.pos);
            written++;
        }
        StardewCraft.LOGGER.info("Installed quarry lobby and mine 77377, {} cells updated",written);
        return true;
    }
}
