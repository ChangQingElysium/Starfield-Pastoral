package com.stardew.craft.animal.runtime;

import com.stardew.craft.api.v1.agriculture.StardewAnimalFacilities;
import com.stardew.craft.blockentity.AutoFeedTroughBlockEntity;
import com.stardew.craft.blockentity.AutoGrabberBlockEntity;
import com.stardew.craft.blockentity.FeedTroughBlockEntity;
import com.stardew.craft.building.runtime.BuildingWorldData;
import com.stardew.craft.farm.FarmInstanceRegistry;
import com.stardew.craft.player.PlayerDataManager;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.ChunkPos;

/** One overnight result spans the livestock ledger, equipment chunks and player statistics. */
final class LivestockSettlement {
    private static final String RECEIPT = "stardewcraft:livestock_settlement";

    private static final class Repair extends IllegalStateException {
        final Component hint;
        Repair(String message, BlockPos pos, String key) {
            super(message + " at " + pos);
            hint = Component.translatable("livestock.stardewcraft.settlement." + key, pos.toShortString());
        }
    }

    private final MinecraftServer server;
    private final LivestockWorldData data;
    private boolean started;

    LivestockSettlement(MinecraftServer server, LivestockWorldData data) {
        this.server = server;
        this.data = data;
    }

    static Map<BlockPos, CompoundTag> plansWithReceipts(Map<BlockPos, CompoundTag> plans) {
        var result = new HashMap<BlockPos, CompoundTag>();
        plans.forEach((pos, original) -> {
            var plan = original.copy();
            // Older pending batches did not have receipts. Persist the assigned IDs before applying.
            if (!plan.hasUUID(RECEIPT)) plan.putUUID(RECEIPT, UUID.randomUUID());
            result.put(pos.immutable(), plan);
        });
        return Map.copyOf(result);
    }

    void submit(LivestockWorldData.Batch batch, boolean spouse) {
        if (!started) {
            // Snapshot inventories together with newly filled troughs and emptied collectors.
            // The integrated host also loads Player from level.dat. Saving chunks alone can
            // restore yesterday's hotbar alongside today's machines. Do this once per pass.
            // Check dirty ownership records before the ordinary save clears their dirty flags.
            FarmInstanceRegistry.get(server).checkpoint(server);
            BuildingWorldData.get(server).checkpoint(server);
            server.saveEverything(true, true, false);
            started = true;
        }
        if (spouse) data.prepareSpouseFeeding(batch);
        else data.prepare(batch);
        settle(server, data, batch);
    }

    static void recover(MinecraftServer server, LivestockWorldData data, boolean retryFailures) {
        for (var batch : data.batches()) {
            if (retryFailures || !data.failed(batch.home())) settle(server, data, batch);
        }
    }

    private static void settle(MinecraftServer server, LivestockWorldData data, LivestockWorldData.Batch batch) {
        // A failed equipment attempt already has a durable journal. Do not rewrite the
        // entire animal ledger every five seconds while waiting for a repair.
        if (!data.failed(batch.home())) {
            data.setDirty();
            data.checkpoint(server);
        }
        try {
            if (!batch.collectors().isEmpty()) applyEquipment(server, batch);
        } catch (RuntimeException unavailable) {
            // Keep the durable batch intact. Only the periodic retry should probe broken
            // equipment again, not every interaction in every other farm.
            data.failed(batch, unavailable, unavailable instanceof Repair repair ? repair.hint : Component.empty());
            return;
        }
        var targets = batch.statTargets();
        if (!targets.isEmpty()) {
            LivestockStats.apply(targets);
            PlayerDataManager.get().checkpointStats(server);
        }
        data.finish(batch);
        data.checkpoint(server);
    }

    private static void applyEquipment(MinecraftServer server, LivestockWorldData.Batch batch) {
        var home = BuildingWorldData.get(server).find(batch.home());
        if (home == null || batch.farm() != null && !batch.farm().equals(home.farmId()))
            throw new IllegalStateException("Missing settlement home or changed farm: " + batch.home());
        var level = LivestockService.level(server, home);
        if (level == null) throw new IllegalStateException("Missing livestock dimension " + home.dimension());
        var expected = new HashMap<ChunkPos, Map<BlockPos, UUID>>();
        // Check every location before editing any machine. A missing last trough must
        // not leave the first collector changed while the batch waits for repair.
        var writes = new ArrayList<Runnable>();
        for (var entry : batch.collectors().entrySet()) {
            var pos = entry.getKey();
            if (!home.claim().contains(pos)) throw new IllegalStateException("Facility outside settlement home at " + pos);
            var plan = entry.getValue();
            var facility = StardewAnimalFacilities.resolve(level, pos);
            if (!facility.provider().toString().equals(plan.getString("Provider")))
                throw new Repair("Pending facility provider changed", pos, "machine");
            if (!facility.builtin()) {
                // Providers own their persistence and implement idempotent apply, including non-block storage.
                writes.add(() -> facility.access().apply(plan.getCompound("State").copy()));
                continue;
            }
            var machine = level.getBlockEntity(pos);
            var state = plan.getCompound("State");
            boolean compatible = state.contains("items", Tag.TAG_LIST)
                    ? machine instanceof AutoGrabberBlockEntity
                    : machine instanceof FeedTroughBlockEntity || machine instanceof AutoFeedTroughBlockEntity;
            if (!compatible) throw new Repair("Pending livestock equipment changed", pos, "machine");
            var receipt = plan.getUUID(RECEIPT);
            boolean applied = matches(machine.getPersistentData(), receipt);
            var current = facility.access().snapshot();
            String key = machine instanceof AutoGrabberBlockEntity ? "items" : "hay";
            if (!applied && plan.contains("Before", Tag.TAG_COMPOUND)
                    && !java.util.Objects.equals(current.get(key), state.get(key))
                    && !java.util.Objects.equals(current.get(key), plan.getCompound("Before").get(key)))
                throw new Repair("Livestock equipment contents changed", pos, "contents");
            if (state.contains(key)) current.put(key, state.get(key).copy());
            else current.remove(key);
            writes.add(() -> {
                if (!applied) {
                    facility.access().apply(current);
                    machine.getPersistentData().putUUID(RECEIPT, receipt);
                }
                // Mark even a replay dirty in case the previous chunk write failed.
                machine.setChanged();
            });
            expected.computeIfAbsent(new ChunkPos(pos), ignored -> new HashMap<>()).put(pos, receipt);
        }
        writes.forEach(Runnable::run);
        level.getChunkSource().save(true);
        // ChunkMap reports some write failures only in the log. Check once per affected chunk.
        expected.forEach((chunk, remaining) -> {
            var saved = level.getChunkSource().chunkMap.read(chunk).join().orElseThrow(
                    () -> new IllegalStateException("Missing saved livestock chunk " + chunk));
            for (var tag : saved.getList("block_entities", Tag.TAG_COMPOUND)) {
                var block = (CompoundTag) tag;
                var pos = new BlockPos(block.getInt("x"), block.getInt("y"), block.getInt("z"));
                var receipt = remaining.get(pos);
                if (receipt != null && matches(block.getCompound("NeoForgeData"), receipt)) remaining.remove(pos);
            }
            if (!remaining.isEmpty()) throw new IllegalStateException("Unsaved livestock equipment " + remaining.keySet());
        });
    }

    private static boolean matches(CompoundTag tag, UUID receipt) {
        return tag.hasUUID(RECEIPT) && receipt.equals(tag.getUUID(RECEIPT));
    }
}
