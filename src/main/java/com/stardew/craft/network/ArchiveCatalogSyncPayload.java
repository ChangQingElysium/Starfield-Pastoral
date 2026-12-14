package com.stardew.craft.network;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.block.crop.StardewCropBlock;
import com.stardew.craft.client.ClientArchiveCatalog;
import com.stardew.craft.npc.data.NpcDataRegistry;
import com.stardew.craft.npc.runtime.NpcInteractionService;
import net.minecraft.core.registries.BuiltInRegistries;
import com.stardew.craft.port.net.minecraft.network.RegistryFriendlyByteBuf;
import com.stardew.craft.port.net.minecraft.network.codec.StreamCodec;
import com.stardew.craft.port.net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import com.stardew.craft.port.net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * S→C: archive facts only the server can answer — crop seasons (each crop's own season rule) and gift tastes
 * (the same resolver used when a gift is given). Shared by every player; spoiler hiding happens on the client.
 */
public record ArchiveCatalogSyncPayload(Map<ResourceLocation, Integer> cropSeasonMasks, List<String> npcs,
                                        Map<ResourceLocation, byte[]> tastes,
                                        List<ClientArchiveCatalog.Buyer> buyers) implements CustomPacketPayload {
    private static final int MAX_ENTRIES = 100_000;
    private static final byte NEUTRAL = (byte) ClientArchiveCatalog.NEUTRAL;
    public static final Type<ArchiveCatalogSyncPayload> TYPE = new Type<>(
            new ResourceLocation(StardewCraft.MODID, "archive_catalog_sync"));

    public static final StreamCodec<RegistryFriendlyByteBuf, ArchiveCatalogSyncPayload> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public ArchiveCatalogSyncPayload decode(RegistryFriendlyByteBuf buf) {
            int crops = count(buf);
            Map<ResourceLocation, Integer> masks = new LinkedHashMap<>();
            for (int i = 0; i < crops; i++) masks.put(buf.readResourceLocation(), (int) buf.readByte());
            int npcCount = count(buf);
            List<String> npcs = new ArrayList<>(npcCount);
            for (int i = 0; i < npcCount; i++) npcs.add(buf.readUtf(64));
            int items = count(buf);
            Map<ResourceLocation, byte[]> tastes = new LinkedHashMap<>();
            for (int i = 0; i < items; i++) {
                ResourceLocation id = buf.readResourceLocation();
                byte[] row = new byte[npcCount];
                buf.readBytes(row);
                tastes.put(id, row);
            }
            int buyerCount = count(buf);
            List<ClientArchiveCatalog.Buyer> buyers = new ArrayList<>(buyerCount);
            for (int i = 0; i < buyerCount; i++) {
                String shop = buf.readUtf(128);
                String owner = buf.readUtf(64);
                int types = count(buf);
                List<String> keys = new ArrayList<>(types);
                for (int t = 0; t < types; t++) keys.add(buf.readUtf(128));
                buyers.add(new ClientArchiveCatalog.Buyer(shop, owner, keys));
            }
            return new ArchiveCatalogSyncPayload(masks, npcs, tastes, buyers);
        }

        @Override
        public void encode(RegistryFriendlyByteBuf buf, ArchiveCatalogSyncPayload payload) {
            buf.writeVarInt(payload.cropSeasonMasks.size());
            payload.cropSeasonMasks.forEach((id, mask) -> {
                buf.writeResourceLocation(id);
                buf.writeByte(mask);
            });
            buf.writeVarInt(payload.npcs.size());
            payload.npcs.forEach(npc -> buf.writeUtf(npc, 64));
            buf.writeVarInt(payload.tastes.size());
            payload.tastes.forEach((id, row) -> {
                buf.writeResourceLocation(id);
                buf.writeBytes(row);
            });
            buf.writeVarInt(payload.buyers.size());
            for (ClientArchiveCatalog.Buyer buyer : payload.buyers) {
                buf.writeUtf(buyer.shopId(), 128);
                buf.writeUtf(buyer.ownerNpcId(), 64);
                buf.writeVarInt(buyer.typeKeys().size());
                buyer.typeKeys().forEach(key -> buf.writeUtf(key, 128));
            }
        }
    };

    private static int count(RegistryFriendlyByteBuf buf) {
        int count = buf.readVarInt();
        if (count < 0 || count > MAX_ENTRIES) throw new IllegalArgumentException("Archive catalog count " + count);
        return count;
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static ArchiveCatalogSyncPayload current(ServerLevel level) {
        Map<ResourceLocation, Integer> masks = new LinkedHashMap<>();
        for (Block block : BuiltInRegistries.BLOCK) {
            if (block instanceof StardewCropBlock crop) {
                try {
                    masks.put(BuiltInRegistries.BLOCK.getKey(block), crop.seasonMaskForDisplay(level));
                } catch (RuntimeException e) {
                    StardewCraft.LOGGER.warn("Archive: cannot evaluate seasons for crop {}", BuiltInRegistries.BLOCK.getKey(block), e);
                }
            }
        }
        List<String> npcs = NpcDataRegistry.tastes().keySet().stream()
                .filter(id -> !"universal".equals(id))
                .map(id -> id.toLowerCase(Locale.ROOT))
                .distinct().sorted().toList();
        Map<ResourceLocation, byte[]> tastes = new LinkedHashMap<>();
        for (Item item : BuiltInRegistries.ITEM) {
            ResourceLocation id = BuiltInRegistries.ITEM.getKey(item);
            if (!StardewCraft.MODID.equals(id.getNamespace())) continue;
            ItemStack stack = new ItemStack(item);
            byte[] row = new byte[npcs.size()];
            boolean any = false;
            for (int i = 0; i < npcs.size(); i++) {
                int taste;
                try {
                    taste = NpcInteractionService.giftTasteOrdinalForDisplay(stack, npcs.get(i));
                } catch (RuntimeException e) {
                    taste = NEUTRAL;
                }
                row[i] = (byte) taste;
                any |= taste != NEUTRAL;
            }
            if (any) tastes.put(id, row);
        }
        List<ClientArchiveCatalog.Buyer> buyers = new ArrayList<>();
        for (String shopId : com.stardew.craft.shop.ShopRegistry.allShopIds()) {
            var shop = com.stardew.craft.shop.ShopRegistry.get(shopId);
            if (shop == null || shop.acceptedSellTypes() == null || shop.acceptedSellTypes().isEmpty()) continue;
            buyers.add(new ClientArchiveCatalog.Buyer(shopId, shop.ownerNpcId() == null ? "" : shop.ownerNpcId(),
                    shop.acceptedSellTypes().stream().sorted().toList()));
        }
        return new ArchiveCatalogSyncPayload(masks, npcs, tastes, buyers);
    }

    public static void handle(ArchiveCatalogSyncPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            ClientArchiveCatalog.replace(payload.toClient());
            com.stardew.craft.client.ClientContentRefreshHooks.onSyncedRegistriesChanged();
        });
    }

    ClientArchiveCatalog.Snapshot toClient() {
        Map<ResourceLocation, Map<String, Integer>> byItem = new HashMap<>();
        tastes.forEach((id, row) -> {
            Map<String, Integer> tasteRow = new HashMap<>();
            for (int i = 0; i < row.length && i < npcs.size(); i++) {
                if (row[i] != NEUTRAL) tasteRow.put(npcs.get(i), (int) row[i]);
            }
            byItem.put(id, tasteRow);
        });
        return new ClientArchiveCatalog.Snapshot(true, cropSeasonMasks, npcs, byItem, buyers);
    }
}
