package com.stardew.craft.festival.nightmarket;

import com.stardew.craft.port.PortEntities;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.cutscene.runtime.EventActorEntity;
import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.festival.FestivalService;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.LevelTickEvent;

/** The decoration merchant stands between the mast and the moon-painted gunwale. */
@EventBusSubscriber(modid = "stardewcraft")
public final class DecorationBoatSeller {
    private static final String MODEL = "night_market_decoration_seller";
    private static final UUID ID = UUID.nameUUIDFromBytes(MODEL.getBytes(StandardCharsets.UTF_8));
    private static final BlockPos DECK = new BlockPos(47, 60, 150);
    public static final String SHOP = "Festival_NightMarket_DecorationBoat";

    private DecorationBoatSeller() {}

    static void remove(ServerLevel level) {
        if (level.getEntity(ID) instanceof EventActorEntity actor) actor.discard();
    }

    @SubscribeEvent
    public static void tick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !ModDimensions.STARDEW_VALLEY.equals(level.dimension())
                || level.getGameTime() % 5 != 0 || !level.isPositionEntityTicking(DECK)) return;
        if (!FestivalService.isPassiveVenuePresent(level, NightMarketPainterService.FESTIVAL_ID)) {
            remove(level);
            return;
        }
        // Older visits keep their exact recovery patch on disk. Finish restoring that visit
        // before the festival service captures its base again with the new ship.
        if (level.getBlockState(new BlockPos(48, 62, 148)).is(net.minecraft.world.level.block.Blocks.POLISHED_BASALT)
                && level.getBlockState(new BlockPos(52, 60, 150)).is(net.minecraft.world.level.block.Blocks.BLUE_CONCRETE)
                && com.stardew.craft.festival.FestivalMapOverlayManager.isApplied(level, "BeachNightMarket")) {
            com.stardew.craft.festival.FestivalMapOverlayManager.beginRestore(level, "BeachNightMarket");
            return;
        }
        EventActorEntity actor;
        if (level.getEntity(ID) instanceof EventActorEntity present) {
            actor = present;
        } else {
            actor = ModEntities.EVENT_ACTOR.get().create(level);
            if (actor == null) return;
            actor.setUUID(ID);
            actor.setNpcId(MODEL);
            actor.moveTo(47.5, 60.125, 151.22, 0, 0);
            actor.setYHeadRot(0);
            actor.setYBodyRot(0);
            level.addFreshEntity(actor);
        }
        String clip = actor.getCustomAnimationName();
        if (!NightMarketShopService.isNightMarketOpen()) {
            if (!"unpack".equals(clip)) actor.setCustomAnimation("unpack", true);
        } else if ("unpack".equals(clip)) {
            actor.setCustomAnimation("rise", false);
        } else if (("rise".equals(clip) || "show".equals(clip))
                && level.getGameTime() - actor.getCustomAnimationStartTick() >= ("rise".equals(clip) ? 21 : 35)) {
            actor.clearCustomAnimation();
        }
    }

    public static boolean atCounter(ServerPlayer customer) {
        if (!ModDimensions.STARDEW_VALLEY.equals(customer.level().dimension())
                || !(customer.serverLevel().getEntity(ID) instanceof EventActorEntity actor)) return false;
        return customer.getZ() >= 152.05 && PortEntities.canInteractWithEntity(customer, actor, 0);
    }

    public static boolean canTrade(ServerPlayer customer) {
        return atCounter(customer) && NightMarketShopService.isNightMarketOpen()
                && FestivalService.isPassiveVenuePresent(customer.serverLevel(), NightMarketPainterService.FESTIVAL_ID);
    }

    public static boolean interact(ServerPlayer player, EventActorEntity actor) {
        if (!actor.getUUID().equals(ID) || !MODEL.equals(actor.getNpcId())) return false;
        if (atCounter(player)) {
            NightMarketShopService.openDecorationBoat(player);
            if (canTrade(player) && !actor.hasCustomAnimation()) actor.setCustomAnimation("show", false);
        } else {
            com.stardew.craft.network.ObjectDialogueService.show(player, "stardewcraft.shop.night_market.decoration_boat.dialogue");
        }
        return true;
    }
}
