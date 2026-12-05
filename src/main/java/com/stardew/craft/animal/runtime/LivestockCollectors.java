package com.stardew.craft.animal.runtime;

import com.stardew.craft.building.runtime.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import java.util.*;

/** Computes complete post-collection inventories without mutating a block before the day journal is saved. */
public final class LivestockCollectors {
    private LivestockCollectors() {}
    private record Box(BlockPos pos, com.stardew.craft.api.v1.agriculture.StardewAnimalFacilities.Resolved facility, CompoundTag state, List<ItemStack> slots) {
        boolean insert(ItemStack product) {
            if (product.isEmpty()) return false;
            // Chest.addItem fills matching stacks before taking a free slot. Stage the
            // whole yield so a failed double harvest can try another box intact.
            int remaining = product.getCount();
            var changes = new LinkedHashMap<Integer, ItemStack>();
            for (int pass = 0; pass < 2; pass++) {
                for (int i = 0; i < slots.size(); i++) {
                    var slot = slots.get(i);
                    if (slot.isEmpty() != (pass == 1)) continue;
                    if (!slot.isEmpty() && !ItemStack.isSameItemSameComponents(slot, product)) continue;
                    if (!facility.access().canInsert(i, product)) continue;
                    int limit = Math.min(product.getMaxStackSize(), facility.access().slotLimit(i, product));
                    if (limit <= slot.getCount()) continue;
                    int added = Math.min(remaining, limit - slot.getCount());
                    changes.put(i, product.copyWithCount(slot.getCount() + added));
                    remaining -= added;
                    if (remaining == 0) {
                        changes.forEach(slots::set);
                        return true;
                    }
                }
            }
            return false;
        }
    }
    public static Map<BlockPos,CompoundTag> collect(ServerLevel level, BuildingRecord home, List<LivestockRecord> animals, List<LivestockWorldData.Product> eggs) {
        var boxes=new ArrayList<Box>(); var bounds=LivestockHomes.bounds(home);
        for(var pos:BlockPos.betweenClosed(bounds.min(),bounds.maxInclusive())) {
            var facility=com.stardew.craft.api.v1.agriculture.StardewAnimalFacilities.resolve(level,pos);
            if(facility.access().units(com.stardew.craft.api.v1.agriculture.StardewAnimalFacilities.Role.COLLECTOR)<=0)continue;
            var slots=new ArrayList<ItemStack>();facility.access().inventory().forEach(stack->slots.add(stack.copy()));
            boxes.add(new Box(pos.immutable(),facility,facility.access().snapshot().copy(),slots));
        }
        if(boxes.isEmpty()) return Map.of(); var changed=new HashSet<BlockPos>();
        eggs.removeIf(egg -> {
            for(var box:boxes) if(box.insert(LivestockProductEntity.stack(egg,level))) {changed.add(box.pos);return true;}
            return false;
        });
        for(int i=0;i<animals.size();i++) {
            var animal=animals.get(i);
            if(animal.baby() || animal.produce().isEmpty() || animal.species().harvest()==LivestockSpecies.Harvest.DROP || animal.species().harvest()==LivestockSpecies.Harvest.DIG
                    || animal.location()!=null && animal.location().outside()) continue;
            for(var box:boxes) if(box.insert(LivestockProducts.held(level,animal))) {
                changed.add(box.pos);animals.set(i,LivestockStats.stage(animal,LivestockProducts.held(level,animal)).produce(""));break;
            }
        }
        var result=new LinkedHashMap<BlockPos,CompoundTag>();
        for(var box:boxes) if(changed.contains(box.pos)) {
            result.put(box.pos,box.facility.plan(box.facility.access().withInventory(box.state.copy(),box.slots)));
        }
        return result;
    }
}
