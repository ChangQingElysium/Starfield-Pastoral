package com.stardew.craft.communitycenter;

import com.stardew.craft.communitycenter.block.CinemaPosterBlock;
import com.stardew.craft.communitycenter.state.CommunityCenterOwnership;
import com.stardew.craft.network.payload.CinemaProjectionPayload;
import com.stardew.craft.network.payload.CinemaReadingPayload;
import com.stardew.craft.network.payload.CinemaAudioPayload;
import net.minecraft.resources.ResourceLocation;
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
    private record Waiting(int ready, int visitors) {}
    private static Map<ServerPlayer, Waiting> waiting = Map.of();
    private static final Map<Audience,Show> shows = new HashMap<>();
    private static final Map<ServerPlayer,Image> watching = new WeakHashMap<>();
    private CinemaScreenings() {}

    static boolean playing(ServerPlayer buyer, CinemaAdmission venue) {
        return shows.containsKey(new Audience(CommunityCenterOwnership.progressKey(buyer.getUUID()), venue,
                StardewTimeManager.get().getAbsoluteDay()));
    }

    static boolean snackServed(ServerPlayer host, CinemaAdmission venue) {
        var show = shows.get(new Audience(CommunityCenterOwnership.progressKey(host.getUUID()), venue,
                StardewTimeManager.get().getAbsoluteDay()));
        return show != null && show.audienceSeated && show.elapsed >= 0 && show.participants.contains(host.getUUID());
    }

    static boolean busyAtEntrance(ServerPlayer player, CinemaAdmission venue) {
        if (playing(player, venue)) return true;
        for (var member : CommunityCenterOwnership.onlineFarmers(player)) {
            if (!venue.inside(member) && !CinemaAuditorium.contains(venue, member)) continue;
            if (CinemaAuditorium.admitted(member, venue)
                    && (CinemaAuditorium.afterShow(member) || CinemaAuditorium.seat(member, venue) != null)) return true;
        }
        return false;
    }

    static Set<net.minecraft.core.BlockPos> reservedSeats(ServerPlayer viewer, CinemaAdmission venue) {
        var show = shows.get(new Audience(CommunityCenterOwnership.progressKey(viewer.getUUID()), venue,
                StardewTimeManager.get().getAbsoluteDay()));
        return show == null || show.background == null ? Set.of() : show.background.seats();
    }

    private static final class Show {
        final int film;
        final Optional<CinemaReel> reel;
        final Set<UUID> participants = new HashSet<>();
        final int duration;
        final CinemaAudienceResponses responses;
        final CinemaBackground background;
        boolean audienceSeated;
        UUID guestPage;
        final Set<UUID> guestReaders = new HashSet<>();
        int reactionDelay;
        int elapsed;
        int nextReading, nextAudio;
        ResourceLocation track = CinemaAudioPayload.SILENCE;
        UUID page;
        final Set<UUID> readers = new HashSet<>();
        Show(List<ServerPlayer> members, CinemaAdmission venue) {
            var first=members.get(0);
            film=CinemaPosterBlock.movie(first,false);
            reel=CinemaReel.load(first.server,film);
            background = reel.map(feature -> new CinemaBackground(first, venue, feature)).orElse(null);
            responses = reel.map(feature -> new CinemaAudienceResponses(feature, venue, members, background.names())).orElse(null);
            duration=reel.map(CinemaReel::duration).orElse(0);
            elapsed=-reel.map(CinemaReel::leadTicks).orElse(0);
            for (var member:members) {
                participants.add(member.getUUID());
                if (reel.isPresent()) CinemaAttendance.guestStarted(member, film, CinemaInvitations.patron(member, venue).getString("Npc"));
                else member.displayClientMessage(net.minecraft.network.chat.Component.translatable(
                        "stardewcraft.cinema.show.unavailable"),true);
            }
        }

        private boolean updateReading(Audience audience, List<ServerPlayer> members, List<ServerPlayer> visitors, boolean paused) {
            if (reel.isEmpty()) return false;
            var readings = reel.get().readings();
            while (true) {
                // The end of a reading can be both a guest cue and the start of the next scene.
                if (page == null && playResponses(audience, members, visitors, paused)) return true;
                if (nextReading >= readings.size()) return false;
                var reading = readings.get(nextReading);
                if (elapsed < reading.start()) return false;
                boolean starting = page == null;
                if (starting) page = UUID.randomUUID();
                readers.removeIf(id -> members.stream().noneMatch(member -> member.getUUID().equals(id)));
                for (var member : members) {
                    if (starting || !watching.containsKey(member)) {
                        readers.add(member.getUUID());
                        PacketDistributor.sendToPlayer(member, new CinemaReadingPayload(page, reading.text(), reading.color()));
                    }
                }
                if (!readers.isEmpty()) return false;
                elapsed = reading.resume();
                nextReading++;
                page = null;
            }
        }

        private boolean playResponses(Audience audience, List<ServerPlayer> members, List<ServerPlayer> visitors, boolean paused) {
            if (reactionDelay > 0) {
                if (!paused) reactionDelay--;
                return true;
            }
            while (!responses.cues.isEmpty() && responses.cues.peek().tick() <= elapsed) {
                var cue = responses.cues.element();
                var guest = cue.guest();
                var host = visitors.stream().filter(p -> p.getUUID().equals(guest.host())).findFirst().orElse(null);
                var action = cue.action();
                if (host != null && participants.contains(guest.host())) {
                    switch (action.op()) {
                        case "speak", "message", "general" -> {
                            if (awaitGuestPage(cue, members)) return true;
                        }
                        case "pause" -> reactionDelay = action.value();
                        case "sound" -> {
                            var sound = new CinemaAudioPayload(false, new ResourceLocation(action.key()));
                            for (var viewer : members) PacketDistributor.sendToPlayer(viewer, sound);
                        }
                        case "film_points" -> CinemaAttendance.awardResponse(host, guest.npc(), false, action.value());
                        case "finish_snack" -> {
                            CinemaAttendance.awardResponse(host, guest.npc(), true, action.value());
                            if (action.value() > 0) CinemaInvitations.eat(host, audience.venue);
                        }
                        case "emote", "jump", "shake", "bite" -> CinemaInvitations.perform(host, audience.venue, action.op(), action.value());
                    }
                } else if (guestPage != null && awaitGuestPage(cue, members)) return true;
                guestPage = null;
                guestReaders.clear();
                responses.cues.remove();
                if (reactionDelay > 0) return true;
            }
            return false;
        }

        private boolean awaitGuestPage(CinemaAudienceResponses.Cue cue, List<ServerPlayer> members) {
            var guest = cue.guest();
            boolean starting = guestPage == null;
            if (starting) guestPage = UUID.randomUUID();
            guestReaders.removeIf(id -> members.stream().noneMatch(p -> p.getUUID().equals(id)));
            for (var viewer : members) {
                if (!starting && watching.containsKey(viewer)) continue;
                guestReaders.add(viewer.getUUID());
                int friendship = com.stardew.craft.npc.runtime.NpcFriendshipDataManager.get(viewer.serverLevel())
                        .getPointsForNpc(viewer.getUUID(), guest.npc());
                boolean portrait = cue.action().op().equals("speak");
                var context = new CinemaReadingPayload.Guest(guest.npc(), reel.orElseThrow().title(), guest.snack(),
                        portrait, cue.action().op().equals("general"), friendship, portrait && guest.npc().equals("dwarf")
                        && !com.stardew.craft.shop.DwarfService.canUnderstandDwarves(viewer));
                PacketDistributor.sendToPlayer(viewer, new CinemaReadingPayload(guestPage, cue.action().key(), -1, context));
            }
            return !guestReaders.isEmpty();
        }

        private void playAudio(Audience audience, List<ServerPlayer> members, boolean holdingScene) {
            if (reel.isEmpty() || reel.get().audio().isEmpty()) return;
            for (var member : members) {
                var last = watching.get(member);
                if (last == null || !audience.equals(last.audience))
                    PacketDistributor.sendToPlayer(member, new CinemaAudioPayload(true, track));
            }
            if (holdingScene) return;
            var cues = reel.get().audio();
            while (nextAudio < cues.size() && cues.get(nextAudio).tick() <= elapsed) {
                var cue = cues.get(nextAudio++);
                var packet = new CinemaAudioPayload(cue.music(), cue.sound());
                if (cue.music()) {
                    // A viewer joining later resumes the background, without replaying a missed single cue.
                    track = cue.loop() ? cue.sound() : CinemaAudioPayload.SILENCE;
                    if (!cue.loop()) packet = new CinemaAudioPayload(CinemaAudioPayload.Playback.FINITE_MUSIC, cue.sound());
                }
                for (var member : members) PacketDistributor.sendToPlayer(member, packet);
            }
        }

        boolean play(Audience audience, List<ServerPlayer> members, List<ServerPlayer> visitors) {
            // A late spectator sees the current frame but cannot earn attendance by walking in at the credits.
            participants.removeIf(id -> visitors.stream().noneMatch(p -> p.getUUID().equals(id)));
            if (background != null) {
                boolean seated = true;
                for (var viewer : visitors) {
                    boolean ready = background.takeSeats(viewer, audienceSeated);
                    if (!ready) seated = false;
                }
                if (!audienceSeated && !seated) return false;
                audienceSeated = true;
            }
            boolean clockPaused = StardewTimePauseService.shouldPauseLevel(com.stardew.craft.port.PortJava.getFirst(visitors).serverLevel());
            boolean reacting = updateReading(audience, members, visitors, clockPaused);
            playAudio(audience, members, reacting);
            if (elapsed < 0) {
                var lead = new Image(audience, -1, clockPaused);
                for (var member : members) watching.put(member, lead);
                if (!clockPaused) elapsed++;
                return false;
            }
            int running=elapsed;
            if (running>=duration && !reacting) {
                for (var p:visitors) {
                    if (!participants.contains(p.getUUID()) && !members.contains(p)) continue;
                    if (reel.isPresent() && participants.contains(p.getUUID())) {
                        CinemaAttendance.finish(p, film);
                    }
                    off(p);
                    CinemaAuditorium.dismiss(p,audience.venue,reel.isPresent());
                }
                return true;
            }
            var feature=reel.orElseThrow();
            int offset=reacting ? Math.max(0, running-1) : running, index=-1;
            var shot=feature.shots().get(0);
            for (var next:feature.shots()) {
                index++;
                if (offset<next.ticks()) { shot=next; break; }
                offset-=next.ticks();
            }
            boolean awaitingPage = page != null && running >= feature.readings().get(nextReading).resume() - 1;
            boolean paused=reacting || awaitingPage || clockPaused;
            var image=new Image(audience,index,paused);
            for (var member:members) {
                if (!image.equals(watching.put(member,image)))
                    PacketDistributor.sendToPlayer(member,new CinemaProjectionPayload(audience.venue.portal,shot,offset,running,paused));
            }
            if (!paused) elapsed++;
            return false;
        }
    }

    public static void acknowledge(ServerPlayer viewer, UUID page) {
        var image = watching.get(viewer);
        if (image == null) return;
        var show = shows.get(image.audience);
        if (show != null && page.equals(show.guestPage)) show.guestReaders.remove(viewer.getUUID());
        if (show != null && page.equals(show.page)) show.readers.remove(viewer.getUUID());
    }

    private static void off(ServerPlayer p) {
        if (watching.remove(p)!=null) PacketDistributor.sendToPlayer(p,CinemaProjectionPayload.off());
    }

    @SubscribeEvent public static void tick(ServerTickEvent.Post event) {
        if (shows.isEmpty() && event.getServer().getTickCount()%5!=0) return;
        var present = new HashMap<Audience,List<ServerPlayer>>();
        var inHall = new HashMap<Audience,List<ServerPlayer>>();
        for (var p:event.getServer().getPlayerList().getPlayers()) {
            Audience projection = null;
            for (var venue:CinemaAdmission.values()) {
                boolean hall = CinemaAuditorium.contains(venue, p);
                if ((!hall && !venue.inside(p)) || !CinemaAuditorium.admitted(p,venue) || CinemaAuditorium.afterShow(p)) continue;
                var group = new Audience(CommunityCenterOwnership.progressKey(p.getUUID()), venue, StardewTimeManager.get().getAbsoluteDay());
                present.computeIfAbsent(group, k -> new ArrayList<>()).add(p);
                if (hall && CinemaAuditorium.prepare(p.serverLevel(),venue)) {
                    inHall.computeIfAbsent(group, k -> new ArrayList<>()).add(p);
                    projection = group;
                }
                break;
            }
            var old=watching.get(p);
            if (old!=null && !old.audience.equals(projection)) off(p);
        }
        shows.keySet().retainAll(present.keySet());
        var stillWaiting = new HashMap<ServerPlayer, Waiting>();
        present.forEach((audience,visitors)->{
            var members = inHall.getOrDefault(audience, List.of());
            var show=shows.get(audience);
            if (show==null) {
                if (members.isEmpty()) return;
                var ready = members.stream().filter(p -> CinemaAuditorium.seat(p, audience.venue) != null
                        && CinemaInvitations.ready(p, audience.venue)).toList();
                if (ready.size() < visitors.size()) {
                    var count = new Waiting(ready.size(), visitors.size());
                    for (var viewer : ready) {
                        stillWaiting.put(viewer, count);
                        if (!count.equals(waiting.get(viewer))) viewer.displayClientMessage(net.minecraft.network.chat.Component.translatable(
                                "stardewcraft.festival.ready_check", count.ready(), count.visitors()), true);
                    }
                    return;
                }
                show=new Show(members,audience.venue);
                shows.put(audience,show);
            }
            if (show.play(audience,members,visitors)) shows.remove(audience);
        });
        waiting = stillWaiting;
    }

    @SubscribeEvent public static void stop(ServerStoppedEvent event) { shows.clear(); watching.clear(); waiting = Map.of(); CinemaBackground.stop(); }
}
