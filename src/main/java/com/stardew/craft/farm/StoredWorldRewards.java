package com.stardew.craft.farm;

import com.stardew.craft.item.ModItems;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import com.stardew.craft.port.net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import com.stardew.craft.port.net.minecraft.world.item.component.CustomData;

/** World items checked by the old mariner, Grandpa’s shrine and the Rarecrow Society, including nested stacks. */
final class StoredWorldRewards {
    static final String ITEM = "stardewcraft:statue_of_perfection";
    static final String PENDANT = "stardewcraft:mermaids_pendant";
    static final String RARECROW_PREFIX = "stardewcraft:scarecrow_";
    private int rarecrows;
    // Chunk boundaries do not coincide with the farm slot boundaries. Keep the source position.
    private Map<BlockPos, Integer> rarecrowLocations;
    private boolean pendant;
    private static final String FARM = "GrandpaShrineFarm";
    private final Set<UUID> farms = new HashSet<>();
    private boolean unmarked;

    static ItemStack reward(UUID farm) {
        var stack = ModItems.STATUE_OF_PERFECTION.toStack();
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putUUID(FARM, farm));
        return stack;
    }

    private void found(CompoundTag tag) {
        var origin = tag.contains("components") ? tag.getCompound("components").getCompound("minecraft:custom_data")
                : tag.contains("tag") ? tag.getCompound("tag") : tag.getCompound("RewardOrigin");
        if (origin.hasUUID(FARM)) farms.add(origin.getUUID(FARM));
        else unmarked = true;
    }

    boolean hasPendant() { return pendant; }

    int rarecrows() { return rarecrows; }

    Map<BlockPos, Integer> rarecrowLocations() {
        return rarecrowLocations == null ? Map.of() : rarecrowLocations;
    }

    void locateRarecrows(BlockPos pos, int variants) {
        if (variants == 0) return;
        if (rarecrowLocations == null) rarecrowLocations = new HashMap<>();
        rarecrowLocations.put(pos, variants);
    }

    private void recordRarecrow(String id) {
        if (id.length() == RARECROW_PREFIX.length() + 1 && id.startsWith(RARECROW_PREFIX)) {
            int variant = id.charAt(RARECROW_PREFIX.length()) - '1';
            if (variant >= 0 && variant < 8) rarecrows |= 1 << variant;
        }
    }

    boolean any() { return rarecrows != 0 || pendant || unmarked || !farms.isEmpty(); }

    // A global pendant query has no farm restriction. Statues keep their issuing farm.
    boolean matches(@Nullable UUID farm, @Nullable UUID legacyFarm) {
        if (farm == null) return pendant;
        return farms.contains(farm) || (unmarked && (legacyFarm == null || legacyFarm.equals(farm)));
    }

    void stacks(@Nullable Tag tag) {
        if (tag instanceof ListTag list) {
            for (var entry : list) stacks(entry);
        } else if (tag instanceof CompoundTag entry) {
            if (entry.getInt("count") > 0 || entry.getInt("Count") > 0) {
                String id = entry.getString("id");
                if (ITEM.equals(id)) found(entry);
                else if (PENDANT.equals(id)) pendant = true;
                else recordRarecrow(id);
            }
            for (String key : entry.getAllKeys()) {
                var value = entry.get(key);
                if (value instanceof CompoundTag || value instanceof ListTag) stacks(value);
            }
        }
    }

    void blockEntity(CompoundTag tag, String blockId) {
        int previous = rarecrows;
        rarecrows = 0;
        if (ITEM.equals(blockId)) found(tag);
        else recordRarecrow(blockId);
        stacks(tag);
        locateRarecrows(new BlockPos(tag.getInt("x"), tag.getInt("y"), tag.getInt("z")), rarecrows);
        rarecrows |= previous;
    }

    static StoredWorldRewards chunk(CompoundTag chunk) {
        var result = new StoredWorldRewards();
        for (var entry : chunk.getList("block_entities", Tag.TAG_COMPOUND)) {
            var be = (CompoundTag) entry;
            String type = be.getString("id");
            String block = "stardewcraft:scarecrow".equals(type) || "stardewcraft:daily_statue".equals(type)
                    ? blockName(chunk, be) : "";
            result.blockEntity(be, block);
        }
        return result;
    }

    // Both daily statues use the same block entity. A palette name alone can also be stale.
    private static String blockName(CompoundTag chunk, CompoundTag be) {
        int y = be.getInt("y");
        for (var entry : chunk.getList("sections", Tag.TAG_COMPOUND)) {
            var section = (CompoundTag) entry;
            if (section.getInt("Y") != (y >> 4)) continue;
            var states = section.getCompound("block_states");
            var palette = states.getList("palette", Tag.TAG_COMPOUND);
            int index = 0;
            if (palette.size() > 1) {
                int bits = Math.max(4, Mth.ceillog2(palette.size()));
                int perLong = Long.SIZE / bits;
                int cell = ((y & 15) << 8) | ((be.getInt("z") & 15) << 4) | (be.getInt("x") & 15);
                var data = states.getLongArray("data");
                index = (int)(data[cell / perLong] >>> ((cell % perLong) * bits)) & ((1 << bits) - 1);
            }
            return palette.getCompound(index).getString("Name");
        }
        return "";
    }
}
