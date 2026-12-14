package com.stardew.craft.manager;

import com.stardew.craft.port.PortLevels;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.decor.DarkTalismanSealBlock;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.item.PowerSpecialItemService;
import com.stardew.craft.network.payload.DesertBusFadePayload;
import com.stardew.craft.network.payload.MagicWarpFlashPayload;
import com.stardew.craft.server.ServerScopedState;
import com.stardew.craft.sound.ModSounds;
import com.stardew.craft.weather.ModParticles;
import com.stardew.craft.world.HenchmanService;
import com.stardew.craft.world.PlayerAreaEvictionService;
import com.stardew.craft.world.WizardBasement;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.event.level.ChunkWatchEvent;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Runtime placement and per-player behavior for the witch cave seal and the cave and hut warp circles. */
@EventBusSubscriber(modid = "stardewcraft")
public final class WitchWarpCaveService {
    public static final BlockPos SEAL_POS = new BlockPos(52, 85, -213);
    public static final BlockPos UPPER_CIRCLE_POS = new BlockPos(52, 85, -221);
    public static final BlockPos LOWER_CIRCLE_POS = new BlockPos(51, 48, -223);

    public static final BlockPos HUT_CIRCLE = new BlockPos(55, 40, -245);
    private static final String ON_RED_CIRCLE = "stardewcraft_on_red_warp_circle";
    private static final byte TO_BASEMENT = 3;
    private static final byte TO_HUT = 4;
    private static final ChunkPos SEAL_CHUNK = new ChunkPos(SEAL_POS);
    private static final Map<UUID, Boolean> HIDDEN = ServerScopedState.track("WitchWarpCaveService.seal", new HashMap<>());
    private static final String SEAL_GATE_ID = "dark_talisman_seal";
    private static final AABB SEALED_AREA = new AABB(50.0D, 84.0D, -223.0D, 55.0D, 89.0D, -212.0D);
    private static final Vec3 SEAL_EXIT = new Vec3(52.5D, 85.0D, -211.5D);

    private static final String PENDING_START = "stardewcraft_magic_warp_start";
    private static final String PENDING_ROUTE = "stardewcraft_magic_warp_route";
    private static final String PENDING_WAS_INVISIBLE = "stardewcraft_magic_warp_was_invisible";
    private static final String LAST_WARP_TICK = "stardewcraft_magic_warp_last";
    private static final byte ROUTE_DOWN = 1;
    private static final byte ROUTE_UP = 2;
    private static final int FADE_OUT_AT = 20;
    private static final int WARP_AT = 28;
    private static final int FADE_IN_AT = 30;
    private static final int TRANSITION_END_AT = 44;

    private WitchWarpCaveService() {
    }

    public static void tickPlayer(ServerPlayer player) {
        if (player.level().dimension() != ModDimensions.STARDEW_VALLEY) {
            clearPendingWarp(player);
            player.getPersistentData().remove(ON_RED_CIRCLE);
            return;
        }

        if (player.tickCount % 40 == 0) {
            ensurePlaced(player.serverLevel());
        }
        boolean hasDarkTalisman = PowerSpecialItemService.hasDarkTalisman(player);
        if (player.tickCount % 20 == 0 && player.serverLevel().getChunkSource().chunkMap.getPlayers(SEAL_CHUNK, false).contains(player)
                && !Boolean.valueOf(hasDarkTalisman).equals(HIDDEN.get(player.getUUID()))) {
            syncSealForPlayer(player);
        }

        boolean evicted = PlayerAreaEvictionService.enforce(
                player,
                SEAL_GATE_ID,
                !hasDarkTalisman && SEALED_AREA.intersects(player.getBoundingBox()),
                SEAL_EXIT,
                null
        );
        if (evicted || tickPendingWarp(player)) {
            return;
        }

        long now = player.serverLevel().getGameTime();
        long lastWarp = player.getPersistentData().getLong(LAST_WARP_TICK);
        if (now - lastWarp < 8L) {
            return;
        }
        if (isStandingOn(player, UPPER_CIRCLE_POS)) {
            beginWarp(player, ROUTE_DOWN, now);
        } else if (isStandingOn(player, LOWER_CIRCLE_POS)) {
            beginWarp(player, ROUTE_UP, now);
        } else if (isStandingOn(player, HUT_CIRCLE) || isStandingOn(player, WizardBasement.CIRCLE)) {
            if (player.getPersistentData().getBoolean(ON_RED_CIRCLE) || player.isSpectator()) return;
            player.getPersistentData().putBoolean(ON_RED_CIRCLE, true);
            boolean fromHut = player.blockPosition().equals(HUT_CIRCLE);
            if (fromHut ? WizardBasement.prepareLanding(player.serverLevel())
                    : HenchmanService.hasMovedAside(player) && prepareHutLanding(player.serverLevel())) {
                beginWarp(player, fromHut ? TO_BASEMENT : TO_HUT, now);
            }
        } else {
            player.getPersistentData().remove(ON_RED_CIRCLE);
        }
    }

    public static void ensurePlaced(ServerLevel level) {
        if (level.dimension() != ModDimensions.STARDEW_VALLEY) {
            return;
        }

        if (level.hasChunkAt(SEAL_POS)) installSeal(level);
        ensureCircle(level, UPPER_CIRCLE_POS);
        ensureCircle(level, LOWER_CIRCLE_POS);
        if (level.hasChunkAt(HUT_CIRCLE)) prepareHutLanding(level);
        WizardBasement.restoreCircle(level);
    }

    private static boolean prepareHutLanding(ServerLevel level) {
        if (level.getBlockState(HUT_CIRCLE).isAir() && level.getBlockState(HUT_CIRCLE.below()).is(Blocks.SPRUCE_PLANKS)) {
            level.setBlockAndUpdate(HUT_CIRCLE, WizardBasement.redCircle());
        }
        return WizardBasement.safeCircle(level, HUT_CIRCLE);
    }

    private static void installSeal(ServerLevel level) {
        var seal = ModBlocks.DARK_TALISMAN_SEAL.get();
        BlockState lower = seal.defaultBlockState().setValue(DarkTalismanSealBlock.FACING, Direction.SOUTH);
        BlockState upper = lower.setValue(DarkTalismanSealBlock.HALF, DoubleBlockHalf.UPPER);
        var head = SEAL_POS.above();
        var footState = level.getBlockState(SEAL_POS);
        var headState = level.getBlockState(head);
        if (footState.equals(lower) && headState.equals(upper)) return;
        if (!footState.isAir() && !footState.is(seal) || !headState.isAir() && !headState.is(seal)) return;

        // The two physical cells are non-solid. Only send changes through the per-player view.
        if (!footState.equals(lower)) level.setBlock(SEAL_POS, lower, Block.UPDATE_KNOWN_SHAPE);
        if (!headState.equals(upper)) level.setBlock(head, upper, Block.UPDATE_KNOWN_SHAPE);
        for (ServerPlayer viewer : level.getChunkSource().chunkMap.getPlayers(SEAL_CHUNK, false)) syncSealForPlayer(viewer);
    }

    @SubscribeEvent
    public static void onSealChunkSent(ChunkWatchEvent.Watch event) {
        if (event.getLevel().dimension() == ModDimensions.STARDEW_VALLEY && SEAL_CHUNK.equals(event.getPos())) {
            syncSealForPlayer(event.getPlayer());
        }
    }

    public static void syncSealForPlayer(ServerPlayer player) {
        if (player.level().dimension() != ModDimensions.STARDEW_VALLEY || !player.serverLevel().hasChunkAt(SEAL_POS)) return;
        boolean hidden = PowerSpecialItemService.hasDarkTalisman(player);
        for (var pos : new BlockPos[]{SEAL_POS, SEAL_POS.above()}) {
            BlockState state = player.serverLevel().getBlockState(pos);
            if (state.is(ModBlocks.DARK_TALISMAN_SEAL.get())) {
                player.connection.send(new ClientboundBlockUpdatePacket(pos, hidden ? Blocks.AIR.defaultBlockState() : state));
            }
        }
        HIDDEN.put(player.getUUID(), hidden);
    }

    public static void onPlayerLogout(ServerPlayer player) {
        HIDDEN.remove(player.getUUID());
        clearPendingWarp(player);
        PlayerAreaEvictionService.clearPlayer(player);
    }

    private static void ensureCircle(ServerLevel level, BlockPos pos) {
        if (level.hasChunkAt(pos) && !level.getBlockState(pos).is(ModBlocks.MAGIC_WARP_CIRCLE.get())) {
            level.setBlock(pos, ModBlocks.MAGIC_WARP_CIRCLE.get().defaultBlockState(), Block.UPDATE_ALL);
        }
    }

    private static boolean isStandingOn(ServerPlayer player, BlockPos pos) {
        return player.blockPosition().equals(pos)
                && player.serverLevel().getBlockState(pos).is(ModBlocks.MAGIC_WARP_CIRCLE.get());
    }

    private static void beginWarp(ServerPlayer player, byte route, long now) {
        player.closeContainer();
        player.stopUsingItem();
        player.setDeltaMovement(Vec3.ZERO);
        player.getPersistentData().putLong(PENDING_START, now);
        player.getPersistentData().putByte(PENDING_ROUTE, route);
        player.getPersistentData().putBoolean(PENDING_WAS_INVISIBLE, player.isInvisible());
        player.getPersistentData().putLong(LAST_WARP_TICK, now);
        player.setInvisible(true);

        spawnBurst(player.serverLevel(), player.position());
        player.serverLevel().playSound(null, player.blockPosition(),
                ModSounds.WAND.get(), SoundSource.PLAYERS, 1.0F, 1.0F);
        PacketDistributor.sendToPlayer(player, new MagicWarpFlashPayload((byte) 0));
    }

    private static boolean tickPendingWarp(ServerPlayer player) {
        if (!player.getPersistentData().contains(PENDING_START)) {
            return false;
        }

        long elapsed = player.serverLevel().getGameTime() - player.getPersistentData().getLong(PENDING_START);
        byte route = player.getPersistentData().getByte(PENDING_ROUTE);
        player.setDeltaMovement(Vec3.ZERO);
        player.fallDistance = 0.0F;
        player.hurtMarked = true;

        if (elapsed >= 0L && elapsed <= 8L) {
            BlockPos origin = switch (route) {
                case ROUTE_DOWN -> UPPER_CIRCLE_POS;
                case TO_BASEMENT -> HUT_CIRCLE;
                case TO_HUT -> WizardBasement.CIRCLE;
                default -> LOWER_CIRCLE_POS;
            };
            spawnSweepStep(player.serverLevel(), origin,
                    (int) elapsed);
        }
        if (elapsed == FADE_OUT_AT) {
            PacketDistributor.sendToPlayer(player, new DesertBusFadePayload((byte) 0, WARP_AT - FADE_OUT_AT));
        } else if (elapsed == WARP_AT) {
            performWarp(player, route);
        } else if (elapsed == FADE_IN_AT) {
            PacketDistributor.sendToPlayer(player, new DesertBusFadePayload((byte) 1,
                    TRANSITION_END_AT - FADE_IN_AT));
        } else if (elapsed >= TRANSITION_END_AT) {
            clearPendingWarp(player);
        }
        return true;
    }

    private static void performWarp(ServerPlayer player, byte route) {
        BlockPos destination = switch (route) {
            case TO_BASEMENT -> WizardBasement.CIRCLE;
            case TO_HUT -> HUT_CIRCLE;
            case ROUTE_DOWN -> LOWER_CIRCLE_POS.north();
            default -> UPPER_CIRCLE_POS.south();
        };
        boolean red = route == TO_HUT || route == TO_BASEMENT;
        var world = player.serverLevel();
        boolean canArrive = red
                ? WizardBasement.safeCircle(world, destination) && (route != TO_HUT || HenchmanService.hasMovedAside(player))
                : (route != ROUTE_DOWN || PowerSpecialItemService.hasDarkTalisman(player))
                  && world.getBlockState(destination.below()).isFaceSturdy(world, destination.below(), Direction.UP)
                  && world.getFluidState(destination).isEmpty() && world.getFluidState(destination.above()).isEmpty()
                  && PortLevels.noBlockCollision(world, player, player.getDimensions(net.minecraft.world.entity.Pose.STANDING)
                          .makeBoundingBox(net.minecraft.world.phys.Vec3.atBottomCenterOf(destination)));
        if (canArrive) {
            float facing = red ? player.getYRot() : (route == ROUTE_DOWN ? Direction.NORTH : Direction.SOUTH).toYRot();
            player.teleportTo(player.serverLevel(), destination.getX() + 0.5, destination.getY(),
                    destination.getZ() + 0.5, facing, red ? player.getXRot() : 0);
        }
        restoreVisibility(player);
        player.setDeltaMovement(Vec3.ZERO);
        player.fallDistance = 0.0F;
        player.hurtMarked = true;
    }

    private static void spawnBurst(ServerLevel level, Vec3 center) {
        for (int i = 0; i < 12; i++) {
            double x = center.x + level.random.nextDouble() * 7.0D - 4.0D;
            double y = center.y + 0.25D + level.random.nextDouble() * 2.5D;
            double z = center.z + level.random.nextDouble() * 7.0D - 4.0D;
            level.sendParticles(ModParticles.MAGIC_WARP_BURST.get(), x, y, z, 1,
                    0.0D, 0.0D, 0.0D, 0.0D);
        }
    }

    private static void spawnSweepStep(ServerLevel level, BlockPos source, int step) {
        int firstIndex = step * 2;
        for (int offset = 0; offset < 2; offset++) {
            int index = firstIndex + offset;
            if (index > 16) {
                return;
            }
            level.sendParticles(ModParticles.MAGIC_WARP_SWEEP.get(),
                    source.getX() + 8.5D - index,
                    source.getY() + 0.5D,
                    source.getZ() + 0.5D,
                    1, 0.0D, 0.0D, 0.0D, -0.00390625D);
        }
    }

    private static void clearPendingWarp(ServerPlayer player) {
        restoreVisibility(player);
        player.getPersistentData().remove(PENDING_START);
        player.getPersistentData().remove(PENDING_ROUTE);
        player.getPersistentData().remove(PENDING_WAS_INVISIBLE);
    }

    private static void restoreVisibility(ServerPlayer player) {
        if (player.getPersistentData().contains(PENDING_WAS_INVISIBLE)) {
            player.setInvisible(player.getPersistentData().getBoolean(PENDING_WAS_INVISIBLE));
        }
    }
}
