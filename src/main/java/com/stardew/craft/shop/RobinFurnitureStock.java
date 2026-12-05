package com.stardew.craft.shop;

import com.stardew.craft.port.PortItemData;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.stardew.craft.time.StardewTimeManager;
import com.stardew.craft.util.StardewDeterministicRandom;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;

/** Carpenter's weekday and daily random offers, shared by visitors to the same save. */
public final class RobinFurnitureStock extends SimpleJsonResourceReloadListener {
    private static final Gson GSON = new Gson();
    private static final ResourceLocation ROBIN = new ResourceLocation("stardewcraft","robin");
    private record Source(int source,int price,String item,String sourceItem,Integer sourceStyle,Integer fixedWeekday,Integer sourceColor,Integer purchaseStack,Integer sourceModel,Integer salePrice,Integer sourceStack,Integer sourceFinish) {}
    private record Slot(int min,int max,Integer weekday,Double chance) {}
    private record Rotation(List<Slot> slots,List<Source> pool) {}
    private static Rotation rotation = new Rotation(List.of(),List.of());

    public RobinFurnitureStock() {
        super(GSON,"furniture_stock");
    }

    @Override protected void apply(Map<ResourceLocation,JsonElement> files,ResourceManager resources,ProfilerFiller profiler) {
        var definition = files.get(ROBIN);
        rotation = definition==null ? new Rotation(List.of(),List.of()) : GSON.fromJson(definition,Rotation.class);
    }

    /** The item mapping for a source furniture ID is independent of today's shop rotation. */
    public static net.minecraft.world.item.ItemStack furnitureItem(int source) {
        for (var row : rotation.pool) {
            if (row.source != source || row.item == null) continue;
            var id = new ResourceLocation(row.sourceItem != null ? row.sourceItem : row.item);
            var item = BuiltInRegistries.ITEM.getOptional(id);
            if (item.isEmpty()) return net.minecraft.world.item.ItemStack.EMPTY;
            var stack = row.sourceStyle == null ? new net.minecraft.world.item.ItemStack(item.get())
                    : com.stardew.craft.block.decor.FurnitureStyle.stack(item.get(), row.sourceStyle);
            if (row.sourceColor != null) com.stardew.craft.item.UpholsteredSeatItem.sofaWithColor(stack, row.sourceColor);
            if (row.sourceFinish != null) PortItemData.set(stack, com.stardew.craft.port.net.minecraft.core.component.DataComponents.BLOCK_STATE,
                    com.stardew.craft.port.net.minecraft.world.item.component.BlockItemStateProperties.EMPTY.with(
                            com.stardew.craft.block.utility.UpholsteredChairBlock.UPHOLSTERY, row.sourceFinish));
            if (row.sourceModel != null) PortItemData.set(stack, com.stardew.craft.port.net.minecraft.core.component.DataComponents.CUSTOM_MODEL_DATA,
                    new com.stardew.craft.port.net.minecraft.world.item.component.CustomModelData(row.sourceModel));
            if (row.sourceStack != null) stack.setCount(row.sourceStack);
            return stack;
        }
        return net.minecraft.world.item.ItemStack.EMPTY;
    }

    static void addOffers(ServerPlayer player,List<ShopItemEntry> stock) {
        var clock = StardewTimeManager.get();
        addOffers(player.server.overworld().getSeed(),clock.getAbsoluteDay(),Math.floorMod(clock.getCurrentDay()-1,7),stock);
    }

    static void addOffers(long seed,int day,int weekday,List<ShopItemEntry> stock) {
        var random = StardewDeterministicRandom.createFromDoubles(day,seed/2L,0,0,0);
        Set<String> listed = new HashSet<>();
        for (var entry : stock) listed.add(entry.itemId());
        Set<Integer> selected = new HashSet<>();
        for (var slot : rotation.slots) {
            if (slot.weekday!=null && slot.weekday!=weekday || slot.chance!=null && random.nextDouble()>=slot.chance) continue;
            var candidates = rotation.pool.stream().filter(row -> row.source>=slot.min && row.source<=slot.max
                    && (row.fixedWeekday==null || row.fixedWeekday!=weekday) && !selected.contains(row.source)
                    && !listed.contains(row.item)).toList();
            if (candidates.isEmpty()) continue;
            var chosen = candidates.get(random.nextInt(candidates.size()));
            selected.add(chosen.source);
            // Keep the original pool's odds when a selected design has no playable counterpart.
            if (chosen.item==null || !BuiltInRegistries.ITEM.containsKey(new ResourceLocation(chosen.item))) continue;
            listed.add(chosen.item);
            var item = BuiltInRegistries.ITEM.get(new ResourceLocation(chosen.item));
            int units = chosen.purchaseStack != null ? chosen.purchaseStack : com.stardew.craft.item.UpholsteredSeatItem.unitsPerPurchase(item);
            int price = chosen.salePrice != null ? chosen.salePrice : chosen.price;
            stock.add(new ShopItemEntry(chosen.item,"","",price,Integer.MAX_VALUE,null,0,Set.of(),1,0,null,-1,0,units));
        }
    }
}
