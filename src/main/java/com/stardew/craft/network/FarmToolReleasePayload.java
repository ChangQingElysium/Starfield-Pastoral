package com.stardew.craft.network;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.item.tool.FarmToolRelease;
import io.netty.buffer.ByteBuf;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.BuiltInRegistries;
import com.stardew.craft.port.net.minecraft.network.codec.ByteBufCodecs;
import com.stardew.craft.port.net.minecraft.network.codec.StreamCodec;
import com.stardew.craft.port.net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;
import com.stardew.craft.port.net.neoforged.neoforge.network.handling.IPayloadContext;

/** Charged-tool release for observers. The user already owns a local release clock. */
public record FarmToolReleasePayload(UUID actor, boolean offHand, ResourceLocation tool, int duration, int heldTicks)
        implements CustomPacketPayload {
    public static final Type<FarmToolReleasePayload> TYPE = new Type<>(
            new ResourceLocation(StardewCraft.MODID, "farm_tool_release"));
    public static final StreamCodec<ByteBuf, FarmToolReleasePayload> CODEC = StreamCodec.composite(
            com.stardew.craft.port.PortCodecs.UUID, FarmToolReleasePayload::actor,
            ByteBufCodecs.BOOL, FarmToolReleasePayload::offHand,
            com.stardew.craft.port.PortCodecs.RESOURCE_LOCATION, FarmToolReleasePayload::tool,
            ByteBufCodecs.VAR_INT, FarmToolReleasePayload::duration,
            ByteBufCodecs.VAR_INT, FarmToolReleasePayload::heldTicks,
            FarmToolReleasePayload::new);

    @Override
    public Type<FarmToolReleasePayload> type() {
        return TYPE;
    }

    public static void send(Player actor, InteractionHand hand, Item item, int duration, int heldTicks) {
        PacketDistributor.sendToPlayersTrackingEntity(actor, new FarmToolReleasePayload(actor.getUUID(),
                hand == InteractionHand.OFF_HAND, BuiltInRegistries.ITEM.getKey(item), duration, heldTicks));
    }

    public static void handle(FarmToolReleasePayload packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            var viewer = context.player();
            var actor = viewer.level().getPlayerByUUID(packet.actor);
            if (actor == null || actor == viewer) return;
            var hand = packet.offHand ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
            var held = actor.getItemInHand(hand);
            if (BuiltInRegistries.ITEM.getKey(held.getItem()).equals(packet.tool)) {
                FarmToolRelease.start(actor, hand, held.getItem(), packet.duration, packet.heldTicks);
            }
        });
    }
}
