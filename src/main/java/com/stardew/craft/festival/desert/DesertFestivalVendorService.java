package com.stardew.craft.festival.desert;

import com.stardew.craft.port.PortEntities;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.desert.DesertConstants;
import com.stardew.craft.entity.npc.StardewNpcEntity;
import com.stardew.craft.festival.FestivalService;
import com.stardew.craft.network.payload.OpenShopScreenPayload;
import com.stardew.craft.npc.data.NpcScheduleDialogueSource;
import com.stardew.craft.player.PlayerStardewDataAPI;
import com.stardew.craft.shop.ShopItemEntry;
import com.stardew.craft.shop.ShopRegistry;
import com.stardew.craft.time.StardewTimeManager;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraftforge.server.ServerLifecycleHooks;
import com.stardew.craft.gingerisland.LeoMainlandArrival;
import com.stardew.craft.util.StardewDeterministicRandom;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@SuppressWarnings("removal")
@EventBusSubscriber(modid = StardewCraft.MODID, bus = EventBusSubscriber.Bus.FORGE)
public final class DesertFestivalVendorService {
    public static final String PAM_VENDOR_SCHEDULE_KEY = "DesertFestivalVendor";
    public static final String STALL_A_POINT = "desert_festival_stall_a";
    public static final String STALL_B_POINT = "desert_festival_stall_b";
    private static final int STALL_A_ARRIVAL = 1130;
    private static final int STALL_B_ARRIVAL = 1140;
    private static final int STALL_CLOSE = 2400;
    private static final BlockPos STALL_A_STAND = DesertFestivalMap.tile(15, 40);
    private static final BlockPos STALL_B_STAND = DesertFestivalMap.tile(26, 40);
    private static final List<BlockPos> COUNTERS = List.of(STALL_A_STAND.south(), STALL_B_STAND.south());

    private static final List<com.stardew.craft.shop.ShopCounterFront> FRONTS = COUNTERS.stream()
            .map(pos -> com.stardew.craft.shop.ShopCounterFront.southOf(pos, 2, 3)).toList();

    // Utility.ForEachVillager visits locations in load order, then NPCs in character insertion order.
    private static final List<VendorCandidate> VENDORS = List.of(
        vendor("evelyn", "Evelyn"),
        vendor("george", "George"),
        vendor("alex", "Alex"),
        vendor("emily", "Emily"),
        vendor("haley", "Haley"),
        vendor("jodi", "Jodi"),
        vendor("kent", "Kent"),
        vendor("sam", "Sam"),
        vendor("vincent", "Vincent"),
        vendor("clint", "Clint"),
        vendor("abigail", "Abigail"),
        vendor("caroline", "Caroline"),
        vendor("pierre", "Pierre"),
        vendor("gus", "Gus"),
        vendor("pam", "Pam"),
        vendor("penny", "Penny"),
        vendor("harvey", "Harvey"),
        vendor("elliott", "Elliott"),
        vendor("demetrius", "Demetrius"),
        vendor("maru", "Maru"),
        vendor("robin", "Robin"),
        vendor("sebastian", "Sebastian"),
        vendor("jas", "Jas"),
        vendor("marnie", "Marnie"),
        vendor("shane", "Shane"),
        vendor("leah", "Leah"),
        vendor("leo", "Leo")
    );

    private DesertFestivalVendorService() {
    }

    public static boolean isSelectedVendor(String npcId) {
        return vendorSlotFor(npcId) >= 0;
    }

    public static int vendorSlotFor(String npcId) {
        if (!DesertFestivalService.isFestivalDay() || npcId == null || npcId.isBlank()) {
            return -1;
        }
        return selectedVendorNpcIds().indexOf(normalize(npcId));
    }

    public static List<String> selectedVendorNpcIds() {
        var server = ServerLifecycleHooks.getCurrentServer();
        if (server == null || !DesertFestivalService.isFestivalDay()) return List.of();
        var day = DesertFestivalRaceService.get(server);
        day.ensureCurrentDay();
        return day.vendorIds();
    }

    public static String stallPointForSlot(int slot) {
        return slot == 0 ? STALL_A_POINT : slot == 1 ? STALL_B_POINT : "";
    }

    public static int arrivalTimeForSlot(int slot) {
        return slot == 0 ? STALL_A_ARRIVAL : slot == 1 ? STALL_B_ARRIVAL : -1;
    }

    public static int closeTime() {
        return STALL_CLOSE;
    }

    public static boolean openVendorShop(ServerPlayer player, int slot) {
        VendorCandidate vendor = availableVendorAtStall(player, slot);
        if (vendor == null) {
            return false;
        }
        ShopRegistry.ShopDefinition shop = ShopRegistry.get(vendor.shopId());
        if (shop == null) {
            return false;
        }
        List<ShopItemEntry> items = ShopRegistry.getFilteredItemsForPlayer(vendor.shopId(), shop, player);
        String greeting = shop.ownerDialogue();
        if (greeting.startsWith(NpcScheduleDialogueSource.PREFIX)) {
            greeting = NpcScheduleDialogueSource.resolve(greeting, player.getLanguage());
            if (greeting.isBlank()) greeting = "stardewcraft.festival.desertfestival.dialogue.vendor";
        }
        PacketDistributor.sendToPlayer(player, new OpenShopScreenPayload(
            vendor.shopId(),
            PlayerStardewDataAPI.getMoney(player),
            items,
            shop.ownerNpcId(),
            greeting,
            List.copyOf(shop.acceptedSellTypes())
        ));
        return true;
    }

    public static boolean shouldUseVendorDialogue(ServerPlayer player, String npcId) {
        return player != null
            && DesertConstants.isInDesertRegion(player.blockPosition())
            && availableVendorAtStall(player, vendorSlotFor(npcId)) != null;
    }

    static List<String> drawVendors(ServerLevel level, int day, StardewDeterministicRandom random) {
        var pool = new ArrayList<String>();
        for (var candidate : VENDORS) {
            String id = candidate.npcId();
            if (!isNpcRuntimeReady(id) || ShopRegistry.get(candidate.shopId()) == null) continue;
            if (("leo".equals(id) && !LeoMainlandArrival.hasMovedIn(level))
                    || ("kent".equals(id) && StardewTimeManager.get().getCurrentYear() == 1)) continue;
            var schedule = com.stardew.craft.npc.data.NpcDataRegistry.schedules().get("leo".equals(id) ? "leo_mainland" : id);
            if (schedule != null && !schedule.has("DesertFestival_" + day)
                    && DesertFestivalNpcVisitService.daySpecificVisit(day, id) == null) pool.add(id);
        }
        // A spouse's farmhouse precedes the village homes in the location traversal.
        var friendships = com.stardew.craft.npc.runtime.NpcFriendshipDataManager.get(level);
        pool.sort(java.util.Comparator.comparing(id -> !friendships.isMarriedToOther(null, id)));
        // SetupFestivalDay discards two draws per prior day from today's eligible pool.
        for (int i = 0; i < 2 * (day - 1) && !pool.isEmpty(); i++) pool.remove(random.nextInt(pool.size()));
        var ids = new ArrayList<String>(2);
        while (ids.size() < 2 && !pool.isEmpty()) ids.add(pool.remove(random.nextInt(pool.size())));
        return List.copyOf(ids);
    }

    private static boolean isNpcRuntimeReady(String npcId) {
        if (npcId == null || npcId.isBlank()) {
            return false;
        }
        com.stardew.craft.npc.data.NpcCapabilityProfile profile =
            com.stardew.craft.npc.data.NpcDataRegistry.capabilities().get(normalize(npcId));
        return profile != null
            && profile.implemented()
            && com.stardew.craft.npc.data.NpcDataRegistry.schedules().containsKey(normalize(npcId));
    }

    private static VendorCandidate vendor(String npcId, String sourceName) {
        return new VendorCandidate(normalize(npcId), "DesertFestival_" + sourceName);
    }

    private static String normalize(String value) {
        return value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
    }

    private static boolean isVendorAtStall(ServerPlayer player, String npcId, int slot) {
        if (player == null || npcId == null || npcId.isBlank()) {
            return false;
        }
        BlockPos stand = slot == 0 ? STALL_A_STAND : slot == 1 ? STALL_B_STAND : null;
        if (stand == null) {
            return false;
        }
        AABB box = new AABB(stand).inflate(1.75D, 2.0D, 1.75D);
        return !player.serverLevel().getEntitiesOfClass(StardewNpcEntity.class, box,
            npc -> normalize(npc.getNpcId()).equals(npcId)).isEmpty();
    }

    public static boolean canOpenCounter(ServerPlayer player, BlockPos pos) {
        return availableVendorAtStall(player, counterSlot(pos)) != null;
    }

    public static boolean isRotatingVendorShop(String shopId) {
        return VENDORS.stream().anyMatch(vendor -> vendor.shopId().equals(shopId));
    }

    public static boolean canPurchaseFromVendor(ServerPlayer player, String shopId) {
        var vendor = availableVendorAtPlayer(player);
        return vendor != null && vendor.shopId().equals(shopId);
    }

    private static VendorCandidate availableVendorAtPlayer(ServerPlayer player) {
        for (int slot = 0; slot < COUNTERS.size(); slot++) {
            var vendor = availableVendorAtStall(player, slot);
            if (vendor != null) return vendor;
        }
        return null;
    }

    private static VendorCandidate availableVendorAtStall(ServerPlayer player, int slot) {
        if (slot < 0 || slot >= COUNTERS.size() || player == null
            || player.level().dimension() != ModDimensions.STARDEW_VALLEY
            || !DesertFestivalService.isFestivalOpen()) {
            return null;
        }
        int arrival = arrivalTimeForSlot(slot);
        int now = FestivalService.currentTimeOfDay();
        if (arrival < 0 || now < arrival || now >= STALL_CLOSE) {
            return null;
        }
        if (!FRONTS.get(slot).contains(player) || !PortEntities.canInteractWithBlock(player, COUNTERS.get(slot), 0)) return null;
        var ids = selectedVendorNpcIds();
        if (slot >= ids.size()) return null;
        var vendor = VENDORS.stream().filter(candidate -> candidate.npcId().equals(ids.get(slot))).findFirst().orElse(null);
        if (vendor == null) return null;
        return isVendorAtStall(player, vendor.npcId(), slot)
            && ShopRegistry.get(vendor.shopId()) != null ? vendor : null;
    }

    private static int counterSlot(BlockPos pos) {
        for (int i = 0; i < COUNTERS.size(); i++) {
            BlockPos counter = COUNTERS.get(i);
            if (Math.abs(pos.getX() - counter.getX()) <= 1 && pos.getZ() == counter.getZ()
                    && pos.getY() >= counter.getY() && pos.getY() <= counter.getY() + 1) return i;
        }
        return -1;
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (event.getHand() != net.minecraft.world.InteractionHand.MAIN_HAND || !(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        if (openVendorShop(player, counterSlot(event.getPos()))) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
        }
    }

    private record VendorCandidate(String npcId, String shopId) {
    }

}
