package com.stardew.craft.communitycenter;

import com.stardew.craft.communitycenter.block.CinemaPosterBlock;
import com.stardew.craft.communitycenter.state.CommunityCenterOwnership;
import com.stardew.craft.network.payload.CinemaProjectionPayload;
import com.stardew.craft.time.StardewTimeManager;
import com.stardew.craft.time.StardewTimePauseService;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.event.server.ServerStoppedEvent;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.ServerTickEvent;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

import java.util.*;

@EventBusSubscriber(modid="stardewcraft")
public final class CinemaScreenings {
    private record Audience(UUID farm, CinemaAdmission venue, int day) {}
    private record Image(Audience audience,int shot,boolean paused) {}
    private static final Map<Audience,Show> shows = new HashMap<>();
    private static final Map<ServerPlayer,Image> watching = new WeakHashMap<>();
    private CinemaScreenings() {}

    private static final class Show {
        final int film;
        final Optional<CinemaReel> reel;
        final Set<UUID> participants = new HashSet<>();
        final int duration;
        final Map<UUID,Integer> snackPoints = new HashMap<>();
        int elapsed;
        boolean reacted, served, cleared;
        Show(List<ServerPlayer> members) {
            var first=com.stardew.craft.port.PortJava.getFirst(members);
            film=CinemaPosterBlock.movie(first,false);
            reel=CinemaReel.load(first.server,film);
            duration=reel.map(CinemaReel::duration).orElse(0);
            for (var member:members) {
                participants.add(member.getUUID());
                if (reel.isEmpty()) member.displayClientMessage(net.minecraft.network.chat.Component.translatable(
                        "stardewcraft.cinema.show.unavailable"),true);
            }
        }

        void play(Audience audience,List<ServerPlayer> members) {
            // A late spectator sees the current frame but cannot earn attendance by walking in at the credits.
            participants.removeIf(id -> members.stream().noneMatch(p -> p.getUUID().equals(id) && CinemaAuditorium.seat(p,audience.venue)!=null));
            int running=elapsed;
            if (running>=duration) {
                for (var p:members) {
                    if (reel.isPresent() && participants.contains(p.getUUID())) {
                        var guest=CinemaInvitations.patron(p,audience.venue);
                        var npc=guest.getString("Npc");
                        int points=100*reel.get().reaction(npc);
                        points+=snackPoints.getOrDefault(p.getUUID(),0);
                        CinemaAttendance.finish(p,film,npc,points);
                    }
                    off(p);
                    CinemaAuditorium.dismiss(p,audience.venue,reel.isPresent());
                }
                return;
            }
            var feature=reel.orElseThrow();
            int offset=running, index=-1;
            var shot=com.stardew.craft.port.PortJava.getFirst(feature.shots());
            for (var next:feature.shots()) {
                index++;
                if (offset<next.ticks()) { shot=next; break; }
                offset-=next.ticks();
            }
            if (!reacted && running>=duration/3) {
                for (var p:members) CinemaInvitations.react(p,audience.venue,feature.reaction(CinemaInvitations.patron(p,audience.venue).getString("Npc")),false);
                reacted=true;
            }
            if (!served && running>=duration*2/3) {
                for (var p:members) {
                    var guest=CinemaInvitations.patron(p,audience.venue);
                    if (guest.contains("Snack") && !guest.getBoolean("Eaten")) {
                        int taste=CinemaAttendance.snackTaste(guest.getString("Snack"),guest.getString("Npc"));
                        CinemaInvitations.react(p,audience.venue,taste,true);
                        snackPoints.put(p.getUUID(),25*taste);
                    }
                }
                served=true;
            }
            if (served && !cleared && running>=Math.min(duration-5,duration*2/3+30)) {
                for (var p:members) {
                    if (snackPoints.getOrDefault(p.getUUID(),0)>0)
                        CinemaInvitations.eat(p,audience.venue);
                }
                cleared=true;
            }
            boolean paused=StardewTimePauseService.shouldPauseLevel(com.stardew.craft.port.PortJava.getFirst(members).serverLevel());
            var image=new Image(audience,index,paused);
            for (var member:members) {
                if (!image.equals(watching.put(member,image)))
                    PacketDistributor.sendToPlayer(member,new CinemaProjectionPayload(audience.venue.portal,shot,offset,running,paused));
            }
            if (!paused) elapsed++;
        }
    }

    private static void off(ServerPlayer p) {
        if (watching.remove(p)!=null) PacketDistributor.sendToPlayer(p,CinemaProjectionPayload.off());
    }

    @SubscribeEvent public static void tick(ServerTickEvent.Post event) {
        if (shows.isEmpty() && event.getServer().getTickCount()%5!=0) return;
        var present=new HashMap<Audience,List<ServerPlayer>>();
        for (var p:event.getServer().getPlayerList().getPlayers()) {
            Audience current=null;
            for (var venue:CinemaAdmission.values()) {
                if (!CinemaAuditorium.contains(venue,p) || !CinemaAuditorium.admitted(p,venue) || CinemaAuditorium.afterShow(p)) continue;
                if (!CinemaAuditorium.prepare(p.serverLevel(),venue)) continue;
                current=new Audience(CommunityCenterOwnership.progressKey(p.getUUID()),venue,StardewTimeManager.get().getAbsoluteDay());
                present.computeIfAbsent(current,k->new ArrayList<>()).add(p);
                break;
            }
            var old=watching.get(p);
            if (old!=null && !old.audience.equals(current)) off(p);
        }
        shows.keySet().retainAll(present.keySet());
        present.forEach((audience,members)->{
            var show=shows.get(audience);
            if (show==null) {
                if (!members.stream().allMatch(p -> CinemaAuditorium.seat(p,audience.venue)!=null && CinemaInvitations.ready(p,audience.venue))) return;
                show=new Show(members);
                shows.put(audience,show);
            }
            show.play(audience,members);
        });
    }

    @SubscribeEvent public static void stop(ServerStoppedEvent event) { shows.clear(); watching.clear(); }
}
