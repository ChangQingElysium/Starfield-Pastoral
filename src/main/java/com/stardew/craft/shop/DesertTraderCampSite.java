package com.stardew.craft.shop;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.TagParser;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SignBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** Replace only the packaged map's old cells, once per world. Player furnishings keep their data. */
final class DesertTraderCampSite {
    private record Legacy(int[] offset, String state, String nbt) {}
    private record Match(BlockPos pos, BlockState state, CompoundTag data) {}
    private static final List<Match> LEGACY = legacyBaseline();

    private static List<Match> legacyBaseline() {
        List<Match> matches = new ArrayList<>();
        try {
            for (var old : DesertTraderCampBlock.resource("legacy", Legacy[].class)) {
                var state = BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK.asLookup(), old.state(), false).blockState();
                var pos = CamelMerchantEvents.POS.offset(old.offset()[0], old.offset()[1], old.offset()[2]);
                var data = old.nbt() == null ? null : TagParser.parseTag(old.nbt());
                if (data != null && state.getBlock() instanceof SignBlock sign) {
                    // Serialize the shipped baseline with the same native sign codec as the live block.
                    // 1.20 writes {"text":""} for the blank literal stored as "" in the 1.21 map.
                    var baseline = sign.newBlockEntity(pos, state);
                    baseline.load(data);
                    data = baseline.saveWithoutMetadata();
                }
                matches.add(new Match(pos, state, data));
            }
        } catch (CommandSyntaxException e) {
            throw new IllegalStateException("Invalid desert trader baseline", e);
        }
        return List.copyOf(matches);
    }

    static void update(ServerLevel level, CamelMerchantManager data) {
        boolean dark = DesertTraderCampBlock.lampsLit();
        var cells = DesertTraderCampBlock.CELLS;
        if (data.campInstalled()) {
            if (data.lastDark != null && data.lastDark == dark) return;
            for (var cell : cells) {
                if (!cell.lamp()) continue;
                if (!level.hasChunkAt(cell.pos())) return;
                var current = level.getBlockState(cell.pos());
                if (current.getBlock() instanceof DesertTraderCampBlock && current.getValue(BlockStateProperties.LIT) != dark)
                    level.setBlock(cell.pos(), current.setValue(BlockStateProperties.LIT, dark), Block.UPDATE_CLIENTS);
            }
            data.lastDark = dark;
            return;
        }
        for (var old : LEGACY) if (!level.hasChunkAt(old.pos())) return;
        var overlay = com.stardew.craft.festival.FestivalWorldData.get(level)
                .getOverlayState(com.stardew.craft.festival.desert.DesertFestivalService.FESTIVAL_ID);
        if (overlay.isPresent() && switch (overlay.get().phase()) {
            case APPLYING, APPLIED, RESTORING -> true;
            default -> false;
        }) return;
        for (var cell : cells) if (!level.hasChunkAt(cell.pos())) return;

        // Collect before writing so neighbour updates cannot change another baseline comparison.
        List<BlockPos> replace = new ArrayList<>();
        for (var old : LEGACY) {
            if (level.getBlockState(old.pos()) != old.state()) continue;
            var entity = level.getBlockEntity(old.pos());
            if (entity == null ? old.data() != null
                    : !entity.saveWithoutMetadata().equals(old.data())) continue;
            replace.add(old.pos());
        }
        for (var pos : replace) {
            var material = pos.getY() < CamelMerchantEvents.POS.getY() ? com.stardew.craft.block.ModBlocks.SAND.get() : Blocks.AIR;
            level.setBlock(pos, material.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
        for (int i = 0; i < cells.length; i++) {
            var pos = cells[i].pos();
            if (level.isEmptyBlock(pos) || level.getBlockState(pos).getBlock() instanceof DesertTraderCampBlock)
                level.setBlock(pos, DesertTraderCampBlock.state(i, dark), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
        data.markCampInstalled();
    }
}
