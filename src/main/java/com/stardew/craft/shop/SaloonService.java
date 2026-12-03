package com.stardew.craft.shop;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.utility.GarbageCanLootTable;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.communitycenter.state.CCStoryFlags;
import com.stardew.craft.entity.npc.StardewNpcEntity;
import com.stardew.craft.gingerisland.ResortVisitors;
import com.stardew.craft.interior.InteriorRegionRegistry;
import com.stardew.craft.network.payload.NpcSpeechBubblePayload;
import com.stardew.craft.network.payload.OpenShopScreenPayload;
import com.stardew.craft.network.payload.ShopWithNotePayload;
import com.stardew.craft.npc.runtime.NpcSpawnManager;
import com.stardew.craft.player.PlayerStardewDataAPI;
import com.stardew.craft.player.RecipeIdNormalizer;
import com.stardew.craft.time.StardewTimeManager;
import com.stardew.craft.weather.WeatherManager;
import net.minecraft.network.chat.Component;
import net.minecraft.util.RandomSource;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.AABB;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Server-side handler for Gus's saloon shop interactions.
 * SDV parity: Data/Shops.json → "Saloon" section.
 * Sells food items and cooking recipes (recipe: prefix items).
 */
@EventBusSubscriber(modid = StardewCraft.MODID)
@SuppressWarnings("null")
public final class SaloonService {

    // Counter area: player must be inside this AABB to trigger shop.
    // Coordinates from user: (22,38,13) to (32,36,15)
    private static final int COUNTER_MIN_X = 22;
    private static final int COUNTER_MAX_X = 32;
    private static final int COUNTER_MIN_Y = 36;
    private static final int COUNTER_MAX_Y = 38;
    private static final int COUNTER_MIN_Z = 13;
    private static final int COUNTER_MAX_Z = 15;

    public static final String SPORTS_ROOM_FLAG = "saloonSportsRoom";
    // Interior of the north storeroom, bounded by the walls and its southern doorway.
    private static final AABB SPORTS_ROOM = new AABB(45, 36, -2, 55, 40, 5);

    public static void performTenMinuteUpdate(MinecraftServer server) {
        var clock = StardewTimeManager.get();
        int minute = clock.getCurrentTime();
        if (clock.getCurrentDay() % 7 != 0 || minute < 720 || minute >= 900) return;
        ServerLevel level = server.getLevel(ModDimensions.STARDEW_VALLEY);
        if (level == null || !CCStoryFlags.anyPlayerHasFlag(SPORTS_ROOM_FLAG)) return;
        var audience = level.getEntitiesOfClass(StardewNpcEntity.class, SPORTS_ROOM,
                npc -> npc.isAlive() && SPORTS_ROOM.contains(npc.position()));
        if (audience.isEmpty()) return;
        RandomSource random = level.getRandom();
        boolean good = random.nextDouble() < 0.25;
        boolean bad = random.nextDouble() < 0.25;
        String reaction = good ? "good" : bad ? "bad" : "neutral";
        audience.removeIf(npc -> random.nextDouble() >= (good || bad ? 0.66 : 0.25));
        for (StardewNpcEntity npc : audience) {
            Component text = Component.translatable("stardewcraft.saloon.sports." + reaction + "." + random.nextInt(5));
            PacketDistributor.sendToPlayersTrackingEntity(npc, new NpcSpeechBubblePayload(npc.getId(), text, 60));
            if (good && random.nextDouble() < 0.55) npc.getJumpControl().jump();
        }
    }

    private enum CounterAccess { STAFFED, SELF_SERVICE, MONEY_BOX }

    private SaloonService() {}

    private static final ShopCounterFront CUSTOMER_AREA = new ShopCounterFront(COUNTER_MIN_X, COUNTER_MIN_Y,
            COUNTER_MIN_Z, COUNTER_MAX_X, COUNTER_MAX_Y, COUNTER_MAX_Z);

    public static boolean isPlayerAtCounter(ServerPlayer player) {
        return CUSTOMER_AREA.contains(player);
    }

    public static boolean canServeAtCounter(ServerPlayer player, StardewNpcEntity gus) {
        var pos = gus.blockPosition();
        // GameLocation.saloon checks the two rows on the staff side. During the first
        // green rain Gus stands on the guest side of this same counter.
        return isPlayerAtCounter(player) && pos.getY() == 36
                && pos.getX() >= COUNTER_MIN_X && pos.getX() <= COUNTER_MAX_X
                && pos.getZ() >= 10 && pos.getZ() <= 11;
    }

    public static void onEnter(ServerPlayer player) {
        var level = player.serverLevel();
        if (CCStoryFlags.anyPlayerHasFlag(SPORTS_ROOM_FLAG)) SaloonSportsRoom.install(level);
        var gus = NpcSpawnManager.getTrackedNpc(level, "gus");
        // The source checks row 18, including both the work and cleaning positions.
        if (gus == null || !gus.isAlive() || gus.blockPosition().getZ() != 11
                || !"saloon".equals(InteriorRegionRegistry.fixedInteriorIdAt(gus.blockPosition()))) return;
        String line = greeting(level.random, StardewTimeManager.get().getCurrentSeason() == 1,
                WeatherManager.isSnowing(level), WeatherManager.isRaining(level, player.blockPosition()));
        if (line != null) {
            PacketDistributor.sendToPlayer(player, new NpcSpeechBubblePayload(gus.getId(),
                    Component.translatable("stardewcraft.npc.gus.saloon_greeting." + line), 60));
        }
    }

    static String greeting(RandomSource random, boolean summer, boolean snow, boolean rain) {
        if (random.nextDouble() >= 0.25) return null;
        String line = switch (random.nextInt(5)) {
            case 0 -> "greeting";
            case 1 -> summer ? "summer" : "notsummer";
            case 2 -> snow ? "snowing1" : "notsnowing1";
            case 3 -> rain ? "raining" : "notraining";
            default -> snow ? "snowing2" : "notsnowing2";
        };
        return random.nextDouble() < 0.001 ? "raregreeting" : line;
    }

    static boolean awayOnIsland(ServerLevel level) {
        var gus = NpcSpawnManager.getTrackedNpc(level, "gus");
        return (gus == null || gus.level() != level || !"saloon".equals(InteriorRegionRegistry.fixedInteriorIdAt(gus.blockPosition())))
                && ResortVisitors.visitingToday(level, "gus");
    }

    @SubscribeEvent
    public static void useCounter(PlayerInteractEvent.RightClickBlock event) {
        if (event.getHand() != InteractionHand.MAIN_HAND || !(event.getEntity() instanceof ServerPlayer player)
                || player.serverLevel().dimension() != ModDimensions.STARDEW_VALLEY || !isPlayerAtCounter(player)) return;
        var level = player.serverLevel();
        var pos = event.getPos();
        boolean clickedBox = ShopMoneyBoxBlock.isSaloonBox(level, pos);
        if (clickedBox) pos = pos.below();
        if (pos.getY() != COUNTER_MIN_Y || pos.getZ() != 12 || pos.getX() < COUNTER_MIN_X
                || pos.getX() > COUNTER_MAX_X || !level.getBlockState(pos).is(ModBlocks.SPRUCE_COUNTER.get())) return;
        var gus = NpcSpawnManager.getTrackedNpc(level, "gus");
        InteractionResult result;
        if (gus != null && canServeAtCounter(player, gus)) {
            result = handleSaloonInteraction(player, gus);
        } else if (ResortVisitors.visitingToday(level, "gus")) {
            result = openShop(player, clickedBox ? CounterAccess.MONEY_BOX : CounterAccess.SELF_SERVICE);
        } else {
            return;
        }
        if (result.consumesAction()) {
            event.setCancellationResult(result);
            event.setCanceled(true);
        }
    }

    public static InteractionResult handleSaloonInteraction(ServerPlayer player, StardewNpcEntity gus) {
        gus.facePlayerTemporarily(player, 40, null);

        return openShop(player, CounterAccess.STAFFED);
    }

    private static InteractionResult openShop(ServerPlayer player, CounterAccess access) {
        ShopRegistry.ShopDefinition shop = ShopRegistry.get("Saloon");
        if (shop == null) return InteractionResult.PASS;

        int money = PlayerStardewDataAPI.getMoney(player);
        List<ShopItemEntry> items = ShopRegistry.getFilteredItemsForPlayer("Saloon", shop, player);

        OpenShopScreenPayload payload = new OpenShopScreenPayload(
            "Saloon", money, items,
            access == CounterAccess.STAFFED ? shop.ownerNpcId() : "",
            access == CounterAccess.STAFFED ? shop.ownerDialogue() : "",
            new ArrayList<>(shop.acceptedSellTypes())
        );
        PacketDistributor.sendToPlayer(player, access == CounterAccess.MONEY_BOX
                ? new ShopWithNotePayload("stardewcraft.shop.saloon.money_box_note", payload) : payload);
        return InteractionResult.SUCCESS;
    }

    public static GarbageCanLootTable.DailyDish dailyDish(ServerPlayer player) {
        var valley = player.server.getLevel(ModDimensions.STARDEW_VALLEY);
        if (valley == null) return null;
        long daySeed = valley.getSeed() / 2L + StardewTimeManager.get().getAbsoluteDay();
        return GarbageCanLootTable.dishOfTheDay(daySeed);
    }

    static boolean isDailyDish(ServerPlayer player, String itemId) {
        if (itemId.startsWith("recipe:")) return false;
        var dish = dailyDish(player);
        return dish != null && dish.itemId().equals(itemId);
    }

    static void addDailyDish(List<ShopItemEntry> rows, ServerPlayer player, boolean includeSoldOut) {
        var dish = dailyDish(player);
        if (dish == null) return;
        var itemId = dish.itemId();
        int remaining = ShopStockTracker.getRemaining(player, "Saloon", itemId, dish.stock());
        if (remaining > 0 || includeSoldOut) {
            rows.add(new ShopItemEntry(itemId, "", "", dish.price(), remaining, null, 0,
                    Set.of(), 1, 0, null, -1, 0, 1));
        }
    }

    /** Converts a shop recipe pseudo ID to the player-storage representation. */
    public static String extractRecipeId(String itemId) {
        return RecipeIdNormalizer.storageId(itemId);
    }
}
