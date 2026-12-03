package com.stardew.craft.festival;

import com.google.gson.JsonParser;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.festival.nightmarket.NightMarketMermaidService;
import com.stardew.craft.warp.ModTeleport;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Replace an already-installed plank venue without interrupting the active show or other boats. */
public final class MermaidBoatHullUpgrade {
    private static final BlockPos SILL = NightMarketMermaidService.DOOR.below();
    private static final ResourceLocation LEGACY = ResourceLocation.parse("stardewcraft:night_market/mermaid_boat/legacy.json");
    private MermaidBoatHullUpgrade() {}

    public static void apply(ServerLevel level) {
        if (!level.getBlockState(SILL).is(Blocks.WARPED_PLANKS)) return;
        var data = FestivalWorldData.get(level);
        var state = data.getOverlayState("BeachNightMarket").orElse(null);
        if (state == null || state.phase() != FestivalMapOverlayPhase.APPLIED || state.runtimePatch() == null) return;
        var patch = state.runtimePatch();
        var definition = FestivalMapOverlayRegistry.get(level, patch.overlayId()).orElseThrow();
        var resources = level.getServer().getResourceManager();
        var venue = SchematicSnapshot.loadFestival(definition, state.year(), resources);
        var sill = SILL.subtract(definition.origin());
        if (venue.isEmpty() || !venue.block(sill.getX(), sill.getY(), sill.getZ()).is(ModBlocks.MERMAID_BOAT_HULL.get())) return;

        var entries = new ArrayList<>(patch.entries());
        var indices = new HashMap<BlockPos,Integer>();
        for (int i = 0; i < entries.size(); i++) indices.put(entries.get(i).relativePos(), i);
        var changes = new LinkedHashMap<BlockPos,BlockState>();
        try (var reader = resources.openAsReader(LEGACY)) {
            for (var group : JsonParser.parseReader(reader).getAsJsonObject().entrySet()) {
                var old = SchematicSnapshot.parseBlockState(group.getKey());
                for (var xyz : group.getValue().getAsJsonArray()) {
                    var v = xyz.getAsJsonArray();
                    var pos = new BlockPos(v.get(0).getAsInt(), v.get(1).getAsInt(), v.get(2).getAsInt());
                    var live = level.getBlockState(pos);
                    var rel = pos.subtract(patch.origin());
                    var idx = indices.get(rel);
                    var saved = idx == null ? null : entries.get(idx);
                    boolean legacyDoor = old.is(Blocks.WARPED_DOOR) && live.is(Blocks.WARPED_DOOR)
                            && live.getValue(DoorBlock.HALF) == old.getValue(DoorBlock.HALF);
                    if (!legacyDoor && live != old) continue;
                    if (level.getBlockEntity(pos) != null || (saved != null && saved.festivalFloor() != null)) continue;
                    var cell = pos.subtract(definition.origin());
                    var target = venue.block(cell.getX(),cell.getY(),cell.getZ());
                    var entry = new FestivalMapPatchEntry(rel, saved == null ? live : saved.baseState(), target,
                            saved == null ? null : saved.baseBlockEntityTag(), null);
                    if (idx == null) entries.add(entry); else entries.set(idx,entry);
                    if (legacyDoor && target.getBlock() instanceof DoorBlock) {
                        target = target.setValue(DoorBlock.OPEN,live.getValue(DoorBlock.OPEN))
                                .setValue(DoorBlock.POWERED,live.getValue(DoorBlock.POWERED));
                    }
                    changes.put(pos,target);
                }
            }
        } catch (IOException failure) {
            throw new IllegalStateException("Cannot read former mermaid boat layout", failure);
        }
        if (changes.isEmpty()) return;
        state.setRuntimePatch(new FestivalMapPatch(patch.overlayId(),patch.origin(),patch.width(),patch.height(),patch.length(),entries));
        data.setDirty();
        changes.forEach((pos,block) -> level.setBlock(pos,block,Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS));
        for (var player : level.players()) {
            var pos = player.blockPosition();
            if (pos.getY() >= SILL.getY() && SILL.distSqr(pos) < 130 && !level.noCollision(player)) {
                ModTeleport.to(player,level,NightMarketMermaidService.DOOR.south(3),player.getYRot(),player.getXRot());
            }
        }
    }
}
