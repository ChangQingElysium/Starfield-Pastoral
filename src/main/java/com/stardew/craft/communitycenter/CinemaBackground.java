package com.stardew.craft.communitycenter;

import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.communitycenter.state.CommunityCenterOwnership;
import com.stardew.craft.network.payload.CinemaReadingPayload;
import com.stardew.craft.npc.runtime.NpcFriendshipDataManager;
import com.stardew.craft.time.StardewTimeManager;
import com.stardew.craft.util.StardewDeterministicRandom;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

/** A show owns its casting and seat assignments. Each observer sees actors for that farm only. */
final class CinemaBackground {
    private static final ResourceLocation FILE = new ResourceLocation("stardewcraft", "cinema/audiences.json");
    private static final Codec<List<List<List<List<String>>>>> SCHEDULE = Codec.STRING.listOf().listOf().listOf().listOf();
    private static final Map<ServerPlayer, Cast> visible = new WeakHashMap<>();
    private record Place(String npc, BlockPos chair, boolean grouped, CinemaInvitations.Guest.WaitingSpot lobby) {}
    private record Cast(CinemaBackground show, List<Patron> actors) {}

    private final CinemaAdmission venue;
    private final UUID farm;
    private final int day;
    private final List<Place> places = new ArrayList<>();

    CinemaBackground(ServerPlayer buyer, CinemaAdmission venue, CinemaReel film) {
        this.venue = venue;
        farm = CommunityCenterOwnership.progressKey(buyer.getUUID());
        var clock = StardewTimeManager.get();
        day = clock.getAbsoluteDay();
        var level = buyer.serverLevel();
        var friends = NpcFriendshipDataManager.get(level);
        var farmers = CommunityCenterOwnership.farmers(buyer.getUUID());
        var used = CinemaInvitations.invitedNames(buyer);
        var occupied = CinemaInvitations.bookedForShow(buyer, venue);
        long seed = buyer.server.overworld().getSeed();
        var roll = StardewDeterministicRandom.createFromDoubles(seed, day - 1, 0, 0, 0);
        int count = (roll.nextDouble() < .75 ? 1 : 0) + (roll.nextDouble() < .75 ? 1 : 0);
        if (count == 0) return;
        try (var reader = buyer.server.getResourceManager().getResourceOrThrow(FILE).openAsReader()) {
            var week = com.stardew.craft.port.PortDataResults.getOrThrow(SCHEDULE.parse(JsonOps.INSTANCE, JsonParser.parseReader(reader)));
            var options = week.get(day % 7).get(clock.getHour() < 12 ? 0 : clock.getHour() < 18 ? 1 : 2);
            for (int i = 0; i < count && !options.isEmpty(); i++) {
                var group = options.get(roll.nextInt(options.size()));
                if (group.isEmpty() || group.stream().anyMatch(npc -> used.contains(npc) || film.reaction(npc) == 0
                        || farmers.stream().noneMatch(id -> friends.get(id, npc) != null))) continue;
                var seats = seats(buyer, group.size(), occupied);
                if (seats.isEmpty()) continue;
                boolean left = places.isEmpty();
                for (int j = 0; j < group.size(); j++) {
                    var o = venue.origin();
                    double x = o.getX() + (left ? 4.65 : 12.75) + (j == 1 ? .8 : 0);
                    double z = o.getZ() + 8.35 + j * 1.18;
                    float yaw = j == 0 ? -32 : 155;
                    var lobby = new CinemaInvitations.Guest.WaitingSpot(new Vec3(x, o.getY()+1, z), yaw);
                    places.add(new Place(group.get(j), seats.get(j), group.size() > 1, lobby));
                }
                occupied.addAll(seats);
                used.addAll(group);
            }
        } catch (Exception e) {
            StardewCraft.LOGGER.error("Could not read cinema audience schedule {}", FILE, e);
        }
    }

    private List<BlockPos> seats(ServerPlayer buyer, int count, Set<BlockPos> occupied) {
        var origin = CinemaAuditorium.origin(venue);
        // Walk along the front of the row and seat the farthest person first.
        for (int z : new int[]{7, 10, 13}) {
            for (int step : new int[]{1, -1}) {
                var run = new ArrayList<BlockPos>();
                for (int x = step == 1 ? 4 : 13; step == 1 ? x <= 7 : x >= 10; x += step) {
                    var chair = origin.offset(x, 1, z);
                    if (occupied.contains(chair) || !CinemaAuditorium.isSeat(buyer.serverLevel(), venue, chair)) run.clear();
                    else run.add(chair);
                    if (run.size() == count) return run;
                }
            }
        }
        return List.of();
    }

    Set<String> names() {
        var result = new HashSet<String>();
        for (var place : places) result.add(place.npc);
        return result;
    }

    boolean takeSeats(ServerPlayer viewer, boolean alreadyPlaying) {
        if (places.isEmpty()) return true;
        var cast = visible.get(viewer);
        if (cast == null || cast.show != this) {
            clear(viewer);
            cast = new Cast(this, new ArrayList<>());
            visible.put(viewer, cast);
        }
        for (int i = 0; i < places.size(); i++) {
            if (i < cast.actors.size() && cast.actors.get(i).isAlive()) continue;
            var patron = new Patron(viewer, this, places.get(i), i);
            if (alreadyPlaying) patron.joinSeated();
            if (!viewer.serverLevel().addFreshEntity(patron)) return false;
            if (i == cast.actors.size()) cast.actors.add(patron);
            else cast.actors.set(i, patron);
        }
        return cast.actors.stream().allMatch(p -> p.cinemaSeated() && ("george".equals(p.getNpcId()) || p.cinemaSeatProgress(0) >= 1));
    }

    Set<BlockPos> seats() {
        var result = new HashSet<BlockPos>();
        for (var place : places) result.add(place.chair);
        return result;
    }

    static boolean present(ServerPlayer viewer, String npc) {
        var cast = visible.get(viewer);
        return cast != null && cast.actors.stream().anyMatch(p -> p.isAlive() && npc.equals(p.getNpcId()));
    }

    static void checkVisit(ServerPlayer viewer, CinemaAdmission venue) {
        var cast = visible.get(viewer);
        if (cast == null) return;
        var show = cast.show;
        if (venue != show.venue || show.day != StardewTimeManager.get().getAbsoluteDay()
                || !show.farm.equals(CommunityCenterOwnership.progressKey(viewer.getUUID())) || !CinemaAuditorium.admitted(viewer, venue)) {
            clear(viewer);
        } else if (CinemaAuditorium.afterShow(viewer)) {
            for (int i = 0; i < cast.actors.size(); i++) cast.actors.get(i).leave((cast.actors.size()-1-i)*12);
        } else if (!CinemaScreenings.playing(viewer, venue)) clear(viewer);
    }

    static void clear(ServerPlayer viewer) {
        var old = visible.remove(viewer);
        if (old != null) old.actors.forEach(Patron::discard);
    }

    static void stop() { visible.clear(); }

    private static final class Patron extends CinemaInvitations.Guest {
        final Place place;
        int wait;
        boolean leaving;
        boolean dispatched;

        Patron(ServerPlayer viewer, CinemaBackground show, Place place, int i) {
            super(viewer, show.farm, show.venue, place.npc, place.lobby);
            this.place = place;
            wait = 14*i;
        }

        void joinSeated() {
            var pos = place.chair;
            double offset = "george".equals(getNpcId()) ? -.5 : CinemaAuditorium.GUEST_STANDING_Z;
            moveTo(pos.getX()+.5, pos.getY(), pos.getZ() + offset, 180, 0);
            setYBodyRot(180);
            setYHeadRot(180);
            chair = pos;
            inHall = true;
            dispatched = true;
            setCinemaSeated(true);
        }

        void leave(int delay) {
            if (leaving) return;
            leaving = true;
            dispatched = false;
            wait = delay;
        }

        @Override public void tick() {
            if (!dispatched && wait-- <= 0) {
                dispatched = true;
                takePlace(!leaving, leaving ? null : place.chair);
            }
            super.tick();
        }

        @Override public boolean canInteract(ServerPlayer player) {
            return leaving && CinemaAuditorium.afterShow(player) && super.canInteract(player);
        }

        @Override public InteractionResult mobInteract(Player player, InteractionHand hand) {
            if (!(player instanceof ServerPlayer visitor) || hand != InteractionHand.MAIN_HAND || !canInteract(visitor))
                return InteractionResult.PASS;
            String key = place.grouped ? "MovieTheater_AfterMovie" : "MovieTheater_AfterMovieAlone";
            var speaker = new CinemaReadingPayload.Guest(getNpcId(), "", "", false, true, 0, false);
            PacketDistributor.sendToPlayer(visitor, new CinemaReadingPayload(UUID.randomUUID(), key, -1, speaker));
            return InteractionResult.SUCCESS;
        }
    }
}
