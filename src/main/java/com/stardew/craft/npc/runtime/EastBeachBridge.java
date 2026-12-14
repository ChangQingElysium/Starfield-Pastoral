package com.stardew.craft.npc.runtime;

import com.stardew.craft.port.PortEntities;
import com.stardew.craft.server.PlayerScopedState;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.network.payload.DesertBusFadePayload;
import com.stardew.craft.network.payload.OpenObjectDialoguePayload;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.sound.ModSounds;
import com.stardew.craft.player.PlayerDataEventHandler;
import com.stardew.craft.time.StardewTimeManager;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.level.ChunkWatchEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.level.ExplosionEvent;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.PlayerTickEvent;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Personal reconstruction of the existing seven-log crossing at the tidal creek. */
@EventBusSubscriber(modid = "stardewcraft")
public final class EastBeachBridge {
    static final String REPAIRED = "beachBridgeFixed";
    private static final String REPAIR_DAY = "eastBeachBridgeRepairDay";
    private static final BlockPos APPROACH = new BlockPos(91, 59, 106);
    private static final Map<UUID, Boolean> nearbyViews = PlayerScopedState.track("EastBeachBridge.nearbyViews", new HashMap<>());
    private static final Map<UUID, Long> construction = PlayerScopedState.track("EastBeachBridge.construction", new HashMap<>());
    private EastBeachBridge() {}

    public static boolean repaired(ServerPlayer player) {
        return PlayerDataManager.getPlayerData(player).hasMailFlag(REPAIRED);
    }

    /** Daily routes are chosen before the farmer can repair the bridge. */
    static boolean repairedBeforeToday(UUID farmer) {
        var data = PlayerDataManager.getPlayerData(farmer);
        return data.hasMailFlag(REPAIRED) && data.getStat(REPAIR_DAY) != StardewTimeManager.get().getAbsoluteDay();
    }

    static final NpcRoutePlanner.NpcRouteStep BEACH_PATH =
            NpcRoutePlanner.NpcRouteStep.via("beach_west_path", new Vec3(66.5, 60, 91.5));
    private static final NpcRoutePlanner.NpcRouteStep WEST_END =
            NpcRoutePlanner.NpcRouteStep.via("beach_bridge_west", Vec3.atBottomCenterOf(APPROACH.above()));
    private static final NpcRoutePlanner.NpcRouteStep EAST_END =
            NpcRoutePlanner.NpcRouteStep.via("beach_bridge_east", Vec3.atBottomCenterOf(APPROACH.east(7).above()));

    static void routeSketchWalk(Vec3 from, List<NpcRoutePlanner.NpcRouteStep> steps) {
        for (int i = 0; i < steps.size(); i++) {
            var step = steps.get(i);
            if (step.mode == NpcRoutePlanner.RouteStepMode.WALK) {
                var feet = BlockPos.containing(from);
                boolean onBridge = gap(feet.below());
                boolean onEastBank = feet.getY() >= 59 && feet.getY() <= 62
                        && TidepoolShore.contains(feet.getX(), feet.getZ());
                if ("leah_tidal_pool".equals(step.pointId)) {
                    if (onBridge) steps.add(i, EAST_END);
                    else if (!onEastBank) steps.addAll(i, List.of(BEACH_PATH, WEST_END, EAST_END));
                    return;
                }
                var to = BlockPos.containing(step.target);
                if ((onEastBank || onBridge) && !TidepoolShore.contains(to.getX(), to.getZ())) {
                    steps.addAll(i, onBridge ? List.of(WEST_END, BEACH_PATH) : List.of(EAST_END, WEST_END, BEACH_PATH));
                    return;
                }
            }
            from = step.target;
        }
    }

    public static boolean gap(BlockPos pos) {
        return pos.getY() == 59 && pos.getZ() >= 105 && pos.getZ() <= 107
                && pos.getX() >= 92 && pos.getX() <= 96
                && !(pos.getX() == 92 && pos.getZ() == 105 || pos.getX() == 96 && pos.getZ() == 107);
    }

    public static BlockState view(ServerPlayer player, BlockPos pos, BlockState actual) {
        if (player.level().dimension() == ModDimensions.STARDEW_VALLEY && gap(pos)
                && timber(actual) && !repaired(player)) return Blocks.WATER.defaultBlockState();
        return actual;
    }

    private static boolean timber(BlockState state) {
        return state.is(Blocks.STRIPPED_SPRUCE_LOG) && state.getValue(RotatedPillarBlock.AXIS) == Direction.Axis.X;
    }

    private static void send(ServerPlayer p, ChunkPos chunk) {
        for (var pos : BlockPos.betweenClosed(92,59,105,96,59,107)) {
            if (!gap(pos) || chunk != null && !chunk.equals(new ChunkPos(pos)) || !p.level().hasChunkAt(pos)) continue;
            var actual = p.level().getBlockState(pos);
            p.connection.send(new ClientboundBlockUpdatePacket(pos.immutable(), view(p,pos,actual)));
        }
    }

    /** Restore the personal missing-plank view after the festival overlay has restored the shared logs. */
    public static void refreshAfterLuau(net.minecraft.server.level.ServerLevel level) {
        for (var player : level.players()) {
            for (int x = 5; x <= 6; x++) {
                var chunk = new ChunkPos(x, 6);
                if (com.stardew.craft.interior.door.CabinDoorViews.contains(player, chunk)) send(player, chunk);
            }
        }
    }

    @SubscribeEvent public static void watch(ChunkWatchEvent.Watch e) {
        if (e.getLevel().dimension() == ModDimensions.STARDEW_VALLEY && e.getPos().z == 6
                && (e.getPos().x == 5 || e.getPos().x == 6)) send(e.getPlayer(), e.getPos());
    }

    private static boolean bridgeDeck(BlockPos pos) {
        return pos.getY() == 59 && pos.getX() >= 91 && pos.getX() <= 97 && pos.getZ() >= 105 && pos.getZ() <= 107;
    }

    @SubscribeEvent
    public static void protectDeck(BlockEvent.BreakEvent event) {
        if (event.getLevel() instanceof net.minecraft.server.level.ServerLevel level
                && level.dimension() == ModDimensions.STARDEW_VALLEY && bridgeDeck(event.getPos()) && timber(event.getState())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void protectDeck(ExplosionEvent.Detonate event) {
        if (event.getLevel().dimension() == ModDimensions.STARDEW_VALLEY)
            event.getAffectedBlocks().removeIf(pos -> bridgeDeck(pos) && timber(event.getLevel().getBlockState(pos)));
    }

    private static boolean repairPoint(BlockPos pos) {
        return pos.getX() == 91 && pos.getY() == 59 && pos.getZ() >= 105 && pos.getZ() <= 107;
    }

    @SubscribeEvent public static void interact(PlayerInteractEvent.RightClickBlock e) {
        if (e.getLevel().dimension() != ModDimensions.STARDEW_VALLEY || e.getHand() != InteractionHand.MAIN_HAND
                || !repairPoint(e.getPos()) || !timber(e.getLevel().getBlockState(e.getPos()))) return;
        if (e.getEntity() instanceof ServerPlayer p) {
            if (repaired(p)) return;
            if (wood(p) < 300) PacketDistributor.sendToPlayer(p, new OpenObjectDialoguePayload(Component.translatable("beach.bridge.hint")));
            else BeachOffer.ask(p, false);
            e.setCancellationResult(InteractionResult.SUCCESS);
            e.setCanceled(true);
        }
    }

    private static int wood(ServerPlayer p) {
        return p.getInventory().clearOrCountMatchingItems(s -> s.is(ModItems.WOOD_NORMAL.get()), 0, p.inventoryMenu.getCraftSlots());
    }

    static void repair(ServerPlayer p) {
        if (repaired(p) || !PortEntities.canInteractWithBlock(p, APPROACH, 1) || !timber(p.level().getBlockState(APPROACH))) return;
        if (wood(p) < 300) {
            PacketDistributor.sendToPlayer(p,new OpenObjectDialoguePayload(Component.translatable("beach.bridge.hint")));
            return;
        }
        p.getInventory().clearOrCountMatchingItems(s -> s.is(ModItems.WOOD_NORMAL.get()), 300, p.inventoryMenu.getCraftSlots());
        var data = PlayerDataManager.getPlayerData(p);
        data.setStat(REPAIR_DAY, StardewTimeManager.get().getAbsoluteDay());
        data.addMailFlag(REPAIRED);
        PlayerDataEventHandler.syncPlayerData(p, data);
        p.containerMenu.broadcastChanges();
        construction.put(p.getUUID(), p.serverLevel().getGameTime());
        PacketDistributor.sendToPlayer(p, new DesertBusFadePayload((byte)0, 8));
        send(p,null);
    }

    @SubscribeEvent public static void tick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        // A farm profile can finish loading after the crossing's chunks were sent.
        // Reconcile both already-tracked chunks on approach and when that player's progress changes.
        if (p.tickCount % 5 == 0) {
            if (p.level().dimension() == ModDimensions.STARDEW_VALLEY && APPROACH.closerToCenterThan(p.position(), 32)) {
                boolean fixed = repaired(p);
                Boolean previous = nearbyViews.put(p.getUUID(), fixed);
                if (previous == null || previous != fixed) send(p, null);
            } else {
                nearbyViews.remove(p.getUUID());
            }
        }
        var started = construction.get(p.getUUID());
        if (started != null) {
            long elapsed = p.serverLevel().getGameTime() - started;
            if (elapsed >= 80 || p.level().dimension() != ModDimensions.STARDEW_VALLEY) {
                construction.remove(p.getUUID());
                PacketDistributor.sendToPlayer(p, new DesertBusFadePayload((byte)1, 8));
            } else if (elapsed == 20 || elapsed == 30 || elapsed == 40 || elapsed == 50 || elapsed == 60 || elapsed == 64) {
                p.playNotifySound((elapsed <= 50 ? ModSounds.CRAFTING : elapsed == 60 ? ModSounds.AXCHOP : ModSounds.SHIP).get(), SoundSource.BLOCKS, 1, 1);
            }
        }
        TidepoolShore.enforce(p);
    }

    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent e) {
        BeachOffer.clear(e.getEntity().getUUID());
    }
}
