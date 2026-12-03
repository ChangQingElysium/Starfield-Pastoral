package com.stardew.craft.network;

import com.stardew.craft.StardewCraft;
import io.netty.buffer.ByteBuf;
import com.stardew.craft.port.net.minecraft.network.codec.ByteBufCodecs;
import com.stardew.craft.port.net.minecraft.network.codec.StreamCodec;
import com.stardew.craft.port.net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import com.stardew.craft.port.net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * 矿井层数同步包 - 服务端 → 客户端
 */
public record MiningFloorSyncPacket(int currentFloor, boolean mustKillAllMonsters) implements CustomPacketPayload {

    /** Floors outside the mines (0) and non-infested floors show no skull. */
    public MiningFloorSyncPacket(int currentFloor) {
        this(currentFloor, false);
    }

    /**
     * Server-side: like MineShaft.mustKillAllMonstersToAdvance(), an infested/overrun floor
     * (monster or slime encounter) gets the skull next to the floor number.
     */
    public static MiningFloorSyncPacket of(net.minecraft.server.level.ServerPlayer player, int floor) {
        boolean mustKill = false;
        if (floor > 0 && player.level() instanceof net.minecraft.server.level.ServerLevel level) {
            mustKill = com.stardew.craft.mining.MineFloorDataManager.get(level)
                    .mustKillAllMonsters(com.stardew.craft.mining.MineFloorAddress.at(player.blockPosition()));
        }
        return new MiningFloorSyncPacket(floor, mustKill);
    }
    
    @SuppressWarnings("null")
    public static final CustomPacketPayload.Type<MiningFloorSyncPacket> TYPE =
            new CustomPacketPayload.Type<>(new ResourceLocation(StardewCraft.MODID, "mining_floor_sync"));
    
    @SuppressWarnings("null")
    public static final StreamCodec<ByteBuf, MiningFloorSyncPacket> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.INT,
                    MiningFloorSyncPacket::currentFloor,
                    ByteBufCodecs.BOOL,
                    MiningFloorSyncPacket::mustKillAllMonsters,
                    MiningFloorSyncPacket::new
            );
    
    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
    
    /**
     * 客户端处理（更新 HUD）
     */
    public static void handle(MiningFloorSyncPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            com.stardew.craft.client.hud.MiningFloorHud.setCurrentFloor(packet.currentFloor(), packet.mustKillAllMonsters());
        });
    }
}
