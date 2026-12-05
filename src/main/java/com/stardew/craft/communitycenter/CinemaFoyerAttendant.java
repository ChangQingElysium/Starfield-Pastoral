package com.stardew.craft.communitycenter;

import com.stardew.craft.cutscene.runtime.EventActorEntity;
import com.stardew.craft.entity.ModEntities;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@EventBusSubscriber(modid = "stardewcraft")
final class CinemaFoyerAttendant extends EventActorEntity implements CinemaInteractionTarget {
    private static final Map<UUID, CinemaFoyerAttendant> staff = new HashMap<>();
    private final UUID viewerId;
    private final CinemaAdmission venue;

    private CinemaFoyerAttendant(ServerPlayer viewer, CinemaAdmission venue) {
        super(ModEntities.EVENT_ACTOR.get(), viewer.serverLevel());
        viewerId = viewer.getUUID();
        this.venue = venue;
        boolean community = venue == CinemaAdmission.STORE;
        setNpcId(community ? "cinema_foyer_attendant" : "cinema_joja_attendant");
        var origin = venue.origin();
        float yaw = community ? -90 : 90;
        moveTo(origin.getX() + (community ? 3.55 : 15.45), origin.getY() + 1,
                origin.getZ() + (community ? 6.25 : 6.90), yaw, 0);
        if (venue.serviceLayout(viewer.level())) {
            var till = venue.register(viewer.serverLevel());
            yaw = 0;
            // Stand beside the register display so the clerk's face can be targeted across the counter.
            moveTo(till.getX()-.22, till.getY()-1, till.getZ()-.48, yaw, 0);
        }
        setYHeadRot(yaw);
        setYBodyRot(yaw);
        long now = level().getGameTime();
        setCustomAnimation("counter_shift", true, now - Math.floorMod(now, 220));
    }

    static void show(ServerPlayer viewer, CinemaAdmission venue) {
        var existing = staff.get(viewer.getUUID());
        if (existing != null) {
            if (existing.venue == venue && existing.isAlive() && existing.level() == viewer.level()) return;
            existing.discard();
            staff.remove(viewer.getUUID());
        }
        if (venue != null) {
            var actor = new CinemaFoyerAttendant(viewer, venue);
            if (viewer.serverLevel().addFreshEntity(actor)) staff.put(viewer.getUUID(), actor);
        }
    }

    @Override public com.stardew.craft.api.v1.interaction.StardewInteractionHintType hintType() {
        return com.stardew.craft.api.v1.interaction.StardewInteractionHintType.GRAB;
    }

    @Override public boolean canInteract(ServerPlayer buyer) {
        return viewerId.equals(buyer.getUUID()) && venue.serves(buyer, venue.register(buyer.serverLevel()));
    }

    @Override public net.minecraft.world.InteractionResult mobInteract(net.minecraft.world.entity.player.Player player, net.minecraft.world.InteractionHand hand) {
        if (player instanceof ServerPlayer buyer && hand == net.minecraft.world.InteractionHand.MAIN_HAND && canInteract(buyer)) {
            var till = venue.register(buyer.serverLevel());
            CinemaConcessions.open(buyer, till);
        }
        return net.minecraft.world.InteractionResult.sidedSuccess(level().isClientSide);
    }

    @Override public boolean broadcastToPlayer(ServerPlayer player) {
        return viewerId.equals(player.getUUID()) && super.broadcastToPlayer(player);
    }

    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) show(player, null);
    }

    @SubscribeEvent public static void stop(ServerStoppedEvent event) {
        staff.clear();
    }
}
