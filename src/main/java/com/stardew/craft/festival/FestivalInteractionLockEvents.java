package com.stardew.craft.festival;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.blockentity.PortalTriggerBlockEntity;
import com.stardew.craft.entity.npc.StardewNpcEntity;
import com.stardew.craft.event.InteriorPortalInteractionEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import com.stardew.craft.port.net.neoforged.neoforge.common.util.TriState;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.BlockEvent;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.PlayerTickEvent;

@EventBusSubscriber(modid = StardewCraft.MODID)
public final class FestivalInteractionLockEvents {
    private FestivalInteractionLockEvents() {
    }

    private static boolean attending(Player player) {
        return player instanceof ServerPlayer guest && ActiveFestivalHandlers.isParticipant(guest);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onLeftClickBlock(PlayerInteractEvent.LeftClickBlock event) {
        if (!attending(event.getEntity())) return;
        if (event.getAction() == PlayerInteractEvent.LeftClickBlock.Action.START && event.getEntity() instanceof ServerPlayer guest
                && EggFestivalService.isEggHuntActive()) {
            if (!EggFestivalService.tryCollectEggAt(guest, event.getPos()) && event.getFace() == net.minecraft.core.Direction.UP)
                EggFestivalService.tryCollectEggAt(guest, event.getPos().above());
        }
        event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        var festival = ActiveFestivalHandlers.getParticipating(player).orElse(null);
        if (festival == null) return;
        if (EggFestivalService.FESTIVAL_ID.equals(festival.festivalId())
                && event.getHand() == net.minecraft.world.InteractionHand.MAIN_HAND
                && (EggFestivalService.tryCollectEggAt(player, event.getPos())
                    || event.getFace() == net.minecraft.core.Direction.UP && EggFestivalService.tryCollectEggAt(player, event.getPos().above())
                    || EggFestivalStall.openAt(player, event.getPos()))) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
            return;
        }
        if (isAuthorizedFestivalFishingRodUse(player, event.getItemStack())) {
            event.setUseBlock(net.minecraftforge.eventbus.api.Event.Result.DENY);
            return;
        }
        if (!festival.blocksNpcInteractionDuringMainEvent() && allowsBlock(player, festival, event.getPos())) {
            return;
        }
        explainBlockedRod(player, event.getItemStack());
        event.setUseBlock(net.minecraftforge.eventbus.api.Event.Result.DENY);
        event.setUseItem(net.minecraftforge.eventbus.api.Event.Result.DENY);
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.FAIL);
    }

    private static boolean allowsBlock(ServerPlayer player, ActiveFestivalHandler festival, BlockPos pos) {
        var level = player.serverLevel();
        if (level.getBlockEntity(pos) instanceof PortalTriggerBlockEntity portal) {
            return InteriorPortalInteractionEvents.allowsFestivalTarget(festival, portal.getTargetId());
        }
        var state = level.getBlockState(pos);
        return switch (festival.festivalId()) {
            case "spring13" -> player.getMainHandItem().isEmpty() && player.getOffhandItem().isEmpty()
                && state.is(ModBlocks.DINING_CHAIR_WOOD.get()) && !player.isShiftKeyDown();
            case "fall16" -> state.is(ModBlocks.FAIR_BARBECUE.get()) || state.is(ModBlocks.FAIR_WHEEL.get())
                || state.is(ModBlocks.FAIR_STRENGTH_TESTER.get())
                || state.is(ModBlocks.FAIR_GRANGE_STAND.get())
                    && FairFestivalService.isPlayerGrangeDisplayTable(pos);
            case "fall27" -> SpiritEveMazeChest.venueChest(player, pos);
            case "summer11" -> LuauFestivalService.canInteractWithSoup(player, pos);
            default -> false;
        };
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !ActiveFestivalHandlers.isParticipant(player)
                || isAuthorizedFestivalFishingRodUse(player, event.getItemStack())) return;
        explainBlockedRod(player, event.getItemStack());
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.FAIL);
    }

    private static boolean blocksEntity(Player player, Entity target) {
        if (!(player instanceof ServerPlayer guest)) return false;
        var festival = ActiveFestivalHandlers.getParticipating(guest).orElse(null);
        if (festival == null) return false;
        if (target instanceof StardewNpcEntity) return false; // The festival NPC dialogue owns this action.
        if (festival.festivalId().equals("spring13") && EggFestivalService.isEggInteraction(target)) return false;
        if (festival.blocksNpcInteractionDuringMainEvent()) return true;
        if (target instanceof com.stardew.craft.npc.runtime.CribInfant child && child.isFestivalChild()) return false;
        if (festival.festivalId().equals("winter8") && target instanceof com.stardew.craft.cutscene.runtime.EventActorEntity merchant
                && IceFestivalMerchant.ownsModel(merchant.getNpcId())) return false;
        if (festival.festivalId().equals("fall16") && target instanceof com.stardew.craft.cutscene.runtime.EventActorEntity actor
                && (FairBoothVendor.owns(actor) || FairVisitor.owns(actor))) return false;
        if (festival.festivalId().equals("spring24") && target instanceof ServerPlayer partner)
            return !festival.isParticipant(partner);
        if (festival.festivalId().equals("fall27") && target instanceof com.stardew.craft.entity.minecart.MinecartStationEntity minecart)
            return !SpiritEveFestivalService.canUseShortcutMinecart(guest, minecart);
        return !InteriorPortalInteractionEvents.isFestivalPortalEntity(festival, target);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onEntityInteract(PlayerInteractEvent.EntityInteract event) {
        if (blocksEntity(event.getEntity(), event.getTarget())) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.FAIL);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onEntityInteractSpecific(PlayerInteractEvent.EntityInteractSpecific event) {
        if (blocksEntity(event.getEntity(), event.getTarget())) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.FAIL);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onAttackEntity(AttackEntityEvent event) {
        if (event.getEntity() instanceof ServerPlayer guest && attending(guest)) {
            EggFestivalService.tryCollectEgg(guest, event.getTarget());
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onBlockBreak(BlockEvent.BreakEvent event) {
        if (attending(event.getPlayer())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onBlockPlace(BlockEvent.EntityPlaceEvent event) {
        if (event.getEntity() instanceof Player player && attending(player)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onBlockMultiPlace(BlockEvent.EntityMultiPlaceEvent event) {
        if (event.getEntity() instanceof Player player && attending(player)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onBlockToolModification(BlockEvent.BlockToolModificationEvent event) {
        if ((Object)event.getPlayer() instanceof Player player && attending(player)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer serverPlayer)) return;
        if (serverPlayer.tickCount % 20 == 0 && serverPlayer.isAlive()) {
            WinterStarFestivalService.recoverExchange(serverPlayer);
        }
        if (!ActiveFestivalHandlers.blocksFishingDuringActiveFestival(serverPlayer)) {
            return;
        }
        com.stardew.craft.fishing.server.FishingSessionManager.get(serverPlayer.server).cancel(serverPlayer);
        if (serverPlayer.fishing != null && serverPlayer.fishing.isAlive()) {
            serverPlayer.fishing.discard();
        }
    }

    private static void explainBlockedRod(ServerPlayer player, ItemStack stack) {
        if (stack.getItem() instanceof net.minecraft.world.item.FishingRodItem) {
            player.displayClientMessage(net.minecraft.network.chat.Component.translatable(
                "stardewcraft.fishing.blocked_during_festival"), true);
        }
    }

    private static boolean isAuthorizedFestivalFishingRodUse(Player player, net.minecraft.world.item.ItemStack stack) {
        return player instanceof ServerPlayer serverPlayer
            && stack != null
            && stack.getItem() instanceof com.stardew.craft.item.tool.FishingRodItem
            && ((FestivalOfIceService.isFishingContestActive(serverPlayer)
                    && FestivalOfIceService.canStartFishingCast(serverPlayer)
                    && FestivalOfIceService.isUsableFishingContestRod(serverPlayer, stack))
                || (com.stardew.craft.festival.fair.FairFishingGameService.isFishingGameActive(serverPlayer)
                    && com.stardew.craft.festival.fair.FairFishingGameService.isUsableFishingGameRod(serverPlayer, stack)));
    }
}
