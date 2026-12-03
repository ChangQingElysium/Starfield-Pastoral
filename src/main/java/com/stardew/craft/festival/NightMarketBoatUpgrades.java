package com.stardew.craft.festival;

import com.google.gson.JsonParser;
import com.stardew.craft.block.ModBlocks;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.DecoratedPotBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** Carry a festival already open in an old save through to its normal restoration. */
public final class NightMarketBoatUpgrades {
    private static final BlockPos OLD_STEM = new BlockPos(48, 60, 161);
    private static final BlockPos OLD_CABIN = new BlockPos(51, 65, 161);
    private static final BlockPos NEW_LAMP = new BlockPos(61, 64, 161);
    private static final AABB BERTH = new AABB(44, 56, 157, 63, 68, 166);
    private static final ResourceLocation LEGACY = ResourceLocation.parse("stardewcraft:night_market/cargo_boat/legacy.json");

    private static final BlockPos OLD_CANOPY = new BlockPos(73, 63, 161);
    private static final BlockPos CANOPY = OLD_CANOPY.below();
    private static final BlockPos SKIFF = new BlockPos(101, 59, 164);
    private static final AABB BOTTLE_BERTH = new AABB(65, 57, 157, 83, 67, 167);
    private static final AABB SKIFF_BERTH = new AABB(98, 57, 160, 105, 63, 169);
    private static final ResourceLocation OLD_BOTTLE_CELLS = ResourceLocation.parse("stardewcraft:night_market/pier_boats/legacy_bottle.json");
    private static final ResourceLocation OLD_SKIFF_CELLS = ResourceLocation.parse("stardewcraft:night_market/pier_boats/legacy_skiff.json");

    private static final BlockPos WEST_STRING = new BlockPos(58, 64, 161);
    private static final BlockPos EAST_STRING = new BlockPos(70, 62, 161);
    private static final BlockPos BOW_STRING = new BlockPos(76, 61, 161);
    private static final ResourceLocation OLD_STRING_CELLS = ResourceLocation.parse("stardewcraft:night_market/pier_boats/legacy_rigging.json");

    private static final ResourceLocation OLD_WEST_LIGHTS = ResourceLocation.parse("stardewcraft:night_market/pier_boats/legacy_west_lights.json");
    private static final ResourceLocation OLD_EAST_LIGHTS = ResourceLocation.parse("stardewcraft:night_market/pier_boats/legacy_east_lights.json");
    private static final BlockPos OLD_WEST_BULB = new BlockPos(44, 67, 148);
    private static final BlockPos OLD_EAST_BULB = new BlockPos(91, 62, 140);
    private static final BlockPos MAST_TIE = new BlockPos(47, 68, 149);
    private static final BlockPos CART_TIE = new BlockPos(81, 63, 136);

    private static final ResourceLocation OLD_FLOATING_LAMPS = ResourceLocation.parse("stardewcraft:night_market/pier_boats/legacy_floating_lamps.json");
    private static final BlockPos OLD_FLOAT = new BlockPos(34, 60, 168);
    private static final BlockPos SEA_LAMP = new BlockPos(25, 60, 163);
    private static final Map<ServerLevel, FestivalMapPatch> checkedFloatPatch = new WeakHashMap<>();

    private NightMarketBoatUpgrades() {}

    public static void tick(ServerLevel level) {
        if (level.getGameTime() % 20 != 0) return;
        if (!FestivalMapOverlayManager.isApplied(level, "BeachNightMarket")) {
            checkedFloatPatch.remove(level);
            return;
        }
        boolean cargo = level.hasChunksAt(44, 158, 62, 165)
                && (level.getBlockState(OLD_STEM).is(Blocks.PURPLE_CONCRETE)
                    || level.getBlockState(OLD_CABIN).is(Blocks.AMETHYST_BLOCK))
                && level.players().stream().noneMatch(player -> BERTH.intersects(player.getBoundingBox()));
        var jarPos = NightMarketSmokeJarBlock.BERTH;
        boolean jar = level.hasChunkAt(jarPos) && level.getBlockState(jarPos).is(Blocks.FLOWER_POT)
                && level.getBlockState(jarPos.above()).is(Blocks.AIR)
                && level.getEntities((net.minecraft.world.entity.Entity) null, new AABB(jarPos).expandTowards(0, 1, 0)).isEmpty();
        boolean bottles = level.hasChunksAt(65, 157, 82, 166) && level.getBlockState(OLD_CANOPY).is(Blocks.LIME_WOOL)
                && level.players().stream().noneMatch(player -> BOTTLE_BERTH.intersects(player.getBoundingBox()));
        boolean skiff = level.hasChunksAt(98, 160, 104, 168) && level.getBlockState(SKIFF).is(Blocks.OAK_PLANKS)
                && level.players().stream().noneMatch(player -> SKIFF_BERTH.intersects(player.getBoundingBox()));
        boolean rigging = level.hasChunksAt(55, 160, 78, 161)
                && (level.getBlockState(WEST_STRING).is(Blocks.PEARLESCENT_FROGLIGHT)
                    || level.getBlockState(EAST_STRING).is(Blocks.PEARLESCENT_FROGLIGHT)
                    || level.getBlockState(EAST_STRING).is(ModBlocks.NIGHT_MARKET_PIER_BOAT.get()) && level.getBlockState(BOW_STRING).isAir());
        boolean westLights = level.hasChunksAt(26, 148, 65, 156)
                && (level.getBlockState(OLD_WEST_BULB).is(Blocks.PEARLESCENT_FROGLIGHT)
                    || level.getBlockState(OLD_WEST_BULB.east(7).above()).is(Blocks.PEARLESCENT_FROGLIGHT));
        boolean eastLights = level.hasChunksAt(80, 136, 103, 145)
                && (level.getBlockState(OLD_EAST_BULB).is(Blocks.PEARLESCENT_FROGLIGHT)
                    || level.getBlockState(new BlockPos(100, 62, 143)).is(Blocks.PEARLESCENT_FROGLIGHT));
        var data = FestivalWorldData.get(level);
        var state = data.getOverlayState("BeachNightMarket").orElse(null);
        if (state == null || state.runtimePatch() == null) return;
        var patch = state.runtimePatch();
        boolean floats = false;
        if (checkedFloatPatch.get(level) != patch) {
            // An already-open beach may load first at the opposite end of the harbour.
            var marker = OLD_FLOAT.subtract(patch.origin());
            floats = patch.entries().stream().anyMatch(entry -> marker.equals(entry.relativePos())
                    && entry.festivalState().is(Blocks.PEARLESCENT_FROGLIGHT));
            if (!floats) checkedFloatPatch.put(level, patch);
        }
        if (!cargo && !jar && !bottles && !skiff && !rigging && !westLights && !eastLights && !floats) return;
        var definition = FestivalMapOverlayRegistry.get(level, patch.overlayId()).orElseThrow();
        var resources = level.getServer().getResourceManager();
        var venue = SchematicSnapshot.loadFestival(definition, state.year(), resources);
        var lamp = NEW_LAMP.subtract(definition.origin());
        if (venue.isEmpty()) return;
        cargo &= venue.block(lamp.getX(), lamp.getY(), lamp.getZ()).is(ModBlocks.NIGHT_MARKET_CARGO_BOAT.get());
        var entries = new ArrayList<>(patch.entries());
        var indices = new HashMap<BlockPos, Integer>();
        for (int i = 0; i < entries.size(); i++) indices.put(entries.get(i).relativePos(), i);
        var changes = new LinkedHashMap<BlockPos, BlockState>();
        if (jar) {
            // An already-open save can have an empty flower pot at deck level. Upgrade both
            // cells together and retain exactly the pre-festival state for withdrawal.
            var lower = jarPos.subtract(patch.origin());
            var upper = lower.above();
            Integer lowerIndex = indices.get(lower), upperIndex = indices.get(upper);
            var previous = lowerIndex == null ? null : entries.get(lowerIndex);
            var headroom = upperIndex == null ? null : entries.get(upperIndex);
            var cell = jarPos.subtract(definition.origin());
            var body = venue.block(cell.getX(), cell.getY(), cell.getZ());
            var lip = venue.block(cell.getX(), cell.getY() + 1, cell.getZ());
            if (previous != null && previous.festivalState().is(Blocks.FLOWER_POT)
                    && previous.festivalFloor() == null && (headroom == null
                    || headroom.festivalState().is(Blocks.AIR) && headroom.festivalFloor() == null)
                    && body.is(ModBlocks.NIGHT_MARKET_SMOKE_JAR.get()) && lip.is(body.getBlock())) {
                entries.set(lowerIndex, new FestivalMapPatchEntry(lower, previous.baseState(), body,
                        previous.baseBlockEntityTag(), null));
                var top = new FestivalMapPatchEntry(upper, headroom == null ? Blocks.AIR.defaultBlockState() : headroom.baseState(),
                        lip, headroom == null ? null : headroom.baseBlockEntityTag(), null);
                if (upperIndex == null) entries.add(top);
                else entries.set(upperIndex, top);
                changes.put(jarPos, body);
                changes.put(jarPos.above(), lip);
            }
        }
        if (cargo) collect(level, LEGACY, patch, definition, venue, entries, indices, changes);
        var canopy = CANOPY.subtract(definition.origin());
        if (bottles && venue.block(canopy.getX(), canopy.getY(), canopy.getZ()).is(ModBlocks.NIGHT_MARKET_PIER_BOAT.get())) {
            collect(level, OLD_BOTTLE_CELLS, patch, definition, venue, entries, indices, changes);
        }
        var landing = SKIFF.subtract(definition.origin());
        if (skiff && venue.block(landing.getX(), landing.getY(), landing.getZ()).is(ModBlocks.NIGHT_MARKET_PIER_BOAT.get())) {
            collect(level, OLD_SKIFF_CELLS, patch, definition, venue, entries, indices, changes);
        }
        var string = EAST_STRING.subtract(definition.origin());
        if (rigging && venue.block(string.getX(), string.getY(), string.getZ()).is(ModBlocks.NIGHT_MARKET_PIER_BOAT.get())) {
            collect(level, OLD_STRING_CELLS, patch, definition, venue, entries, indices, changes);
        }
        if (westLights && hasPierPart(venue, definition, MAST_TIE)) {
            collect(level, OLD_WEST_LIGHTS, patch, definition, venue, entries, indices, changes);
        }
        if (eastLights && hasPierPart(venue, definition, CART_TIE)) {
            collect(level, OLD_EAST_LIGHTS, patch, definition, venue, entries, indices, changes);
        }
        var buoy = SEA_LAMP.subtract(definition.origin());
        if (floats && venue.block(buoy.getX(), buoy.getY(), buoy.getZ()).is(ModBlocks.NIGHT_MARKET_FLOATING_LAMP.get())) {
            collect(level, OLD_FLOATING_LAMPS, patch, definition, venue, entries, indices, changes);
            checkedFloatPatch.put(level, patch);
        }
        if (changes.isEmpty()) return;
        state.setRuntimePatch(new FestivalMapPatch(patch.overlayId(), patch.origin(), patch.width(), patch.height(), patch.length(), entries));
        data.setDirty();
        var lighting = new NightMarketLighting(level);
        changes.forEach((pos, block) -> {
            lighting.changed(pos, level.getBlockState(pos), block);
            // Vanilla pots otherwise scatter the original scenery prop on replacement.
            if (level.getBlockEntity(pos) instanceof DecoratedPotBlockEntity pot) pot.setTheItem(ItemStack.EMPTY);
            level.setBlock(pos, block, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS);
        });
        lighting.send();
    }

    private static boolean hasPierPart(SchematicSnapshot venue, FestivalMapOverlayDefinition definition, BlockPos pos) {
        var cell = pos.subtract(definition.origin());
        return venue.block(cell.getX(), cell.getY(), cell.getZ()).is(ModBlocks.NIGHT_MARKET_PIER_BOAT.get());
    }

    private static void collect(ServerLevel level, ResourceLocation manifest, FestivalMapPatch patch,
            FestivalMapOverlayDefinition definition, SchematicSnapshot venue, List<FestivalMapPatchEntry> entries,
            Map<BlockPos, Integer> indices, Map<BlockPos, BlockState> changes) {
        try (var reader = level.getServer().getResourceManager().openAsReader(manifest)) {
            for (var group : JsonParser.parseReader(reader).getAsJsonObject().entrySet()) {
                var old = SchematicSnapshot.parseBlockState(group.getKey());
                for (var point : group.getValue().getAsJsonArray()) {
                    var xyz = point.getAsJsonArray();
                    var pos = new BlockPos(xyz.get(0).getAsInt(), xyz.get(1).getAsInt(), xyz.get(2).getAsInt());
                    if (level.getBlockState(pos) != old) continue;
                    var relative = pos.subtract(patch.origin());
                    var index = indices.get(relative);
                    var saved = index == null ? null : entries.get(index);
                    if (saved != null && (saved.festivalState() != old || saved.festivalFloor() != null)) continue;
                    if (!isOriginalFitting(level, pos, old, saved)) continue;
                    var cell = pos.subtract(definition.origin());
                    var next = venue.block(cell.getX(), cell.getY(), cell.getZ());
                    if (next == old) continue;
                    var entry = new FestivalMapPatchEntry(relative, saved == null ? old : saved.baseState(), next,
                            saved == null ? null : saved.baseBlockEntityTag(), null);
                    if (index == null) {
                        indices.put(relative, entries.size());
                        entries.add(entry);
                    } else entries.set(index, entry);
                    changes.put(pos, next);
                }
            }
        } catch (IOException failure) {
            throw new IllegalStateException("Cannot read previous boat layout " + manifest, failure);
        }
    }

    private static boolean isOriginalFitting(ServerLevel level, BlockPos pos, BlockState state, FestivalMapPatchEntry saved) {
        var actual = level.getBlockEntity(pos);
        if (actual == null) return true;
        if (!(state.getBlock() instanceof EntityBlock owner)) return false;
        var blank = owner.newBlockEntity(pos, state);
        if (blank == null) return false;
        var registry = level.registryAccess();
        if (actual instanceof DecoratedPotBlockEntity && saved != null && saved.festivalBlockEntityTag() != null) {
            // Compare the whole authored pot, including its contents, sherds and components.
            var original = saved.festivalBlockEntityTag();
            blank.loadWithComponents(original.contains("Data", Tag.TAG_COMPOUND) ? original.getCompound("Data") : original, registry);
        }
        return actual.saveWithoutMetadata(registry).equals(blank.saveWithoutMetadata(registry));
    }
}
