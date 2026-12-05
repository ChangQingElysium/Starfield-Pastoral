package com.stardew.craft.lostandfound;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.blockentity.TimedProductionBlockEntity;
import com.stardew.craft.communitycenter.state.CommunityCenterOwnership;
import com.stardew.craft.communitycenter.state.CommunityCenterSavedData;
import com.stardew.craft.communitycenter.state.FarmCinema;
import com.stardew.craft.communitycenter.state.FarmTownHistory;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.farm.FarmInstanceRegistry;
import com.stardew.craft.inventory.ChestStorage;
import com.stardew.craft.time.StardewTimeManager;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.BlockEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** One physical store serves multiple towns. Never infer ownership from a room scan. */
@EventBusSubscriber(modid = StardewCraft.MODID)
public final class MartReturns {
    private MartReturns() {}

    record Placement(UUID farm, String block, boolean shared) {}

    // Interior air above the shipped shop floor, excluding the door, walls and ceiling.
    public static boolean inside(BlockPos p) {
        return p.getX() >= 96 && p.getX() <= 122 && p.getZ() >= -42 && p.getZ() <= -18
                && p.getY() >= 45 && p.getY() < 50;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void placed(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)
                || player.serverLevel().dimension() != ModDimensions.STARDEW_VALLEY) return;
        var level = player.serverLevel();
        var snapshots = event instanceof BlockEvent.EntityMultiPlaceEvent multi
                ? multi.getReplacedBlockSnapshots() : List.of(event.getBlockSnapshot());
        for (var snapshot : snapshots) {
            BlockPos pos = snapshot.getPos();
            if (!inside(pos) || !snapshot.getReplacedBlock().canBeReplaced()) continue;
            var block = level.getBlockState(pos).getBlock();
            if (block.asItem() == net.minecraft.world.item.Items.AIR || snapshot.getReplacedBlock().is(block)) continue;
            var data = LostAndFoundData.get(level);
            data.mart.put(pos.immutable(), new Placement(CommunityCenterOwnership.progressKey(player.getUUID()),
                    BuiltInRegistries.BLOCK.getKey(block).toString(), false));
            data.setDirty();
        }
    }

    // Covers break, piston, explosion and replacement with an identical block later.
    public static void removed(ServerLevel level, BlockPos pos) {
        if (level.dimension() != ModDimensions.STARDEW_VALLEY || !level.getServer().isSameThread()) return;
        var data = LostAndFoundData.get(level);
        if (data.mart.remove(pos) != null) data.setDirty();
    }

    @SubscribeEvent
    public static void used(PlayerInteractEvent.RightClickBlock event) {
        var pos = event.getPos();
        if (!inside(pos) || !(event.getEntity() instanceof ServerPlayer player)
                || player.serverLevel().dimension() != ModDimensions.STARDEW_VALLEY) return;
        markShared(player, pos);
        var state = player.serverLevel().getBlockState(pos);
        if (state.getBlock() instanceof ChestBlock && state.getValue(ChestBlock.TYPE) != ChestType.SINGLE)
            markShared(player, pos.relative(ChestBlock.getConnectedDirection(state)));
    }

    private static void markShared(ServerPlayer player, BlockPos pos) {
        var data = LostAndFoundData.get(player.serverLevel());
        var placed = data.mart.get(pos);
        if (placed == null || placed.shared || placed.farm.equals(CommunityCenterOwnership.progressKey(player.getUUID()))) return;
        data.mart.put(pos.immutable(), new Placement(placed.farm, placed.block, true));
        data.setDirty();
    }

    static ListTag save(Map<BlockPos, Placement> entries) {
        var list = new ListTag();
        entries.forEach((pos, p) -> {
            var tag = new CompoundTag();
            tag.putLong("Pos", pos.asLong());
            tag.putUUID("Farm", p.farm);
            tag.putString("Block", p.block);
            tag.putBoolean("Shared", p.shared);
            list.add(tag);
        });
        return list;
    }

    static void load(Map<BlockPos, Placement> entries, ListTag list) {
        for (var raw : list) {
            var tag = (CompoundTag) raw;
            var pos = BlockPos.of(tag.getLong("Pos"));
            if (inside(pos) && tag.hasUUID("Farm"))
                entries.put(pos, new Placement(tag.getUUID("Farm"), tag.getString("Block"), tag.getBoolean("Shared")));
        }
    }

    public static void onNewDay(ServerLevel level) {
        if (level.dimension() != ModDimensions.STARDEW_VALLEY) return;
        var data = LostAndFoundData.get(level);
        if (data.mart.isEmpty()) return;
        var registry = FarmInstanceRegistry.get(level.getServer());
        var towns = CommunityCenterSavedData.get(level);
        int day = StardewTimeManager.get().getAbsoluteDay();
        // Remove upper objects before their supports. Removal can also invalidate companion blocks.
        var positions = new ArrayList<>(data.mart.keySet());
        positions.sort(java.util.Comparator.comparingInt((BlockPos pos) -> pos.getY()).reversed());
        for (var pos : positions) {
            var placed = data.mart.get(pos);
            if (placed == null || placed.shared) continue;
            var farm = registry.getFarmByInstanceId(placed.farm);
            UUID owner = farm == null ? placed.farm : registry.getRegistryKey(farm);
            if (owner == null || !placed.farm.equals(CommunityCenterOwnership.progressKey(owner))) continue;
            if (!FarmTownHistory.effective(towns, owner, FarmTownHistory.REOPENED)
                    && FarmCinema.site(towns, owner, day, false) != FarmCinema.Site.FORMER_STORE) continue;
            var state = level.getBlockState(pos);
            if (!placed.block.equals(BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString())) continue;
            // Opening either half exposes both inventories. Never auto-split a mixed or unmarked pair.
            if (state.getBlock() instanceof ChestBlock && state.getValue(ChestBlock.TYPE) != ChestType.SINGLE) {
                var partner = data.mart.get(pos.relative(ChestBlock.getConnectedDirection(state)));
                if (partner == null || partner.shared || !partner.farm.equals(placed.farm)) continue;
            }
            recover(level, owner, pos);
        }
    }

    // Normal removal already knows how to empty project machines, chests and their secondary slots.
    // Intercept only new item entities emitted at this exact block during that synchronous call.
    private record Removal(ServerLevel level, BlockPos pos, List<ItemStack> items) {}
    private static final ThreadLocal<Removal> collecting = new ThreadLocal<>();

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void collect(EntityJoinLevelEvent event) {
        if (!(event.getEntity() instanceof ItemEntity item) || event.loadedFromDisk()) return;
        var target = collecting.get();
        if (target == null || event.getLevel() != target.level || !item.blockPosition().equals(target.pos)) return;
        target.items.add(item.getItem().copy());
        event.setCanceled(true);
    }

    private static boolean supported(BlockEntity entity) {
        return entity instanceof ChestStorage || entity instanceof ChestBlockEntity
                || entity instanceof BarrelBlockEntity || entity instanceof TimedProductionBlockEntity;
    }

    private static boolean recover(ServerLevel level, UUID owner, BlockPos pos) {
        if (level.dimension() != ModDimensions.STARDEW_VALLEY || !inside(pos) || collecting.get() != null) return false;
        var state = level.getBlockState(pos);
        var entity = level.getBlockEntity(pos);
        if (entity instanceof ChestStorage chest && (chest.isInUse() || chest.isSharedStorage())) return false;
        if (entity instanceof BarrelBlockEntity && state.getValue(BarrelBlock.OPEN)) return false;
        if (entity instanceof ChestBlockEntity && ChestBlockEntity.getOpenCount(level, pos) > 0) return false;
        if (entity != null && !supported(entity)) return false;
        var items = new ArrayList<>(Block.getDrops(state, level, pos, entity));
        if (items.stream().noneMatch(stack -> stack.is(state.getBlock().asItem()))) return false;
        collecting.set(new Removal(level, pos, items));
        try {
            if (!level.removeBlock(pos, false)) return false;
        } finally {
            collecting.remove();
        }
        removed(level, pos);
        LostAndFoundService.queueForPlayer(level, owner, items, StardewTimeManager.get().getAbsoluteDay());
        return true;
    }

    public static int recoverLegacy(CommandSourceStack source, ServerPlayer recipient, BlockPos pos) {
        var level = source.getServer().getLevel(ModDimensions.STARDEW_VALLEY);
        if (level != null && inside(pos) && CommunityCenterOwnership.hasReopened(recipient)) {
            var record = LostAndFoundData.get(level).mart.get(pos);
            // An untracked bit of scenery is never an implicit donation to the requesting farm.
            var entity = level.getBlockEntity(pos);
            if ((record == null ? supported(entity) : record.farm.equals(CommunityCenterOwnership.progressKey(recipient.getUUID())))
                    && recover(level, recipient.getUUID(), pos)) {
                source.sendSuccess(() -> Component.translatable("stardewcraft.cc.returned", recipient.getName()), true);
                return 1;
            }
        }
        source.sendFailure(Component.translatable("stardewcraft.cc.return_failed"));
        return 0;
    }
}
