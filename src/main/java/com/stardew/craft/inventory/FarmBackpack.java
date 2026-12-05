package com.stardew.craft.inventory;

import com.stardew.craft.port.PortItemStacks;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.utility.WoodenChestBlock;
import com.stardew.craft.blockentity.WoodenChestBlockEntity;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.farm.FarmDailyProcessHelper;
import com.stardew.craft.interior.CrossDimensionTeleporter;
import com.stardew.craft.network.payload.StarterChestHintPayload;
import com.stardew.craft.player.PlayerDataManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.player.Inventory;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.PlayerTickEvent;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = "stardewcraft")
public final class FarmBackpack {
    private static final String OVERFLOW = "StardewBackpackOverflow";
    private static final String OWNER = "StardewStarterChestOwner";
    private static final String PENDING = "StardewStarterChestPending";
    private FarmBackpack() {}

    public static int capacity(Player player) {
        if (player == null || !player.level().dimension().location().getNamespace().equals("stardewcraft")) return 36;
        int tier = player instanceof ServerPlayer server ? PlayerDataManager.getPlayerData(server).getBackpackTier()
                : player.level().isClientSide ? com.stardew.craft.client.ClientPlayerDataCache.backpackTier : 3;
        return 9 * (1 + tier);
    }

    public static List<ItemStack> availableItems(Inventory inventory) {
        return inventory.items.subList(0, capacity(inventory.player));
    }

    public static boolean locked(Player player, int index) {
        return index >= 9 && index < 36 && index >= capacity(player);
    }

    public static boolean deliverStarter(ServerPlayer player, ItemStack[] gifts, boolean direct) {
        var chest = destination(player, gifts.length);
        if (chest == null) {
            player.getPersistentData().putInt(PENDING, direct ? 2 : 1);
            return false;
        }
        for (var gift : gifts) {
            if (direct) {
                var inv = player.getInventory();
                while (!gift.isEmpty()) {
                    int slot = inv.getSlotWithRemainingSpace(gift);
                    if (slot < 0) slot = inv.getFreeSlot();
                    if (slot < 0 || !inv.add(slot,gift)) break;
                }
            }
            if (!gift.isEmpty()) deposit(chest, gift);
        }
        player.getPersistentData().remove(PENDING);
        storeOverflow(player);
        PacketDistributor.sendToPlayer(player, new StarterChestHintPayload(chest.getBlockPos(), true));
        return true;
    }

    public static void storeOverflow(ServerPlayer player) {
        Inventory inv = player.getInventory();
        CompoundTag persistent = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        ListTag waiting = persistent.getList(OVERFLOW, Tag.TAG_COMPOUND);
        int capacity = capacity(player);
        for (int slot = capacity; slot < 36; slot++) {
            ItemStack stack = inv.getItem(slot);
            if (stack.isEmpty()) continue;
            CompoundTag entry = new CompoundTag();
            entry.putInt("Slot", slot);
            entry.put("Stack", stack.save(new CompoundTag()));
            waiting.add(entry);
            inv.setItem(slot, ItemStack.EMPTY);
        }
        if (waiting.isEmpty()) return;
        persistent.put(OVERFLOW, waiting);
        player.getPersistentData().put(Player.PERSISTED_NBT_TAG, persistent);

        // A farm may be assigned after dimension entry. Keep undelivered stacks across
        // upgrades, disconnects and respawns until an owned chest can receive them.
        WoodenChestBlockEntity chest = destination(player, 1);
        for (int i = 0; i < waiting.size();) {
            CompoundTag entry = waiting.getCompound(i);
            var parsed = PortItemStacks.parse(player.level().registryAccess(), entry.getCompound("Stack"));
            if (parsed.isEmpty()) { i++; continue; }
            ItemStack stack = parsed.get();
            if (chest != null && emptySlots(chest) == 0) chest = destination(player, 1);
            if (chest == null) {
                // Leaving before farm assignment restores the original slot when it is free.
                int slot = entry.getInt("Slot");
                if (player.level().dimension().location().getNamespace().equals("stardewcraft")
                        || slot < 9 || slot >= 36 || !inv.getItem(slot).isEmpty()) { i++; continue; }
                inv.setItem(slot, stack);
            } else {
                deposit(chest, stack);
                if (!stack.isEmpty()) {
                    entry.put("Stack", stack.save(new CompoundTag()));
                    i++;
                    continue;
                }
            }
            waiting.remove(i);
        }
        if (waiting.isEmpty()) persistent.remove(OVERFLOW);
        inv.setChanged();
    }

    private static void deposit(WoodenChestBlockEntity chest, ItemStack source) {
        for (int i = 0; i < chest.getContainerSize() && !source.isEmpty(); i++) {
            if (chest.getItem(i).isEmpty()) chest.setItem(i, source.split(source.getMaxStackSize()));
        }
    }

    private static int emptySlots(WoodenChestBlockEntity chest) {
        int free = 0;
        for (int i = 0; i < chest.getContainerSize(); i++) if (chest.getItem(i).isEmpty()) free++;
        return free;
    }

    private static boolean owned(WoodenChestBlockEntity chest, ServerPlayer player) {
        var tag = chest.getPersistentData();
        return tag.hasUUID(OWNER) && tag.getUUID(OWNER).equals(player.getUUID());
    }

    /** Read only the personal chests used by overflow delivery. Never create a chest for a lookup. */
    public static List<WoodenChestBlockEntity> storageChests(ServerPlayer player, BlockPos farmSpawn) {
        var level = player.server.getLevel(ModDimensions.STARDEW_VALLEY);
        if (level == null) return List.of();
        var origin = farmSpawn.south();
        var chests = new java.util.LinkedHashSet<WoodenChestBlockEntity>();
        var primary = PlayerDataManager.getPlayerData(player).getStarterChest();
        if (primary != null && primary.distSqr(origin) <= 128
                && level.getBlockEntity(primary) instanceof WoodenChestBlockEntity chest && owned(chest, player))
            chests.add(chest);
        for (var pos : BlockPos.withinManhattan(origin, 5, 1, 5))
            if (level.getBlockEntity(pos) instanceof WoodenChestBlockEntity chest && owned(chest, player))
                chests.add(chest);
        return List.copyOf(chests);
    }

    private static WoodenChestBlockEntity destination(ServerPlayer player, int required) {
        ServerLevel level = player.server.getLevel(ModDimensions.STARDEW_VALLEY);
        var farm = FarmDailyProcessHelper.getPlayerFarm(player.getUUID());
        if (level == null || farm == null) return null;
        var data = PlayerDataManager.getPlayerData(player);
        var origin = farm.getSpawnPoint().south();
        var primary = data.getStarterChest();
        boolean hasPrimary = primary != null && primary.distSqr(origin) <= 128
                && level.getBlockEntity(primary) instanceof WoodenChestBlockEntity existing && owned(existing, player);
        if (hasPrimary && level.getBlockEntity(primary) instanceof WoodenChestBlockEntity chest
                && emptySlots(chest) >= required) return chest;
        BlockPos vacant = null;
        for (var pos : BlockPos.withinManhattan(origin, 5, 1, 5)) {
            if (level.getBlockEntity(pos) instanceof WoodenChestBlockEntity chest && owned(chest, player)
                    && emptySlots(chest) >= required) return chest;
            if (vacant == null && level.isEmptyBlock(pos) && level.isEmptyBlock(pos.above())
                    && !pos.equals(farm.getSpawnPoint()) && level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP)) {
                vacant = pos.immutable();
            }
        }
        if (vacant == null || !level.setBlockAndUpdate(vacant, ModBlocks.WOODEN_CHEST.get().defaultBlockState()
                .setValue(WoodenChestBlock.FACING, Direction.NORTH))
                || !(level.getBlockEntity(vacant) instanceof WoodenChestBlockEntity chest)) return null;
        chest.getPersistentData().putUUID(OWNER, player.getUUID());
        chest.setChanged();
        if (!hasPrimary) data.setStarterChest(vacant);
        return chest;
    }

    @SubscribeEvent public static void entered(net.minecraftforge.event.entity.player.PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) storeOverflow(player);
    }

    @SubscribeEvent public static void login(net.minecraftforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) storeOverflow(player);
    }

    @SubscribeEvent public static void reconcile(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % 20 != 0
                || !player.level().dimension().location().getNamespace().equals("stardewcraft")) return;
        if (player.getPersistentData().contains(PENDING)) {
            CrossDimensionTeleporter.giveStarterToolsIfNeeded(player, player.getPersistentData().getInt(PENDING) == 2);
        } else storeOverflow(player);
    }
}
