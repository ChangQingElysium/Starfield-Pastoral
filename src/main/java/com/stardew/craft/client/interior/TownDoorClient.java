package com.stardew.craft.client.interior;

import com.stardew.craft.client.gui.common.StardewConfirmDialogScreen;
import com.stardew.craft.client.gui.common.StardewQuestionDialogSpec;
import com.stardew.craft.communitycenter.CinemaAdmission;
import com.stardew.craft.core.ModDimensions;
import net.minecraft.network.chat.Component;
import com.stardew.craft.interior.door.TownDoorDefinitions;
import com.stardew.craft.interior.door.TownDoorNetwork;
import net.minecraft.client.Camera;
import com.stardew.craft.port.net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.event.level.LevelEvent;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Matrix4f;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class TownDoorClient {
    private static ClientLevel level;
    private static List<TownDoorNetwork.DoorState> doors = List.of();
    private static Vec3 previousFeet;
    private static int sequence;
    private static boolean awaitingCorrection;
    private static int suppressBlockOverlayFrames;
    private static final ArrayDeque<Integer> PENDING = new ArrayDeque<>();
    private static final Map<Integer, Integer> LAST_REVISIONS = new HashMap<>();
    private static final TownDoorRenderer RENDERER = new TownDoorRenderer();

    private TownDoorClient() {}

    public static boolean isPamHouseInstalled() {
        return doors.stream().anyMatch(door ->
                TownDoorDefinitions.isPamHouseConnection(door.id(), door.connection()));
    }

    public static void register(IEventBus bus) {
        bus.addListener(TownDoorComposite::registerReloadListener);
        // A slow frame can span several movement ticks, including the entire door threshold.
        MinecraftForge.EVENT_BUS.addListener((com.stardew.craft.port.net.neoforged.neoforge.client.event.ClientTickEvent.Post event) -> checkCrossing());
        TownDoorNetwork.receiveCinemaExit = question -> Minecraft.getInstance().setScreen(
                StardewConfirmDialogScreen.createQuestionDialog(StardewQuestionDialogSpec.of(
                        Component.translatable("stardewcraft.cinema.exit.question"),
                        List.of(Component.translatable("gui.yes"), Component.translatable("gui.no")),
                        answer -> PacketDistributor.sendToServer(new TownDoorNetwork.CinemaExitAnswer(question.sequence(), answer == 0)), -1)));
        TownDoorNetwork.receiveState = state -> {
            ClientLevel current = Minecraft.getInstance().level;
            if (current != level) resetLevel(current);

            // Payloads are ordered on the play connection, but keeping the revision guard here
            // protects the render state if a reconnect or another client-side queue replays an
            // older snapshot. A stale snapshot must not undo a newer open/closed transition.
            for (TownDoorNetwork.DoorState door : state.doors()) {
                Integer last = LAST_REVISIONS.get(door.id());
                if (last != null && door.revision() < last) return;
            }
            Map<Integer, TownDoorNetwork.DoorState> previous = new HashMap<>();
            for (TownDoorNetwork.DoorState door : doors) previous.put(door.id(), door);
            Map<Integer, TownDoorNetwork.DoorState> incoming = new HashMap<>();
            for (TownDoorNetwork.DoorState door : state.doors()) incoming.put(door.id(), door);

            for (TownDoorNetwork.DoorState old : doors) {
                TownDoorNetwork.DoorState next = incoming.get(old.id());
                if (next == null && TownDoorDefinitions.isFarmDoor(old.id())) LAST_REVISIONS.remove(old.id());
                if (next == null || !old.equals(next)) RENDERER.invalidateDoor(old.id());
            }
            for (TownDoorNetwork.DoorState door : state.doors()) {
                TownDoorNetwork.DoorState old = previous.get(door.id());
                LAST_REVISIONS.merge(door.id(), door.revision(), Math::max);
                if (!door.equals(old)) {
                    RENDERER.invalidateDoor(door.id());
                }
                // Re-apply even when the logical payload is unchanged. Another chunk update may
                // have arrived while this doorway was unloaded, leaving the client mesh stale.
                applyDoorBlockState(current, door);
            }
            doors = state.doors();
            if (doors.stream().noneMatch(door -> door.open() && TownDoorDefinitions.usesRemoteView(door.id())))
                CabinChunkRenderHooks.release();
            if (doors.stream().noneMatch(TownDoorNetwork.DoorState::open)) previousFeet = null;
        };
        TownDoorNetwork.receiveAck = ack -> {
            PENDING.removeIf(id -> id <= ack.sequence());
            if (ack.accepted()) {
                com.stardew.craft.client.sound.StardewMusicManager.leaveSamBoombox();
            } else {
                PENDING.clear();
                previousFeet = null;
                awaitingCorrection = true;
            }
        };
        MinecraftForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut event) -> {
            resetLevel(null);
            sequence = 0;
        });
        MinecraftForge.EVENT_BUS.addListener((LevelEvent.Unload event) -> {
            if (event.getLevel() == level) resetLevel(null);
        });
    }

    private static void resetLevel(ClientLevel next) {
        level = next;
        doors = List.of();
        LAST_REVISIONS.clear();
        previousFeet = null;
        awaitingCorrection = false;
        suppressBlockOverlayFrames = 0;
        PENDING.clear();
        RENDERER.close();
    }

    /** Applies the authoritative pair state immediately, closing the gap before block packets arrive. */
    private static void applyDoorBlockState(ClientLevel current, TownDoorNetwork.DoorState door) {
        if (current == null) return;
        var cinema = CinemaAdmission.forPortal(door.id());
        if (cinema != null) {
            var left = cinema.lobbyDoor();
            if (current.dimension() == com.stardew.craft.core.ModDimensions.STARDEW_VALLEY && current.hasChunkAt(left)) {
                applyDoorHalf(current, left, door.open());
                applyDoorHalf(current, left.east(), door.open());
            }
            return;
        }
        TownDoorDefinitions.Definition definition = TownDoorDefinitions.forConnection(door.id(), door.connection());
        if (definition == null) return;
        if (current.dimension() == com.stardew.craft.gingerisland.IslandInstanceSlots.DIMENSION)
            definition = definition.translated(com.stardew.craft.gingerisland.IslandInstanceSlots.translation(current,
                    net.minecraft.core.BlockPos.containing(door.connection().outside())));
        for (net.minecraft.core.BlockPos pos : definition.outsideDoors()) applyDoorHalf(current, pos, door.open());
        for (net.minecraft.core.BlockPos pos : definition.insideDoors()) applyDoorHalf(current, pos, door.open());
    }

    public static BlockState cinemaDoorCorrection(ClientLevel current, net.minecraft.core.BlockPos pos, BlockState state) {
        if (current != level || current.dimension() != ModDimensions.STARDEW_VALLEY || pos.getY() >= 0
                || !state.is(com.stardew.craft.block.ModBlocks.SHOP_GLASS_DOOR.get())) return state;
        for (var door : doors) {
            var cinema = CinemaAdmission.forPortal(door.id());
            if (cinema != null && cinema.lobbyDoorCell(pos)) return state.setValue(DoorBlock.OPEN, door.open());
        }
        return state;
    }

    private static void applyDoorHalf(ClientLevel level, net.minecraft.core.BlockPos lowerPos, boolean open) {
        applyDoorState(level, lowerPos, open);
        applyDoorState(level, lowerPos.above(), open);
    }

    private static void applyDoorState(ClientLevel level, net.minecraft.core.BlockPos pos, boolean open) {
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof DoorBlock || state.getBlock() instanceof com.stardew.craft.block.decor.JojaEntryBlock)) return;
        BlockState updated = state.setValue(DoorBlock.OPEN, open);
        if (updated != state) level.setBlock(pos, updated, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
    }

    /** Runs before the outer render updates its camera and visibility state. */
    public static void beforeRender(DeltaTracker delta) {
        if (suppressBlockOverlayFrames > 0) suppressBlockOverlayFrames--;
        checkCrossing();
    }

    /** Allocates and clears the stencil immediately before the outer world starts drawing. */
    public static void prepareFrame() {
        Minecraft mc = Minecraft.getInstance();
        if (!doors.isEmpty() && mc.player != null && mc.level != null
                && (com.stardew.craft.gingerisland.VolcanoPassages.portalWorld(mc.level) || mc.level.dimension() == net.minecraft.world.level.Level.OVERWORLD)) {
            RENDERER.prepareFrame(doors);
        }
    }

    /** Pre-camera traversal order adapted from Immersive Portals (Apache-2.0). */
    private static void checkCrossing() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != level) resetLevel(mc.level);
        if (mc.player == null || doors.isEmpty() || awaitingCorrection
                || mc.isPaused() || mc.getCameraEntity() != mc.player || mc.player.isPassenger() || mc.player.isVehicle()
                || !(com.stardew.craft.gingerisland.VolcanoPassages.portalWorld(mc.level) || mc.level.dimension() == net.minecraft.world.level.Level.OVERWORLD)) {
            previousFeet = null;
            return;
        }
        var player = mc.player;
        Vec3 physical = player.position();
        if (previousFeet != null && PENDING.size() < 8) {
            crossing:
            for (TownDoorNetwork.DoorState door : doors) {
                if (!door.open()) continue;
                for (int side = 0; side < 2; side++) {
                    boolean entering = side == 0;
                    if (!(entering ? door.enter() : door.exit())) continue;
                    if (!door.connection().crosses(previousFeet, physical,
                            player.getBbWidth(), player.getBbHeight(), entering)) continue;
                    var target = new net.minecraft.world.level.ChunkPos(net.minecraft.core.BlockPos.containing(door.connection().destination(entering)));
                    boolean needsSync = !entering && CinemaAdmission.forPortal(door.id()) != null
                            || TownDoorDefinitions.usesRemoteView(door.id())
                            && mc.level.getChunkSource().getChunk(target.x,target.z,false)==null;
                    boolean housing = TownDoorDefinitions.isFarmhouse(door.id());
                    Vec3 destination = needsSync ? null : door.connection().movementDestination(mc.level, player, physical, entering, housing);
                    if (destination == null && !needsSync && !housing) continue;
                    needsSync |= destination == null;
                    int id = ++sequence;
                    PacketDistributor.sendToServer(new TownDoorNetwork.Cross(id, door.id(), door.revision(),
                            entering, previousFeet, physical, needsSync));
                    PENDING.addLast(id);
                    if (needsSync) {
                        awaitingCorrection = true;
                        break crossing;
                    }
                    door.connection().movePlayer(player, destination, entering);
                    suppressBlockOverlayFrames = 5;
                    RENDERER.onClientTeleport(door.id());
                    physical = destination;
                    break crossing;
                }
            }
        }
        previousFeet = physical;
    }

    public static void corrected() {
        previousFeet = null;
        awaitingCorrection = false;
        PENDING.clear();
    }

    /** Avoids the vanilla full-screen in-wall texture while the eye crosses a doorway. */
    public static boolean suppressBlockOverlay() {
        if (suppressBlockOverlayFrames > 0) return true;
        Minecraft mc = Minecraft.getInstance();
        if (doors.isEmpty() || mc.player == null || mc.level == null
                || !(com.stardew.craft.gingerisland.VolcanoPassages.portalWorld(mc.level) || mc.level.dimension() == net.minecraft.world.level.Level.OVERWORLD)) return false;
        Vec3 eye = mc.player.getEyePosition(com.stardew.craft.port.net.minecraft.client.DeltaTracker.client().getGameTimeDeltaPartialTick(true));
        for (TownDoorNetwork.DoorState door : doors) {
            if (!door.open()) continue;
            for (int side = 0; side < 2; side++) {
                boolean entering = side == 0;
                Vec3 center = door.connection().origin(entering);
                if (Math.abs(door.connection().distance(eye, entering)) <= .35
                        && Math.abs(door.connection().lateralOffset(eye, center, entering)) <= door.connection().width() * .5 + .2
                        && Math.abs(eye.y - center.y) <= door.connection().halfHeight() + .2) return true;
            }
        }
        return false;
    }

    /** Third-person camera rays continue through the closest crossed doorway. */
    public static net.minecraft.world.phys.BlockHitResult clipCamera(net.minecraft.world.level.BlockGetter world,
                                                                    net.minecraft.world.level.ClipContext context) {
        var hit = world.clip(context);
        CameraCrossing portal = nearestCameraCrossing(context.getFrom(), context.getTo());
        if (portal == null) return hit;
        Vec3 from = context.getFrom(), to = context.getTo();
        Vec3 crossing = from.lerp(to, portal.fraction());
        if (hit.getType() != net.minecraft.world.phys.HitResult.Type.MISS
                && hit.getLocation().distanceToSqr(from) < crossing.distanceToSqr(from) - 1e-5) return hit;
        var link = portal.door().connection();
        boolean entering = portal.entering();
        Vec3 start = link.mapPoint(crossing.add(to.subtract(from).normalize().scale(.001)), entering);
        var remote = world.clip(new net.minecraft.world.level.ClipContext(start, link.mapPoint(to, entering),
                net.minecraft.world.level.ClipContext.Block.VISUAL, net.minecraft.world.level.ClipContext.Fluid.NONE,
                Minecraft.getInstance().player));
        Vec3 translated = link.mapPoint(remote.getLocation(), !entering);
        return remote.getType() == net.minecraft.world.phys.HitResult.Type.MISS
                ? net.minecraft.world.phys.BlockHitResult.miss(translated, remote.getDirection(), remote.getBlockPos())
                : new net.minecraft.world.phys.BlockHitResult(translated, remote.getDirection(), remote.getBlockPos(), remote.isInside());
    }

    public static CameraCrossing thirdPersonCrossing(Vec3 camera) {
        Minecraft mc = Minecraft.getInstance();
        if (doors.isEmpty() || mc.player == null || mc.options.getCameraType().isFirstPerson()
                || mc.getCameraEntity() != mc.player) return null;
        Vec3 eye = mc.player.getEyePosition(com.stardew.craft.port.net.minecraft.client.DeltaTracker.client().getGameTimeDeltaPartialTick(true));
        return nearestCameraCrossing(eye, camera);
    }

    private static CameraCrossing nearestCameraCrossing(Vec3 from, Vec3 to) {
        CameraCrossing best = null;
        for (TownDoorNetwork.DoorState door : doors) {
            if (!door.open()) continue;
            for (int side = 0; side < 2; side++) {
                boolean entering = side == 0;
                double fraction = cameraCrossing(door, from, to, entering);
                if (!Double.isNaN(fraction) && (best == null || fraction < best.fraction())) {
                    best = new CameraCrossing(door, entering, fraction);
                }
            }
        }
        return best;
    }

    private static double cameraCrossing(TownDoorNetwork.DoorState door, Vec3 from, Vec3 to, boolean entering) {
        double before = door.connection().distance(from, entering);
        double after = door.connection().distance(to, entering);
        if (before <= 0 || after >= 0) return Double.NaN;
        double fraction = before / (before - after);
        Vec3 point = from.lerp(to, fraction), center = door.connection().origin(entering);
        return Math.abs(door.connection().lateralOffset(point, center, entering)) <= door.connection().width() * .5
                && Math.abs(point.y - center.y) <= door.connection().halfHeight() ? fraction : Double.NaN;
    }

    public static void renderPortal(DeltaTracker delta, long finishNanoTime, Camera camera,
                                    com.mojang.blaze3d.vertex.PoseStack.Pose view, Matrix4f projection) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != level) resetLevel(mc.level);
        if (!doors.isEmpty() && mc.player != null && mc.level != null
                && (com.stardew.craft.gingerisland.VolcanoPassages.portalWorld(mc.level) || mc.level.dimension() == net.minecraft.world.level.Level.OVERWORLD)) {
            RENDERER.render(delta, finishNanoTime, camera, view, projection);
        }
    }

    public static void renderAfterWorld(DeltaTracker delta, long finishNanoTime, Camera camera, com.mojang.blaze3d.vertex.PoseStack.Pose view, Matrix4f projection) {
        if (Minecraft.getInstance().level == level && !doors.isEmpty()) RENDERER.renderAfterWorld(delta, finishNanoTime, camera, view, projection);
    }

    public static void shaderReload() {
        RENDERER.close();
    }

    public record CameraCrossing(TownDoorNetwork.DoorState door, boolean entering, double fraction) {}
}
