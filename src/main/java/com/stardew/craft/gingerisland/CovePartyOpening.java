package com.stardew.craft.gingerisland;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.fishing.server.FishingSessionManager;
import com.stardew.craft.time.StardewTimeManager;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.UUIDUtil;
import com.stardew.craft.port.net.minecraft.network.codec.StreamCodec;
import com.stardew.craft.port.net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.PlayerTickEvent;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;
import com.stardew.craft.port.net.neoforged.neoforge.network.registration.PayloadRegistrar;

/** Only visitors who entered the quiet cave step outside when the gathering starts. */
@EventBusSubscriber(modid = StardewCraft.MODID)
public final class CovePartyOpening {
    private record Visit(int partyDay, UUID token) {}
    private static final Visit QUIET = new Visit(-1, null);
    private static final Visit ENTERED_DURING_PARTY = new Visit(-2, null);
    private static final Map<ServerPlayer, Visit> visits = new WeakHashMap<>();

    private CovePartyOpening() {}

    private record Check(UUID token) implements CustomPacketPayload {
        static final Type<Check> TYPE = new Type<>(new ResourceLocation(StardewCraft.MODID, "cove_opening"));
        @Override public Type<Check> type() { return TYPE; }
    }

    static void register(PayloadRegistrar registrar) {
        registrar.playBidirectional(Check.TYPE, StreamCodec.composite(com.stardew.craft.port.PortCodecs.UUID, Check::token, Check::new),
                (check, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer player) leaveIfReady(player, check);
                    else checkClient(check);
                }));
    }

    private static boolean inside(ServerPlayer player) {
        var level = player.level();
        var at = player.blockPosition();
        return player.isAlive() && !player.isSpectator()
                && (level.dimension() == ModDimensions.STARDEW_VALLEY || level.dimension() == IslandInstanceSlots.DIMENSION)
                && SoutheastBeachPassage.insideCove(at.subtract(IslandInstanceSlots.translation(level, at)));
    }

    @SubscribeEvent public static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (!inside(player)) {
            visits.remove(player);
            return;
        }
        Visit visit = visits.get(player);
        if (visit == ENTERED_DURING_PARTY) return;
        boolean party = PirateCoveParty.isPartyTime(player.serverLevel(), player.blockPosition());
        if (visit == null) {
            visits.put(player, party ? ENTERED_DURING_PARTY : QUIET);
            return;
        }
        if (!party) {
            if (visit != QUIET) visits.put(player, QUIET);
            return;
        }
        if (player.tickCount % 10 != 0 || !PirateCoveParty.isPirateNight(player.serverLevel(), player.blockPosition())) return;
        int day = StardewTimeManager.get().getAbsoluteDay();
        if (visit.partyDay != day) {
            visit = new Visit(day, UUID.randomUUID());
            visits.put(player, visit);
        }
        if (serverReady(player) && SoutheastBeachPassage.partyLanding(player) != null) PacketDistributor.sendToPlayer(player, new Check(visit.token));
    }

    private static boolean serverReady(ServerPlayer player) {
        return !player.isSleeping() && player.containerMenu == player.inventoryMenu
                && !FishingSessionManager.get(player.server).isResolvingCatch(player) && !PirateDarts.isPlaying(player);
    }

    @OnlyIn(Dist.CLIENT)
    private static void checkClient(Check check) {
        com.stardew.craft.client.gingerisland.CoveOpeningFade.check(() -> PacketDistributor.sendToServer(check));
    }

    private static void leaveIfReady(ServerPlayer player, Check check) {
        var visit = visits.get(player);
        var level = player.serverLevel();
        if (visit == null || !check.token.equals(visit.token) || visit.partyDay != StardewTimeManager.get().getAbsoluteDay()
                || !inside(player) || !PirateCoveParty.isPirateNight(level, player.blockPosition()) || !serverReady(player)) return;
        var landing = SoutheastBeachPassage.partyLanding(player);
        if (landing == null) return;
        visits.remove(player);
        FishingSessionManager.get(player.server).cancel(player);
        if (player.fishing != null) player.fishing.discard();
        if (player.isPassenger()) player.stopRiding();
        player.stopUsingItem();
        player.setDeltaMovement(Vec3.ZERO);
        player.fallDistance = 0;
        player.teleportTo(level, landing.x, landing.y, landing.z, -90, 0);
    }
}
