package com.stardew.craft.festival.desert;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.cutscene.runtime.EventActorEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;

/** A visitor can click either the host or their counter while the original server services own the transaction. */
@EventBusSubscriber(modid = StardewCraft.MODID)
public final class DesertFestivalInteractions {
    private DesertFestivalInteractions() {}

    @SubscribeEvent
    public static void counter(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || event.getHand() != InteractionHand.MAIN_HAND
                || !DesertFestivalMap.isPresent(player.serverLevel())) return;
        BlockPos pos = event.getPos();
        if (DesertFestivalMap.atCounter(pos, 37, 13, 1, 1)) DesertFestivalService.visitEggShop(player);
        else if (DesertFestivalMap.atCounter(pos, 8, 23, 1, 1)) DesertFestivalCookService.openCook(player);
        else if (DesertFestivalMap.atCounter(pos, 28, 66, 0, 1)) DesertFestivalCactusGift.visit(player);
        else if (DesertFestivalMap.atCounter(pos, 44, 39, 0, 1)) DesertFestivalRaceService.openRaceScreen(player);
        else if (DesertFestivalMap.atCounter(pos, 1, 50, 0, 1)) DesertFestivalRaceService.openShadyGuyScreen(player);
        else if (DesertFestivalMap.atCounter(pos, 44, 7, 0, 0)) DesertFestivalSpecialInteractionService.openScholar(player);
        else if (DesertFestivalMap.atCounter(pos, 36, 5, 1, 0)) DesertFestivalSpecialInteractionService.openWarper(player);
        else if (DesertFestivalMap.atCounter(pos, 19, 7, 0, 0)) DesertFestivalMarlonChallengeService.openChallengeDialog(player);
        else if (DesertFestivalMap.atCounter(pos, 21, 8, 0, 0)) DesertFestivalMineService.openMarlonRatingDialog(player);
        else return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
    }

    @SubscribeEvent
    public static void actor(PlayerInteractEvent.EntityInteract event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || event.getHand() != InteractionHand.MAIN_HAND
                || !(event.getTarget() instanceof EventActorEntity actor)
                || !actor.getTags().contains("sdv_desert_festival_actor")
                || !DesertFestivalMap.isPresent(player.serverLevel())) return;
        switch (actor.getNpcId()) {
            case "desert_cactus_seller" -> DesertFestivalCactusGift.visit(player);
            case "gil" -> DesertFestivalMineService.openMarlonRatingDialog(player);
            case "desert_shady_guy" -> DesertFestivalRaceService.openShadyGuyScreen(player);
            case "desert_festival_chef" -> DesertFestivalCookService.openCook(player);
            case "desert_festival_egg_merchant" -> DesertFestivalService.visitEggShop(player);
            case "desert_festival_race_host" -> DesertFestivalRaceService.openRaceScreen(player);
            case "desert_festival_scholar" -> DesertFestivalSpecialInteractionService.openScholar(player);
            case "desert_festival_farm_warper", "desert_festival_warp_totem" -> DesertFestivalSpecialInteractionService.openWarper(player);
            default -> { return; }
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
    }
}
