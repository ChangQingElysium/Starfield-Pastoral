package com.stardew.craft.network.payload;

import com.stardew.craft.farm.RenovationSite;
import com.stardew.craft.building.runtime.BuildingBounds;
import com.stardew.craft.farm.FarmhouseRenovation;
import java.util.UUID;
import net.minecraft.network.FriendlyByteBuf;
import com.stardew.craft.port.net.minecraft.network.codec.StreamCodec;
import com.stardew.craft.port.net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import com.stardew.craft.port.net.neoforged.neoforge.network.handling.IPayloadContext;

public record RenovationViewPayload(UUID visit, Status status, FarmhouseRenovation kind, int flags, int price, RenovationSite site) implements CustomPacketPayload {
    public enum Status { OPEN, BUSY, MONEY, BUILT, RETURN }
    public static final Type<RenovationViewPayload> TYPE = new Type<>(new ResourceLocation("stardewcraft","renovation_view"));
    public static final StreamCodec<FriendlyByteBuf,RenovationViewPayload> CODEC = StreamCodec.of((buf,p) -> {
        buf.writeUUID(p.visit); buf.writeEnum(p.status); buf.writeEnum(p.kind); buf.writeVarInt(p.flags); buf.writeInt(p.price);
        buf.writeBlockPos(p.site.lens()); buf.writeBlockPos(p.site.first()); buf.writeBlockPos(p.site.last());
        buf.writeBlockPos(p.site.preview().min()); buf.writeBlockPos(p.site.preview().maxExclusive());
    }, buf -> new RenovationViewPayload(buf.readUUID(),buf.readEnum(Status.class),buf.readEnum(FarmhouseRenovation.class),
            buf.readVarInt(),buf.readInt(),new RenovationSite(buf.readBlockPos(),buf.readBlockPos(),buf.readBlockPos(),
                    new BuildingBounds(buf.readBlockPos(),buf.readBlockPos()))));
    @Override public Type<RenovationViewPayload> type() { return TYPE; }
    public static void handle(RenovationViewPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> com.stardew.craft.client.gui.RenovationScreen.receive(payload));
    }
}
