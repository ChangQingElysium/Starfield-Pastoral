package com.stardew.craft.festival;

import com.stardew.craft.block.mine.MineRailBlock;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.entity.minecart.MinecartStationEntity;
import com.stardew.craft.network.payload.DesertBusFadePayload;
import com.stardew.craft.sound.ModSounds;
import com.stardew.craft.warp.ModTeleport;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.BaseRailBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

import java.util.UUID;

/** The two visible ends of the maze tunnel, linked during the fade. */
final class SpiritEveMinecartShortcut {
    static final String BOARDING_ID = "spirit_eve_shortcut";
    static final String EXIT_ID = "spirit_eve_return_display";
    private static final int FADE_START = 8;
    private static final int TUNNEL = 18;
    private static final int ARRIVE = 34;

    record Track(BlockPos boarding, Direction intoTunnel, int boardingRailCount, double departureDistance,
                 BlockPos exit, Direction outOfTunnel) {
        BlockPos dismount() {
            return exit.relative(outOfTunnel, 3);
        }

        boolean hasRails(BlockGetter level) {
            return aligned(level, boarding, intoTunnel, boardingRailCount)
                && aligned(level, exit, outOfTunnel, 3);
        }
    }

    private static final Track ODD = new Track(new BlockPos(68, 66, -60), Direction.NORTH, 2, 0.15,
        new BlockPos(-12, 64, -13), Direction.SOUTH);
    private static final Track EVEN = new Track(new BlockPos(33, 66, -56), Direction.NORTH, 4, 3.0,
        new BlockPos(-3, 64, -3), Direction.EAST);

    private record Ride(UUID rider, long start, Track track, MinecartStationEntity boardingCart,
                        MinecartStationEntity exitCart, Vec3 approach) {}

    private static Ride ride;

    private SpiritEveMinecartShortcut() {}

    static Track track(int year) {
        return year % 2 == 0 ? EVEN : ODD;
    }

    private static boolean aligned(BlockGetter level, BlockPos start, Direction direction, int count) {
        for (int step = 0; step < count; step++) {
            BlockPos pos = start.relative(direction, step);
            var state = level.getBlockState(pos);
            if (!(state.getBlock() instanceof BaseRailBlock rail)) {
                return false;
            }
            var shape = rail.getRailDirection(state, level, pos, null);
            if (!MineRailBlock.exits(shape, direction) || !MineRailBlock.exits(shape, direction.getOpposite())) {
                return false;
            }
        }
        return true;
    }

    static boolean offersRide(ServerPlayer player, MinecartStationEntity cart) {
        return ride == null && BOARDING_ID.equals(cart.getStationId())
            && cart.blockPosition().equals(track(SpiritEveFestivalService.currentYear()).boarding())
            && SpiritEveFestivalService.isParticipant(player);
    }

    static void start(ServerPlayer player) {
        if (ride != null || player.isPassenger() || player.isSpectator()
                || !SpiritEveFestivalService.isParticipant(player)) {
            return;
        }
        ServerLevel level = player.serverLevel();
        Track track = track(SpiritEveFestivalService.currentYear());
        if (!player.blockPosition().closerThan(track.boarding(), 5.0) || !track.hasRails(level)) {
            return;
        }
        MinecartStationEntity boarding = find(level, track.boarding(), BOARDING_ID);
        MinecartStationEntity exit = find(level, track.exit(), EXIT_ID);
        if (boarding == null || exit == null) {
            return;
        }
        Vec3 approach = player.position();
        player.closeContainer();
        player.stopUsingItem();
        if (player.startRiding(boarding, true)) {
            ride = new Ride(player.getUUID(), level.getGameTime(), track, boarding, exit, approach);
            player.playNotifySound(SoundEvents.MINECART_RIDING, SoundSource.PLAYERS, 0.65F, 0.9F);
        }
    }

    static boolean isRiding(ServerPlayer player) {
        return ride != null && ride.rider().equals(player.getUUID());
    }

    static void tick(ServerLevel level) {
        Ride active = ride;
        if (active == null || active.boardingCart().level() != level) {
            return;
        }
        ServerPlayer player = level.getServer().getPlayerList().getPlayer(active.rider());
        long elapsed = level.getGameTime() - active.start();
        MinecartStationEntity expected = elapsed <= TUNNEL ? active.boardingCart() : active.exitCart();
        if (player == null || player.level() != level || !player.isAlive() || player.isSpectator()
                || !SpiritEveFestivalService.isParticipant(player) || player.getVehicle() != expected
                || !active.boardingCart().isAlive() || !active.exitCart().isAlive()) {
            cancel(player, true);
            return;
        }
        Track track = active.track();
        if (elapsed < TUNNEL) {
            double distance = track.departureDistance() * elapsed / TUNNEL;
            positionCart(active.boardingCart(), track.boarding(), track.intoTunnel(), distance);
            if (elapsed == FADE_START) {
                fade(player, true, TUNNEL - FADE_START);
            }
        } else if (elapsed == TUNNEL) {
            player.stopRiding();
            positionCart(active.exitCart(), track.exit(), track.outOfTunnel(), 0);
            movePlayer(player, Vec3.atBottomCenterOf(track.exit()), track.outOfTunnel());
            if (!player.startRiding(active.exitCart(), true)) {
                finish(player, active);
                fade(player, false, 8);
                return;
            }
            positionCart(active.boardingCart(), track.boarding(), track.intoTunnel(), 0);
            player.playNotifySound(SoundEvents.MINECART_RIDING, SoundSource.PLAYERS, 0.65F, 1.05F);
            fade(player, false, 8);
        } else if (elapsed < ARRIVE) {
            double distance = 2.0 * (elapsed - TUNNEL) / (ARRIVE - TUNNEL);
            positionCart(active.exitCart(), track.exit(), track.outOfTunnel(), distance);
        } else {
            finish(player, active);
        }
    }

    private static void finish(ServerPlayer player, Ride active) {
        player.stopRiding();
        Vec3 target = SpiritEveFestivalService.safeInsideEntryTarget(player,
            Vec3.atBottomCenterOf(active.track().dismount()));
        movePlayer(player, target, active.track().outOfTunnel());
        player.playNotifySound(ModSounds.STAIRS_DOWN.get(), SoundSource.PLAYERS, 1.0F, 1.0F);
        positionCart(active.exitCart(), active.track().exit(), active.track().outOfTunnel(), 2.0);
        ride = null;
    }

    static void onLogout(ServerPlayer player) {
        if (isRiding(player)) {
            player.stopRiding();
            cancel(null, false);
        }
    }

    private static void cancel(ServerPlayer player, boolean returnToApproach) {
        Ride active = ride;
        if (active == null) {
            return;
        }
        ride = null;
        if (player != null) {
            if (player.getVehicle() == active.boardingCart() || player.getVehicle() == active.exitCart()) {
                player.stopRiding();
            }
            if (returnToApproach && player.level() == active.boardingCart().level() && player.isAlive()
                    && !player.isSpectator() && SpiritEveFestivalService.isParticipant(player)) {
                movePlayer(player, SpiritEveFestivalService.safeInsideEntryTarget(player, active.approach()),
                    active.track().intoTunnel());
            }
            long elapsed = active.boardingCart().level().getGameTime() - active.start();
            if (elapsed >= FADE_START && elapsed <= TUNNEL) {
                fade(player, false, 4);
            }
        }
        reset(active);
    }

    private static void reset(Ride active) {
        ride = null;
        Track track = active.track();
        if (active.boardingCart().isAlive()) {
            positionCart(active.boardingCart(), track.boarding(), track.intoTunnel(), 0);
        }
        if (active.exitCart().isAlive()) {
            positionCart(active.exitCart(), track.exit(), track.outOfTunnel(), 0);
        }
    }

    private static void movePlayer(ServerPlayer player, Vec3 pos, Direction direction) {
        ModTeleport.to(player, player.serverLevel(), pos.x, pos.y, pos.z, direction.toYRot(), 0);
        player.setDeltaMovement(Vec3.ZERO);
        player.fallDistance = 0;
    }

    private static void fade(ServerPlayer player, boolean darken, int ticks) {
        PacketDistributor.sendToPlayer(player, new DesertBusFadePayload((byte) (darken ? 0 : 1), ticks));
    }

    static void ensure(ServerLevel level, int year, String actorTag) {
        if (ride != null && ride.boardingCart().level() == level) {
            return;
        }
        ride = null;
        Track track = track(year);
        if (track.hasRails(level)) {
            ensureCart(level, track.boarding(), track.intoTunnel(), BOARDING_ID, actorTag);
            ensureCart(level, track.exit(), track.outOfTunnel(), EXIT_ID, actorTag);
        }
    }

    private static void ensureCart(ServerLevel level, BlockPos at, Direction direction, String id, String actorTag) {
        MinecartStationEntity existing = find(level, at, id);
        if (existing != null) {
            boolean parkedAtExit = EXIT_ID.equals(id) && existing.blockPosition().equals(at.relative(direction, 2));
            if ((!existing.blockPosition().equals(at) && !parkedAtExit) || existing.getYRot() != direction.toYRot()) {
                positionCart(existing, at, direction, 0);
            }
            return;
        }
        MinecartStationEntity cart = new MinecartStationEntity(level, at, id);
        positionCart(cart, at, direction, 0);
        cart.addTag(actorTag);
        cart.addTag(id);
        if (!level.addFreshEntity(cart)) {
            cart.discard();
        }
    }

    private static void positionCart(MinecartStationEntity cart, BlockPos at, Direction direction, double distance) {
        Vec3 pos = Vec3.atBottomCenterOf(at);
        cart.setPos(pos.x + direction.getStepX() * distance, pos.y, pos.z + direction.getStepZ() * distance);
        cart.setYRot(direction.toYRot());
        cart.yRotO = cart.getYRot();
        cart.hasImpulse = true;
    }

    private static MinecartStationEntity find(ServerLevel level, BlockPos pos, String id) {
        // The old even-year cart was three rail cells farther into the tunnel.
        return level.getEntitiesOfClass(MinecartStationEntity.class, new AABB(pos).inflate(2.5, 1.5, 3.5),
            cart -> cart.isAlive() && id.equals(cart.getStationId())).stream().findFirst().orElse(null);
    }

    static void remove(ServerLevel level, AABB venue) {
        if (level == null || level.dimension() != ModDimensions.STARDEW_VALLEY) {
            return;
        }
        if (ride != null && ride.boardingCart().level() == level) {
            cancel(level.getServer().getPlayerList().getPlayer(ride.rider()), false);
        }
        level.getEntitiesOfClass(MinecartStationEntity.class, venue,
            cart -> BOARDING_ID.equals(cart.getStationId()) || EXIT_ID.equals(cart.getStationId()))
            .forEach(MinecartStationEntity::discard);
    }
}
