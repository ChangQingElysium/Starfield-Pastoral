package com.stardew.craft.communitycenter;

import com.stardew.craft.communitycenter.state.CommunityCenterOwnership;
import com.stardew.craft.communitycenter.state.CommunityCenterSavedData;
import com.stardew.craft.cutscene.runtime.EventActorEntity;
import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.network.ObjectDialogueService;
import com.stardew.craft.time.StardewTimeManager;
import com.stardew.craft.util.StardewDeterministicRandom;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@EventBusSubscriber(modid="stardewcraft")
final class CinemaCranePatron {
    private static final String VISITS="stardewcraft:cinema_foyer";
    private static final int PERIOD=200, TURN=30, PRESS=58;
    private record Visit(UUID farm,CinemaAdmission venue,int day) {}
    private static final java.util.Set<Visit> afterShows=new java.util.HashSet<>();
    record Guests(boolean family, boolean routeGuests) {}
    private record Daily(Visit visit, boolean occupied, Guests guests) {}
    private static final Map<UUID,Daily> schedules=new HashMap<>();
    private static final Map<UUID,Patron> actors=new HashMap<>();

    private static Visit visit(ServerPlayer viewer,CinemaAdmission venue) {
        return new Visit(CommunityCenterOwnership.progressKey(viewer.getUUID()),venue,StardewTimeManager.get().getAbsoluteDay());
    }

    static void entered(ServerPlayer viewer) {
        var data=CommunityCenterSavedData.get(viewer.serverLevel());
        if (data.getAddonData(viewer.getUUID(),VISITS)!=null) return;
        var visits=new CompoundTag();
        var attendance=data.getAddonData(viewer.getUUID(),"stardewcraft:cinema_attendance");
        // An older recorded screening establishes an earlier visit even if its exact day is unknown.
        int day=StardewTimeManager.get().getAbsoluteDay();
        boolean earlier=attendance!=null && attendance.getAllKeys().size()>1 && attendance.getInt("Week")<(day-1)/7;
        visits.putInt("FirstDay",earlier ? -1 : day);
        data.putAddonData(viewer.getUUID(),VISITS,visits);
    }

    static void dismissed(ServerPlayer viewer,CinemaAdmission venue) { afterShows.add(visit(viewer,venue)); }

    static boolean scheduled(ServerPlayer viewer,CinemaAdmission venue) {
        var visit=visit(viewer,venue);
        if (CinemaAuditorium.afterShow(viewer) || afterShows.contains(visit)) return true;
        return dailyPatrons(viewer, visit).occupied;
    }

    static Guests waitingGuests(ServerPlayer viewer, CinemaAdmission venue) {
        var visit = visit(viewer, venue);
        return CinemaAuditorium.afterShow(viewer) || afterShows.contains(visit) ? null : dailyPatrons(viewer, visit).guests;
    }

    private static Daily dailyPatrons(ServerPlayer viewer, Visit visit) {
        var cached = schedules.get(visit.farm);
        if (cached != null && cached.visit.equals(visit)) return cached;
        entered(viewer);
        var row = CommunityCenterSavedData.get(viewer.serverLevel()).getAddonData(viewer.getUUID(), VISITS);
        var random = daily(viewer, visit);
        boolean occupied = row.getInt("FirstDay") == visit.day || random.nextDouble() < .25;
        // The route-specific attraction and the paired visitors draw before the seasonal group.
        boolean routeGuests = random.nextDouble() < (visit.venue == CinemaAdmission.STORE ? .28 : .33);
        random.nextDouble();
        boolean family = StardewTimeManager.get().getCurrentSeason() == 0 && random.nextDouble() < .5;
        var result = new Daily(visit, occupied, new Guests(family, routeGuests));
        schedules.put(visit.farm, result);
        return result;
    }

    private static StardewDeterministicRandom daily(ServerPlayer viewer,Visit visit) {
        long town=viewer.serverLevel().getSeed() ^ visit.farm.getMostSignificantBits() ^ visit.farm.getLeastSignificantBits();
        return StardewDeterministicRandom.create(town,visit.day-1,0);
    }

    /** One missed grab per ten-second loop. Everyone looking at this cabinet sees the same phase. */
    static CraneMotion motion(long now,CraneBoard bed) {
        int age=Math.floorMod(now,PERIOD);
        long start=now-age;
        var across=new CraneMotion(CraneMotion.ACROSS,start,CraneMotion.HOME_X,CraneMotion.HOME_Z,-1,bed);
        if (age<TURN) return across;
        var depth=new CraneMotion(CraneMotion.DEPTH,start+TURN,across.pose(TURN).x(),CraneMotion.HOME_Z,-1,bed);
        if (age<PRESS) return depth;
        if (age<PRESS+CraneMotion.CYCLE) return new CraneMotion(CraneMotion.LOWER,start+PRESS,
                depth.lockedX(),depth.pose(PRESS-TURN).z(),-1,bed);
        return new CraneMotion(CraneMotion.IDLE,0,CraneMotion.HOME_X,CraneMotion.HOME_Z,-1,bed);
    }

    static void show(ServerPlayer viewer,CinemaAdmission venue,boolean show) {
        var existing=actors.get(viewer.getUUID());
        if (show && existing!=null && existing.isAlive() && existing.visit.equals(visit(viewer,venue))) return;
        if (existing!=null) { existing.discard(); actors.remove(viewer.getUUID()); }
        if (!show) return;
        var actor=new Patron(viewer,visit(viewer,venue));
        if (viewer.serverLevel().addFreshEntity(actor)) actors.put(viewer.getUUID(),actor);
    }

    @SubscribeEvent public static void tick(ServerTickEvent.Post e) {
        if (!afterShows.isEmpty()) {
            var occupied=new java.util.HashSet<Visit>();
            for (var p:e.getServer().getPlayerList().getPlayers())
                for (var v:CinemaAdmission.values()) if ((v.inside(p) || CinemaAuditorium.contains(v,p)) && CinemaAuditorium.admitted(p,v))
                    occupied.add(visit(p,v));
            afterShows.retainAll(occupied);
        }
    }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent e) {
        if (e.getEntity() instanceof ServerPlayer viewer) show(viewer,null,false);
    }
    @SubscribeEvent public static void stop(ServerStoppedEvent e) { actors.clear(); afterShows.clear(); schedules.clear(); }

    private static final class Patron extends EventActorEntity implements CinemaInteractionTarget {
        private final UUID viewerId;
        private final Visit visit;
        Patron(ServerPlayer viewer,Visit visit) {
            super(ModEntities.EVENT_ACTOR.get(),viewer.serverLevel());
            this.viewerId=viewer.getUUID();
            this.visit=visit;
            setNpcId("fair_town_visitor");
            var root=visit.venue.craneOrigin(viewer.level());
            moveTo(root.getX()+1.05,root.getY(),root.getZ()-.38,0,0);
            if (visit.venue.serviceLayout(viewer.level())) moveTo(root.getX()-.05,root.getY(),root.getZ()+1.38,180,0);
            setYHeadRot(getYRot());
            setYBodyRot(getYRot());
            long now=level().getGameTime();
            setCustomAnimation("operate_crane",true,now-Math.floorMod(now,PERIOD));
        }
        @Override public boolean broadcastToPlayer(ServerPlayer p) {
            return viewerId.equals(p.getUUID()) && super.broadcastToPlayer(p);
        }
        @Override public boolean canInteract(ServerPlayer p) {
            return viewerId.equals(p.getUUID()) && distanceToSqr(p) <= 25 && visit.venue.inside(p)
                    && visit.equals(visit(p,visit.venue)) && CinemaAuditorium.admitted(p,visit.venue);
        }

        @Override public InteractionResult mobInteract(Player player,InteractionHand hand) {
            if (player instanceof ServerPlayer p && hand == net.minecraft.world.InteractionHand.MAIN_HAND && canInteract(p)) {
                String line=daily(p,visit).nextInt(2)==0 ? "line_up" : "one_more";
                ObjectDialogueService.show(p,"stardewcraft.cinema.crane."+line);
            }
            return InteractionResult.SUCCESS;
        }
    }
    private CinemaCranePatron() {}
}
