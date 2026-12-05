package com.stardew.craft.client;

import com.stardew.craft.communitycenter.TownExterior;
import com.stardew.craft.network.payload.CinemaSitePayload;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;

/** Chunk watches arrive after the ordinary chunk, including its original block entities. */
public final class TownExteriorClient {
    private TownExteriorClient() {}

    public static void apply(ClientLevel level, TownExterior.View view, TownExterior.View previous, long watched) {
        applyBuilding(level, view, view.center(), previous, watched);
        applyBuilding(level, view, view.store(), previous, watched);
    }

    private static void applyBuilding(ClientLevel level, TownExterior.View view, TownExterior building,
                                      TownExterior.View previous, long watched) {
        var t = building.template();
        var base = t.origin();
        boolean reload = watched != CinemaSitePayload.ALL || previous == null || previous.building(base) != building;
        for (int z = base.getZ(); z < base.getZ() + t.depth(); z++) {
            for (int x = base.getX(); x < base.getX() + t.width(); x++) {
                if (watched != CinemaSitePayload.ALL && ChunkPos.asLong(x >> 4, z >> 4) != watched) continue;
                if (level.getChunkSource().getChunk(x >> 4, z >> 4, false) == null) continue;
                for (int y = base.getY(); y < base.getY() + t.height(); y++) {
                    var pos = new BlockPos(x, y, z);
                    var state = view.state(pos);
                    if (!reload && previous.state(pos) == state) continue;
                    if (level.getBlockState(pos) != state)
                        level.setBlock(pos, state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS);
                    if (reload) appearance(level, pos, t);
                }
            }
        }
    }

    private static void appearance(ClientLevel level, BlockPos pos, TownExterior.Template t) {
        var nbt = t.appearances().get(t.index(pos));
        if (nbt == null) return;
        var entity = level.getBlockEntity(pos);
        if (entity != null) {
            entity.loadWithComponents(nbt, level.registryAccess());
            entity.requestModelDataUpdate();
            var state = level.getBlockState(pos);
            level.sendBlockUpdated(pos, state, state, Block.UPDATE_CLIENTS);
        }
    }
}
