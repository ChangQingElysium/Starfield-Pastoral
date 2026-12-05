package com.stardew.craft.gingerisland;

import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.block.utility.OakTableBlock;
import com.stardew.craft.blockentity.TableDisplayBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.AABB;

/** Replace the builder's original empty table arrangement once at its original location. */
final class FieldOfficeFurniture {
    private static final BlockPos ORIGIN = new BlockPos(175, 45, 1811);
    private static final ResourceLocation ORIGINAL = id("field_office_original");
    private static final ResourceLocation FURNISHED = id("field_office_furnished");

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath("stardewcraft", "ginger_island/" + path);
    }

    static boolean fit(ServerLevel level) {
        openCanvasEntrance(level);
        var storage = level.getServer().getCommandStorage();
        if (storage.get(FURNISHED).getBoolean("installed")) return dressInterior(level);
        var original = level.getStructureManager().get(ORIGINAL);
        var furnished = level.getStructureManager().get(FURNISHED);
        if (original.isEmpty() || furnished.isEmpty()) return false;
        var before = ResortRestoration.states(level, original.get());
        var after = ResortRestoration.states(level, furnished.get());
        if (before.isEmpty() || !before.keySet().equals(after.keySet())) return false;
        for (var entry : before.entrySet()) {
            var pos = ORIGIN.offset(entry.getKey());
            if (!level.hasChunkAt(pos)) return false;
            var actual = level.getBlockState(pos);
            var next = after.get(entry.getKey());
            if (actual == next) continue;
            if (actual != entry.getValue()) return false;
            var be = level.getBlockEntity(pos);
            if (be != null) {
                if (!(be instanceof TableDisplayBlockEntity table) || table.hasDisplayItem()
                        || table.getClothColor() != OakTableBlock.DEFAULT_CLOTH_COLOR) return false;
                var saved = table.saveWithoutMetadata(level.registryAccess());
                if (!saved.getAllKeys().stream().allMatch(key -> key.equals("ClothColor") || key.equals("HasDisplayItem"))) return false;
            }
            if (!next.isAir() && !level.getEntitiesOfClass(net.minecraft.world.entity.Entity.class, new AABB(pos), entity -> entity.blocksBuilding).isEmpty()) return false;
        }
        MapDecorStaticBlock.runWithDropsSuppressed(() -> after.forEach((offset, state) -> {
            var pos = ORIGIN.offset(offset);
            if (level.getBlockState(pos) != state)
                MapDecorStaticBlock.replaceStructureCell(level, pos, state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }));
        var record = storage.get(FURNISHED).copy();
        record.putBoolean("installed", true);
        storage.set(FURNISHED, record);
        // The portal may already have cached the workshop mesh on the other side. Publish the
        // completed section data once, including the retired table display block entities.
        var chunk = new net.minecraft.world.level.ChunkPos(ORIGIN.east());
        var chunks = level.getChunkSource();
        var lights = chunks.getLightEngine();
        lights.waitForPendingTasks(chunk.x, chunk.z).thenRunAsync(() -> {
            var watchers = chunks.chunkMap.getPlayers(chunk, false);
            var loaded = chunks.getChunkNow(chunk.x, chunk.z);
            if (loaded == null || watchers.isEmpty()) return;
            var packet = new net.minecraft.network.protocol.game.ClientboundLevelChunkWithLightPacket(loaded, lights, null, null);
            for (var watcher : watchers) watcher.connection.send(packet);
        }, level.getServer());
        return true;
    }

    // The exterior already has parted canvas flaps. Retire only the matching
    // builder door behind the seam, keeping its timber jambs and the threshold.
    private static void openCanvasEntrance(ServerLevel level) {
        var key = id("field_office_canvas_entrance");
        var store = level.getServer().getCommandStorage();
        if (store.get(key).getBoolean("installed")) return;
        var foot = ORIGIN.offset(5, 0, 10);
        if (!level.hasChunkAt(foot)) return;
        var lower = level.getBlockState(foot);
        var door = com.stardew.craft.block.ModBlocks.GREEN_PANEL_DOOR.get();
        if (lower.is(door) && lower.getValue(net.minecraft.world.level.block.DoorBlock.FACING) == net.minecraft.core.Direction.SOUTH
                && lower.getValue(net.minecraft.world.level.block.DoorBlock.HINGE) == net.minecraft.world.level.block.state.properties.DoorHingeSide.RIGHT
                && lower.getValue(net.minecraft.world.level.block.DoorBlock.HALF) == net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER
                && level.getBlockState(foot.above()) == lower.setValue(net.minecraft.world.level.block.DoorBlock.HALF,
                        net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER)) {
            var air = net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
            level.setBlock(foot.above(), air, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            level.setBlock(foot, air, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
        var record = new net.minecraft.nbt.CompoundTag();
        record.putBoolean("installed", true);
        store.set(key, record);
    }

    private static boolean dressInterior(ServerLevel level) {
        var storage = level.getServer().getCommandStorage();
        var key = id("field_office_interior_after");
        if (storage.get(key).getBoolean("installed")) return true;
        var original = level.getStructureManager().get(id("field_office_interior_before"));
        var dressed = level.getStructureManager().get(key);
        if (original.isEmpty() || dressed.isEmpty()) return false;
        var before = ResortRestoration.states(level,original.get());
        var after = ResortRestoration.states(level,dressed.get());
        if (before.isEmpty() || !before.keySet().equals(after.keySet())) return false;
        var origin = ORIGIN.below();
        for (var offset : before.keySet()) if (!level.hasChunkAt(origin.offset(offset))) return false;
        for (var entry : before.entrySet()) {
            var pos = origin.offset(entry.getKey());
            if (level.getBlockState(pos) != entry.getValue() || level.getBlockEntity(pos) != null) continue;
            var next = after.get(entry.getKey());
            if (!next.isAir() && !level.getEntitiesOfClass(net.minecraft.world.entity.Entity.class,
                    new AABB(pos), e -> e.blocksBuilding).isEmpty()) return false;
        }
        // A rug is one multi-block object. Preserve all four cells if a player edited any corner.
        var rug = GingerIslandBlocks.get("ginger_burlap_rug");
        boolean clearRug = before.entrySet().stream().filter(e -> after.get(e.getKey()).is(rug))
                .allMatch(e -> level.getBlockState(origin.offset(e.getKey()))==e.getValue()
                        && level.getBlockEntity(origin.offset(e.getKey()))==null);
        before.forEach((offset,previous) -> {
            if (!clearRug && after.get(offset).is(rug)) return;
            var pos = origin.offset(offset);
            if (level.getBlockState(pos)==previous && level.getBlockEntity(pos)==null)
                level.setBlock(pos,after.get(offset),Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        });
        var record = storage.get(key).copy();
        record.putBoolean("installed",true);
        storage.set(key,record);
        return true;
    }

    private FieldOfficeFurniture() {}
}
