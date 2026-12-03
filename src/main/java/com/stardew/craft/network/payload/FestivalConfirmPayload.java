package com.stardew.craft.network.payload;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.festival.ActiveFestivalConfirmState;
import java.util.UUID;
import net.minecraft.network.FriendlyByteBuf;
import com.stardew.craft.port.net.minecraft.network.codec.StreamCodec;
import com.stardew.craft.port.net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import com.stardew.craft.port.net.neoforged.neoforge.network.handling.IPayloadContext;

@SuppressWarnings("null")
public record FestivalConfirmPayload(OpenFestivalConfirmPayload.Action action, UUID promptId, boolean confirmed, int slot) implements CustomPacketPayload {
    public FestivalConfirmPayload(OpenFestivalConfirmPayload.Action action, UUID promptId, boolean confirmed) {
        this(action, promptId, confirmed, -1);
    }

    public static final Type<FestivalConfirmPayload> TYPE =
        new Type<>(new ResourceLocation(StardewCraft.MODID, "festival_confirm"));

    public static final StreamCodec<FriendlyByteBuf, FestivalConfirmPayload> STREAM_CODEC = StreamCodec.of(
        (buf, payload) -> {
            buf.writeEnum(payload.action());
            buf.writeUUID(payload.promptId());
            buf.writeBoolean(payload.confirmed());
            if (payload.action() == OpenFestivalConfirmPayload.Action.LUAU_ADD_SOUP && payload.confirmed() && payload.slot() >= 0) buf.writeVarInt(payload.slot());
        },
        buf -> {
            var action = buf.readEnum(OpenFestivalConfirmPayload.Action.class);
            UUID prompt = buf.readUUID();
            boolean confirmed = buf.readBoolean();
            int slot = action == OpenFestivalConfirmPayload.Action.LUAU_ADD_SOUP && confirmed && buf.isReadable()
                    ? buf.readVarInt() : -1;
            return new FestivalConfirmPayload(action, prompt, confirmed, slot);
        }
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(FestivalConfirmPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                if (payload.action() == OpenFestivalConfirmPayload.Action.LUAU_ADD_SOUP && payload.confirmed() && payload.slot() >= 0) {
                    com.stardew.craft.festival.LuauFestivalService.selectSoupIngredient(player, payload.promptId(), payload.slot());
                    return;
                }
                ActiveFestivalConfirmState.answer(player, payload.action(), payload.promptId(), payload.confirmed());
            }
        });
    }
}
