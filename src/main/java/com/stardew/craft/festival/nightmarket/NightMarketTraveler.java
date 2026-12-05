package com.stardew.craft.festival.nightmarket;

import com.stardew.craft.port.PortEntities;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.cutscene.runtime.EventActorEntity;
import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.festival.FestivalMapOverlayManager;
import com.stardew.craft.festival.FestivalService;
import com.stardew.craft.network.ObjectDialogueService;
import com.stardew.craft.shop.ShopCounterFront;
import com.stardew.craft.time.StardewTimeManager;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.LevelTickEvent;

@EventBusSubscriber(modid = "stardewcraft")
public final class NightMarketTraveler {
    public static final String SHOP = "Traveler";
    private static final BlockPos DECK = new BlockPos(78, 60, 136);
    private static final ShopCounterFront COUNTER = ShopCounterFront.southOf(DECK.south(), 1, 3);
    private static final UUID SELLER = id("seller");
    private static final UUID PIG = id("pig");
    private static final Map<ServerPlayer, Integer> visits = new WeakHashMap<>();

    private NightMarketTraveler() {}

    private static UUID id(String part) {
        return UUID.nameUUIDFromBytes(("stardewcraft:night_market_traveler/" + part).getBytes(StandardCharsets.UTF_8));
    }

    @SubscribeEvent
    public static void tick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !ModDimensions.STARDEW_VALLEY.equals(level.dimension())
                || level.getGameTime() % 20 != 0 || !level.isPositionEntityTicking(DECK)) return;
        if (!FestivalService.isPassiveVenuePresent(level, NightMarketPainterService.FESTIVAL_ID)) {
            remove(level);
            return;
        }
        if (!level.getBlockState(DECK).is(ModBlocks.TRAVELING_MERCHANT_BOAT.get())) {
            if (level.getBlockState(DECK).is(Blocks.MAGENTA_CONCRETE)
                    && FestivalMapOverlayManager.isApplied(level, "BeachNightMarket")) {
                FestivalMapOverlayManager.beginRestore(level, "BeachNightMarket");
            }
            return;
        }
        boolean closed = !NightMarketShopService.isNightMarketOpen();
        ModBlocks.TRAVELING_MERCHANT_BOAT.get().applyShutter(level, closed);
        if (level.getEntity(SELLER) == null) {
            NightMarketShopService.removeTravelingCart(level);
            spawn(level, SELLER, "ice_festival_merchant", "night_market_greeting", 78.5, 60.08, 136.72, 0, 1);
        }
        if (level.getEntity(SELLER) instanceof EventActorEntity seller && seller.isInvisible() != closed) {
            seller.setInvisible(closed);
        }
        if (level.getEntity(PIG) == null) {
            spawn(level, PIG, "ice_festival_pig", "night_market_float", 83.8125, 59.90625, 136.19, 35, .75);
        }
    }

    private static void spawn(ServerLevel level, UUID id, String model, String clip,
                              double x, double y, double z, float yaw, double scale) {
        var actor = ModEntities.EVENT_ACTOR.get().create(level);
        if (actor == null) return;
        actor.setUUID(id);
        actor.setNpcId(model);
        actor.moveTo(x, y, z, yaw, 0);
        actor.setYBodyRot(yaw);
        actor.setYHeadRot(yaw);
        actor.getAttribute(com.stardew.craft.port.PortAttributes.SCALE.get()).setBaseValue(scale);
        actor.setCustomAnimation(clip, true);
        level.addFreshEntity(actor);
    }

    static void remove(ServerLevel level) {
        if (level.getEntity(SELLER) instanceof EventActorEntity seller) {
            ModBlocks.TRAVELING_MERCHANT_BOAT.get().applyShutter(level, false);
            seller.discard();
        }
        if (level.getEntity(PIG) instanceof EventActorEntity pig) pig.discard();
    }

    public static boolean interact(ServerPlayer player, EventActorEntity actor) {
        if (PIG.equals(actor.getUUID())) {
            actor.playSound(SoundEvents.PIG_AMBIENT);
            return true;
        }
        if (!SELLER.equals(actor.getUUID())) return false;
        if (!COUNTER.contains(player) || !PortEntities.canInteractWithEntity(player, actor, 0)) {
            ObjectDialogueService.show(player, NightMarketShopService.TRAVELING_CART_DIALOGUE);
        } else if (NightMarketShopService.canOpenBoatShop(player)) {
            visits.put(player, StardewTimeManager.get().getAbsoluteDay());
            com.stardew.craft.shop.TravelingCartEvents.openTravelingCartShop(player, true);
        }
        return true;
    }

    public static void leave(ServerPlayer player) { visits.remove(player); }
    public static boolean hasVisit(ServerPlayer player) { return visits.containsKey(player); }

    public static boolean canPurchase(ServerPlayer player) {
        return visits.getOrDefault(player, -1) == StardewTimeManager.get().getAbsoluteDay()
                && COUNTER.contains(player) && NightMarketShopService.isNightMarketOpen()
                && player.serverLevel().getEntity(SELLER) instanceof EventActorEntity seller
                && PortEntities.canInteractWithEntity(player, seller, 0);
    }
}
