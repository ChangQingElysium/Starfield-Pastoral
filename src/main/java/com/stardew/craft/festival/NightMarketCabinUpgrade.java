package com.stardew.craft.festival;

import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.festival.nightmarket.NightMarketMermaidService;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

import java.util.ArrayList;
import java.util.HashMap;

/** Install the new cabin into a visit already saved with the former solid-sand interior. */
public final class NightMarketCabinUpgrade {
    private NightMarketCabinUpgrade() {}

    public static void applySubmarine(ServerLevel level) {
        var data = FestivalWorldData.get(level);
        var state = data.getOverlayState("BeachNightMarket").orElse(null);
        if (state == null || state.phase() != FestivalMapOverlayPhase.APPLIED || state.runtimePatch() == null) return;
        var serviceDeck = com.stardew.craft.festival.nightmarket.NightMarketSubmarineService.DECK;
        if (com.stardew.craft.festival.nightmarket.NightMarketSubmarineService.installed(level)
                && level.getBlockState(new BlockPos(26,59,156)).is(ModBlocks.SUBMARINE_HULL.get("shell").get())
                && level.getBlockState(new BlockPos(28,46,147)).is(Blocks.BLUE_STAINED_GLASS)
                && level.getBlockState(new BlockPos(25,60,157)).is(ModBlocks.SUBMARINE_HULL.get("shell").get())
                && !(level.getBlockState(new BlockPos(26,60,157)).getBlock() instanceof net.minecraft.world.level.block.DoorBlock)
                && !(level.getBlockState(new BlockPos(28,44,163)).getBlock() instanceof net.minecraft.world.level.block.DoorBlock)) return;
        var patch = state.runtimePatch();
        var definition = FestivalMapOverlayRegistry.get(level, patch.overlayId()).orElseThrow();
        var venue = SchematicSnapshot.loadFestival(definition, state.year(), level.getServer().getResourceManager());
        var deck = serviceDeck.subtract(definition.origin());
        if (venue.isEmpty() || !venue.block(deck.getX(), deck.getY(), deck.getZ()).is(ModBlocks.SUBMARINE_HULL.get("side").get())) return;
        var entries = new ArrayList<>(patch.entries());
        var indices = new HashMap<BlockPos,Integer>();
        for (int i = 0; i < entries.size(); i++) indices.put(entries.get(i).relativePos(), i);
        var changes = new java.util.LinkedHashMap<BlockPos,net.minecraft.world.level.block.state.BlockState>();
        var rows = net.minecraft.resources.ResourceLocation.parse("stardewcraft:structures/festivals/submarine_legacy_rows.json");
        try (var reader = level.getServer().getResourceManager().openAsReader(rows)) {
            for (var item : com.google.gson.JsonParser.parseReader(reader).getAsJsonArray()) {
                var row = item.getAsJsonArray();
                var accepted = new java.util.HashSet<net.minecraft.world.level.block.state.BlockState>();
                for (var name : row.get(4).getAsJsonArray()) accepted.add(SchematicSnapshot.parseBlockState(name.getAsString()));
                for (int x = row.get(0).getAsInt(); x <= row.get(1).getAsInt(); x++) {
                    var pos = new BlockPos(x, row.get(2).getAsInt(), row.get(3).getAsInt());
                    var rel = pos.subtract(patch.origin());
                    var cell = pos.subtract(definition.origin());
                    var target = venue.block(cell.getX(), cell.getY(), cell.getZ());
                    var live = level.getBlockState(pos);
                    var index = indices.get(rel);
                    var saved = index == null ? null : entries.get(index);
                    boolean movingPlate = pos.getY() == 44 && x >= 24 && x <= 32 && pos.getZ() >= 153
                            && pos.getZ() <= 156 && (live.isAir() || live.is(Blocks.BARRIER) || live.is(Blocks.WATER));
                    boolean voyageLight = live.is(Blocks.LIGHT) && accepted.stream().anyMatch(s -> s.is(Blocks.LIGHT));
                    if (live != target && !accepted.contains(live) && !movingPlate && !voyageLight
                            && (saved == null || live != saved.festivalState())) continue;
                    if (saved == null && live == target) continue;
                    var be = level.getBlockEntity(pos);
                    if (be != null && (saved == null || saved.festivalBlockEntityTag() == null)) continue;
                    var entry = new FestivalMapPatchEntry(rel, saved == null ? live : saved.baseState(), target,
                            saved == null ? null : saved.baseBlockEntityTag(), venue.blockEntity(cell.getX(), cell.getY(), cell.getZ()));
                    if (saved == null) entries.add(entry); else entries.set(index,entry);
                    if (live != target) changes.put(pos,target);
                }
            }
        } catch (java.io.IOException failure) {
            throw new IllegalStateException("Cannot read legacy submarine layout", failure);
        }
        state.setRuntimePatch(new FestivalMapPatch(patch.overlayId(), patch.origin(), patch.width(), patch.height(), patch.length(), entries));
        data.setDirty();
        changes.forEach((p,s) -> level.setBlock(p,s,Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS));
        for (var player : level.players()) {
            if (com.stardew.craft.festival.nightmarket.NightMarketSubmarineService.isInsideSubmarineBounds(player.blockPosition())
                    && !level.noCollision(player)) {
                var safe = com.stardew.craft.festival.nightmarket.NightMarketSubmarineService.SUBMARINE_ARRIVAL_POS;
                com.stardew.craft.warp.ModTeleport.to(player,level,safe,player.getYRot(),player.getXRot());
            }
        }
    }

    public static void apply(ServerLevel level) {
        var origin = NightMarketMermaidService.CABIN;
        var data = FestivalWorldData.get(level);
        var state = data.getOverlayState("BeachNightMarket").orElse(null);
        if (state == null || state.phase() != FestivalMapOverlayPhase.APPLIED || state.runtimePatch() == null) return;
        var patch = state.runtimePatch();
        var cells = BlockPos.betweenClosed(origin, origin.offset(8, 7, 11));
        for (var pos : cells) {
            var old = level.getBlockState(pos);
            if (!old.is(Blocks.SAND) && !old.is(ModBlocks.SAND.get())) return;
        }
        var definition = FestivalMapOverlayRegistry.get(level, patch.overlayId()).orElseThrow();
        var venue = SchematicSnapshot.loadFestival(definition, state.year(), level.getServer().getResourceManager());
        if (venue.isEmpty() || !venue.block(92, 9, 20).is(ModBlocks.BLUE_PAINTED_PLANKS.get())) return;
        var entries = new ArrayList<>(patch.entries());
        var indices = new HashMap<BlockPos,Integer>();
        for (int i = 0; i < entries.size(); i++) indices.put(entries.get(i).relativePos(), i);
        for (var pos : cells) {
            var rel = pos.subtract(patch.origin());
            var target = venue.block(rel.getX(), rel.getY(), rel.getZ());
            var index = indices.get(rel);
            if (index == null) {
                entries.add(new FestivalMapPatchEntry(rel, level.getBlockState(pos), target, null, null));
            } else {
                var saved = entries.get(index);
                entries.set(index, new FestivalMapPatchEntry(rel, saved.baseState(), target, saved.baseBlockEntityTag(), null));
            }
        }
        state.setRuntimePatch(new FestivalMapPatch(patch.overlayId(), patch.origin(), patch.width(), patch.height(), patch.length(), entries));
        data.setDirty();
        for (var pos : cells) {
            var r = pos.subtract(patch.origin());
            level.setBlock(pos, venue.block(r.getX(), r.getY(), r.getZ()),
                    Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS);
        }
    }
}
