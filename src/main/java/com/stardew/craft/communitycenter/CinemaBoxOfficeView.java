package com.stardew.craft.communitycenter;

import com.stardew.craft.communitycenter.block.CinemaPosterBlock;
import com.stardew.craft.communitycenter.block.CinemaTicketWindowBlock;
import com.stardew.craft.communitycenter.block.CinemaWallPosterBlock;
import com.stardew.craft.communitycenter.state.CCStoryFlags;
import com.stardew.craft.communitycenter.state.CommunityCenterSavedData;
import com.stardew.craft.communitycenter.state.FarmCinema;
import com.stardew.craft.communitycenter.state.FarmTownHistory;
import com.stardew.craft.gingerisland.WillyRepairNight;
import com.stardew.craft.communitycenter.state.FarmCinema.Site;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.network.payload.CinemaSitePayload;
import com.stardew.craft.time.StardewTimeManager;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.level.ChunkWatchEvent;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.PlayerTickEvent;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;
import java.util.Map;
import java.util.WeakHashMap;

@EventBusSubscriber(modid = "stardewcraft")
public final class CinemaBoxOfficeView {
    private static final Map<ServerPlayer, TownExterior.View> shown = new WeakHashMap<>();
    private static final BlockPos SHOP_LEAF = new BlockPos(108, 65, -17);
    private CinemaBoxOfficeView() {}

    public static Site openSite(ServerPlayer p) {
        return FarmCinema.site(CommunityCenterSavedData.get(p.serverLevel()), p.getUUID(),
                StardewTimeManager.get().getAbsoluteDay(), false);
    }

    public static TownExterior.View resolve(ServerPlayer p) {
        var level = p.serverLevel();
        var data = CommunityCenterSavedData.get(level);
        var farmer = p.getUUID();
        var site = FarmCinema.site(data, farmer, StardewTimeManager.get().getAbsoluteDay(), false);
        // The calendar has rolled over. Keep the previous facade for this viewer until the night fades.
        if (WillyRepairNight.watchingCinemaBuild(p)) site = Site.NONE;
        boolean member = FarmTownHistory.effective(data, farmer, CCStoryFlags.JOJA_MEMBER);
        boolean struck = !member && site == Site.NONE && CCStoryFlags.farmHasFlag(p, CCStoryFlags.ABANDONED_OPEN);
        boolean reopened = site == Site.FORMER_STORE || (!member && FarmTownHistory.effective(data, farmer, FarmTownHistory.REOPENED));
        TownExterior center;
        if (site == Site.FORMER_COMMUNITY_CENTER) center = TownExterior.CENTER_CINEMA;
        else if (member) center = TownExterior.WAREHOUSE;
        else if (reopened || FarmTownHistory.effective(data, farmer, CCStoryFlags.CC_IS_COMPLETE) || data.areAllAreasComplete(farmer))
            center = TownExterior.CENTER_RESTORED;
        else center = TownExterior.CENTER_OLD;

        var store = site == Site.FORMER_STORE ? TownExterior.STORE_CINEMA
                : reopened || struck ? TownExterior.STORE_RUINS : TownExterior.STORE;
        boolean shopOpen = store == TownExterior.STORE && level.hasChunkAt(SHOP_LEAF)
                && level.getBlockState(SHOP_LEAF).getOptionalValue(BlockStateProperties.OPEN).orElse(false);
        return new TownExterior.View(center, store, CinemaAdmission.STORE.canEnter(p) || CinemaAdmission.CENTER.canEnter(p)
                || CinemaAdmission.STORE.returnDoorOpen(p) || CinemaAdmission.CENTER.returnDoorOpen(p),
                shopOpen, struck && !WillyRepairNight.beforeJojaStrike(p), site == Site.NONE ? 0 : CinemaPosterBlock.movie(p, false),
                site == Site.NONE ? 0 : CinemaPosterBlock.movie(p, true));
    }

    public static BlockState collision(ServerPlayer p, BlockPos pos, BlockState actual) {
        if (!TownExterior.contains(pos) || p.level().dimension() != ModDimensions.STARDEW_VALLEY) return actual;
        return shown.computeIfAbsent(p, CinemaBoxOfficeView::resolve).state(pos);
    }

    private static void sync(ServerPlayer player, long chunk) {
        var view = resolve(player);
        boolean changed = !view.equals(shown.put(player, view));
        if (changed)
            PacketDistributor.sendToPlayer(player, new CinemaSitePayload(view, CinemaSitePayload.ALL));
        // A vanilla chunk snapshot also replaces cells unchanged between the two farm views.
        if (chunk != CinemaSitePayload.ALL)
            PacketDistributor.sendToPlayer(player, new CinemaSitePayload(view, chunk));
    }

    private static boolean nearby(ChunkPos c) {
        return c.x >= 2 && c.x <= 4 && c.z >= -4 && c.z <= -3 || c.x >= 5 && c.x <= 8 && c.z >= -3 && c.z <= -1;
    }

    @SubscribeEvent public static void watch(ChunkWatchEvent.Watch event) {
        if (event.getLevel().dimension() == ModDimensions.STARDEW_VALLEY && nearby(event.getPos()))
            sync(event.getPlayer(), event.getPos().toLong());
    }

    @SubscribeEvent public static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        if (p.level().dimension() != ModDimensions.STARDEW_VALLEY) { shown.remove(p); return; }
        if (p.tickCount % 5 == 0 && (shown.containsKey(p) || nearby(p.chunkPosition()))) sync(p, CinemaSitePayload.ALL);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void use(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || p.level().dimension() != ModDimensions.STARDEW_VALLEY) return;
        var pos = event.getPos();
        if (!TownExterior.contains(pos)) return;
        var view = resolve(p);
        var building = view.building(pos);
        var porch = CinemaBoxOfficeSite.at(pos);
        boolean cinema = building == TownExterior.CENTER_CINEMA || building == TownExterior.STORE_CINEMA;
        if (cinema && porch != null && porch.isDoor(pos)) {
            (porch == CinemaBoxOfficeSite.STORE ? CinemaAdmission.STORE : CinemaAdmission.CENTER).open(p);
        } else if (cinema && porch != null && porch.isCounter(pos)) {
            CinemaTicketWindowBlock.open(p, pos);
        } else if (cinema && view.state(pos).getBlock() instanceof CinemaWallPosterBlock) {
            CinemaPosterBlock.showProgramme(p, TownExterior.nextPoster(pos));
        } else if (!cinema && pos.getX() == 54 && pos.getZ() == -50 && pos.getY() >= 67 && pos.getY() <= 68) {
            com.stardew.craft.event.InteriorPortalInteractionEvents.handlePortalInteraction(p, "community_center_enter");
        } else if (building == TownExterior.STORE && TownExterior.shopDoor(pos)) {
            return; // The native town-door pair owns the physical lower and upper leaves.
        }
        event.setCancellationResult(InteractionResult.CONSUME);
        event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void dig(PlayerInteractEvent.LeftClickBlock event) {
        if (event.getLevel().dimension() == ModDimensions.STARDEW_VALLEY && TownExterior.contains(event.getPos())) event.setCanceled(true);
    }
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void place(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getLevel() instanceof net.minecraft.server.level.ServerLevel level) || level.dimension() != ModDimensions.STARDEW_VALLEY) return;
        if (TownExterior.contains(event.getPos()) || event instanceof BlockEvent.EntityMultiPlaceEvent multi
                && multi.getReplacedBlockSnapshots().stream().anyMatch(snapshot -> TownExterior.contains(snapshot.getPos())))
            event.setCanceled(true);
    }
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void breakBlock(BlockEvent.BreakEvent event) {
        if (event.getLevel() instanceof net.minecraft.server.level.ServerLevel level && level.dimension() == ModDimensions.STARDEW_VALLEY
                && TownExterior.contains(event.getPos())) event.setCanceled(true);
    }
}
