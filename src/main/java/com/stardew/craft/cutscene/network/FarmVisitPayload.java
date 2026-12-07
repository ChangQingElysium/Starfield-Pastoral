package com.stardew.craft.cutscene.network;

import com.mojang.authlib.GameProfile;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.player.PlayerDisplayName;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.List;

/** The broadcast uses a copy of the speaking farmer, even when a farmhand watches later. */
public record FarmVisitPayload(String eventId, long sessionId, Farmer farmer) implements CustomPacketPayload {
    public static final Type<FarmVisitPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, "farm_visit"));

    public record Outfit(String hat, ItemStack shirt, ItemStack pants) {
        public static final Outfit EMPTY = new Outfit("", ItemStack.EMPTY, ItemStack.EMPTY);
        private static final StreamCodec<RegistryFriendlyByteBuf, Outfit> CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, Outfit::hat,
                ItemStack.OPTIONAL_STREAM_CODEC, Outfit::shirt,
                ItemStack.OPTIONAL_STREAM_CODEC, Outfit::pants, Outfit::new);
    }

    public record Farmer(GameProfile profile, String name, boolean male, List<ItemStack> armor, Outfit outfit) {
        public static final List<EquipmentSlot> SLOTS = List.of(
                EquipmentSlot.FEET, EquipmentSlot.LEGS, EquipmentSlot.CHEST, EquipmentSlot.HEAD);
        public Farmer {
            armor = List.copyOf(armor);
            if (armor.size() != SLOTS.size()) throw new IllegalArgumentException("Expected four armor slots");
        }
        public static Farmer copyOf(ServerPlayer host) {
            var data = PlayerDataManager.getPlayerData(host);
            return new Farmer(host.getGameProfile(), PlayerDisplayName.get(host), data.isMale(), SLOTS.stream()
                    .map(slot -> host.getItemBySlot(slot).copy()).toList(),
                    new Outfit(data.getEquippedHat(), data.getEquippedShirtStack(), data.getEquippedPantsStack()));
        }
    }

    public static final StreamCodec<RegistryFriendlyByteBuf, Farmer> FARMER_CODEC = StreamCodec.composite(
            ByteBufCodecs.GAME_PROFILE, Farmer::profile,
            ByteBufCodecs.STRING_UTF8, Farmer::name, ByteBufCodecs.BOOL, Farmer::male,
            ItemStack.OPTIONAL_STREAM_CODEC.apply(ByteBufCodecs.list(4)), Farmer::armor,
            Outfit.CODEC, Farmer::outfit,
            Farmer::new);
    public static final StreamCodec<RegistryFriendlyByteBuf, FarmVisitPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, FarmVisitPayload::eventId, ByteBufCodecs.VAR_LONG, FarmVisitPayload::sessionId, FARMER_CODEC, FarmVisitPayload::farmer,
            FarmVisitPayload::new);

    public static void handle(FarmVisitPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> TriggerEventPayload.play(payload.eventId, payload.sessionId, List.of(), payload.farmer));
    }

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
