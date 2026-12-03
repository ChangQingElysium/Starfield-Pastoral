package com.stardew.craft.shop;

import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.farm.FarmhouseRenovation;
import com.stardew.craft.farm.FarmhouseUpgrades;
import com.stardew.craft.farm.RenovationSite;
import com.stardew.craft.time.ServerRealTickTaskScheduler;
import com.stardew.craft.network.payload.RenovationViewPayload;
import com.stardew.craft.network.payload.RenovationViewPayload.Status;
import java.util.Comparator;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.event.entity.player.PlayerEvent;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.PlayerTickEvent;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

/** Stream the real household to the customer, leaving their body and saved position at Robin. */
@EventBusSubscriber(modid="stardewcraft")
public final class RenovationVisit {
    private static final Map<ServerPlayer,RenovationVisit> OPEN = new WeakHashMap<>();
    private static final TicketType<ChunkPos> VIEW = TicketType.create("stardewcraft_renovation_view",Comparator.comparingLong(ChunkPos::toLong),60);
    private final UUID id = UUID.randomUUID();
    private final UUID home;
    private final int flags, price, deadline;
    private final FarmhouseRenovation kind;
    private final RenovationSite site;
    private final Set<ChunkPos> work;
    private int returnAt;
    private boolean pending;

    private RenovationVisit(UUID home,int flags,int price,FarmhouseRenovation kind,RenovationSite site,Set<ChunkPos> work,int now) {
        this.home = home;
        this.flags = flags;
        this.price = price;
        this.kind = kind;
        this.site = site;
        this.work = work;
        deadline = now + 2400;
    }

    static void open(ServerPlayer player,UUID home,int flags,int price,FarmhouseRenovation kind,RenovationSite site,Set<ChunkPos> work) {
        var visit = new RenovationVisit(home,flags,price,kind,site,work,player.server.getTickCount());
        OPEN.put(player,visit);
        visit.loadView(player);
        visit.send(player,Status.OPEN);
    }

    public static Vec3 eye(ServerPlayer player) {
        var visit = OPEN.get(player);
        return visit == null || player.level().dimension() != ModDimensions.STARDEW_VALLEY ? null : visit.site.eye();
    }

    public static Vec3 watchCenter(ServerPlayer player) {
        var visit = OPEN.get(player);
        return visit==null || eye(player)==null ? null : visit.site.watchCenter();
    }

    public static int watchDistance(ServerPlayer player,int vanilla) {
        var visit = OPEN.get(player);
        return visit==null || eye(player)==null ? vanilla : Math.max(vanilla,visit.site.watchDistance());
    }

    private void loadView(ServerPlayer player) {
        var center = new ChunkPos(net.minecraft.core.BlockPos.containing(site.watchCenter()));
        // Keep the last strip of walls meshed even when the room is far from the chosen work site.
        player.serverLevel().getChunkSource().addRegionTicket(VIEW,center,site.watchDistance()+1,center);
    }

    private void send(ServerPlayer player,Status status) {
        PacketDistributor.sendToPlayer(player,new RenovationViewPayload(id,status,kind,flags,price,site));
    }

    private void close(ServerPlayer player) {
        OPEN.remove(player);
        send(player,Status.RETURN);
        // The new chunk batch is acknowledged after the remote watch is released. Re-pair the
        // counter staff without requiring a stationary customer to take a step first.
        var level=player.serverLevel();
        for (int delay : new int[]{4,12,24}) {
            ServerRealTickTaskScheduler.schedule(player.server,delay,() -> {
                if (!player.hasDisconnected() && player.serverLevel()==level && !OPEN.containsKey(player))
                    level.getChunkSource().move(player);
            });
        }
    }

    public static void choose(ServerPlayer player,UUID visit,boolean confirm) {
        var current=OPEN.get(player);
        if (current==null || !current.id.equals(visit) || current.returnAt!=0) return;
        if (!confirm) current.close(player);
        else current.pending=true;
    }

    @SubscribeEvent public static void update(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        var visit=OPEN.get(player);
        if (visit==null) return;
        int now=player.server.getTickCount();
        if (!player.isAlive() || eye(player)==null || !RobinService.isPlayerAtCounter(player)
                || now>=visit.deadline || visit.returnAt!=0 && now>=visit.returnAt) {
            visit.close(player);
            return;
        }
        if (now%20==0) visit.loadView(player);
        // Vanilla recalculates entity pairings on movement. A stationary remote customer also needs
        // the players and furniture entities in newly received chunks.
        if (now%10==0) player.serverLevel().getChunkSource().move(player);
        if (!visit.pending || !FarmhouseRenovation.prepareSite(player.serverLevel(),visit.work)) return;
        visit.pending=false;
        var result=FarmhouseUpgrades.get(player.server).renovate(player,visit.home,visit.flags,visit.kind);
        switch(result) {
            case ACCEPTED -> {
                visit.returnAt=now+visit.kind.animationTicks(visit.flags);
                visit.send(player,Status.BUILT);
            }
            case SITE_CHANGED -> visit.send(player,Status.BUSY);
            case NOT_ENOUGH_MONEY -> visit.send(player,Status.MONEY);
            default -> visit.close(player);
        }
    }

    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) OPEN.remove(player);
    }
}
