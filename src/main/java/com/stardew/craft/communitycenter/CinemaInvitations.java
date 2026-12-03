package com.stardew.craft.communitycenter;

import com.stardew.craft.communitycenter.state.CommunityCenterOwnership;
import com.stardew.craft.communitycenter.state.CommunityCenterSavedData;
import com.stardew.craft.communitycenter.state.FarmCinema;
import com.stardew.craft.cutscene.runtime.EventActorEntity;
import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.entity.npc.StardewNpcEntity;
import com.stardew.craft.festival.FestivalService;
import com.stardew.craft.gingerisland.LeoMainlandArrival;
import com.stardew.craft.item.ModItems;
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
    private static final String TEXT = "stardewcraft.cinema.invite.";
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

    private static String refusal(ServerPlayer player, String id) {
        if (CinemaAttendance.watched(player) || CinemaAttendance.guestWatched(player,id)) return "week_complete";
        if (CinemaBoxOfficeView.openSite(player) == FarmCinema.Site.NONE) return "no_venue";
        var time = StardewTimeManager.get();
        if (FestivalService.isFestivalDay() || time.getCurrentTime() > 21*60) return "not_today";
        if (!NpcSocialRules.canSocialize(id, player)
                || ("dwarf".equals(id) && !DwarfService.canUnderstandDwarves(player))
                || ("leo".equals(id) && !LeoMainlandArrival.hasMovedIn(player.serverLevel()))
                || ("krobus".equals(id) && (time.getCurrentDay()-1)%7 == 4)) return "declined";
        var friend = NpcFriendshipDataManager.get(player.serverLevel()).get(player.getUUID(), id);
        if (!NpcSocialRules.isMet(friend)) return "not_met";
        return friend.isDivorced() ? "declined" : null;
    }

    public static boolean offer(ServerPlayer player, StardewNpcEntity npc, String id, InteractionHand hand) {
        var ticket = player.getItemInHand(hand);
        if (!ticket.is(ModItems.MOVIE_TICKET.get())) return false;
        var row = today(player);
        var list = row.getCompound("Guests");
        var farmer = player.getStringUUID();
        String message = refusal(player, id);
        if (message == null && list.contains(farmer)) message = "already_booked";
        if (message == null && list.getAllKeys().stream().anyMatch(k -> id.equals(list.getCompound(k).getString("Npc"))))
            message = "guest_booked";
        if (message == null) {
            var invite = new CompoundTag();
            invite.putString("Npc", id);
            list.put(farmer, invite);
            CommunityCenterSavedData.get(player.serverLevel()).putAddonData(player.getUUID(), KEY, row);
            ticket.shrink(1);
            player.getInventory().setChanged();
            player.inventoryMenu.broadcastChanges();
            message = "accepted";
        }
        ObjectDialogueService.show(player, TEXT+message, npc.getName());
        return true;
    }

    static void entered(ServerPlayer player, CinemaAdmission venue) {
        var row = today(player);
        var list = row.getCompound("Guests");
        if (!list.contains(player.getStringUUID())) return;
        var invitation = list.getCompound(player.getStringUUID());
        if (invitation.getInt("Portal") == venue.portal) return;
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

    static void react(ServerPlayer host,CinemaAdmission venue,int taste,boolean eating) {
        for (var viewer : CommunityCenterOwnership.onlineFarmers(host)) {
            if (!CinemaAuditorium.contains(venue,viewer)) continue;
            var actors=guests.get(viewer);
            var patron=actors==null ? null : actors.get(host.getUUID());
            if (patron==null || !patron.cinemaSeated()) continue;
            if (eating && taste>0) patron.beginCinemaBite();
            var bubble=new com.stardew.craft.network.payload.EmoteBroadcastPayload(patron.getId(),
                    taste==2 ? 20 : taste==1 ? 56 : 40);
            com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(viewer,bubble);
        }
    }

    static boolean invited(ServerPlayer player, CinemaAdmission venue) {
        return ownGuest(player, today(player)).getInt("Portal") == venue.portal;
    }

    private record Neighbours(BlockPos host, BlockPos guest) {}
    private static final Map<ServerPlayer, Neighbours> neighbours = new WeakHashMap<>();

    private static java.util.Set<BlockPos> occupiedSeats(ServerPlayer buyer, CinemaAdmission venue) {
        var occupied = new java.util.HashSet<BlockPos>();
        for (var other : buyer.serverLevel().players()) {
            if (other == buyer) continue;
            var seated = CinemaAuditorium.seat(other, venue);
            if (seated != null) occupied.add(seated);
        }
        for (var host : CommunityCenterOwnership.onlineFarmers(buyer)) {
            if (host == buyer) continue;
            var pair = neighbours.get(host);
            if (pair != null && pair.host.equals(CinemaAuditorium.seat(host, venue)) && invited(host,venue))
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
        return occupied.contains(chair) || (invited(buyer, venue) && reserveNeighbour(buyer, venue, chair, occupied) == null);
    }

    static boolean ready(ServerPlayer host, CinemaAdmission venue) {
        if (!invited(host,venue)) return true;
        var actors = guests.get(host);
        var own = actors == null ? null : actors.get(host.getUUID());
        return own != null && own.cinemaSeated();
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
            var existing = shown.get(host.getUUID());
            if (existing != null && existing.isAlive() && existing.farm.equals(farm)
                    && existing.venue == venue && existing.getNpcId().equals(id)) {
                existing.follow(host);
                existing.carry(row.getBoolean("Eaten") ? "" : row.getString("Snack"));
                continue;
            }
            if (existing != null) existing.discard();
            var actor = new Guest(viewer, farm, venue, id, row.getInt("Slot"));
            actor.follow(host);
            actor.carry(row.getBoolean("Eaten") ? "" : row.getString("Snack"));
            if (viewer.serverLevel().addFreshEntity(actor)) shown.put(host.getUUID(), actor);
        }
        shown.entrySet().removeIf(entry -> {
            if (present.contains(entry.getKey())) return false;
            entry.getValue().discard();
            return true;
        });
    }

    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) clear(player);
    }

    private static final class Guest extends EventActorEntity {
        final UUID viewer;
        final UUID farm;
        final CinemaAdmission venue;

        final java.util.ArrayDeque<Vec3> route = new java.util.ArrayDeque<>();
        final Vec3 lobby;
        boolean inHall;
        BlockPos chair;
        boolean routing;

        Guest(ServerPlayer viewer, UUID farm, CinemaAdmission venue, String id, int slot) {
            super(ModEntities.EVENT_ACTOR.get(), viewer.serverLevel());
            this.viewer = viewer.getUUID();
            this.farm = farm;
            this.venue = venue;
            setNpcId(id);
            // Two groups stand in the open space between the aisle and the waiting seats.
            double side = (slot%2 == 0) == (venue == CinemaAdmission.CENTER) ? -1 : 1;
            Vec3 spot = venue.door.inside().add(side * 2.65, -1, -4.1-(slot/2)*1.6);
            float yaw = side < 0 ? -65 : 65;
            this.lobby = spot;
            moveTo(spot.x,spot.y,spot.z,yaw,0);
            yBodyRot = yaw;
            setYHeadRot(yaw);
        }

        void follow(ServerPlayer host) {
            boolean hall = CinemaAuditorium.contains(venue,host) && !CinemaAuditorium.afterShow(host);
            BlockPos hostSeat = hall ? CinemaAuditorium.seat(host,venue) : null;
            var pair = neighbours.get(host);
            BlockPos target = null;
            if (hostSeat != null) {
                target = pair != null && hostSeat.equals(pair.host) ? pair.guest
                        : reserveNeighbour(host, venue, hostSeat, occupiedSeats(host, venue));
            }
            if (hall == inHall && java.util.Objects.equals(target,chair)) return;
            var origin = CinemaAuditorium.origin(venue);
            double floor = origin.getY()+1;
            double aisle = origin.getX()+8.5;
            route.clear();
            if (chair != null) route.add(new Vec3(getX(),floor,chair.getZ()-.5));
            if (inHall != hall) {
                if (inHall && chair!=null) route.add(new Vec3(aisle,floor,chair.getZ()-.5));
                if (!inHall) route.add(new Vec3(aisle,floor,venue.origin().getZ()+2.6));
                route.add(new Vec3(aisle,floor,origin.getZ()+16));
            }
            if (!hall) {
                route.add(new Vec3(aisle,floor,venue.origin().getZ()+2.6));
                route.add(lobby);
            } else if (target != null) {
                if (inHall && chair != null) route.add(new Vec3(aisle,floor,chair.getZ()-.5));
                route.add(new Vec3(aisle,floor,target.getZ()-.5));
                route.add(new Vec3(target.getX()+.5,floor,target.getZ()-.5));
                // A wheelchair occupies the empty space in front of the companion chair.
                if (!"george".equals(getNpcId())) route.add(new Vec3(target.getX()+.5,floor,target.getZ()+.5));
            } else route.add(new Vec3(aisle,floor,origin.getZ()+15.5));
            setCinemaSeated(false);
            inHall=hall;
            chair=target;
            routing=true;
            walkTo(route.peek(),.078);
        }

        @Override public void tick() {
            super.tick();
            if (!routing || route.isEmpty() || position().distanceToSqr(route.peek()) > .01) return;
            route.remove();
            if (!route.isEmpty()) {
                walkTo(route.peek(),.078);
                return;
            }
            routing=false;
            stopWalking();
            if (chair != null) {
                setYRot(180); setYBodyRot(180); setYHeadRot(180);
                if (!"george".equals(getNpcId())) setPos(getX(),chair.getY()-.1875,getZ());
                setCinemaSeated(true);
            }
        }

        void carry(String snack) {
            var item = switch (snack) {
                case "stardewcraft:cinema_popcorn" -> ModItems.CINEMA_POPCORN.get();
                case "stardewcraft:cinema_pizza" -> ModItems.CINEMA_PIZZA.get();
                default -> null;
            };
            var held = cinemaSnack();
            if (item == null && held.isEmpty() || item != null && held.is(item)) return;
            setCinemaSnack(item == null ? net.minecraft.world.item.ItemStack.EMPTY : item.getDefaultInstance());
        }

        @Override public boolean broadcastToPlayer(ServerPlayer player) {
            return player.getUUID().equals(viewer) && super.broadcastToPlayer(player);
        }

        @Override public InteractionResult mobInteract(Player player, InteractionHand hand) {
            if (player instanceof ServerPlayer visitor && visitor.getUUID().equals(viewer) && venue.inside(visitor)
                    && farm.equals(CommunityCenterOwnership.progressKey(viewer)) && distanceToSqr(visitor) <= 25
                    && hand == InteractionHand.MAIN_HAND) {
                if (CinemaAuditorium.afterShow(visitor)) ObjectDialogueService.show(visitor,"stardewcraft.cinema.show.lobby",getName());
                else if (cinemaSnack().isEmpty()) ObjectDialogueService.show(visitor, TEXT+"waiting", getName());
                else ObjectDialogueService.show(visitor, "stardewcraft.cinema.snack.served", getName(), cinemaSnack().getHoverName());
            }
            return InteractionResult.SUCCESS;
        }
    }
}
