package com.stardew.craft.festival.desert;

import com.stardew.craft.item.ModItems;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemContainerContents;

/** Removes the currency while retaining the surrounding item, components, and slot numbers. */
public final class CalicoEggs {
    public static final String ID = "stardewcraft:calico_egg";

    private static final List<String> HELD_STACK_FIELDS = List.of(
        "input", "Input", "product", "Product", "produceStack", "bait", "hay", "Fertilizer", "Offering",
        "ShipmentItem", "StoredFood", "Fish", "Fish0", "Fish1", "Fish2", "Book", "RecordItem", "item");

    private CalicoEggs() {}

    public static int remove(ItemStack stack) {
        if (stack.isEmpty()) return 0;
        if (stack.is(ModItems.CALICO_EGG.get())) {
            int count = stack.getCount();
            stack.setCount(0);
            return count;
        }
        int removed = 0;
        var contents = stack.get(DataComponents.CONTAINER);
        if (contents != null && contents.getSlots() > 0) {
            var slots = contents.stream().toList();
            int count = remove(slots);
            if (count > 0) stack.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(slots));
            removed += count;
        }
        var bundle = stack.get(DataComponents.BUNDLE_CONTENTS);
        if (bundle != null && !bundle.isEmpty()) {
            var items = new ArrayList<>(bundle.itemCopyStream().toList());
            int count = remove(items);
            if (count > 0) {
                items.removeIf(ItemStack::isEmpty);
                stack.set(DataComponents.BUNDLE_CONTENTS, new BundleContents(items));
            }
            removed += count;
        }
        var block = stack.get(DataComponents.BLOCK_ENTITY_DATA);
        if (block != null) {
            var tag = block.copyTag();
            int count = removeStoredItems(tag);
            if (count > 0) stack.set(DataComponents.BLOCK_ENTITY_DATA, CustomData.of(tag));
            removed += count;
        }
        return removed;
    }

    public static int remove(List<ItemStack> stacks) {
        int count = 0;
        for (ItemStack stack : stacks) count += remove(stack);
        return count;
    }

    public static int remove(Container storage) {
        int count = 0;
        for (int i = 0; i < storage.getContainerSize(); i++) {
            var item = storage.getItem(i);
            int removed = remove(item);
            if (removed > 0) storage.setItem(i, item.isEmpty() ? ItemStack.EMPTY : item);
            count += removed;
        }
        return count;
    }

    /** Reads inventory fields only. Signs, recipe samples and filter configuration may also look like stacks. */
    public static int removeStoredItems(CompoundTag block) {
        int count = cleanList(block.getList("Items", Tag.TAG_COMPOUND));
        count += cleanList(block.getList("items", Tag.TAG_COMPOUND));
        var accounts = block.getList("ShippingAccounts", Tag.TAG_COMPOUND);
        for (int i = 0; i < accounts.size(); i++) {
            count += cleanList(accounts.getCompound(i).getList("Items", Tag.TAG_COMPOUND));
        }
        for (String key : HELD_STACK_FIELDS) {
            if (!block.contains(key, Tag.TAG_COMPOUND)) continue;
            var item = block.getCompound(key);
            if (isEgg(item)) {
                block.remove(key);
                count += storedCount(item);
            } else {
                count += removePackedContents(item);
            }
        }
        return count;
    }

    public static int removePackedContents(CompoundTag stack) {
        if (!stack.contains("components", Tag.TAG_COMPOUND)) return 0;
        var components = stack.getCompound("components");
        int removed = cleanList(components.getList("minecraft:container", Tag.TAG_COMPOUND));
        removed += cleanList(components.getList("minecraft:bundle_contents", Tag.TAG_COMPOUND));
        if (components.contains("minecraft:block_entity_data", Tag.TAG_COMPOUND)) {
            removed += removeStoredItems(components.getCompound("minecraft:block_entity_data"));
        }
        return removed;
    }

    private static int cleanList(ListTag slots) {
        int count = 0;
        for (int i = slots.size() - 1; i >= 0; i--) {
            var entry = slots.getCompound(i);
            var item = entry;
            if (entry.contains("Stack", Tag.TAG_COMPOUND)) item = entry.getCompound("Stack");
            else if (entry.contains("item", Tag.TAG_COMPOUND)) item = entry.getCompound("item");
            if (isEgg(item)) {
                slots.remove(i);
                count += storedCount(item);
            } else {
                count += removePackedContents(item);
            }
        }
        return count;
    }

    private static boolean isEgg(CompoundTag item) {
        return ID.equals(item.getString("id"));
    }

    private static int storedCount(CompoundTag item) {
        return item.contains("count", Tag.TAG_ANY_NUMERIC) ? Math.max(1, item.getInt("count")) : 1;
    }
}
