package com.stardew.craft.gingerisland;

import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.farm.FarmInstance;
import com.stardew.craft.mining.GoldenWalnutData;
import com.stardew.craft.sound.ModSounds;
import com.stardew.craft.warp.ModTeleport;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import com.stardew.craft.port.net.minecraft.network.codec.StreamCodec;
import com.stardew.craft.port.net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.event.entity.player.PlayerEvent;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.PlayerTickEvent;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;
import com.stardew.craft.port.net.neoforged.neoforge.network.registration.PayloadRegistrar;

@EventBusSubscriber(modid = "stardewcraft")
public final class ParrotExpress {
    public enum Stop {
        VOLCANO(191,62,1789), ARCHAEOLOGY(137,62,1826), FARM(130,63,1859),
        FOREST(234,63,1850), DOCKS(163,60,1906);

        public final BlockPos root;
        Stop(int x, int y, int z) { root = new BlockPos(x,y,z); }

        public boolean present(Level level) {
            return present(level, BlockPos.ZERO);
        }

        /** {@code offset} is the island instance site translation (zero for the authored copy). */
        public boolean present(Level level, BlockPos offset) {
            var root = this.root.offset(offset);
            if (!island(level) || !level.hasChunkAt(root)) return false;
            var state = level.getBlockState(root);
            return state.is(GingerIslandBlocks.get("ginger_island_parrot_platform"))
                    && state.getValue(MapDecorStaticBlock.PART) == MapDecorStaticBlock.Part.MAIN
                    && state.getValue(MapDecorStaticBlock.FACING) == Direction.SOUTH;
        }

        boolean boarded(ServerPlayer p) {
            var offset = IslandInstanceSlots.translation(p.level(), p.blockPosition());
            var pos = p.blockPosition().subtract(offset);
            return pos.getZ() == root.getZ()-1 && pos.getX() >= root.getX()-2 && pos.getX() <= root.getX()
                    && p.getY() >= root.getY() && p.getY() <= root.getY()+.6 && present(p.level(), offset)
                    && !p.level().noCollision(p,p.getBoundingBox().move(0,-.04,0));
        }

        boolean accessible(ServerLevel level, FarmInstance farm, BlockPos offset) {
            var root = this.root.offset(offset);
            if (IslandContext.isBound(level,root) && IslandContext.farmInstance(level,root)
                    .filter(farm.getInstanceId()::equals).isEmpty()) return false;
            return switch (this) {
                case FARM -> IslandParrotWorks.WEST.completed(farm);
                case VOLCANO, ARCHAEOLOGY -> NorthTurtlePassage.open(
                        GoldenWalnutData.get(level.getServer(),farm.getInstanceId()),level.getGameTime())
                        && (this != ARCHAEOLOGY || IslandParrotWorks.DIG_SITE.completed(farm));
                default -> true;
            };
        }

        Optional<Vec3> landing(ServerPlayer player) {
            var level = player.serverLevel();
            var offset = IslandInstanceSlots.translation(level, player.blockPosition());
            var root = this.root.offset(offset);
            level.getChunkAt(root);
            if (!present(level, offset)) return Optional.empty();
            // South-facing, one tile beyond the open centre of the deck.
            return LeoTreehouseDoor.landing(level,root.west().south(),player).filter(at -> {
                var box = player.getDimensions(Pose.STANDING).makeBoundingBox(at);
                return level.getEntitiesOfClass(Player.class,box,p -> p!=player && p.isAlive() && !p.isSpectator()).isEmpty();
            });
        }
    }

    static final String FLAG = "Island_UpgradeParrotPlatform";
    public static final int ARRIVAL = 74;
    private record Ticket(UUID token, UUID farm, ServerLevel level, Stop from, int routes, BlockPos offset) {}
    private record Flight(Ticket ticket, Stop to, int started) {}
    private static final Map<ServerPlayer, Stop> standing = new WeakHashMap<>();
    private static final Map<ServerPlayer, Ticket> tickets = new WeakHashMap<>();
    private static final Map<ServerPlayer, Flight> flights = new WeakHashMap<>();
    private ParrotExpress() {}

    public record Service(boolean operating) implements CustomPacketPayload {
        static final Type<Service> TYPE = id("service");
        @Override public Type<Service> type() { return TYPE; }
    }
    public record Menu(UUID token, int routes) implements CustomPacketPayload {
        static final Type<Menu> TYPE = id("menu");
        @Override public Type<Menu> type() { return TYPE; }
    }
    public record Choice(UUID token, Stop stop) implements CustomPacketPayload {
        static final Type<Choice> TYPE = id("choice");
        @Override public Type<Choice> type() { return TYPE; }
    }
    public record Departure(Stop from, long start) implements CustomPacketPayload {
        static final Type<Departure> TYPE = id("departure");
        @Override public Type<Departure> type() { return TYPE; }
    }
    private static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> id(String suffix) {
        return new CustomPacketPayload.Type<>(new ResourceLocation("stardewcraft:parrot_express_"+suffix));
    }

    static void register(PayloadRegistrar registrar) {
        registrar.playToClient(Service.TYPE, StreamCodec.of((b,p) -> b.writeBoolean(p.operating()),
                b -> new Service(b.readBoolean())), (p,ctx) -> ctx.enqueueWork(() ->
                com.stardew.craft.client.gingerisland.ParrotExpressView.service(p.operating())));
        registrar.playToClient(Menu.TYPE,StreamCodec.of((b,p) -> { b.writeUUID(p.token()); b.writeByte(p.routes()); },
                b -> new Menu(b.readUUID(),b.readUnsignedByte())), (p,ctx) -> ctx.enqueueWork(() ->
                com.stardew.craft.client.gingerisland.ParrotExpressView.menu(p)));
        registrar.playToServer(Choice.TYPE,StreamCodec.of((b,p) -> { b.writeUUID(p.token()); b.writeEnum(p.stop()); },
                b -> new Choice(b.readUUID(),b.readEnum(Stop.class))), (p,ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer rider) depart(rider,p);
                }));
        registrar.playToClient(Departure.TYPE,StreamCodec.of((b,p) -> { b.writeEnum(p.from()); b.writeLong(p.start()); },
                b -> new Departure(b.readEnum(Stop.class),b.readLong())), (p,ctx) -> ctx.enqueueWork(() ->
                com.stardew.craft.client.gingerisland.ParrotExpressView.departure(p)));
    }

    private static boolean island(Level level) {
        return level.dimension() == ModDimensions.STARDEW_VALLEY || level.dimension() == IslandInstanceSlots.DIMENSION;
    }

    private static boolean ready(ServerPlayer p) {
        return island(p.level()) && p.isAlive() && !p.isSpectator()
                && !p.isPassenger() && !p.isFallFlying() && !p.getAbilities().flying
                && !com.stardew.craft.cutscene.server.ServerCutsceneTracker.isActive(p.getUUID());
    }

    private static boolean routeOpen(ServerPlayer rider, Ticket ticket, Stop to) {
        if (ticket.level()!=rider.level() || !ready(rider) || !ticket.from().boarded(rider)
                || (ticket.routes() & (1<<to.ordinal())) == 0
                || !ticket.offset().equals(IslandInstanceSlots.translation(rider.level(), rider.blockPosition()))) return false;
        var host = IslandParrotWorks.EXPRESS.farmAt(ticket.level(), rider.blockPosition()).orElse(null);
        return host!=null && host.getInstanceId().equals(ticket.farm()) && IslandParrotWorks.EXPRESS.completed(host)
                && ticket.from().accessible(ticket.level(),host,ticket.offset()) && to.accessible(ticket.level(),host,ticket.offset());
    }

    static void depart(ServerPlayer rider, Choice choice) {
        var ticket = tickets.get(rider);
        if (ticket==null || !ticket.token().equals(choice.token())) return;
        tickets.remove(rider);
        if (!routeOpen(rider,ticket,choice.stop()) || choice.stop().landing(rider).isEmpty()) return;
        flights.put(rider,new Flight(ticket,choice.stop(),rider.tickCount));
        rider.setSprinting(false);
        rider.setDeltaMovement(Vec3.ZERO);
        rider.playNotifySound(ModSounds.PARROT_CALL.get(),SoundSource.BLOCKS,1,1);
        PacketDistributor.sendToPlayer(rider,new Departure(ticket.from(),rider.level().getGameTime()));
    }

    private static void fly(ServerPlayer rider, Flight flight) {
        var ticket = flight.ticket();
        int age = rider.tickCount-flight.started();
        if (!ready(rider) || rider.level()!=ticket.level() || !ticket.from().boarded(rider)) {
            finish(rider,flight);
            return;
        }
        if (age==10) rider.playNotifySound(ModSounds.DWOP.get(),SoundSource.BLOCKS,1,1);
        if (age==30) rider.playNotifySound(ModSounds.TREE_THUD.get(),SoundSource.BLOCKS,1,1);
        if (age>10 && age%5==0) rider.playNotifySound(ModSounds.PARROT_FLAP.get(),SoundSource.BLOCKS,.4F,1);
        if (age<ARRIVAL) return;
        var at = routeOpen(rider,ticket,flight.to()) ? flight.to().landing(rider) : Optional.<Vec3>empty();
        finish(rider,flight);
        at.ifPresent(pos -> {
            ModTeleport.to(rider,ticket.level(),pos.x,pos.y,pos.z,Direction.SOUTH.toYRot(),0);
            rider.fallDistance=0;
        });
    }
    private static void finish(ServerPlayer rider, Flight flight) {
        flights.remove(rider);
        PacketDistributor.sendToPlayer(rider,new Departure(flight.ticket().from(),-1));
    }

    @SubscribeEvent public static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        var flight = flights.get(player);
        if (flight!=null) { fly(player,flight); return; }
        Stop aboard = null;
        if (island(player.level()) && player.tickCount%20==0) {
            var offset = IslandInstanceSlots.translation(player.level(), player.blockPosition());
            for (Stop stop : Stop.values()) {
                if (stop.root.offset(offset).closerToCenterThan(player.position(),48) && stop.present(player.level(), offset)) {
                    PacketDistributor.sendToPlayer(player,new Service(IslandParrotWorks.EXPRESS.completedAt(player.serverLevel(), player.blockPosition())));
                    // One update per nearby player is sufficient for all visible stations.
                    break;
                }
            }
        }
        if (ready(player)) {
            for (Stop stop : Stop.values()) if (stop.boarded(player)) { aboard=stop; break; }
        }
        if (aboard==null) {
            standing.remove(player);
            tickets.remove(player);
            return;
        }
        if (standing.put(player,aboard)==aboard) return;
        var level=player.serverLevel();
        var offset=IslandInstanceSlots.translation(level, player.blockPosition());
        var farm=IslandParrotWorks.EXPRESS.farmAt(level, player.blockPosition()).orElse(null);
        if (farm==null || !IslandParrotWorks.EXPRESS.completed(farm) || !aboard.accessible(level,farm,offset)) return;
        int routes=0;
        for (Stop stop : Stop.values()) if (stop!=aboard && stop.accessible(level,farm,offset)) routes |= 1<<stop.ordinal();
        var ticket=new Ticket(UUID.randomUUID(),farm.getInstanceId(),level,aboard,routes,offset);
        tickets.put(player,ticket);
        PacketDistributor.sendToPlayer(player,new Menu(ticket.token(),routes));
    }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) { standing.remove(p); tickets.remove(p); flights.remove(p); }
    }
}
