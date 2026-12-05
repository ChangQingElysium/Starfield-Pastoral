package com.stardew.craft.communitycenter;

import com.stardew.craft.communitycenter.state.CommunityCenterOwnership;
import com.stardew.craft.network.ObjectDialogueService;
import com.stardew.craft.network.payload.OpenShopScreenPayload;
import com.stardew.craft.network.payload.ShopPurchasePayload;
import com.stardew.craft.network.payload.ShopPurchaseResultPayload;
import com.stardew.craft.player.PlayerStardewDataAPI;
import com.stardew.craft.shop.ShopItemEntry;
import com.stardew.craft.time.StardewTimeManager;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

public final class CinemaConcessions {
    public static final String SHOP = "stardewcraft:cinema_concessions";
    private record Visit(CinemaAdmission venue, BlockPos sample, UUID farm, int day, String guest) {}
    private record Counter(Visit visit, List<ShopItemEntry> offers) {}
    private static final Map<ServerPlayer, Counter> visits = new WeakHashMap<>();
    private record Question(UUID id, Visit visit) {}
    private static final Map<ServerPlayer, Question> questions = new WeakHashMap<>();
    private CinemaConcessions() {}

    public static boolean isCounter(ServerPlayer buyer, BlockPos sample) {
        for (var venue : CinemaAdmission.values())
            if (venue.serves(buyer, sample)) return true;
        return false;
    }

    public static void open(ServerPlayer buyer, BlockPos sample) {
        visits.remove(buyer);
        questions.remove(buyer);
        for (var venue : CinemaAdmission.values()) {
            if (!venue.serves(buyer, sample)) continue;
            String reason = CinemaInvitations.snackRefusal(buyer, venue);
            if (reason != null) {
                if (reason.equals("stardewcraft.cinema.snack.already")) {
                    receipt(buyer, CinemaInvitations.patron(buyer, venue).getString("Snack"));
                } else {
                    ObjectDialogueService.show(buyer, reason);
                }
                return;
            }
            var visit = new Visit(venue, sample.immutable(), CommunityCenterOwnership.progressKey(buyer.getUUID()),
                    StardewTimeManager.get().getAbsoluteDay(), CinemaInvitations.patron(buyer, venue).getString("Npc"));
            UUID id = UUID.randomUUID();
            questions.put(buyer, new Question(id, visit));
            PacketDistributor.sendToPlayer(buyer, new CinemaConcessionQuestion(id));
            return;
        }
    }

    static void answer(ServerPlayer buyer, UUID id, boolean yes) {
        var pending = questions.get(buyer);
        if (pending == null || !pending.id.equals(id)) return;
        questions.remove(buyer);
        var visit = pending.visit;
        if (!yes || !canOrder(buyer, visit)) return;
        var offers = CinemaMenu.load(buyer.server).offers(buyer.server.overworld().getSeed(),
                visit.day, visit.guest, visit.venue == CinemaAdmission.CENTER);
        if (offers.isEmpty()) return;
        visits.put(buyer, new Counter(visit, offers));
        PacketDistributor.sendToPlayer(buyer, new OpenShopScreenPayload(SHOP, PlayerStardewDataAPI.getMoney(buyer),
                offers, "", "", List.of()));
    }

    private static boolean canOrder(ServerPlayer buyer, Visit visit) {
        return visit.day == StardewTimeManager.get().getAbsoluteDay()
                && visit.farm.equals(CommunityCenterOwnership.progressKey(buyer.getUUID()))
                && visit.guest.equals(CinemaInvitations.patron(buyer, visit.venue).getString("Npc"))
                && visit.venue.serves(buyer, visit.sample) && CinemaInvitations.snackRefusal(buyer, visit.venue) == null;
    }

    public static void buy(ServerPlayer buyer, ShopPurchasePayload request) {
        var counter = visits.get(buyer);
        int index = request.itemIndex();
        boolean sold = false;
        if (counter != null && request.quantity() == 1 && index >= 0 && index < counter.offers.size()
                && canOrder(buyer, counter.visit)) {
            var entry = counter.offers.get(index);
            if (entry.itemId().equals(request.itemId()))
                sold = CinemaInvitations.orderSnack(buyer, counter.visit.venue, entry.itemId(), entry.price());
        }
        PacketDistributor.sendToPlayer(buyer, new ShopPurchaseResultPayload(sold, SHOP, PlayerStardewDataAPI.getMoney(buyer),
                "", 0, request.itemIndex()));
        if (sold) {
            visits.remove(buyer);
            receipt(buyer, request.itemId());
        }
    }

    private static void receipt(ServerPlayer buyer, String itemId) {
        ObjectDialogueService.show(buyer, "stardewcraft.cinema.snack.served", CinemaInvitations.guestName(buyer),
                CinemaMenu.name(itemId, itemId));
    }
}
