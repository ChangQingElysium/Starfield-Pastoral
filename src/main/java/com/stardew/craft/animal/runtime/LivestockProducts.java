package com.stardew.craft.animal.runtime;

import com.stardew.craft.port.PortItemStacks;
import com.stardew.craft.building.runtime.*;
import com.stardew.craft.animal.service.AnimalToolHarvestService;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.item.quality.QualityHelper;
import com.stardew.craft.player.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import java.util.List;
import java.util.Random;

public final class LivestockProducts {
    private LivestockProducts() {}
    public static ItemStack stack(String item, int count, int sourceQuality) {
        var result = new ItemStack(BuiltInRegistries.ITEM.get(new ResourceLocation(item.contains(":") ? item : "stardewcraft:" + item)), count);
        // The gameplay reducer keeps SDV's 4; this mod's item model/price helpers use 3 for iridium.
        QualityHelper.setQuality(result, sourceQuality == 4 ? QualityHelper.IRIDIUM : sourceQuality);
        return result;
    }
    public static boolean fits(ServerPlayer player, ItemStack stack) {
        return !deliveryPlan(player, stack).isEmpty();
    }

    /** Locked slots and partial merges must never consume a floor or tool receipt. */
    private static java.util.Map<Integer, Integer> deliveryPlan(ServerPlayer player, ItemStack stack) {
        var inventory = player.getInventory();
        return deliveryPlan(com.stardew.craft.inventory.FarmBackpack.availableItems(inventory), inventory.getMaxStackSize(), stack);
    }

    /** Reserve only whole stacks in a private copy, using the same slot order as actual delivery. */
    static boolean reserve(List<ItemStack> slots, int limit, ItemStack stack) {
        var additions = deliveryPlan(slots, limit, stack);
        additions.forEach((index, amount) -> {
            var slot = slots.get(index);
            slots.set(index, stack.copyWithCount(slot.getCount() + amount));
        });
        return !additions.isEmpty();
    }

    private static java.util.Map<Integer, Integer> deliveryPlan(List<ItemStack> slots, int maxSize, ItemStack stack) {
        if (stack.isEmpty()) return java.util.Map.of();
        int limit = Math.min(maxSize, stack.getMaxStackSize());
        int remaining = stack.getCount();
        var additions = new java.util.LinkedHashMap<Integer, Integer>();
        for (boolean empty : new boolean[]{false, true}) {
            for (int i = 0; i < slots.size() && remaining > 0; i++) {
                var slot = slots.get(i);
                if (slot.isEmpty() != empty || !empty && !ItemStack.isSameItemSameTags(slot, stack)) continue;
                int amount = Math.min(remaining, limit - slot.getCount());
                if (amount <= 0) continue;
                additions.put(i, amount);
                remaining -= amount;
            }
        }
        return remaining == 0 ? additions : java.util.Map.of();
    }

    static boolean deliver(ServerPlayer player, ItemStack stack) {
        var additions = deliveryPlan(player, stack);
        if (additions.isEmpty()) return false;
        var inventory = player.getInventory();
        additions.forEach((index, amount) -> {
            var slot = inventory.getItem(index);
            if (slot.isEmpty()) inventory.setItem(index, stack.copyWithCount(amount));
            else slot.grow(amount);
            inventory.getItem(index).setPopTime(5);
        });
        inventory.setChanged();
        return true;
    }
    /** Matches this mod's per-player luck roll for the settlement date, including offline farm members. */
    public static double dailyLuck(MinecraftServer server, BuildingRecord home, int absoluteDay) {
        var farm = LivestockOutdoors.farm(server, home); if (farm == null) return 0;
        int dateKey = absoluteDay - 1 + 112; double sum = 0;
        for (var id : farm.getAllFarmers()) {
            var data = PlayerDataManager.getPlayerData(id);
            if (data.getDailyLuckDateKey() == dateKey) sum += data.getDailyLuck();
            else sum += (new Random(id.getMostSignificantBits() ^ id.getLeastSignificantBits() ^ (long)dateKey * 0x9E3779B97F4A7C15L).nextInt(201) - 100) / 1000.0;
        }
        return sum / farm.getFarmerCount();
    }
    public static ItemStack held(ServerLevel level,LivestockRecord animal){
        var saved=animal.extra().getCompound("HeldProduce");
        var stack=saved.isEmpty()?stack(animal.produce(),1,animal.care().quality()):PortItemStacks.parseOptional(level.registryAccess(),saved);
        if(animal.cracker())stack.setCount(Math.multiplyExact(stack.getCount(),2));return stack;
    }
    public static boolean interact(ServerPlayer player, net.minecraft.world.entity.PathfinderMob entity) {
        var held = player.getMainHandItem();
        if (held.isEmpty()) return false;
        boolean milk = held.is(ModItems.MILK_PAIL.get()), shear = held.is(ModItems.SHEARS.get()), cracker = held.is(ModItems.GOLDEN_ANIMAL_CRACKER.get());

        var server = player.serverLevel().getServer(); LivestockService.recover(server);
        var data = LivestockWorldData.get(server); var animal = data.find(entity.getUUID());
        var definition=animal==null?null:animal.species().definition();
        boolean tool=definition!=null&&definition.harvestTool()!=null&&held.is(BuiltInRegistries.ITEM.get(definition.harvestTool()));
        if(!milk&&!shear&&!cracker&&!tool)return false;
        var buildings = BuildingWorldData.get(server);
        var home = animal == null ? null : buildings.find(animal.home());
        if (animal == null || !animal.livesIn(home) || LivestockHomes.suspended(buildings, home) || !BuildingService.canManage(player, home)) { LivestockService.message(player, "permission"); return true; }
        if (data.pendingHome(home.id())) {
            player.displayClientMessage(net.minecraft.network.chat.Component.translatable(
                    "stardewcraft.animal.interact.catching_up"), true);
            return true;
        }
        if (cracker) {
            if (animal.cracker() || definition==null || !definition.canEatGoldenCrackers()) { LivestockService.message(player, "cracker_unavailable"); return true; }
            data.put(animal.cracker(true)); held.shrink(1); return true;
        }
        if (!tool) {
            LivestockService.message(player, "wrong_tool");
            return true;
        }
        if (!AnimalToolHarvestService.payToolCost(player)) return true;
        if (animal.baby() || animal.produce().isEmpty()) {
            LivestockService.message(player, animal.baby() ? "too_young" : "no_produce");
            return true;
        }
        var product = held(player.serverLevel(), animal);
        if (product.isEmpty()) {
            LivestockService.message(player, "no_produce");
            return true;
        }
        if (data.pickups.harvest(player, data, animal, product)) {
            LivestockProjection.refresh(entity, data.find(animal.id()));
            if ((milk || shear) && entity instanceof LivestockEntity resident) resident.reactToHarvest();
            if (milk || shear) entity.playSound(milk ? net.minecraft.sounds.SoundEvents.COW_MILK
                    : net.minecraft.sounds.SoundEvents.SHEEP_SHEAR, 1, 1);
        }
        return true;
    }
}
