package com.stardew.craft.communitycenter;

import com.stardew.craft.communitycenter.block.CinemaTicketWindowBlock;
import com.stardew.craft.communitycenter.state.CommunityCenterSavedData;
import com.stardew.craft.communitycenter.state.FarmCinema;
import com.stardew.craft.communitycenter.state.FarmCinema.Site;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.network.payload.CinemaSitePayload;
import com.stardew.craft.time.StardewTimeManager;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.ChunkWatchEvent;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.PlayerTickEvent;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

import java.util.Map;
import java.util.WeakHashMap;

@EventBusSubscriber(modid = "stardewcraft")
public final class CinemaBoxOfficeView {
    private record View(ServerLevel level, Site site, boolean opened) {}
    private static final Map<ServerPlayer, View> shown = new WeakHashMap<>();

    private CinemaBoxOfficeView() {}

    public static Site openSite(ServerPlayer player) {
        return FarmCinema.site(CommunityCenterSavedData.get(player.serverLevel()), player.getUUID(),
                StardewTimeManager.get().getAbsoluteDay(), false);
    }

    public static BlockState collision(ServerPlayer player, CinemaBoxOfficeSite porch, BlockPos pos, BlockState actual) {
        var view = shown.get(player);
        if (view == null || view.level() != player.level()) return actual;
        return porch.visible(view.site(), pos, actual, view.opened());
    }

    private static void send(ServerPlayer player, CinemaBoxOfficeSite porch, View view, ChunkPos watched,
                             boolean changed, boolean booth) {
        if (booth) sendCells(player, porch, view, watched, changed, porch.frontRight.offset(-2,0,-1), porch.frontRight.above(2));
        sendCells(player, porch, view, watched, changed, porch.doorBase, porch.doorBase.offset(1,1,0));
    }

    private static void sendCells(ServerPlayer player, CinemaBoxOfficeSite porch, View view, ChunkPos watched,
                                  boolean changed, BlockPos from, BlockPos to) {
        for (var pos : BlockPos.betweenClosed(from, to)) {
            var chunk = new ChunkPos(pos);
            if (!chunk.equals(watched) && (!changed || !com.stardew.craft.interior.door.CabinDoorViews.contains(player, chunk))) continue;
            if (!player.level().hasChunkAt(pos)) continue;
            var actual = player.level().getBlockState(pos);
            player.connection.send(new ClientboundBlockUpdatePacket(pos.immutable(), porch.visible(view.site(), pos, actual, view.opened())));
        }
    }

    private static void sync(ServerPlayer p, ChunkPos watched) {
        var site = openSite(p);
        var previous = shown.get(p);
        boolean siteChanged = previous == null || previous.level() != p.level() || previous.site() != site;
        var view = new View(p.serverLevel(), site, CinemaAdmission.STORE.canEnter(p) || CinemaAdmission.CENTER.canEnter(p));
        boolean changed = !view.equals(previous);
        if (changed) {
            shown.put(p, view);
            PacketDistributor.sendToPlayer(p, new CinemaSitePayload(site, view.opened()));
        }
        if (!changed && watched == null) return;
        for (var porch : CinemaBoxOfficeSite.values()) {
            if (porch.site == site || (changed && previous != null && previous.site() == porch.site))
                send(p, porch, view, watched, changed, siteChanged || watched != null);
        }
    }

    @SubscribeEvent public static void watch(ChunkWatchEvent.Watch event) {
        if (event.getLevel().dimension() != ModDimensions.STARDEW_VALLEY) return;
        var chunk = event.getPos();
        for (var porch : CinemaBoxOfficeSite.values()) {
            if (chunk.equals(new ChunkPos(porch.doorBase)) || chunk.x == (porch.frontRight.getX() >> 4)
                    && (chunk.z == (porch.frontRight.getZ() >> 4) || chunk.z == ((porch.frontRight.getZ() - 1) >> 4))) {
                sync(event.getPlayer(), chunk);
                return;
            }
        }
    }

    @SubscribeEvent public static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        if (p.level().dimension() != ModDimensions.STARDEW_VALLEY) { shown.remove(p); return; }
        if (p.tickCount % 10 == 0) sync(p, null);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void use(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || p.level().dimension() != ModDimensions.STARDEW_VALLEY) return;
        var pos = event.getPos();
        var porch = CinemaBoxOfficeSite.at(pos);
        if (porch == null || porch.isDoor(pos)) return;
        var actual = p.level().getBlockState(pos);
        var visible = porch.visible(openSite(p), pos, actual, false);
        if (actual == visible) return;
        event.setCanceled(true);
        event.setCancellationResult(CinemaTicketWindowBlock.open(p, pos) ? InteractionResult.CONSUME : InteractionResult.FAIL);
    }
}
