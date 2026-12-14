package com.stardew.craft.shop;

import com.stardew.craft.server.ServerScopedState;
import com.stardew.craft.inventory.FarmBackpack;

import com.stardew.craft.farm.FarmInstanceRegistry;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.mining.GoldenWalnutData;
import com.stardew.craft.network.ItemPickupHudPacket;
import com.stardew.craft.network.payload.GeodeCrackResultPayload;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.player.PlayerStardewDataAPI;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/** Server-authoritative processing of the shared builtin and addon geode catalog. */
@SuppressWarnings("null")
public class GeodeLootService {

    private static final int GEODE_COST = 25;

    /**
     * Pending treasure per player — SDV only gives treasure when geodeAnimationTimer <= 0.
     * Stored here until the client sends GeodeClaimPayload after animation finishes.
     */
    private record PendingGeode(ItemStack stack, boolean firstCoconut, Optional<UUID> farm) {}
    private static final Map<UUID, PendingGeode> pendingTreasure = ServerScopedState.track("GeodeLootService.pendingTreasure", new ConcurrentHashMap<>());

    public static void handleGeodeCrack(ServerPlayer player, int slot) {
        if (pendingTreasure.containsKey(player.getUUID())) return;
        if (slot < 0 || slot >= FarmBackpack.capacity(player)) return;

        ItemStack geodeStack = player.getInventory().getItem(slot);
        if (geodeStack.isEmpty()) return;

        String geodeType = getGeodeType(geodeStack);
        if (geodeType == null) return;
        ResourceLocation customId = geodeType.indexOf(':') >= 0 ? ResourceLocation.tryParse(geodeType) : null;
        if (customId != null && !GeodeDropData.isAvailable(customId, player)) return;

        int money = PlayerStardewDataAPI.getMoney(player);
        if (money < GEODE_COST) return;

        int freeSlots = countFreeSlots(player);
        if (freeSlots < 1) return;

        // Query failures must not consume an addon item or charge the player.
        var effects = new ArrayList<com.stardew.craft.api.v1.action.StardewAction>();
        // GeodeMenu increments GeodesCracked before the treasure is rolled, so the roll sees the post-increment value.
        int crackedAfter = crackedCount(player) + 1;
        boolean box = "stardewcraft:mystery_box".equals(geodeType) || "stardewcraft:golden_mystery_box".equals(geodeType);
        long rollCounter = box ? (long) PlayerDataManager.getPlayerData(player).getStat(STAT_MYSTERY_BOXES_OPENED) + 1 : crackedAfter;
        var rollStats = box ? Map.of(STAT_GEODES_CRACKED_KEY, (double) crackedAfter, "stat:" + STAT_MYSTERY_BOXES_OPENED, (double) rollCounter)
                : Map.of(STAT_GEODES_CRACKED_KEY, (double) crackedAfter);
        boolean coconut = "stardewcraft:golden_coconut".equals(geodeType);
        var farm = coconut ? Optional.ofNullable(FarmInstanceRegistry.get(player.server).getFarmForPlayer(player.getUUID()))
                .map(com.stardew.craft.farm.FarmInstance::getInstanceId) : Optional.<UUID>empty();
        boolean firstCoconut = coconut && !GoldenWalnutData.firstCoconutOpened(player.server, farm)
                && pendingTreasure.values().stream().noneMatch(p -> p.firstCoconut() && p.farm().equals(farm));
        ItemStack treasure = firstCoconut ? new ItemStack(ModItems.GOLDEN_WALNUT.get())
                : getTreasureFromGeode(geodeType, player, seededRandom(player, rollCounter),
                effects::add, rollStats);
        if (treasure.isEmpty()) return;
        PlayerDataManager.getPlayerData(player).incrementStat(STAT_GEODES_CRACKED, 1);

        // Deduct cost (SDV: Game1.player.Money -= 25)
        PlayerStardewDataAPI.removeMoney(player, GEODE_COST);

        // Consume one geode
        geodeStack.shrink(1);
        com.stardew.craft.loot.LootEffects.commit(player, effects);

        // SDV: treasure is given to player ONLY when geodeAnimationTimer <= 0 in update().
        // Store pending treasure — the client will send GeodeClaimPayload after animation finishes.
        if (!treasure.isEmpty()) {
            pendingTreasure.put(player.getUUID(), new PendingGeode(treasure.copy(), firstCoconut, farm));
        }

        // Sync the geode consumption to client (geode stack shrunk above).
        player.inventoryMenu.broadcastChanges();

        int newMoney = PlayerStardewDataAPI.getMoney(player);
        String treasureId = BuiltInRegistries.ITEM.getKey(treasure.getItem()).toString();
        PacketDistributor.sendToPlayer(player,
            new GeodeCrackResultPayload(treasureId, customId == null ? geodeType
                    : GeodeDropData.snapshot().definitions().get(customId).animation(), newMoney));
    }

    /**
     * Called when client sends GeodeClaimPayload (animation finished).
     * Matches SDV: Game1.player.addItemToInventoryBool(geodeTreasure) at timer <= 0.
     */
    public static void handleGeodeClaim(ServerPlayer player) {
        deliverPending(player, true);
    }

    public static void onPlayerLogout(ServerPlayer player) {
        deliverPending(player, false);
    }

    private static void deliverPending(ServerPlayer player, boolean showHud) {
        PendingGeode pending = pendingTreasure.remove(player.getUUID());
        if (pending == null) return;
        ItemStack treasure = pending.stack();
        ItemStack hud = treasure.copy();
        if (pending.firstCoconut()) {
            pending.farm().map(id -> GoldenWalnutData.get(player.server, id))
                    .orElseGet(() -> GoldenWalnutData.get(player.server)).finishFirstCoconut();
            com.stardew.craft.mining.WalnutFeedback.collect(player, pending.farm(), 1, false, showHud);
        } else if (!player.getInventory().add(treasure)) {
            player.drop(treasure, false);
        }
        if (showHud) {
            if (!pending.firstCoconut()) ItemPickupHudPacket.sendTo(player, hud, hud.getCount(), false);
            player.inventoryMenu.broadcastChanges();
        }
    }

    /**
     * SDV Utility.getTreasureFromGeode() parity.
     */

    private static ItemStack getTreasureFromGeode(String geodeType, ServerPlayer player, Random r,
            java.util.function.Consumer<com.stardew.craft.api.v1.action.StardewAction> effects,
            Map<String, Double> parameters) {
        // SDV: two prewarm rounds of r.Next(1, 10) draws on the seeded generator.
        for (int round = 0; round < 2; round++) {
            int prewarm = r.nextInt(9) + 1;
            for (int i = 0; i < prewarm; i++) r.nextDouble();
        }

        ResourceLocation id = ResourceLocation.tryParse(geodeType);
        if (id != null && player != null && isOrdinaryGeode(id)
                && r.nextDouble() < 0.10
                && PlayerStardewDataAPI.isSpecialOrderRuleActive(player, "DROP_QI_BEANS")) {
            return com.stardew.craft.specialorder.QiChallengeBeans.beanStack(player, r.nextDouble() < 0.25 ? 5 : 1);
        }
        return id == null ? ItemStack.EMPTY : GeodeDropData.roll(id, player, r, effects, parameters).orElse(ItemStack.EMPTY);
    }

    private static boolean isOrdinaryGeode(ResourceLocation id) {
        return id.getNamespace().equals("stardewcraft") && switch (id.getPath()) {
            case "geode", "frozen_geode", "magma_geode", "omni_geode", "golden_coconut", "artifact_trove" -> true;
            default -> false;
        };
    }
    private static final String STAT_GEODES_CRACKED = "GeodesCracked";
    private static final String STAT_GEODES_CRACKED_KEY = "stat:" + STAT_GEODES_CRACKED;
    private static final String STAT_MYSTERY_BOXES_OPENED = "MysteryBoxesOpened";

    private static int crackedCount(ServerPlayer player) {
        return player == null ? 0 : PlayerDataManager.getPlayerData(player).getStat(STAT_GEODES_CRACKED);
    }

    /**
     * Utility.getTreasureFromGeode seeds its generator from the cracked-geode counter (the mystery box counter for
     * mystery boxes), the world and the player, so the result is reproducible across save and reload.
     */
    private static Random seededRandom(ServerPlayer player, long counter) {
        return player == null ? new Random(counter) : seededRandom(player.serverLevel().getSeed(), player.getUUID(), counter);
    }

    private static Random seededRandom(long worldSeed, UUID farmer, long counter) {
        long worldHalf = worldSeed / 2L;
        long playerHalf = farmer.getLeastSignificantBits() / 2L;
        long seed = counter * 0x9E3779B97F4A7C15L;
        seed = (seed ^ (seed >>> 31)) + worldHalf * 0xBF58476D1CE4E5B9L;
        seed = (seed ^ (seed >>> 29)) + playerHalf * 0x94D049BB133111EBL;
        return new Random(seed ^ (seed >>> 32));
    }

    public static boolean isGeodeCrusherInput(ItemStack stack) {
        ResourceLocation id = GeodeDropData.definitionFor(stack);
        return id != null && GeodeDropData.snapshot().definitions().get(id).crusherAllowed();
    }

    /**
     * Object.OutputGeodeCrusher: Utility.getTreasureFromGeode with the loading farmer's current counters. The machine
     * then increments GeodesCracked (and MysteryBoxesOpened for boxes) as Data/Machines StatsToIncrementWhenLoaded,
     * see {@link #recordGeodeCrushed}, so the next geode rolls from a new seed. A hopper has no farmer at hand: it
     * counts for the owner of the farm the crusher stands on, and rolls freely where no farm owns the machine.
     */
    public static ItemStack getTreasureForGeodeCrusher(ItemStack stack, net.minecraft.server.level.ServerLevel level,
                                                       @javax.annotation.Nullable UUID farmer, @javax.annotation.Nullable ServerPlayer player) {
        String geodeType = getGeodeType(stack);
        if (!isGeodeCrusherInput(stack) || geodeType == null) {
            return ItemStack.EMPTY;
        }
        if (player == null) {
            // Drop conditions read a farmer, as SDV reads Game1.player: the owner when online, else the host.
            var players = level.getServer().getPlayerList();
            player = farmer == null ? null : players.getPlayer(farmer);
            if (player == null && !players.getPlayers().isEmpty()) player = com.stardew.craft.port.PortJava.getFirst(players.getPlayers());
            if (player == null) return ItemStack.EMPTY;
        }
        Random random = farmer == null ? new Random(level.random.nextLong())
                : seededRandom(level.getSeed(), farmer, crusherCounter(farmer, geodeType));
        return getTreasureFromGeode(geodeType, player, random, action -> {}, Map.of());
    }

    public static void recordGeodeCrushed(@javax.annotation.Nullable UUID farmer, ItemStack geode) {
        if (farmer == null) return;
        var data = PlayerDataManager.get().getOrCreateData(farmer);
        data.incrementStat(STAT_GEODES_CRACKED, 1);
        if (isMysteryBox(getGeodeType(geode))) data.incrementStat(STAT_MYSTERY_BOXES_OPENED, 1);
    }

    private static long crusherCounter(UUID farmer, String geodeType) {
        var data = PlayerDataManager.get().getOrCreateData(farmer);
        return data.getStat(isMysteryBox(geodeType) ? STAT_MYSTERY_BOXES_OPENED : STAT_GEODES_CRACKED);
    }

    private static boolean isMysteryBox(String geodeType) {
        return "stardewcraft:mystery_box".equals(geodeType) || "stardewcraft:golden_mystery_box".equals(geodeType);
    }

    /** The blacksmith menu and its inventory picker use the same inputs as server processing. */
    public static boolean isClintInput(ItemStack stack) {
        return getGeodeType(stack) != null;
    }

    public static List<ResourceLocation> clintInputs(ServerPlayer player) {
        var inputs = new LinkedHashSet<ResourceLocation>();
        GeodeDropData.snapshot().definitions().forEach((id, definition) -> {
            if (GeodeDropData.isAvailable(id, player)) inputs.addAll(GeodeDropData.inputsFor(id));
        });
        return List.copyOf(inputs);
    }

    private static String getGeodeType(ItemStack stack) {
        if (stack.isEmpty()) return null;
        ResourceLocation custom = GeodeDropData.definitionFor(stack);
        if (custom != null) return custom.toString();
        return null;
    }

    private static int countFreeSlots(ServerPlayer player) {
        int count = 0;
        for (int i = 0; i < FarmBackpack.capacity(player); i++) {
            if (player.getInventory().getItem(i).isEmpty()) count++;
        }
        return count;
    }
}
