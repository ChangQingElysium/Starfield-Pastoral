package com.stardew.craft.communitycenter;

import com.stardew.craft.port.PortItemData;
import com.stardew.craft.communitycenter.state.CommunityCenterOwnership;
import com.stardew.craft.communitycenter.state.CommunityCenterSavedData;
import com.stardew.craft.communitycenter.state.FarmCinema;
import com.stardew.craft.cutscene.runtime.EventActorEntity;
import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.entity.npc.StardewNpcEntity;
import com.stardew.craft.festival.FestivalService;
import com.stardew.craft.gingerisland.LeoMainlandArrival;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.port.net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import com.stardew.craft.port.net.minecraft.world.item.component.CustomModelData;
import com.stardew.craft.communitycenter.block.CinemaPosterBlock;
import com.stardew.craft.npc.runtime.NpcInteractionService;
import com.stardew.craft.network.payload.OpenNpcDialogueScreenPayload;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;
import net.minecraft.util.Mth;
import com.stardew.craft.network.ObjectDialogueService;
import com.stardew.craft.npc.data.NpcSocialRules;
import com.stardew.craft.npc.runtime.NpcFriendshipDataManager;
import com.stardew.craft.shop.DwarfService;
import com.stardew.craft.time.StardewTimeManager;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.event.entity.player.PlayerEvent;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

@EventBusSubscriber(modid = "stardewcraft")
public final class CinemaInvitations {
    private static final String KEY = "stardewcraft:cinema_invitations";
    private static final String SOURCE = "stardewcraft.cinema.source.";
    private static final Map<ServerPlayer, Map<UUID, Guest>> guests = new WeakHashMap<>();
    private CinemaInvitations() {}

    private static CompoundTag today(ServerPlayer player) {
        var row = CommunityCenterSavedData.get(player.serverLevel()).getAddonData(player.getUUID(), KEY);
        int day = StardewTimeManager.get().getAbsoluteDay();
        if (row != null && row.getInt("Day") == day) return row;
        var fresh = new CompoundTag();
        fresh.putInt("Day", day);
        fresh.put("Guests", new CompoundTag());
        return fresh;
    }

    private static CompoundTag ownGuest(ServerPlayer player, CompoundTag day) {
        return day.getCompound("Guests").getCompound(player.getStringUUID());
    }

    static net.minecraft.network.chat.Component guestName(ServerPlayer player) {
        return net.minecraft.network.chat.Component.translatable("entity.stardewcraft.npc." + ownGuest(player, today(player)).getString("Npc"));
    }

    static String snackRefusal(ServerPlayer player, CinemaAdmission venue) {
        if (CinemaAuditorium.afterShow(player)) return "stardewcraft.cinema.snack.after";
        if (CinemaScreenings.playing(player, venue))
            return "stardewcraft.cinema.snack.closed";
        var guest = ownGuest(player, today(player));
        if (guest.getInt("Portal") != venue.portal) return "stardewcraft.cinema.snack.no_guest";
        return guest.contains("Snack") ? "stardewcraft.cinema.snack.already" : null;
    }

    static boolean orderSnack(ServerPlayer player, CinemaAdmission venue, String item, int price) {
        var day = today(player);
        var guest = ownGuest(player, day);
        if (guest.getInt("Portal") != venue.portal || guest.contains("Snack") || price < 0
                || !com.stardew.craft.player.PlayerStardewDataAPI.removeMoney(player, price)) return false;
        guest.putString("Snack", item);
        CommunityCenterSavedData.get(player.serverLevel()).putAddonData(player.getUUID(), KEY, day);
        return true;
    }

    private enum Invitation {
        ACCEPTED, NO_THEATER, CANT_INVITE, DIVORCED, WATCHED, FESTIVAL, CLOSED, BOOKED, CLAIMED, GUEST_WATCHED
    }

    private static Invitation invitation(ServerPlayer player, String id, CompoundTag list) {
        var clock = StardewTimeManager.get();
        if (CinemaBoxOfficeView.openSite(player) == FarmCinema.Site.NONE
                || ("dwarf".equals(id) && !DwarfService.canUnderstandDwarves(player))
                || ("leo".equals(id) && !LeoMainlandArrival.hasMovedIn(player.serverLevel()))
                || ("krobus".equals(id) && (clock.getCurrentDay()-1)%7 == 4)) return Invitation.NO_THEATER;
        if (!NpcSocialRules.canSocialize(id, player)) return Invitation.CANT_INVITE;
        var friend = NpcFriendshipDataManager.get(player.serverLevel()).get(player.getUUID(), id);
        if (!NpcSocialRules.isMet(friend)) return Invitation.NO_THEATER;
        if (friend.isDivorced()) return Invitation.DIVORCED;
        if (CinemaAttendance.watched(player)) return Invitation.WATCHED;
        if (FestivalService.isFestivalDay()) return Invitation.FESTIVAL;
        if (clock.getCurrentTime() > 21*60) return Invitation.CLOSED;
        if (list.contains(player.getStringUUID())) return Invitation.BOOKED;
        for (var farmer : list.getAllKeys())
            if (id.equals(list.getCompound(farmer).getString("Npc"))) return Invitation.CLAIMED;
        if (CinemaAttendance.guestWatched(player, id)) return Invitation.GUEST_WATCHED;
        return Invitation.ACCEPTED;
    }

    public static boolean canInvite(ServerPlayer player, String npcId) {
        return invitation(player, npcId, today(player).getCompound("Guests")) == Invitation.ACCEPTED;
    }

    private static String acceptedLine(ServerPlayer player, String id) {
        var friend = NpcFriendshipDataManager.get(player.serverLevel()).get(player.getUUID(), id);
        if (friend.isMarried() && switch (id) {
            case "abigail", "penny", "haley", "emily", "leah", "maru", "alex", "sam", "sebastian", "shane", "elliott", "harvey" -> true;
            default -> false;
        }) return SOURCE + "movieinvite_spouse_" + id;
        String personal = NpcInteractionService.dialogueEntry(player, id, "MovieInvitation");
        if (personal != null) return personal;
        String fallback = SOURCE + "movieinvite_invited";
        if (java.util.Set.of("sandy", "dwarf", "krobus", "wizard").contains(id)) return fallback + "_" + id;
        var profile = com.stardew.craft.npc.data.NpcDataRegistry.capabilities().get(id);
        if (profile != null && profile.manners() == com.stardew.craft.npc.data.NpcCapabilityProfile.MANNERS_RUDE) return fallback + "_rude";
        if (profile != null && profile.age() == com.stardew.craft.npc.data.NpcCapabilityProfile.AGE_CHILD) return fallback + "_child";
        return fallback;
    }

    private static String rejection(ServerPlayer player, String id, String specific, String fallback) {
        String line = NpcInteractionService.dialogueEntry(player, id, "RejectMovieTicket_" + specific);
        if (line == null) line = NpcInteractionService.dialogueEntry(player, id, "RejectMovieTicket");
        return line != null ? line : SOURCE + fallback;
    }

    public static boolean offer(ServerPlayer player, StardewNpcEntity npc, String id, InteractionHand hand) {
        var ticket = player.getItemInHand(hand);
        if (!ticket.is(ModItems.MOVIE_TICKET.get())) return false;
        var row = today(player);
        var list = row.getCompound("Guests");
        var farmer = player.getStringUUID();
        switch (invitation(player, id, list)) {
            case NO_THEATER -> ObjectDialogueService.show(player, SOURCE + "movieinvite_notheater", npc.getName());
            case CANT_INVITE -> ObjectDialogueService.show(player, SOURCE + "movieinvite_cantinvite", npc.getName());
            case WATCHED -> ObjectDialogueService.show(player, SOURCE + "movieinvite_farmeralreadyseen");
            case FESTIVAL -> ObjectDialogueService.show(player, SOURCE + "movieinvite_festival");
            case CLOSED -> ObjectDialogueService.show(player, SOURCE + "movieinvite_closed");
            case BOOKED -> ObjectDialogueService.show(player, SOURCE + "movieinvite_alreadyinvitedsomeone", guestName(player));
            case DIVORCED -> NpcInteractionService.showInvitationReply(player, npc, rejection(player, id, "Divorced", "divorced_gift"));
            case CLAIMED -> NpcInteractionService.showInvitationReply(player, npc,
                    rejection(player, id, "AlreadyInvitedBySomeoneElse", "movieinvite_invitedbysomeoneelse"));
            case GUEST_WATCHED -> NpcInteractionService.showInvitationReply(player, npc,
                    rejection(player, id, "AlreadyWatchedThisWeek", "movieinvite_alreadyseen"));
            case ACCEPTED -> {
                var invite = new CompoundTag();
                invite.putString("Npc", id);
                list.put(farmer, invite);
                CommunityCenterSavedData.get(player.serverLevel()).putAddonData(player.getUUID(), KEY, row);
                ticket.shrink(1);
                player.getInventory().setChanged();
                player.inventoryMenu.broadcastChanges();
                player.playNotifySound(com.stardew.craft.sound.ModSounds.GIVE_GIFT.get(),
                        net.minecraft.sounds.SoundSource.PLAYERS, 1, 1);
                NpcInteractionService.showInvitationReply(player, npc, acceptedLine(player, id));
            }
        }
        return true;
    }

    static void entered(ServerPlayer player, CinemaAdmission venue) {
        var row = today(player);
        var list = row.getCompound("Guests");
        if (!list.contains(player.getStringUUID())) return;
        var invitation = list.getCompound(player.getStringUUID());
        if (invitation.getBoolean("VisitEnded") || invitation.getInt("Portal") == venue.portal) return;
        boolean[] occupied = new boolean[8];
        for (String key : list.getAllKeys()) {
            var other = list.getCompound(key);
            int slot = other.getInt("Slot");
            if (other.getInt("Portal") == venue.portal && slot >= 0 && slot < occupied.length) occupied[slot] = true;
        }
        for (int slot = 0; slot < occupied.length; slot++) {
            if (occupied[slot]) continue;
            invitation.putInt("Portal", venue.portal);
            invitation.putInt("Slot", slot);
            CommunityCenterSavedData.get(player.serverLevel()).putAddonData(player.getUUID(), KEY, row);
            return;
        }
    }

    static void departed(ServerPlayer player, CinemaAdmission venue) {
        var day = today(player);
        var invite = ownGuest(player, day);
        if (invite.getInt("Portal") != venue.portal) return;
        invite.putBoolean("VisitEnded", true);
        invite.remove("Portal");
        invite.remove("Slot");
        neighbours.remove(player);
        CommunityCenterSavedData.get(player.serverLevel()).putAddonData(player.getUUID(), KEY, day);
    }

    static CompoundTag patron(ServerPlayer player, CinemaAdmission venue) {
        var guest=ownGuest(player,today(player));
        return guest.getInt("Portal")==venue.portal ? guest : new CompoundTag();
    }

    static void eat(ServerPlayer host, CinemaAdmission venue) {
        var day=today(host);
        var guest=ownGuest(host,day);
        if (guest.getInt("Portal")!=venue.portal || !guest.contains("Snack") || guest.getBoolean("Eaten")) return;
        guest.putBoolean("Eaten",true);
        CommunityCenterSavedData.get(host.serverLevel()).putAddonData(host.getUUID(),KEY,day);
    }

    static void perform(ServerPlayer host, CinemaAdmission venue, String action, int value) {
        for (var viewer : CommunityCenterOwnership.onlineFarmers(host)) {
            if (!CinemaAuditorium.contains(venue, viewer)) continue;
            var actors = guests.get(viewer);
            var actor = actors == null ? null : actors.get(host.getUUID());
            if (actor == null || !actor.cinemaSeated()) continue;
            switch (action) {
                case "bite" -> actor.beginCinemaBite();
                case "emote" -> PacketDistributor.sendToPlayer(viewer,
                        new com.stardew.craft.network.payload.EmoteBroadcastPayload(actor.getId(), value));
                case "jump", "shake" -> PacketDistributor.sendToPlayer(viewer,
                        new com.stardew.craft.network.payload.CinemaActorMotionPayload(actor.getId(), value));
                default -> throw new IllegalArgumentException("Unknown cinema motion " + action);
            }
        }
    }

    static boolean invited(ServerPlayer player, CinemaAdmission venue) {
        return ownGuest(player, today(player)).getInt("Portal") == venue.portal;
    }

    private record Neighbours(BlockPos host, BlockPos guest) {}
    private static final Map<ServerPlayer, Neighbours> neighbours = new WeakHashMap<>();

    static java.util.Set<String> invitedNames(ServerPlayer viewer) {
        var rows = today(viewer).getCompound("Guests");
        var names = new java.util.HashSet<String>();
        for (var key : rows.getAllKeys()) {
            var invite = rows.getCompound(key);
            if (!invite.getBoolean("VisitEnded")) names.add(invite.getString("Npc"));
        }
        return names;
    }

    static java.util.Set<BlockPos> bookedForShow(ServerPlayer buyer, CinemaAdmission venue) {
        var occupied = occupiedSeats(buyer, venue);
        var seat = CinemaAuditorium.seat(buyer, venue);
        if (seat != null) occupied.add(seat);
        var pair = neighbours.get(buyer);
        if (pair != null && pair.host.equals(seat) && invited(buyer, venue)) occupied.add(pair.guest);
        return occupied;
    }

    private static java.util.Set<BlockPos> occupiedSeats(ServerPlayer buyer, CinemaAdmission venue) {
        var occupied = new java.util.HashSet<>(CinemaScreenings.reservedSeats(buyer, venue));
        for (var other : buyer.serverLevel().players()) {
            if (other == buyer) continue;
            var seated = CinemaAuditorium.seat(other, venue);
            if (seated != null) occupied.add(seated);
        }
        for (var host : CommunityCenterOwnership.onlineFarmers(buyer)) {
            if (host == buyer) continue;
            var pair = neighbours.get(host);
            if (pair != null && invited(host, venue)
                    && (pair.host.equals(CinemaAuditorium.seat(host, venue)) || CinemaScreenings.playing(host, venue)))
                occupied.add(pair.guest);
        }
        return occupied;
    }

    private static BlockPos reserveNeighbour(ServerPlayer host, CinemaAdmission venue, BlockPos seat,
                                              java.util.Set<BlockPos> occupied) {
        var previous = neighbours.get(host);
        if (previous != null && seat.equals(previous.host) && !occupied.contains(previous.guest)
                && CinemaAuditorium.isSeat(host.serverLevel(), venue, previous.guest)) return previous.guest;
        for (var adjacent : new BlockPos[]{seat.east(), seat.west()}) {
            if (CinemaAuditorium.isSeat(host.serverLevel(), venue, adjacent) && !occupied.contains(adjacent)) {
                neighbours.put(host, new Neighbours(seat, adjacent));
                return adjacent;
            }
        }
        neighbours.remove(host);
        return null;
    }

    static boolean needsBothSeats(ServerPlayer buyer, CinemaAdmission venue, BlockPos chair) {
        var occupied = occupiedSeats(buyer, venue);
        if (occupied.contains(chair)) return true;
        if (!invited(buyer, venue)) return false;
        var pair = neighbours.get(buyer);
        if (pair != null && CinemaScreenings.playing(buyer, venue)) return chair.equals(pair.guest);
        return reserveNeighbour(buyer, venue, chair, occupied) == null;
    }

    static boolean ready(ServerPlayer host, CinemaAdmission venue) {
        if (!invited(host,venue)) return true;
        var actors = guests.get(host);
        var own = actors == null ? null : actors.get(host.getUUID());
        var pair = neighbours.get(host);
        return own != null && pair != null && pair.host.equals(CinemaAuditorium.seat(host, venue))
                && pair.guest.equals(own.chair) && own.cinemaSeated()
                && (own.cinemaSeatProgress(0) == 1 || "george".equals(own.getNpcId()));
    }

    private static CinemaAdmission room(ServerPlayer player) {
        for (var venue : CinemaAdmission.values()) {
            if (venue.inside(player) || CinemaAuditorium.contains(venue,player)) return venue;
        }
        return null;
    }

    private static void clear(ServerPlayer viewer) {
        var shown = guests.remove(viewer);
        if (shown != null) shown.values().forEach(Guest::discard);
    }

    /** Each observer sees only their own farm's guests. The town NPC keeps its regular schedule. */
    @SubscribeEvent public static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer viewer) || viewer.tickCount%10 != 0) return;
        var venue = room(viewer);
        CinemaBackground.checkVisit(viewer, venue);
        if (venue == null) { clear(viewer); return; }
        var invited = today(viewer).getCompound("Guests");
        var farm = CommunityCenterOwnership.progressKey(viewer.getUUID());
        var shown = guests.computeIfAbsent(viewer, ignored -> new HashMap<>());
        var present = new java.util.HashSet<UUID>();
        for (var host : CommunityCenterOwnership.onlineFarmers(viewer)) {
            if (room(host) != venue) continue;
            var row = invited.getCompound(host.getStringUUID());
            if (row.getInt("Portal") != venue.portal) continue;
            present.add(host.getUUID());
            String id = row.getString("Npc");
            String snack = !row.getBoolean("Eaten") && row.contains("Snack") && CinemaScreenings.snackServed(host, venue)
                    ? row.getString("Snack") : "";
            var existing = shown.get(host.getUUID());
            if (existing != null && existing.isAlive() && existing.farm.equals(farm)
                    && existing.venue == venue && existing.getNpcId().equals(id)) {
                existing.follow(host);
                existing.carry(snack);
                continue;
            }
            if (existing != null) existing.discard();
            var actor = new Guest(viewer, farm, venue, id, row.getInt("Slot"));
            actor.follow(host);
            actor.carry(snack);
            if (viewer.serverLevel().addFreshEntity(actor)) shown.put(host.getUUID(), actor);
        }
        shown.entrySet().removeIf(entry -> {
            if (present.contains(entry.getKey())) return false;
            entry.getValue().discard();
            return true;
        });
    }

    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            clear(player);
            CinemaBackground.clear(player);
            neighbours.remove(player);
        }
    }

    static class Guest extends EventActorEntity implements CinemaInteractionTarget {
        private String carriedOrder;
        final UUID viewer;
        final UUID farm;
        final CinemaAdmission venue;

        final java.util.ArrayDeque<Vec3> route = new java.util.ArrayDeque<>();
        final Vec3 lobby;
        boolean inHall;
        BlockPos chair;
        boolean routing;
        boolean turningToScreen;
        boolean gettingUp;
        final float lobbyYaw;
        int faceViewerTicks;
        int facingTicks;
        String pendingLine;
        int lastFilm = -1;
        CinemaReel programme;

        Guest(ServerPlayer viewer, UUID farm, CinemaAdmission venue, String id, int slot) {
            this(viewer, farm, venue, id, waitingSpot(viewer, venue, slot));
        }

        record WaitingSpot(Vec3 point, float yaw) {}

        private static WaitingSpot waitingSpot(ServerPlayer viewer, CinemaAdmission venue, int slot) {
            // Two groups stand in the open space between the aisle and the waiting seats.
            double side = (slot%2 == 0) == (venue == CinemaAdmission.CENTER) ? -1 : 1;
            Vec3 spot = venue.door.inside().add(side * 2.65, -1, -4.1-(slot/2)*1.6);
            float yaw = side < 0 ? -65 : 65;
            if (venue.serviceLayout(viewer.level())) {
                // Keep the till, crane controls and two-block central aisle accessible with all eight guests.
                boolean counterSide = slot % 2 == 0;
                var o = venue.origin();
                spot = new Vec3(o.getX() + (counterSide ? 6.65 : 11.45), o.getY()+1, o.getZ()+6.15+(slot/2)*1.65);
                yaw = counterSide ? 150 : 60;
            }
            return new WaitingSpot(spot, yaw);
        }

        Guest(ServerPlayer viewer, UUID farm, CinemaAdmission venue, String id, WaitingSpot waiting) {
            super(ModEntities.EVENT_ACTOR.get(), viewer.serverLevel());
            this.viewer = viewer.getUUID();
            this.farm = farm;
            this.venue = venue;
            setNpcId(id);
            useScriptedBodyYaw();
            var spot = waiting.point();
            float yaw = waiting.yaw();
            this.lobby = spot;
            this.lobbyYaw = yaw;
            moveTo(spot.x,spot.y,spot.z,yaw,0);
            yBodyRot = yaw;
            setYHeadRot(yaw);
        }

        void follow(ServerPlayer host) {
            boolean hall = CinemaAuditorium.contains(venue,host) && !CinemaAuditorium.afterShow(host);
            BlockPos hostSeat = hall ? CinemaAuditorium.seat(host,venue) : null;
            var pair = neighbours.get(host);
            // Every viewer sees the invited guest keep the opening seat, even when the host changes rows.
            if (pair != null && !CinemaAuditorium.afterShow(host) && CinemaScreenings.playing(host,venue)) {
                takePlace(true, pair.guest);
                return;
            }
            BlockPos target = null;
            if (hostSeat != null) {
                target = pair != null && hostSeat.equals(pair.host) ? pair.guest
                        : reserveNeighbour(host, venue, hostSeat, occupiedSeats(host, venue));
            }
            takePlace(hall, target);
        }

        void takePlace(boolean hall, BlockPos target) {
            if (hall == inHall && java.util.Objects.equals(target,chair)) return;
            var origin = CinemaAuditorium.origin(venue);
            double floor = origin.getY()+1;
            // The paired doorway and the gap between seat columns 7 and 10 share this centerline.
            double aisle = origin.getX() + 9.0;
            faceViewerTicks = 0;
            pendingLine = null;
            turningToScreen = false;
            route.clear();
            stopWalking();
            boolean serviceFoyer = venue.serviceLayout(level());
            boolean insideHall = getZ() < venue.origin().getZ();
            if (insideHall && chair != null && Math.abs(getZ() - (chair.getZ() - .5)) <= .7) {
                // A reserved chair may still be across the room. Only leave the row we actually reached.
                route.add(new Vec3(getX(), floor, chair.getZ() - .5));
                route.add(new Vec3(aisle, floor, chair.getZ() - .5));
            }
            if (serviceFoyer && !insideHall) {
                // Join the aisle from the public side before passing the end of the counter.
                route.add(new Vec3(aisle, floor, getZ()));
            }
            if (hall != insideHall) {
                if (!insideHall && !serviceFoyer) route.add(new Vec3(aisle,floor,venue.origin().getZ()+2.6));
                route.add(new Vec3(aisle,floor,origin.getZ()+16));
            }
            if (!hall) {
                route.add(new Vec3(aisle,floor,serviceFoyer ? lobby.z : venue.origin().getZ()+2.6));
                route.add(lobby);
            } else if (target != null) {
                route.add(new Vec3(aisle,floor,target.getZ()-.5));
                route.add(new Vec3(target.getX()+.5,floor,target.getZ()-.5));
                // A wheelchair occupies the empty space in front of the companion chair.
                if (!"george".equals(getNpcId()))
                    route.add(new Vec3(target.getX()+.5, floor, target.getZ() + CinemaAuditorium.GUEST_STANDING_Z));
            } else route.add(new Vec3(aisle,floor,origin.getZ()+15.5));
            setCinemaSeated(false);
            inHall=hall;
            chair=target;
            routing=true;
            gettingUp = cinemaSeatProgress(0) > 0 && !"george".equals(getNpcId());
            if (!gettingUp) walkTo(route.peek(),.078);
        }

        @Override public void tick() {
            super.tick();
            if (gettingUp) {
                if (cinemaSeatProgress(0) > 0) return;
                gettingUp = false;
                walkTo(route.peek(), .078);
            }
            if (turningToScreen) {
                turnTo(180);
                if (Math.abs(Mth.wrapDegrees(getYRot()-180)) < 1) {
                    turningToScreen = false;
                    setCinemaSeated(true);
                }
                return;
            }
            if (faceViewerTicks > 0 && !routing) {
                faceViewerTicks--;
                if (level().getPlayerByUUID(viewer) instanceof ServerPlayer guestViewer && canInteract(guestViewer)) {
                    double dx = guestViewer.getX() - getX();
                    double dz = guestViewer.getZ() - getZ();
                    float targetYaw = dx * dx + dz * dz < .001 ? getYRot() : (float) Math.toDegrees(Math.atan2(-dx, dz));
                    turnTo(targetYaw);
                    if (pendingLine != null) {
                        // Let the tracked actor finish turning on the client before dialogue can pause the world.
                        facingTicks = Math.abs(Mth.wrapDegrees(targetYaw - getYRot())) < 2 ? facingTicks + 1 : 0;
                        if (facingTicks >= 4) {
                            String npc = getNpcId();
                            int points = NpcInteractionService.talkToVisitingActor(guestViewer, npc);
                            PacketDistributor.sendToPlayer(guestViewer, new OpenNpcDialogueScreenPayload(
                                    npc, pendingLine, points, "", "dwarf".equals(npc) && !DwarfService.canUnderstandDwarves(guestViewer)));
                            pendingLine = null;
                        }
                    }
                } else {
                    pendingLine = null;
                    faceViewerTicks = 0;
                }
                if (faceViewerTicks == 0) pendingLine = null;
            }
            if (!routing && !inHall && faceViewerTicks == 0) turnTo(lobbyYaw);
            if (!routing || route.isEmpty() || position().distanceToSqr(route.peek()) > 1e-8) return;
            route.remove();
            if (!route.isEmpty()) {
                walkTo(route.peek(),.078);
                return;
            }
            routing=false;
            stopWalking();
            if (chair != null) {
                turningToScreen = true;
            }
        }

        private void turnTo(float target) {
            float yaw = Mth.approachDegrees(getYRot(), target, 12);
            setYRot(yaw);
            setYBodyRot(yaw);
            setYHeadRot(yaw);
        }

        private String conversation(ServerPlayer player) {
            int film = CinemaPosterBlock.movie(player, false);
            if (lastFilm != film) {
                programme = CinemaReel.load(player.server, film).orElse(null);
                lastFilm = film;
            }
            if (programme == null) return null;
            var guestsHere = guests.getOrDefault(player, java.util.Map.of()).values();
            for (var line : programme.guestDialogue().getOrDefault(getNpcId(), java.util.List.of())) {
                if (line.with().stream().allMatch(id -> CinemaBackground.present(player, id) || guestsHere.stream().anyMatch(guest -> id.equals(guest.getNpcId())))) {
                    String key = CinemaAuditorium.afterShow(player) ? line.after() : line.before();
                    return OpenNpcDialogueScreenPayload.cinemaGuestLine(key, programme.title());
                }
            }
            return null;
        }

        void carry(String snack) {
            if (snack.equals(carriedOrder)) return;
            int slot = CinemaMenu.slot(snack);
            var held = switch (slot) {
                case 4 -> ModItems.CINEMA_PIZZA.get().getDefaultInstance();
                case 8 -> ModItems.CINEMA_POPCORN.get().getDefaultInstance();
                case 0, 1, 2, 3, 5, 6, 7, 9, 10, 11, 12, 13, 14, 15, 16, 17, 18, 19, 20, 21, 22, 23 -> {
                    var food = ModItems.CINEMA_POPCORN.get().getDefaultInstance();
                    PortItemData.set(food, DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(slot == 0 ? CinemaMenu.COTTON_CANDY_MODEL : slot));
                    yield food;
                }
                default -> ItemStack.EMPTY;
            };
            setCinemaSnack(held);
            carriedOrder = snack;
        }

        @Override public boolean broadcastToPlayer(ServerPlayer player) {
            return player.getUUID().equals(viewer) && super.broadcastToPlayer(player);
        }

        @Override public boolean canInteract(ServerPlayer visitor) {
            return visitor.getUUID().equals(viewer) && venue.inside(visitor)
                    && farm.equals(CommunityCenterOwnership.progressKey(viewer)) && distanceToSqr(visitor) <= 25
                    && !routing && !inHall && CinemaAuditorium.admitted(visitor, venue);
        }

        @Override public InteractionResult mobInteract(Player player, InteractionHand hand) {
            if (player instanceof ServerPlayer visitor && hand == net.minecraft.world.InteractionHand.MAIN_HAND && canInteract(visitor)) {
                if (pendingLine == null) {
                    pendingLine = conversation(visitor);
                    if (pendingLine == null) return InteractionResult.PASS;
                    facingTicks = 0;
                    faceViewerTicks = 100;
                }
            }
            return InteractionResult.SUCCESS;
        }
    }
}
