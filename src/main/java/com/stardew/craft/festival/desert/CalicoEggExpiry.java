package com.stardew.craft.festival.desert;

import com.mojang.serialization.Codec;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.auction.AuctionWorldData;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.festival.FestivalDefinition;
import com.stardew.craft.festival.FestivalRegistry;
import com.stardew.craft.festival.FestivalService;
import com.stardew.craft.festival.FestivalSessionState;
import com.stardew.craft.festival.FestivalWorldData;
import com.stardew.craft.inventory.JunimoChestData;
import com.stardew.craft.lostandfound.LostAndFoundData;
import com.stardew.craft.player.PassOutRecoveryData;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.shop.ShopPendingPickupData;
import com.stardew.craft.specialorder.SpecialOrderWorldData;
import com.stardew.craft.time.StardewTimeManager;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.InventoryCarrier;
import net.minecraft.world.entity.vehicle.ContainerEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

@EventBusSubscriber(modid = StardewCraft.MODID)
public final class CalicoEggExpiry extends SavedData {
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
        DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, StardewCraft.MODID);
    private static final DeferredHolder<AttachmentType<?>, AttachmentType<Integer>> CLEANED =
        ATTACHMENTS.register("calico_eggs_expired_through", () -> AttachmentType.builder(() -> 0)
            .serialize(Codec.INT).copyOnDeath().build());
    private static final Set<LevelChunk> LOADED = Collections.newSetFromMap(new WeakHashMap<>());
    private int lastFestivalEnd;

    private static final Factory<CalicoEggExpiry> FACTORY = new Factory<>(CalicoEggExpiry::new, (tag, provider) -> {
        var state = new CalicoEggExpiry();
        state.lastFestivalEnd = tag.getInt("LastFestivalEnd");
        return state;
    });

    private static CalicoEggExpiry get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, "stardew_desert_festival_expiry");
    }

    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider provider) {
        tag.putInt("LastFestivalEnd", lastFestivalEnd);
        return tag;
    }

    @SubscribeEvent public static void resumeSavedVisit(ServerStartedEvent event) {
        var venue = event.getServer().getLevel(ModDimensions.STARDEW_VALLEY);
        if (venue == null) return;
        String id = DesertFestivalService.FESTIVAL_ID;
        var definition = FestivalRegistry.get(id).orElse(null);
        var lastVisit = FestivalWorldData.get(venue).getSession(id).orElse(null);
        closeVenue(venue, definition, lastVisit);
    }

    static void closeVenue(ServerLevel venue, FestivalDefinition festival, FestivalSessionState visit) {
        var time = StardewTimeManager.get();
        if (visit == null || festival == null || FestivalService.isDebugPassiveFestival(festival.id())
            || !festival.isDate(visit.season(), visit.day())) return;
        int cutoff = (visit.year() - 1) * 112 + festival.season() * 28 + festival.endDay();
        if (time.getAbsoluteDay() <= cutoff) return;
        var server = venue.getServer();
        var state = get(server);
        if (state.lastFestivalEnd >= cutoff) return;
        for (var chunk : List.copyOf(LOADED)) {
            if (chunk.getLevel().getServer() == server) cleanChunk(chunk, cutoff);
        }
        for (var level : server.getAllLevels()) {
            var holders = new ArrayList<Entity>();
            for (var entity : level.getAllEntities()) {
                if (!(entity instanceof ServerPlayer) && hasStoredItems(entity)) holders.add(entity);
            }
            for (var entity : holders) cleanEntity(entity, cutoff, true);
        }
        JunimoChestData.get(server).removeCalicoEggs();
        LostAndFoundData.get(venue).removeCalicoEggs();
        ShopPendingPickupData.get(server).removeCalicoEggs();
        AuctionWorldData.get().expireCalicoEggs();
        SpecialOrderWorldData.removeFestivalItems(venue);
        PassOutRecoveryData.get(server).removeCalicoEggs();
        for (var data : PlayerDataManager.get().getAllPlayerData().values()) data.expireDesertFestival(cutoff);
        for (var player : server.getPlayerList().getPlayers()) cleanPlayer(player, cutoff);
        state.lastFestivalEnd = cutoff;
        state.setDirty();
    }

    public static boolean snapshotExpired(ServerLevel level, int year, int season, int day) {
        int cutoff = get(level.getServer()).lastFestivalEnd;
        return cutoff > 0 && year > 0 && (year - 1) * 112 + season * 28 + day <= cutoff;
    }

    public static void onLogin(ServerPlayer player) {
        cleanPlayer(player, get(player.server).lastFestivalEnd);
    }

    private static void cleanPlayer(ServerPlayer player, int cutoff) {
        if (cutoff <= 0 || player.getData(CLEANED) >= cutoff) return;
        DesertFestivalService.clearEggs(player);
        player.setData(CLEANED, cutoff);
    }

    @SubscribeEvent public static void loaded(ChunkEvent.Load event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !(event.getChunk() instanceof LevelChunk chunk)) return;
        LOADED.add(chunk);
        if (level.getServer().overworld() != null) cleanChunk(chunk, get(level.getServer()).lastFestivalEnd);
    }

    @SubscribeEvent public static void unloaded(ChunkEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel && event.getChunk() instanceof LevelChunk chunk) LOADED.remove(chunk);
    }

    private static void cleanChunk(LevelChunk chunk, int cutoff) {
        if (cutoff <= 0 || chunk.getData(CLEANED) >= cutoff) return;
        // Work on this chunk's data only. Pending block entities need not load, unpack loot or notify neighbours.
        var registries = chunk.getLevel().registryAccess();
        for (var pos : chunk.getBlockEntitiesPos()) {
            var packed = chunk.getBlockEntityNbt(pos);
            if (packed != null) CalicoEggs.removeStoredItems(packed);
            var block = chunk.getBlockEntities().get(pos);
            if (block == null) continue;
            var tag = block.saveCustomOnly(registries);
            if (CalicoEggs.removeStoredItems(tag) > 0) block.loadCustomOnly(tag, registries);
        }
        chunk.setData(CLEANED, cutoff);
        chunk.setUnsaved(true);
    }

    @SubscribeEvent public static void joined(EntityJoinLevelEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || event.getEntity() instanceof ServerPlayer
            || !hasStoredItems(event.getEntity()) || level.getServer().overworld() == null) return;
        if (cleanEntity(event.getEntity(), get(level.getServer()).lastFestivalEnd, event.loadedFromDisk())) event.setCanceled(true);
    }

    private static boolean hasStoredItems(Entity e) {
        return e instanceof ItemEntity || e instanceof ItemFrame || e instanceof Container
            || e instanceof LivingEntity || e instanceof Display.ItemDisplay;
    }

    private static boolean cleanEntity(Entity entity, int cutoff, boolean existing) {
        if (cutoff <= 0 || !hasStoredItems(entity) || entity.getData(CLEANED) >= cutoff) return false;
        entity.setData(CLEANED, cutoff);
        if (!existing) return false;
        if (entity instanceof ItemEntity drop) {
            var stack = drop.getItem().copy();
            if (CalicoEggs.remove(stack) > 0) {
                if (stack.isEmpty()) {
                    drop.discard();
                    return true;
                }
                drop.setItem(stack);
            }
        } else if (entity instanceof ItemFrame frame) {
            var stack = frame.getItem().copy();
            if (CalicoEggs.remove(stack) > 0) frame.setItem(stack, false);
        } else if (entity instanceof Display.ItemDisplay display) {
            var slot = display.getSlot(0);
            var stack = slot.get().copy();
            if (CalicoEggs.remove(stack) > 0) slot.set(stack);
        } else if (entity instanceof LivingEntity living) {
            for (var slot : EquipmentSlot.values()) {
                var stack = living.getItemBySlot(slot).copy();
                if (CalicoEggs.remove(stack) > 0) living.setItemSlot(slot, stack);
            }
            if (living instanceof AbstractHorse horse) CalicoEggs.remove(horse.getInventory());
            if (living instanceof InventoryCarrier carrier) CalicoEggs.remove(carrier.getInventory());
        }
        if (entity instanceof Container container && !(entity instanceof RandomizableContainer loot && loot.getLootTable() != null)
            && !(entity instanceof ContainerEntity vehicle && vehicle.getLootTable() != null)) {
            CalicoEggs.remove(container);
        }
        return false;
    }
}
