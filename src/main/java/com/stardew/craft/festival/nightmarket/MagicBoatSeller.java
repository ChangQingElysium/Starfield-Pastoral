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
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.LevelTickEvent;

@EventBusSubscriber(modid = "stardewcraft")
public final class MagicBoatSeller {
    private static final BlockPos DECK = new BlockPos(92, 60, 154);
    private static final ShopCounterFront COUNTER = ShopCounterFront.southOf(DECK, 1, 3);
    private static final UUID SELLER = UUID.nameUUIDFromBytes(
            "stardewcraft:night_market_magic_boat/seller".getBytes(StandardCharsets.UTF_8));

    private MagicBoatSeller() {}

    @SubscribeEvent
    public static void tick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !ModDimensions.STARDEW_VALLEY.equals(level.dimension())
                || level.getGameTime() % 20 != 0 || !level.isPositionEntityTicking(DECK)) return;
        if (!FestivalService.isPassiveVenuePresent(level, NightMarketPainterService.FESTIVAL_ID)) {
            remove(level);
            return;
        }
        if (!level.getBlockState(DECK).is(ModBlocks.MAGIC_BOAT.get())) {
            if (level.getBlockState(DECK).is(Blocks.STRIPPED_SPRUCE_WOOD)
                    && FestivalMapOverlayManager.isApplied(level, "BeachNightMarket")) {
                FestivalMapOverlayManager.beginRestore(level, "BeachNightMarket");
            }
            return;
        }
        boolean closed = !NightMarketShopService.isNightMarketOpen();
        ModBlocks.MAGIC_BOAT.get().applyShutter(level, closed);
        if (closed) {
            remove(level);
        } else if (level.getEntity(SELLER) == null) {
            EventActorEntity actor = ModEntities.EVENT_ACTOR.get().create(level);
            if (actor == null) return;
            actor.setUUID(SELLER);
            actor.setNpcId("desert_festival_egg_merchant");
            actor.moveTo(92.475, 60.659375, 154.85, 0, 0);
            actor.setYBodyRot(0);
            actor.setYHeadRot(0);
            actor.getAttribute(com.stardew.craft.port.PortAttributes.SCALE.get()).setBaseValue(0.70);
            actor.setCustomAnimation("idle", true);
            level.addFreshEntity(actor);
        }
    }

    static void remove(ServerLevel level) {
        if (level.getEntity(SELLER) instanceof EventActorEntity actor) actor.discard();
    }

    static boolean atCounter(ServerPlayer player) {
        return COUNTER.contains(player) && player.getZ() >= 155.2 && player.isAlive() && !player.isSpectator()
                && player.serverLevel().getEntity(SELLER) instanceof EventActorEntity actor
                && PortEntities.canInteractWithEntity(player, actor, 0);
    }

    public static boolean interact(ServerPlayer player, EventActorEntity actor) {
        if (!SELLER.equals(actor.getUUID())) return false;
        if (atCounter(player)) NightMarketShopService.openMagicBoat(player);
        else ObjectDialogueService.show(player, "stardewcraft.shop.night_market.magic_boat.dialogue");
        return true;
    }
}
