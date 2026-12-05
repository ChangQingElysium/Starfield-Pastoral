package com.stardew.craft.communitycenter;

import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.utility.SofaBlock;
import com.stardew.craft.communitycenter.state.CommunityCenterOwnership;
import com.stardew.craft.cutscene.runtime.EventActorEntity;
import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.entity.seat.SofaSeatEntity;
import com.stardew.craft.network.ObjectDialogueService;
import com.stardew.craft.network.payload.OpenNpcDialogueScreenPayload;
import com.stardew.craft.npc.runtime.NpcFriendshipDataManager;
import com.stardew.craft.time.StardewTimeManager;
import com.stardew.craft.util.StardewDeterministicRandom;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@EventBusSubscriber(modid = "stardewcraft")
public final class CinemaWaitingVisitors {
    private enum Person {
        PARENT("fair_simon_parent", "cinema_wait", 144, 4.40, 10.65, -30),
        CHILD("fair_simon", "cinema_wait", 144, 5.32, 10.80, 28),
        GIL("gil", "cinema_doze", 160, 0, 0, 0),
        MARLON("marlon", "cinema_watch", 160, 12.95, 9.85, -61),
        MORRIS("morris", "cinema_welcome", 136, 11.35, 11.63, 39);

        final String model, clip;
        final int period;
        final double x, z;
        final float yaw;
        Person(String model, String clip, int period, double x, double z, float yaw) {
            this.model = model;
            this.clip = clip;
            this.period = period;
            this.x = x;
            this.z = z;
            this.yaw = yaw;
        }
    }

    private record Visit(UUID farm, CinemaAdmission venue, int day) {}
    private static final Map<UUID, EnumMap<Person, Visitor>> visible = new HashMap<>();

    static void show(ServerPlayer viewer, CinemaAdmission venue) {
        var schedule = venue == null ? null : CinemaCranePatron.waitingGuests(viewer, venue);
        if (schedule == null || !(schedule.family() || schedule.routeGuests())) {
            remove(viewer.getUUID());
            return;
        }
        var visit = new Visit(CommunityCenterOwnership.progressKey(viewer.getUUID()), venue, StardewTimeManager.get().getAbsoluteDay());
        var actors = visible.computeIfAbsent(viewer.getUUID(), ignored -> new EnumMap<>(Person.class));
        boolean guild = venue == CinemaAdmission.STORE && schedule.routeGuests();
        var seat = guild ? guildSeat(viewer) : null;
        for (var person : Person.values()) {
            var previous = actors.get(person);
            boolean wanted = switch (person) {
                case PARENT, CHILD -> schedule.family();
                case MARLON -> guild;
                case MORRIS -> venue == CinemaAdmission.CENTER && schedule.routeGuests();
                case GIL -> seat != null;
            };
            var support = person == Person.GIL ? seat : null;
            if (previous != null) {
                if (wanted && previous.isAlive() && previous.level() == viewer.level() && previous.visit.equals(visit)
                        && java.util.Objects.equals(previous.seat, support)) continue;
                previous.discard();
                actors.remove(person);
            }
            if (wanted) {
                var actor = new Visitor(viewer, visit, person, support);
                if (viewer.serverLevel().addFreshEntity(actor)) actors.put(person, actor);
            }
        }
    }

    // Use actual seat availability. A player from a different farm can already be sitting here.
    private static BlockPos guildSeat(ServerPlayer viewer) {
        var preferred = CinemaAdmission.STORE.origin().offset(14, 1, 10);
        var level = viewer.serverLevel();
        for (var pos : java.util.List.of(preferred, preferred.south(2))) {
            if (level.getBlockState(pos).is(ModBlocks.SOFA.get()) && !SofaSeatEntity.occupied(level, pos)) return pos;
        }
        return null;
    }

    public static boolean seatReserved(ServerPlayer viewer, BlockPos pos) {
        var venue = CinemaAdmission.STORE;
        var first = venue.origin().offset(14, 1, 10);
        if (!(pos.equals(first) || pos.equals(first.south(2))) || !venue.inside(viewer) || !CinemaAuditorium.admitted(viewer, venue)) return false;
        var schedule = CinemaCranePatron.waitingGuests(viewer, venue);
        return schedule != null && schedule.routeGuests() && pos.equals(guildSeat(viewer));
    }

    private static final class Visitor extends EventActorEntity implements CinemaInteractionTarget {
        final UUID viewerId;
        final Visit visit;
        final Person person;
        final BlockPos seat;
        final String line;
        final float restingYaw;
        int greetingTicks;

        Visitor(ServerPlayer viewer, Visit visit, Person person, BlockPos seat) {
            super(ModEntities.EVENT_ACTOR.get(), viewer.serverLevel());
            this.viewerId = viewer.getUUID();
            this.visit = visit;
            this.person = person;
            this.seat = seat;
            setNpcId(person.model);
            long seed = levelSeed(viewer, visit.farm);
            int branch = switch (person) { case PARENT, CHILD -> 3; case GIL -> 4; case MARLON -> 11; case MORRIS -> 13; };
            var random = StardewDeterministicRandom.create(seed, visit.day - 1, branch);
            if (person == Person.CHILD) random.nextInt(2);
            int choice = random.nextInt(2);
            line = "stardewcraft.cinema." + switch (person) {
                case PARENT -> "family.parent."; case CHILD -> "family.child.";
                default -> "visitor." + person.model + ".";
            } + choice;
            var o = visit.venue.origin();
            if (seat == null) {
                restingYaw = person.yaw;
                moveTo(o.getX() + person.x, o.getY() + 1, o.getZ() + person.z, restingYaw, 0);
            } else {
                var direction = level().getBlockState(seat).getValue(SofaBlock.FACING);
                restingYaw = direction.toYRot();
                moveTo(seat.getX() + .5 + direction.getStepX() * .25, seat.getY(),
                        seat.getZ() + .5 + direction.getStepZ() * .25, restingYaw, 0);
            }
            setYHeadRot(restingYaw);
            setYBodyRot(restingYaw);
            long now = level().getGameTime();
            setCustomAnimation(person.clip, true, now - Math.floorMod(now, person.period));
        }

        @Override public void tick() {
            super.tick();
            if (person != Person.MARLON && person != Person.MORRIS) return;
            float target = restingYaw;
            if (greetingTicks > 0) {
                greetingTicks--;
                var viewer = level().getPlayerByUUID(viewerId);
                if (viewer != null && distanceToSqr(viewer) < 25) target =
                        (float)Math.toDegrees(Math.atan2(getZ() - viewer.getZ(), getX() - viewer.getX())) + 90;
            }
            float yaw = Mth.approachDegrees(getYRot(), target, 4);
            setYRot(yaw);
            setYBodyRot(yaw);
            setYHeadRot(yaw);
        }

        @Override public boolean broadcastToPlayer(ServerPlayer player) {
            return viewerId.equals(player.getUUID()) && super.broadcastToPlayer(player);
        }

        @Override public boolean canInteract(ServerPlayer viewer) {
            if (!viewerId.equals(viewer.getUUID()) || !isAlive() || viewer.level() != level()
                    || distanceToSqr(viewer) > 25 || !visit.venue.inside(viewer)
                    || visit.day != StardewTimeManager.get().getAbsoluteDay()
                    || !visit.farm.equals(CommunityCenterOwnership.progressKey(viewerId))
                    || !CinemaAuditorium.admitted(viewer, visit.venue)) return false;
            var schedule = CinemaCranePatron.waitingGuests(viewer, visit.venue);
            if (schedule == null) return false;
            return person == Person.PARENT || person == Person.CHILD ? schedule.family()
                    : person != Person.GIL && schedule.routeGuests();
        }

        @Override public InteractionResult mobInteract(Player player, InteractionHand hand) {
            if (!(player instanceof ServerPlayer viewer) || hand != InteractionHand.MAIN_HAND || !canInteract(viewer))
                return InteractionResult.PASS;
            if (person == Person.PARENT || person == Person.CHILD) {
                ObjectDialogueService.show(viewer, line);
            } else {
                greetingTicks = 55;
                int points = NpcFriendshipDataManager.get(viewer.serverLevel()).getPointsForNpc(viewerId, person.model);
                PacketDistributor.sendToPlayer(viewer, new OpenNpcDialogueScreenPayload(person.model, line, points, "", false));
            }
            return InteractionResult.SUCCESS;
        }
    }

    private static void remove(UUID viewer) {
        var actors = visible.remove(viewer);
        if (actors != null) actors.values().forEach(Visitor::discard);
    }

    private static long levelSeed(ServerPlayer viewer, UUID farm) {
        return viewer.serverLevel().getSeed() ^ farm.getMostSignificantBits() ^ farm.getLeastSignificantBits();
    }

    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event) { remove(event.getEntity().getUUID()); }
    @SubscribeEvent public static void stop(ServerStoppedEvent event) { visible.clear(); }
    private CinemaWaitingVisitors() {}
}
