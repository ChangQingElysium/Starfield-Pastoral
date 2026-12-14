package com.stardew.craft.minigame.rail;

import com.stardew.craft.port.PortEntities;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.decor.ArcadeMachineBlock;
import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.client.gui.arcade.RailArcadeScreen;
import com.stardew.craft.communitycenter.state.CCStoryFlags;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.cutscene.server.ServerCutsceneTracker;
import com.stardew.craft.player.PlayerStardewDataAPI;
import com.stardew.craft.specialorder.QiChallengeOrders;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import com.stardew.craft.port.net.minecraft.network.codec.StreamCodec;
import com.stardew.craft.port.net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.PlayerTickEvent;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;
import com.stardew.craft.port.net.neoforged.neoforge.network.registration.PayloadRegistrar;

import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;
import java.util.concurrent.TimeUnit;

/** One independently playable cabinet per visitor, with a server-verified result. */
@EventBusSubscriber(modid = "stardewcraft")
public final class RailArcade {
    public static final BlockPos CABINET = new BlockPos(54, 36, 9);
    private static final int IDLE_TICKS = 20 * 60 * 10;
    private static final Map<ServerPlayer, Seat> SEATS = new WeakHashMap<>();

    private RailArcade() {}

    public enum Action { START_ENDLESS, START_ROUTE, FINISH, LEAVE }
    public enum Phase { OPEN, RUN, RESULT, RETRY, CLOSED }
    public record Input(long seat, long run, Action action, int frames, int[] edges) implements CustomPacketPayload {
        private static final Type<Input> TYPE = new Type<>(new ResourceLocation("stardewcraft:rail_arcade_input"));
        @Override public Type<Input> type() { return TYPE; }
    }
    public record State(long seat, long run, Phase phase, RailRun.Mode mode, long seed, int score, int best)
            implements CustomPacketPayload {
        private static final Type<State> TYPE = new Type<>(new ResourceLocation("stardewcraft:rail_arcade_state"));
        @Override public Type<State> type() { return TYPE; }
    }
    private record Attempt(long id, long seed, RailRun.Mode mode, long startNanos,
                           Optional<QiChallengeOrders.ArcadeEntry> challenge) {}
    private static final class Seat {
        final long id;
        long lastUsed;
        Attempt attempt;

        Seat(long id, long lastUsed) {
            this.id = id;
            this.lastUsed = lastUsed;
        }
    }

    public static void register(PayloadRegistrar registrar) {
        registrar.playToServer(Input.TYPE, StreamCodec.of((buf, packet) -> {
            buf.writeLong(packet.seat());
            buf.writeLong(packet.run());
            buf.writeEnum(packet.action());
            buf.writeVarInt(packet.frames());
            buf.writeVarIntArray(packet.edges());
        }, buf -> new Input(buf.readLong(), buf.readLong(), buf.readEnum(Action.class),
                buf.readVarInt(), buf.readVarIntArray(RailRun.MAX_EDGES))),
                (packet, context) -> context.enqueueWork(() -> {
                    if (context.player() instanceof ServerPlayer player) receive(player, packet);
                }));
        registrar.playToClient(State.TYPE, StreamCodec.of((buf, state) -> {
            buf.writeLong(state.seat());
            buf.writeLong(state.run());
            buf.writeEnum(state.phase());
            buf.writeEnum(state.mode());
            buf.writeLong(state.seed());
            buf.writeVarInt(state.score());
            buf.writeVarInt(state.best());
        }, buf -> new State(buf.readLong(), buf.readLong(), buf.readEnum(Phase.class),
                buf.readEnum(RailRun.Mode.class), buf.readLong(), buf.readVarInt(), buf.readVarInt())),
                (state, context) -> context.enqueueWork(() -> RailArcadeScreen.sync(state)));
    }

    /** Installs the existing cabinet model on the free floor cell next to the vending machine. */
    public static void install(ServerLevel level) {
        if (level.dimension() != ModDimensions.STARDEW_VALLEY
                || !level.getBlockState(CABINET.below()).is(ModBlocks.FLOORING_BLOCK.get())) return;
        var cabinet = (ArcadeMachineBlock) ModBlocks.ARCADE_MACHINE.get();
        var original = level.getBlockState(CABINET);
        var base = cabinet.defaultBlockState().setValue(MapDecorStaticBlock.FACING, Direction.SOUTH);
        var installed = base.setValue(ArcadeMachineBlock.KART, true);
        if (!original.isAir() && original != base && original != installed) return;
        var top = level.getBlockState(CABINET.above());
        var extension = installed.setValue(MapDecorStaticBlock.PART, MapDecorStaticBlock.Part.EXTENSION);
        if (top == extension && original == installed) return;
        if (!top.isAir() && top != extension) return;
        if (original != installed && !level.setBlock(CABINET, installed, Block.UPDATE_CLIENTS)) return;
        if (!cabinet.placeExtensions(level, CABINET, installed) && original != installed) {
            MapDecorStaticBlock.runWithDropsSuppressed(() -> level.setBlock(CABINET, original, Block.UPDATE_CLIENTS));
        }
    }

    @SubscribeEvent public static void interact(PlayerInteractEvent.RightClickBlock event) {
        if (event.getHand() != InteractionHand.MAIN_HAND || event.getLevel().dimension() != ModDimensions.STARDEW_VALLEY
                || !(event.getLevel().getBlockState(event.getPos()).getBlock() instanceof MapDecorStaticBlock cabinet)
                || cabinet != ModBlocks.ARCADE_MACHINE.get()
                || !CABINET.equals(cabinet.findMainPos(event.getLevel(), event.getPos(), event.getLevel().getBlockState(event.getPos())))) return;
        event.setCancellationResult(InteractionResult.SUCCESS);
        event.setCanceled(true);
        if (!(event.getEntity() instanceof ServerPlayer player) || !atCabinet(player)) return;
        install(player.serverLevel());
        if (!hasKey(player)) {
            player.displayClientMessage(Component.translatable("stardewcraft.rail_arcade.locked"), true);
            return;
        }
        var seat = new Seat(player.getRandom().nextLong(), player.level().getGameTime());
        SEATS.put(player, seat);
        send(player, seat, Phase.OPEN, 0, RailRun.Mode.ENDLESS, 0, 0);
    }

    private static boolean atCabinet(ServerPlayer player) {
        return player.isAlive() && !player.isSpectator() && player.level().dimension() == ModDimensions.STARDEW_VALLEY
                && PortEntities.canInteractWithBlock(player, CABINET, .75)
                && player.level().getBlockState(CABINET).is(ModBlocks.ARCADE_MACHINE.get())
                && !ServerCutsceneTracker.isActive(player.getUUID());
    }

    private static boolean hasKey(ServerPlayer player) {
        return PlayerStardewDataAPI.getData(player).hasMailFlag(CCStoryFlags.HAS_SKULL_KEY);
    }

    private static void receive(ServerPlayer player, Input input) {
        var seat = SEATS.get(player);
        if (seat == null || seat.id != input.seat()) return;
        if (input.action() == Action.LEAVE) {
            SEATS.remove(player);
            return;
        }
        if (!atCabinet(player) || !hasKey(player)) {
            close(player, seat);
            return;
        }
        seat.lastUsed = player.level().getGameTime();
        if (input.action() == Action.START_ENDLESS || input.action() == Action.START_ROUTE) {
            if (seat.attempt != null) return;
            var mode = input.action() == Action.START_ENDLESS ? RailRun.Mode.ENDLESS : RailRun.Mode.ROUTE;
            var ticket = mode == RailRun.Mode.ENDLESS ? QiChallengeOrders.arcadeEntry(player)
                    : Optional.<QiChallengeOrders.ArcadeEntry>empty();
            seat.attempt = new Attempt(player.getRandom().nextLong(), player.getRandom().nextLong(), mode,
                    System.nanoTime(), ticket);
            send(player, seat, Phase.RUN, seat.attempt.id(), mode, seat.attempt.seed(), 0);
            return;
        }

        var attempt = seat.attempt;
        if (attempt == null || attempt.id() != input.run()) return;
        seat.attempt = null;
        long elapsed = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - attempt.startNanos());
        var score = input.frames() > elapsed * RailRun.FRAMES_PER_SECOND / 1_000 + 6
                ? java.util.OptionalInt.empty() : RailRun.replay(attempt.seed(), attempt.mode(), input.frames(), input.edges());
        if (score.isEmpty()) {
            send(player, seat, Phase.RETRY, attempt.id(), attempt.mode(), 0, 0);
            return;
        }
        if (attempt.mode() == RailRun.Mode.ENDLESS) {
            RailArcadeRecords.get(player.serverLevel()).record(player.getUUID(), score.getAsInt());
            attempt.challenge().ifPresent(ticket -> QiChallengeOrders.recordArcadeScore(player, ticket, score.getAsInt()));
        }
        send(player, seat, Phase.RESULT, attempt.id(), attempt.mode(), 0, score.getAsInt());
    }

    @SubscribeEvent public static void maintain(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % 10 != 0) return;
        var seat = SEATS.get(player);
        if (seat != null && (!atCabinet(player) || player.level().getGameTime() - seat.lastUsed > IDLE_TICKS)) close(player, seat);
    }

    private static void close(ServerPlayer player, Seat seat) {
        SEATS.remove(player);
        send(player, seat, Phase.CLOSED, 0, RailRun.Mode.ENDLESS, 0, 0);
    }

    private static void send(ServerPlayer player, Seat seat, Phase phase, long run, RailRun.Mode mode, long seed, int score) {
        PacketDistributor.sendToPlayer(player,
                new State(seat.id, run, phase, mode, seed, score, RailArcadeRecords.get(player.serverLevel()).best(player.getUUID())));
    }
}
