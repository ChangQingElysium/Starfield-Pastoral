package com.stardew.craft.event;

import com.stardew.craft.server.ServerScopedState;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.core.ModMiningDimensions;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.network.payload.OpenSleepConfirmScreenPayload;
import com.stardew.craft.network.payload.SleepFadeRestorePayload;
import com.stardew.craft.time.StardewTimeManager;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import com.stardew.craft.port.net.neoforged.neoforge.event.entity.player.CanContinueSleepingEvent;
import com.stardew.craft.port.net.neoforged.neoforge.event.entity.player.CanPlayerSleepEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.entity.player.PlayerWakeUpEvent;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@SuppressWarnings("removal")
@EventBusSubscriber(modid = StardewCraft.MODID, bus = EventBusSubscriber.Bus.FORGE)
public final class SleepInteractionHandler {
    private SleepInteractionHandler() {
    }

    /** 玩家右键床后暂存的床位置，确认睡觉时取出使用 */
    private static final Map<UUID, BlockPos> pendingBedPositions = ServerScopedState.track("SleepInteractionHandler.pendingBedPositions", new ConcurrentHashMap<>());

    /** 保存玩家待确认的床位置 */
    public static void storePendingBedPos(ServerPlayer player, BlockPos bedPos) {
        pendingBedPositions.put(player.getUUID(), bedPos.immutable());
    }

    /** 取出并移除玩家待确认的床位置 */
    public static BlockPos consumePendingBedPos(ServerPlayer player) {
        return pendingBedPositions.remove(player.getUUID());
    }

    /** 清除所有暂存的床位置 */
    public static void clearAllPendingBedPositions() {
        pendingBedPositions.clear();
    }

    /**
     * 允许星露谷维度的玩家在任何时间（包括白天）继续睡觉。
     * 原版会在白天踢出睡觉的玩家（BedSleepingProblem.NOT_POSSIBLE_NOW），这里覆盖该行为。
     */
    @SubscribeEvent
    public static void onCanContinueSleeping(CanContinueSleepingEvent event) {
        var dim = event.getEntity().level().dimension();
        if (ModDimensions.isStardewWorld(dim)) {
            event.setContinueSleeping(true);
        }
    }

    @SuppressWarnings("null")
    @SubscribeEvent
    public static void onCanPlayerSleep(CanPlayerSleepEvent event) {
        var dim = event.getEntity().level().dimension();
        if ((ModDimensions.isStardewWorld(dim))
                && isSleepAnchorState(event.getState())) {
            event.setProblem(null);
        }
    }

    @SubscribeEvent
    public static void onPlayerWakeUp(PlayerWakeUpEvent event) {
        if (!event.updateLevel() || !(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        consumePendingBedPos(player);
        if (SleepVoteTracker.hasVoted(player)) {
            SleepVoteTracker.revokeVoteAndBroadcast(player);
            PacketDistributor.sendToPlayer(
                    player,
                    new SleepFadeRestorePayload());
        }
    }

    @SuppressWarnings("null")
    @SubscribeEvent
    public static void onRightClickBed(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        if (event.getHand() != InteractionHand.MAIN_HAND) {
            return;
        }
        // The island farmhouse bed also exists in every farm's island instance.
        if (player.level().dimension() != ModDimensions.STARDEW_VALLEY
                && player.level().dimension() != ModDimensions.GINGER_ISLAND) {
            return;
        }
        var state = player.level().getBlockState(event.getPos());
        if (!isSleepAnchorState(state)) {
            return;
        }
        if (player.isShiftKeyDown() && event.getItemStack().is(ModItems.PAINTBRUSH.get())) {
            return;
        }

        // 只能在已登记的玩家农场实例中睡觉。
        if (!com.stardew.craft.core.FarmAreaResolver.isInFarmArea(player.level(), event.getPos())
                && !com.stardew.craft.gingerisland.IslandFarmhouse.maySleep(player,player.serverLevel(),event.getPos())) {
            player.displayClientMessage(
                    net.minecraft.network.chat.Component.translatable("stardewcraft.farm.sleep_farm_only"), true);
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
            return;
        }

        // 不能在别人农场睡觉（需要 PERM_FULL 权限）
        if (com.stardew.craft.event.FarmAreaProtectionEvents.isOnProtectedFarm(player, event.getPos())) {
            player.displayClientMessage(
                    net.minecraft.network.chat.Component.translatable("stardewcraft.farm.sleep_no_permission"), true);
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
            return;
        }

        int currentMinute = StardewTimeManager.get().getCurrentTime();
        BlockPos sleepAnchor = resolveSleepAnchor(player.level(), event.getPos(), state, event.getHitVec());
        if (state.getBlock() instanceof com.stardew.craft.block.decor.BedDecorBlock bed
                && !player.isSleeping() && bed.pillowInUse(player.level(), sleepAnchor)) {
            player.displayClientMessage(net.minecraft.network.chat.Component.translatable("block.minecraft.bed.occupied"), true);
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
            return;
        }
        if (!player.isSleeping()) {
            player.startSleepInBed(sleepAnchor);
            if (!player.isSleeping()) {
                player.startSleeping(sleepAnchor);
                player.serverLevel().updateSleepingPlayerList();
            }
        }
        if (player.isSleeping()) {
            storePendingBedPos(player, sleepAnchor);
            PacketDistributor.sendToPlayer(player, new OpenSleepConfirmScreenPayload(currentMinute));
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
    }

    public static void leaveBed(ServerPlayer player, boolean immediately, boolean updateLevel) {
        var level = player.serverLevel();
        var landing = player.getSleepingPos().flatMap(bed ->
                level.getBlockEntity(bed) instanceof com.stardew.craft.block.utility.TentKitBlock.Camp
                        ? java.util.Optional.of(net.minecraft.world.phys.Vec3.atBottomCenterOf(bed))
                        : com.stardew.craft.gingerisland.IslandFarmhouse.wakeBesideBed(player, level, bed)
                                .or(() -> com.stardew.craft.farm.FarmhouseInterior.wakeBesideBed(player,level,bed)));
        player.stopSleepInBed(immediately, updateLevel);
        landing.ifPresent(feet -> com.stardew.craft.warp.ModTeleport.to(
                player, level, feet.x, feet.y, feet.z, player.getYRot(), 0));
    }

    private static boolean isSleepAnchorState(BlockState state) {
        return com.stardew.craft.block.decor.BedDecorBlock.isPlayerBed(state);
    }

    private static BlockPos resolveSleepAnchor(Level level, BlockPos pos, BlockState state,
                                               net.minecraft.world.phys.BlockHitResult hit) {
        if (state.getBlock() instanceof BedBlock && state.getValue(BedBlock.PART) == BedPart.FOOT) {
            BlockPos headPos = pos.relative(state.getValue(BedBlock.FACING));
            if (level.getBlockState(headPos).is(state.getBlock())) {
                return headPos;
            }
        }
        if (state.getBlock() instanceof com.stardew.craft.block.decor.BedDecorBlock bed) {
            return bed.sleepAnchor(level, pos, state, hit.getLocation());
        }
        return pos;
    }

}
