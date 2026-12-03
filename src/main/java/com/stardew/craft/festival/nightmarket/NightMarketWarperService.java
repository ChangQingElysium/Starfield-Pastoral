package com.stardew.craft.festival.nightmarket;

import com.stardew.craft.port.PortEntities;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.cutscene.runtime.EventActorEntity;
import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.festival.FestivalService;
import com.stardew.craft.warp.ObeliskWarpService;
import com.stardew.craft.network.ObjectDialogueService;
import com.stardew.craft.network.payload.OpenDesertFestivalQuestionPayload;
import com.stardew.craft.player.PlayerStardewDataAPI;
import com.stardew.craft.time.StardewTimeManager;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.LevelTickEvent;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = "stardewcraft")
public final class NightMarketWarperService {
    public static final String MODEL = "night_market_warper";
    public static final String QUESTION_CONTEXT = MODEL;
    private static final UUID SELLER = UUID.nameUUIDFromBytes(MODEL.getBytes(StandardCharsets.UTF_8));
    private static final BlockPos STAND = new BlockPos(68, 60, 152);
    private static final int PRICE = 250;
    private static final String CHOICE_YES = "yes";
    private static final Map<ServerPlayer, Integer> offers = new WeakHashMap<>();

    private NightMarketWarperService() {}

    @SubscribeEvent
    public static void tick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !ModDimensions.STARDEW_VALLEY.equals(level.dimension())
                || level.getGameTime() % 20 != 0 || !level.isPositionEntityTicking(STAND)) return;
        if (FestivalService.isPassiveVenuePresent(level, NightMarketPainterService.FESTIVAL_ID)) {
            install(level);
        } else if (level.getEntity(SELLER) != null) {
            cleanup(level);
        }
    }

    public static void install(ServerLevel level) {
        if (!level.isPositionEntityTicking(STAND) || level.getEntity(SELLER) != null) return;
        removeOldMarkers(level);
        EventActorEntity seller = ModEntities.EVENT_ACTOR.get().create(level);
        if (seller == null) return;
        seller.setUUID(SELLER);
        seller.setNpcId(MODEL);
        seller.moveTo(STAND.getX() + .5, STAND.getY(), STAND.getZ() + .15, 0, 0);
        seller.setYHeadRot(0);
        seller.setYBodyRot(0);
        level.addFreshEntity(seller);
    }

    public static void cleanup(ServerLevel level) {
        if (level.getEntity(SELLER) instanceof EventActorEntity actor) actor.discard();
        removeOldMarkers(level);
        offers.keySet().removeIf(player -> player.serverLevel() == level);
    }

    private static void removeOldMarkers(ServerLevel level) {
        for (Entity entity : level.getEntitiesOfClass(Entity.class, new AABB(STAND).inflate(3), candidate ->
                candidate.getTags().contains("sdv_festival_marker:night_market_warper")
                        || candidate.getTags().contains("sdv_festival_marker:night_market_warper_display"))) {
            entity.discard();
        }
    }

    public static boolean interact(ServerPlayer player, EventActorEntity actor) {
        if (!SELLER.equals(actor.getUUID()) || !MODEL.equals(actor.getNpcId())) return false;
        if (!canReachWarper(player)) return true;
        offers.put(player, StardewTimeManager.get().getCurrentDay());
        Component question = Component.translatable("stardewcraft.night_market.warper.question");
        PacketDistributor.sendToPlayer(player, new OpenDesertFestivalQuestionPayload(
            QUESTION_CONTEXT,
            0,
            "",
            Component.Serializer.toJson(question),
            List.of(
                response(CHOICE_YES, Component.translatable("stardewcraft.dialog.yes"), player),
                response("no", Component.translatable("stardewcraft.dialog.no"), player)
            )
        ));
        return true;
    }

    public static void handleQuestionResponse(ServerPlayer player, String choiceId) {
        Integer day = offers.remove(player);
        if (day == null || day != StardewTimeManager.get().getCurrentDay()
                || !CHOICE_YES.equals(choiceId) || !canReachWarper(player)) {
            return;
        }
        if (PlayerStardewDataAPI.getMoney(player) < PRICE) {
            ObjectDialogueService.show(player, "stardewcraft.night_market.warper.no_money");
            return;
        }
        ObeliskWarpService.beginFarmReturn(player, PRICE);
    }

    private static boolean canReachWarper(ServerPlayer player) {
        return ModDimensions.STARDEW_VALLEY.equals(player.level().dimension())
                && FestivalService.isPassiveVenuePresent(player.serverLevel(), NightMarketPainterService.FESTIVAL_ID)
                && player.serverLevel().getEntity(SELLER) instanceof EventActorEntity actor
                && PortEntities.canInteractWithEntity(player, actor, 0);
    }

    private static OpenDesertFestivalQuestionPayload.ResponseOption response(
        String id,
        Component label,
        ServerPlayer player
    ) {
        return new OpenDesertFestivalQuestionPayload.ResponseOption(
            id,
            Component.Serializer.toJson(label)
        );
    }
}
