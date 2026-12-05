package com.stardew.craft.communitycenter;

import com.stardew.craft.api.v1.npc.StardewNpcProfiles;
import com.stardew.craft.communitycenter.CinemaReel.Action;
import com.stardew.craft.communitycenter.CinemaReel.During;
import net.minecraft.server.level.ServerPlayer;

import java.util.*;

/** Insert a party's responses at the reel's scene boundaries, preserving the order of each guest's cues. */
final class CinemaAudienceResponses {
    record Guest(UUID host, String npc, String snack, int filmTaste, int snackTaste, boolean drink,
                 List<String> companions, List<During> options) {}
    record Cue(int tick, Guest guest, Action action) {}

    final ArrayDeque<Cue> cues = new ArrayDeque<>();

    CinemaAudienceResponses(CinemaReel reel, CinemaAdmission venue, List<ServerPlayer> party, Set<String> otherPatrons) {
        Set<String> present = new HashSet<>(otherPatrons);
        for (var player : party) present.add(CinemaInvitations.patron(player, venue).getString("Npc"));
        var menu = CinemaMenu.load(com.stardew.craft.port.PortJava.getFirst(party).server);
        List<Guest> guests = new ArrayList<>();
        for (var player : party) {
            var ticket = CinemaInvitations.patron(player, venue);
            String npc = ticket.getString("Npc");
            if (npc.isEmpty()) continue;
            String snack = ticket.getBoolean("Eaten") ? "" : ticket.getString("Snack");
            var variant = reel.guestDialogue().getOrDefault(npc, List.of()).stream()
                    .filter(v -> present.containsAll(v.with())).findFirst();
            int taste = variant.map(CinemaReel.GuestDialogue::taste).filter(t -> t >= 0).orElse(reel.reaction(npc));
            var food = menu.food(snack);
            guests.add(new Guest(player.getUUID(), npc, snack, taste, food == null ? 1 : food.taste(npc),
                    food != null && food.drink(),
                    variant.map(CinemaReel.GuestDialogue::with).orElse(List.of()),
                    variant.map(CinemaReel.GuestDialogue::during).orElse(List.of())));
        }
        Collections.shuffle(guests, new Random(com.stardew.craft.port.PortJava.getFirst(party).getRandom().nextLong()));
        var companions = new HashSet<String>();
        for (var guest : guests) companions.addAll(guest.companions);
        var remaining = new ArrayList<>(guests);
        remaining.removeIf(g -> companions.contains(g.npc));
        Map<Integer, Guest> seats = new TreeMap<>();
        var points = reel.reactionPoints();
        for (int i = 0; i < points.size(); i++) {
            final String point = points.get(i).name(), index = Integer.toString(i);
            var assigned = remaining.stream().filter(g -> !g.companions.isEmpty() || matches(g, point)).findFirst()
                    .or(() -> remaining.stream().filter(g -> matches(g, index)).findFirst());
            if (assigned.isPresent()) {
                seats.put(i, assigned.get());
                remaining.remove(assigned.get());
            }
        }
        int free = 0;
        for (var guest : remaining) {
            while (seats.containsKey(free)) free++;
            seats.put(free++, guest);
        }
        for (var entry : seats.entrySet()) {
            int index = entry.getKey();
            var point = index < points.size() ? points.get(index) : new CinemaReel.ReactionPoint(reel.duration(), "");
            var guest = entry.getValue();
            var special = guest.options.stream().filter(d -> !guest.companions.isEmpty() || d.point().orElse("").isEmpty()
                    || d.point().get().equals(point.name()) || d.point().get().equals(Integer.toString(index))).findFirst();
            add(point.tick(), guest, new Action("pause", "", 10));
            boolean scripted = false;
            if (special.isPresent()) for (var action : special.get().actions()) {
                add(point.tick(), guest, action);
                scripted |= !action.op().equals("speak");
            }
            response(point.tick(), guest, guest.filmTaste, scripted);
            for (var other : guests) if (guest.companions.contains(other.npc))
                response(point.tick(), other, guest.filmTaste, false);
        }
    }

    private static boolean matches(Guest guest, String point) {
        return guest.options.stream().anyMatch(d -> d.point().filter(point::equals).isPresent());
    }

    private void add(int tick, Guest guest, Action action) { cues.add(new Cue(tick, guest, action)); }

    private void response(int tick, Guest guest, int taste, boolean scripted) {
        add(tick, guest, new Action("film_points", "", 100 * taste));
        if (!scripted) feedback(tick, guest, taste, false);
        if (guest.snack.isEmpty()) return;
        if (guest.snackTaste > 0) {
            add(tick, guest, new Action("sound", "stardewcraft:dwop", 0));
            add(tick, guest, new Action("bite", "", 0));
            add(tick, guest, new Action("pause", "", 20));
            add(tick, guest, new Action("sound", guest.drink ? "stardewcraft:gulp" : "stardewcraft:eat", 0));
            add(tick, guest, new Action("shake", "", 10));
        } else add(tick, guest, new Action("sound", "stardewcraft:croak", 0));
        add(tick, guest, new Action("pause", "", 20));
        add(tick, guest, new Action("finish_snack", "", 25 * guest.snackTaste));
        feedback(tick, guest, guest.snackTaste, true);
    }

    private void feedback(int tick, Guest guest, int taste, boolean snack) {
        String sound = switch (taste) { case 2 -> "reward"; case 1 -> "give_gift"; default -> "new_artifact"; };
        add(tick, guest, new Action("sound", "stardewcraft:" + sound, 0));
        add(tick, guest, new Action("emote", "", taste == 2 ? 20 : taste == 1 ? 56 : snack ? 40 : 24));
        String rating = switch (taste) { case 2 -> "Love"; case 1 -> "Like"; default -> "Dislike"; };
        String suffix = snack ? "Concession" + StardewNpcProfiles.resolve(guest.npc).map(def -> switch (def.profile().gender()) {
            case 0 -> "_Male"; case 1 -> "_Female"; default -> "";
        }).orElse("") : "Movie";
        add(tick, guest, new Action("general", "MovieTheater_" + rating + suffix, 0));
    }
}
