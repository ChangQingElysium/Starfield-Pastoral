package com.stardew.craft.gingerisland;

import com.stardew.craft.port.PortEntities;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.client.gingerisland.PirateDartsView;
import com.stardew.craft.mining.GoldenWalnutData;
import com.stardew.craft.network.payload.OpenObjectDialoguePayload;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import com.stardew.craft.port.net.minecraft.network.codec.StreamCodec;
import com.stardew.craft.port.net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.PlayerTickEvent;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;
import com.stardew.craft.port.net.neoforged.neoforge.network.registration.PayloadRegistrar;

@EventBusSubscriber(modid="stardewcraft")
public final class PirateDarts {
    // 7 Stardew board pixels per model unit, 16 model units per Minecraft block.
    public static final double PIXELS_PER_BLOCK = 112;
    public static final BlockPos BOARD = PirateCoveDartboard.MOUNT;
    // Source debris pixel (1984,512) is tile (31,8), the stool east of the host.
    private static final BlockPos PRIZE_DROP = new BlockPos(264,52,1893);
    public static final Vec3 CENTER = Vec3.atLowerCornerOf(BOARD).add(1, 1, 2.5 / 16);
    // Each player sights along the same board axis without occupying a shared physical spot.
    public static final Vec3 THROW_EYE = new Vec3(265.18, 52.62, 1893.35);
    private static final int[] SECTORS = {20,1,18,4,13,6,10,15,2,17,3,19,7,16,8,11,14,9,12,5};
    private record Invitation(UUID nonce, UUID host, UUID farm, long expires) {}
    private static final Map<ServerPlayer,Invitation> invitations = new WeakHashMap<>();
    private static final Map<ServerPlayer,Round> rounds = new WeakHashMap<>();
    private static final class Round {
        final Invitation invitation;
        final int stage;
        // Translation of the island copy whose board is in play (always ZERO in the valley).
        final BlockPos offset;
        final Vec3 center, eye;
        final Vec3 start;
        final float startYaw;
        final float startPitch;
        int remaining, points = 301, thrown;
        long charge = -1, ready;
        long resultUntil = -1;
        Phase phase = Phase.AIM;
        int hitRemaining, beforeThrow;
        Vec3 aim;
        Round(Invitation invitation, ServerPlayer player, int stage, BlockPos offset) {
            this.invitation = invitation;
            this.stage = stage;
            this.offset = offset;
            center = CENTER.add(Vec3.atLowerCornerOf(offset));
            eye = THROW_EYE.add(Vec3.atLowerCornerOf(offset));
            start = player.position();
            startYaw = player.getYRot();
            startPitch = player.getXRot();
            remaining = switch (stage) { case 1 -> 15; case 2 -> 10; default -> 20; };
        }
    }

    public record Input(UUID nonce, int action) implements CustomPacketPayload {
        static final Type<Input> TYPE = new Type<>(new ResourceLocation("stardewcraft","darts_input"));
        public Type<Input> type() { return TYPE; }
    }
    public enum Phase { AIM, FLIGHT, SHOW_HIT, COUNT, BUST, CLOSED }
    public record State(UUID nonce,int points,int remaining,long charge,Vec3 mark,Phase phase,int hitRemaining,int resultThrows) implements CustomPacketPayload {
        static final Type<State> TYPE = new Type<>(new ResourceLocation("stardewcraft","darts_state"));
        public Type<State> type() { return TYPE; }
    }
    private record Prize(UUID ticket, boolean perfect) implements CustomPacketPayload {
        static final Type<Prize> TYPE = new Type<>(new ResourceLocation("stardewcraft","darts_prize"));
        public Type<Prize> type() { return TYPE; }
    }
    public record PrizeRead(UUID ticket) implements CustomPacketPayload {
        static final Type<PrizeRead> TYPE = new Type<>(new ResourceLocation("stardewcraft","darts_prize_read"));
        public Type<PrizeRead> type() { return TYPE; }
    }
    static void register(PayloadRegistrar registrar) {
        registrar.playToClient(Prize.TYPE, StreamCodec.of((b,p) -> { b.writeUUID(p.ticket); b.writeBoolean(p.perfect); },
                b -> new Prize(b.readUUID(), b.readBoolean())), (p,c) -> c.enqueueWork(() ->
                PirateDartsView.showPrize(p.ticket, victoryLines(p.perfect, true))));
        registrar.playToServer(PrizeRead.TYPE, StreamCodec.of((b,p) -> b.writeUUID(p.ticket), b -> new PrizeRead(b.readUUID())),
                (p,c) -> c.enqueueWork(() -> { if (c.player() instanceof ServerPlayer player) collectPrize(player, p.ticket); }));
        registrar.playToServer(Input.TYPE,StreamCodec.of((b,p)->{b.writeUUID(p.nonce);b.writeByte(p.action);},
                b->new Input(b.readUUID(),b.readByte())),(p,c)->c.enqueueWork(()-> {
                    if (c.player() instanceof ServerPlayer visitor) input(visitor,p);
                }));
        registrar.playToClient(State.TYPE,StreamCodec.of((b,p)->{
            b.writeUUID(p.nonce); b.writeInt(p.points); b.writeByte(p.remaining); b.writeLong(p.charge);
            b.writeDouble(p.mark.x); b.writeDouble(p.mark.y); b.writeDouble(p.mark.z); b.writeEnum(p.phase); b.writeByte(p.hitRemaining); b.writeByte(p.resultThrows);
        },b->new State(b.readUUID(),b.readInt(),b.readByte(),b.readLong(),new Vec3(b.readDouble(),b.readDouble(),b.readDouble()),b.readEnum(Phase.class),b.readByte(),b.readByte())),
                (p,c)->c.enqueueWork(()->PirateDartsView.sync(p)));
    }

    static boolean isPlaying(ServerPlayer player) { return rounds.containsKey(player); }

    static void offer(ServerPlayer player, PirateDartman host) {
        if (rounds.containsKey(player) || !PirateCoveParty.isPirateNight(player.serverLevel(), host.blockPosition())) return;
        var farm = PirateCoveParty.resortFarm(player.serverLevel(), host.blockPosition()).orElseThrow().getInstanceId();
        var data = GoldenWalnutData.get(player.server,farm);
        var pending = data.pendingDartsPrize(player.getUUID());
        if (pending != null && IslandContext.canModify(player, farm)) {
            PacketDistributor.sendToPlayer(player, new Prize(pending.ticket(), pending.perfect()));
            return;
        }
        int stage = data.dartsStage();
        var invite = new Invitation(UUID.randomUUID(),host.getUUID(),farm,player.level().getGameTime()+600);
        invitations.put(player,invite);
        PacketDistributor.sendToPlayer(player,new WillyDockNetwork.Offer(invite.nonce,"ginger.cove.pirates7_"+Math.min(3,stage)));
    }
    static boolean confirm(ServerPlayer p, UUID nonce) {
        var invite = invitations.get(p);
        if (invite == null || !invite.nonce.equals(nonce)) return false;
        invitations.remove(p);
        var level = p.serverLevel();
        if (!p.isAlive() || p.isSpectator() || level.getGameTime() > invite.expires
                || !(level.getEntity(invite.host) instanceof PirateDartman host) || !PirateCoveParty.isPirateNight(level, host.blockPosition())
                || !PortEntities.canInteractWithEntity(p, host, 0)) return true;
        var offset = IslandInstanceSlots.translation(level, host.blockPosition());
        if (!level.getBlockState(BOARD.offset(offset)).is(ModBlocks.PIRATE_COVE_DARTBOARD.get())
                || PirateCoveParty.resortFarm(level, host.blockPosition()).filter(f->f.getInstanceId().equals(invite.farm)).isEmpty()) return true;
        var r = new Round(invite, p, GoldenWalnutData.get(p.server, invite.farm).dartsStage(), offset);
        rounds.put(p,r);
        var sight = r.center.subtract(r.eye);
        float yaw = (float) Math.toDegrees(Math.atan2(-sight.x, sight.z));
        float pitch = (float) -Math.toDegrees(Math.atan2(sight.y, sight.horizontalDistance()));
        p.connection.teleport(p.getX(), p.getY(), p.getZ(), yaw, pitch);
        send(p,r,r.center);
        return true;
    }
    public static Vec3 aim(Vec3 eye,Vec3 direction,double ticks) {
        return aim(eye, direction, ticks, CENTER.z);
    }
    /** {@code boardZ} is the face plane of the board in play (its site's shifted CENTER.z). */
    public static Vec3 aim(Vec3 eye,Vec3 direction,double ticks,double boardZ) {
        if (direction.z >= -.001) return null;
        var intersection = eye.add(direction.scale((boardZ-eye.z)/direction.z));
        double seconds=ticks/20;
        return intersection.add(Math.sin(seconds*.75) * 32 / PIXELS_PER_BLOCK,-Math.sin(seconds*1.5) * 32 / PIXELS_PER_BLOCK,0);
    }
    public static double chargeTime(double elapsed) { return Math.abs(1 - (Math.max(0, elapsed) % 40) / 20); }
    public static double spread(double elapsed) { return Math.sqrt(chargeTime(elapsed)) * 32 / PIXELS_PER_BLOCK; }
    public static int score(double x, double up) {
        double r = Math.hypot(x,up);
        if (r < 5) return 50;
        if (r < 12) return 25;
        if (r > 88) return 0;
        double angle = (Math.toDegrees(Math.atan2(x,up))+369)%360;
        return SECTORS[(int)(angle/18)] * (r>=79 ? 2 : r>=46 && r<55 ? 3 : 1);
    }
    private static boolean valid(ServerPlayer p,Round r) {
        return p.isAlive() && !p.isSpectator() && p.position().distanceToSqr(r.start)<2.25
                && PirateCoveParty.isPirateNight(p.serverLevel(), BOARD.offset(r.offset))
                && p.serverLevel().getBlockState(BOARD.offset(r.offset)).is(ModBlocks.PIRATE_COVE_DARTBOARD.get());
    }
    private static void send(ServerPlayer p,Round r,Vec3 target) {
        PacketDistributor.sendToPlayer(p,new State(r.invitation.nonce,r.points,r.remaining,r.charge,target,r.phase,r.hitRemaining,r.resultUntil < 0 ? 0 : r.thrown));
    }
    private static void close(ServerPlayer p, Round r) {
        rounds.remove(p);
        if (p.isAlive() && (p.level().dimension() == com.stardew.craft.core.ModDimensions.STARDEW_VALLEY
                        || p.level().dimension() == IslandInstanceSlots.DIMENSION)
                && p.position().distanceToSqr(r.start) < 2.25) {
            p.connection.teleport(p.getX(), p.getY(), p.getZ(), r.startYaw, r.startPitch);
        }
        PacketDistributor.sendToPlayer(p,new State(r.invitation.nonce,-1,0,-1,r.center,Phase.CLOSED,0,0));
    }
    private static void input(ServerPlayer p,Input request) {
        var r=rounds.get(p);
        if (r==null || !r.invitation.nonce.equals(request.nonce)) return;
        if (!valid(p,r)) { close(p,r); return; }
        if (r.resultUntil >= 0) {
            if (request.action == 3 || request.action == 2) finish(p, r);
            return;
        }
        if (request.action==2) { close(p,r); return; }
        long now = p.level().getGameTime();
        if (r.phase != Phase.AIM || r.points==0 || r.remaining==0) return;
        if (request.action==0 && r.charge<0) {
            var target=aim(r.eye,p.getLookAngle(),now,r.center.z);
            if (target==null || Math.abs(target.x-r.center.x)>1.43 || Math.abs(target.y-r.center.y)>1.43) return;
            r.aim=target;
            r.charge=now;
            send(p,r,target);
        } else if (request.action==1 && r.charge>=0) {
            long held=now-r.charge;
            r.charge=-1;
            if (held<4) { send(p,r,r.center); return; }
            double angle=p.getRandom().nextDouble()*2*Math.PI;
            double distance=p.getRandom().nextDouble()*spread(held);
            var hit=r.aim.add(Math.sin(angle)*distance,Math.cos(angle)*distance,0);
            int hitPoints=score((hit.x-r.center.x) * PIXELS_PER_BLOCK,(hit.y-r.center.y) * PIXELS_PER_BLOCK);
            r.aim = hit;
            r.beforeThrow = r.points;
            r.hitRemaining = hitPoints;
            r.phase = Phase.FLIGHT;
            r.remaining--;
            r.thrown++;
            r.ready=now+20;
            send(p,r,hit);
        }
    }
    @SubscribeEvent public static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        var r=rounds.get(p);
        if (r==null) return;
        if (!valid(p,r)) { close(p,r); return; }
        long now = p.level().getGameTime();
        if (r.resultUntil >= 0) {
            if (now >= r.resultUntil) finish(p, r);
            return;
        }
        if (r.phase == Phase.AIM || now < r.ready) return;
        switch (r.phase) {
            case FLIGHT -> {
                r.phase = Phase.SHOW_HIT;
                r.ready = now + 20;
            }
            case SHOW_HIT -> {
                if (r.hitRemaining == 0) endThrow(r, now);
                else {
                    r.phase = Phase.COUNT;
                    r.ready = now + 10;
                }
            }
            case COUNT -> {
                if (r.hitRemaining == 0) {
                    endThrow(r, now);
                } else {
                    int step = r.hitRemaining > 10 && r.points > 10 ? 10 : 1;
                    r.points -= step;
                    r.hitRemaining -= step;
                    r.ready = now + 1;
                    if (r.points < 0) {
                        r.phase = Phase.BUST;
                        r.hitRemaining = 0;
                        r.ready = now + 20;
                    }
                }
            }
            case BUST -> {
                r.points = r.beforeThrow;
                endThrow(r, now);
            }
        }
        send(p, r, r.aim);
    }

    private static void endThrow(Round r, long now) {
        r.phase = Phase.AIM;
        if (r.points == 0 || r.remaining == 0) r.resultUntil = now + 60;
    }

    private static void finish(ServerPlayer p, Round r) {
        close(p,r);
        if (r.points!=0) {
            PacketDistributor.sendToPlayer(p, new OpenObjectDialoguePayload(List.of(Component.translatable("ginger.cove.pirates7_lose"))));
            return;
        }
        boolean perfect = r.thrown <= 6;
        if (p.server.isDedicatedServer() || p.server.getPlayerCount() > 1 || p.server.isPublished()) {
            var announcement = perfect ? Component.translatable("ginger.cove.darts_chat_perfect", p.getDisplayName())
                    : Component.translatable("ginger.cove.darts_chat_win", p.getDisplayName(), r.thrown);
            IslandContext.onlineFarmers(p.server, Optional.of(r.invitation.farm))
                    .forEach(member -> member.sendSystemMessage(announcement));
        }
        var data=GoldenWalnutData.get(p.server,r.invitation.farm);
        if (IslandContext.canModify(p,r.invitation.farm) && data.promiseDartsPrize(p.getUUID(), r.stage,
                new GoldenWalnutData.DartsPrize(r.invitation.nonce, perfect))) {
            PacketDistributor.sendToPlayer(p, new Prize(r.invitation.nonce, perfect));
        } else {
            PacketDistributor.sendToPlayer(p, new OpenObjectDialoguePayload(victoryLines(perfect, false)));
        }
    }

    private static List<Component> victoryLines(boolean perfect, boolean prize) {
        return List.of(Component.translatable("ginger.cove.pirates7_win" + (perfect ? "_perfect" : "")),
                Component.translatable("ginger.cove.pirates7_win" + (prize ? "prize" : "noprize")));
    }

    private static void collectPrize(ServerPlayer player, UUID ticket) {
        var level = player.serverLevel();
        if (level.dimension() != com.stardew.craft.core.ModDimensions.STARDEW_VALLEY
                && level.dimension() != IslandInstanceSlots.DIMENSION) return;
        var drop = PRIZE_DROP.offset(IslandInstanceSlots.translation(level, player.blockPosition()));
        if (!player.isAlive() || player.isSpectator() || !PortEntities.canInteractWithBlock(player, drop, 2)) return;
        PirateCoveParty.resortFarm(level, drop).filter(farm -> IslandContext.canModify(player, farm.getInstanceId()))
                .ifPresent(farm -> GoldenWalnutData.get(player.server, farm.getInstanceId()).deliverDartsPrize(
                        player.getUUID(), ticket, () -> WalnutDebris.tryReward(level, drop, 1, Optional.of(farm.getInstanceId()))));
    }
}
