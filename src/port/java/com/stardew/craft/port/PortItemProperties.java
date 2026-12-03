package com.stardew.craft.port;

import com.stardew.craft.port.net.minecraft.core.component.DataComponentType;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Native 1.20 stacks need the named furniture state and clothing dye written into their item tag. */
public final class PortItemProperties extends Item.Properties {
    private static final String REMOVED = "stardewcraft:RemovedDefaults";
    private static final Map<Item, PortItemProperties> ITEMS = Collections.synchronizedMap(new IdentityHashMap<>());
    private final Map<DataComponentType<?>, Consumer<ItemStack>> defaults = new IdentityHashMap<>();

    @Override public PortItemProperties stacksTo(int size) {
        super.stacksTo(size);
        return this;
    }

    public <T> PortItemProperties component(DataComponentType<T> type, T value) {
        defaults.put(type, stack -> type.portWrite(stack, value));
        return this;
    }

    public static void register(Item item, Item.Properties properties) {
        if (properties instanceof PortItemProperties port && !port.defaults.isEmpty()) ITEMS.put(item, port);
    }

    public static boolean has(Item item, DataComponentType<?> type) {
        var properties = ITEMS.get(item);
        return properties != null && properties.defaults.containsKey(type);
    }

    public static void apply(ItemStack stack) {
        var properties = ITEMS.get(stack.getItem());
        if (properties == null) return;
        var removed = stack.getTagElement(REMOVED);
        properties.defaults.forEach((type, write) -> {
            if ((removed == null || !removed.getBoolean(type.portName())) && type.portRead(stack) == null) write.accept(stack);
        });
    }

    public static void removed(ItemStack stack, DataComponentType<?> type, boolean removed) {
        if (!has(stack.getItem(), type)) return;
        if (removed) stack.getOrCreateTagElement(REMOVED).putBoolean(type.portName(), true);
        else PortItemNbt.removeChild(stack, REMOVED, type.portName());
    }
}
