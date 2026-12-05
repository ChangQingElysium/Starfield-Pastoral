package com.stardew.craft.network.payload;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.animal.runtime.LivestockShopPayload;
import com.stardew.craft.blockentity.IncubatorBlockEntity;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import com.stardew.craft.port.net.minecraft.network.codec.StreamCodec;
import com.stardew.craft.port.net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import com.stardew.craft.port.net.neoforged.neoforge.network.handling.IPayloadContext;

public record IncubatorClaimSubmitPayload(ResourceLocation dimension, BlockPos pos, UUID receipt,
                                          UUID request, String name) implements CustomPacketPayload {
    public static final Type<IncubatorClaimSubmitPayload> TYPE =
            new Type<>(new ResourceLocation(StardewCraft.MODID, "incubator_claim_submit"));

    // Legacy purchase menus only know a position. They may request a fresh prompt, never claim by position.
    public static IncubatorClaimSubmitPayload reopen(ResourceLocation dimension, BlockPos pos) {
        return new IncubatorClaimSubmitPayload(dimension, pos, null, UUID.randomUUID(), "");
    }

    public static final StreamCodec<FriendlyByteBuf, IncubatorClaimSubmitPayload> STREAM_CODEC = StreamCodec.of(
        (buf, p) -> {
            buf.writeResourceLocation(p.dimension);
            buf.writeBlockPos(p.pos);
            buf.writeNullable(p.receipt, (b, id) -> b.writeUUID(id));
            buf.writeUUID(p.request);
            buf.writeUtf(p.name, 32);
        },
        buf -> new IncubatorClaimSubmitPayload(buf.readResourceLocation(), buf.readBlockPos(),
                buf.readNullable(b -> b.readUUID()), buf.readUUID(), buf.readUtf(32))
    );

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(IncubatorClaimSubmitPayload p, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) return;
            var level = player.serverLevel();
            var machine = level.dimension().location().equals(p.dimension) && level.hasChunkAt(p.pos)
                    && level.getBlockEntity(p.pos) instanceof IncubatorBlockEntity be ? be : null;
            String changed = "livestock.stardewcraft.management_changed";
            if (p.receipt == null) {
                if (machine != null && machine.isReady() && player.distanceToSqr(p.pos.getCenter()) <= 64)
                    machine.open(player);
                else player.sendSystemMessage(Component.translatable(changed));
                return;
            }
            String error = machine == null ? changed : switch (machine.claimReadyAnimal(player, p.name, p.receipt)) {
                case SUCCESS -> "";
                case NOT_READY -> changed;
                case NOT_OWNER -> "livestock.stardewcraft.permission";
                case BUILDING_FULL -> "livestock.stardewcraft.full";
                case INVALID_NAME -> "livestock.stardewcraft.name_required";
                case NAME_DUPLICATE -> "livestock.stardewcraft.name_taken";
                case INVALID_BUILDING, NOT_IN_BUILDING -> "stardewcraft.incubator.claim.invalid_building";
                case INVALID_EGG -> "stardewcraft.incubator.claim.invalid_egg";
                case FAILED -> "stardewcraft.incubator.claim.failed";
            };
            if (machine != null && !error.isEmpty() && !error.equals(changed))
                LivestockShopPayload.namingReply(player, p.request, error, machine.retryDetails(player, p.receipt));
            else LivestockShopPayload.namingReply(player, p.request, error);
            if (error.equals(changed)) player.sendSystemMessage(Component.translatable(changed));
            if (error.isEmpty()) player.sendSystemMessage(Component.translatable("stardewcraft.incubator.claim.success", p.name.strip()));
        });
    }
}
