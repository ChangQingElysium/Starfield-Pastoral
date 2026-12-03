package com.stardew.craft.farm;

import com.stardew.craft.item.ModItems;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import com.stardew.craft.port.net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import com.stardew.craft.port.net.minecraft.world.item.component.CustomData;

/** World items checked by the old mariner and Grandpa’s shrine, including nested stacks. */
final class StoredWorldRewards {
    static final String ITEM = "stardewcraft:statue_of_perfection";
    static final String PENDANT = "stardewcraft:mermaids_pendant";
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

    boolean any() { return pendant || unmarked || !farms.isEmpty(); }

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
            }
            for (String key : entry.getAllKeys()) {
                var value = entry.get(key);
                if (value instanceof CompoundTag || value instanceof ListTag) stacks(value);
            }
        }
    }

    void blockEntity(CompoundTag tag, boolean placedStatue) {
        if (placedStatue) found(tag);
        stacks(tag);
    }

    static StoredWorldRewards chunk(CompoundTag chunk) {
        var result = new StoredWorldRewards();
        for (var entry : chunk.getList("block_entities", Tag.TAG_COMPOUND)) {
            var be = (CompoundTag) entry;
            result.blockEntity(be, "stardewcraft:daily_statue".equals(be.getString("id")) && isPerfectionBlock(chunk, be));
        }
        return result;
    }

    // Both daily statues use the same block entity. A palette name alone can also be stale.
    private static boolean isPerfectionBlock(CompoundTag chunk, CompoundTag be) {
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
            return ITEM.equals(palette.getCompound(index).getString("Name"));
        }
        return false;
    }
}
