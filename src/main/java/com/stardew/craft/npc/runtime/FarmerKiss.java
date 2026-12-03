package com.stardew.craft.npc.runtime;

import com.stardew.craft.sound.ModSounds;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.particles.ParticleTypes;
import com.stardew.craft.port.net.minecraft.network.codec.StreamCodec;
import com.stardew.craft.port.net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;
import com.stardew.craft.port.net.neoforged.neoforge.network.registration.PayloadRegistrar;

public record FarmerKiss(int actor, float yaw) implements CustomPacketPayload {
    private static final Type<FarmerKiss> TYPE = new Type<>(new ResourceLocation("stardewcraft","farmer_kiss"));
    private static final Map<ServerPlayer, Integer> nextKiss = new WeakHashMap<>();
    @Override public Type<FarmerKiss> type() { return TYPE; }

    public static void register(PayloadRegistrar registrar) {
        registrar.playToClient(TYPE, StreamCodec.of((buf, p) -> {
            buf.writeVarInt(p.actor); buf.writeFloat(p.yaw);
        }, buf -> new FarmerKiss(buf.readVarInt(), buf.readFloat())), (p, ctx) -> ctx.enqueueWork(() ->
                com.stardew.craft.client.combat.FarmerKissPose.begin(p.actor, p.yaw)));
    }

    static boolean withinReach(double dx, double dy, double dz) {
        return Math.abs(dy) <= .5 && dx * dx + dz * dz <= 1.25 * 1.25
                && Math.abs(dx) > .05 && Math.abs(dx) > Math.abs(dz) - 10.0 / 64;
    }

    static boolean ready(ServerPlayer p) {
        return p.onGround() && !p.isPassenger() && !p.isUsingItem() && p.containerMenu == p.inventoryMenu
                && Math.hypot(p.getX() - p.xo, p.getZ() - p.zo) < .02
                && p.getDeltaMovement().horizontalDistanceSqr() < .0004 && p.tickCount >= nextKiss.getOrDefault(p, 0);
    }

    static boolean tryKiss(ServerPlayer a, ServerPlayer b) {
        double dx = b.getX() - a.getX(), dz = b.getZ() - a.getZ();
        if (!withinReach(dx, b.getY() - a.getY(), dz) || !ready(a) || !ready(b)) return false;
        var pair = NpcFriendshipDataManager.get(a.serverLevel()).farmers().between(a.getUUID(), b.getUUID());
        if (pair == null || pair.weddingDay() <= 0) return false;
        face(a, (float)Math.toDegrees(Math.atan2(-dx, dz)));
        face(b, (float)Math.toDegrees(Math.atan2(dx, -dz)));
        a.serverLevel().sendParticles(ParticleTypes.HEART, b.getX(), b.getEyeY() + .3, b.getZ(), 1, 0, .02, 0, .01);
        a.serverLevel().playSound(null, b.blockPosition(), ModSounds.DWOP.get(), SoundSource.PLAYERS, 1, 1);
        return true;
    }

    static void face(ServerPlayer p, float yaw) {
        p.setYRot(yaw); p.setYHeadRot(yaw); p.setYBodyRot(yaw);
        nextKiss.put(p, p.tickCount + 20);
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(p, new FarmerKiss(p.getId(), yaw));
    }
}
