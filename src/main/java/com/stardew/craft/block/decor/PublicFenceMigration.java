package com.stardew.craft.block.decor;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.mojang.serialization.JsonOps;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.core.ModDimensions;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.event.AddReloadListenerEvent;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.LevelTickEvent;

/** Loaded-only replacement of explicitly authored public railing columns, never arbitrary fences. */
@EventBusSubscriber(modid = StardewCraft.MODID)
public final class PublicFenceMigration {
    public record Cell(BlockPos pos, BlockState base, BlockState upper) {}
    private static volatile List<List<Cell>> segments = List.of();
    private PublicFenceMigration() {}

    @SubscribeEvent public static void reload(AddReloadListenerEvent event) {
        event.addListener(new SimpleJsonResourceReloadListener(new Gson(), "map_repairs") {
            @Override protected void apply(Map<ResourceLocation, JsonElement> resources, ResourceManager manager, ProfilerFiller profiler) {
                var root = resources.get(new ResourceLocation(StardewCraft.MODID, "public_fences"));
                var parsed = new ArrayList<List<Cell>>();
                if (root != null) for (var segment : root.getAsJsonObject().getAsJsonArray("segments")) {
                    var cells = new ArrayList<Cell>();
                    for (var element : segment.getAsJsonObject().getAsJsonArray("cells")) {
                        var row = element.getAsJsonObject(); var pos = row.getAsJsonArray("pos");
                        cells.add(new Cell(new BlockPos(pos.get(0).getAsInt(), pos.get(1).getAsInt(), pos.get(2).getAsInt()),
                                com.stardew.craft.port.PortDataResults.getOrThrow(BlockState.CODEC.parse(JsonOps.INSTANCE, row.get("base"))),
                                com.stardew.craft.port.PortDataResults.getOrThrow(BlockState.CODEC.parse(JsonOps.INSTANCE, row.get("upper")))));
                    }
                    parsed.add(List.copyOf(cells));
                }
                segments = List.copyOf(parsed);
            }
        });
    }

    @SubscribeEvent public static void tick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != ModDimensions.STARDEW_VALLEY
                || level.getGameTime() % 40 != 0) return;
        for (var segment : segments) repair(level, segment);
    }

    /** A changed column defers its entire segment; there is no item loss or partial replacement. */
    public static boolean repair(ServerLevel level, List<Cell> cells) {
        var block = ModBlocks.WOOD_FENCE.get();
        var before = new LinkedHashMap<BlockPos, BlockState>();
        var pending = new ArrayList<Cell>();
        for (var cell : cells) {
            var pos = cell.pos();
            if (!level.hasChunkAt(pos) || level.isOutsideBuildHeight(pos.above())
                    || !level.getWorldBorder().isWithinBounds(pos)) return false;
            var base = level.getBlockState(pos); var upper = level.getBlockState(pos.above());
            if (base.is(block) && base.getValue(MapDecorStaticBlock.PART) == MapDecorStaticBlock.Part.MAIN
                    && upper.is(block) && pos.equals(block.findMainPos(level, pos.above(), upper))) continue;
            if (!base.equals(cell.base()) || !upper.equals(cell.upper())
                    || level.getBlockEntity(pos) != null || level.getBlockEntity(pos.above()) != null) return false;
            pending.add(cell); before.put(pos, base); before.put(pos.above(), upper);
        }
        if (pending.isEmpty()) return true;
        boolean[] success = {true};
        MapDecorStaticBlock.runWithDropsSuppressed(() -> {
            for (var cell : pending) level.setBlock(cell.pos().above(), Blocks.AIR.defaultBlockState(), 18);
            for (var cell : pending) {
                var state = block.defaultBlockState().setValue(RuralFenceBlock.VARIANT,
                        Math.floorMod(net.minecraft.util.Mth.getSeed(cell.pos()), 3));
                if (!level.setBlock(cell.pos(), state, 18) || !block.placeExtensions(level, cell.pos(), state)) {
                    success[0] = false;
                    before.forEach((pos, previous) -> level.setBlock(pos, previous, 18));
                    return;
                }
            }
            for (var cell : cells) level.scheduleTick(cell.pos(), block, 1);
        });
        return success[0];
    }
}
