package com.stardew.craft.event;

import com.stardew.craft.server.PlayerScopedState;
import com.stardew.craft.block.decor.ResourceClumpBlock;
import com.stardew.craft.block.mine.MineRockClumpBlock;
import com.stardew.craft.mining.MineRockClumpMining;
import com.stardew.craft.network.payload.HudHintPayload;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.player.PlayerStardewDataAPI;
import com.stardew.craft.player.SkillType;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.BlockEvent;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@SuppressWarnings("null")
public final class ResourceClumpEvents {
    private static final int TOOL_SWING_TICKS = 7;
    private static final Map<UUID, MiningState> MINING = PlayerScopedState.track("ResourceClumpEvents.MINING", new ConcurrentHashMap<>());

    private ResourceClumpEvents() {
    }

    private record MiningState(BlockPos pos, long startTick) {
    }

    @SubscribeEvent
    public static void onMiningAttempt(PlayerInteractEvent.LeftClickBlock event) {
        var player = event.getEntity();
        if (player.isCreative() || player.isSpectator()
                || event.getAction() != PlayerInteractEvent.LeftClickBlock.Action.START) return;
        var block = player.level().getBlockState(event.getPos()).getBlock();
        String hint = block instanceof MineRockClumpBlock rock
                ? MineRockClumpMining.failureHint(rock.sourceId(), player.getMainHandItem())
                : block instanceof ResourceClumpBlock clump ? clump.failureHint(player.getMainHandItem()) : null;
        if (hint == null) return;
        // Zero destroy progress never reaches BreakEvent. Reject and explain on the initial hit,
        // equally for the main cell and every extension; server owns the throttled HUD message.
        event.setCanceled(true);
        if (player instanceof ServerPlayer serverPlayer) HudHintPayload.send(serverPlayer, hint);
    }

    @SubscribeEvent
    public static void onInspect(PlayerInteractEvent.RightClickBlock event) {
        var player = event.getEntity();
        if (player.isSpectator() || player.isShiftKeyDown()
                || event.getHand() != net.minecraft.world.InteractionHand.MAIN_HAND) return;
        var block = player.level().getBlockState(event.getPos()).getBlock();
        String hint = block instanceof MineRockClumpBlock rock ? MineRockClumpMining.inspectionHint(rock.sourceId())
                : block instanceof ResourceClumpBlock clump ? clump.inspectionHint() : null;
        if (hint == null) return;
        if (player instanceof ServerPlayer serverPlayer) HudHintPayload.send(serverPlayer, hint);
        event.setCanceled(true);
        event.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
    }

    @SubscribeEvent
    public static void onBreakSpeed(PlayerEvent.BreakSpeed event) {
        Player player = event.getEntity();
        if (player == null || player.isCreative()) {
            return;
        }

        BlockState state = event.getState();
        if (!(state.getBlock() instanceof ResourceClumpBlock clump)) {
            return;
        }

        ItemStack tool = player.getMainHandItem();
        if (!player.level().isClientSide
                && player instanceof ServerPlayer serverPlayer
                && player.level().dimension() == ModDimensions.STARDEW_VALLEY
                && !PlayerStardewDataAPI.canConsumeEnergy(serverPlayer, Float.MIN_NORMAL)) {
            event.setNewSpeed(0.0F);
            return;
        }

        event.setNewSpeed(clump.getDestroySpeed(tool));

        if (!player.level().isClientSide) {
            UUID playerId = player.getUUID();
            long now = player.level().getGameTime();
            MiningState prev = MINING.get(playerId);
            BlockPos pos = event.getPosition().orElse(null);
            if (pos != null && (prev == null || !prev.pos.equals(pos))) {
                MINING.put(playerId, new MiningState(pos, now));
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onBlockBreak(BlockEvent.BreakEvent event) {
        if (!(event.getPlayer() instanceof ServerPlayer player)
                || !(event.getLevel() instanceof ServerLevel level)) {
            return;
        }

        BlockState state = event.getState();
        if (!(state.getBlock() instanceof ResourceClumpBlock clump)) {
            return;
        }

        event.setCanceled(true);

        ItemStack tool = player.getMainHandItem();
        BlockPos pos = event.getPos().immutable();
        if (!player.isCreative() && clump.getRequiredPower(tool) <= 0.0F) {
            com.stardew.craft.network.payload.HudHintPayload.send(
                    player, clump.getRequirementTranslationKey());
            return;
        }

        // Canceling the vanilla break sends a correction to the player. Clear the clump
        // after that response so the replacement state reaches the player last.
        player.server.tell(new TickTask(player.server.getTickCount(), () -> {
            if (player.serverLevel() != level) {
                return;
            }
            if (level.getBlockState(pos) == state && consumeEnergyForClumpBreak(player, clump, pos)) {
                clump.breakClump(level, pos, state, player);
            }
            if (level.getBlockState(pos) != state) {
                player.connection.send(new ClientboundBlockUpdatePacket(level, pos));
            }
        }));
    }

    private static boolean consumeEnergyForClumpBreak(ServerPlayer player, ResourceClumpBlock clump, BlockPos pos) {
        if (player.isCreative() || player.level().dimension() != ModDimensions.STARDEW_VALLEY) {
            MINING.remove(player.getUUID());
            return true;
        }

        MiningState mining = MINING.remove(player.getUUID());
        if (mining == null || !mining.pos.equals(pos)) {
            return true;
        }

        long durationTicks = Math.max(1L, player.serverLevel().getGameTime() - mining.startTick);
        SkillType skill = clump.getRequiredTool() == ResourceClumpBlock.RequiredTool.AXE
                ? SkillType.FORAGING
                : SkillType.MINING;
        int skillLevel = PlayerStardewDataAPI.getSkillLevel(player, skill);
        float perSwing = Math.max(0.5F, 2.0F - skillLevel * 0.1F);
        float swings = (float) durationTicks / (float) TOOL_SWING_TICKS;
        float cost = perSwing * swings;
        return cost <= 0.0F || PlayerStardewDataAPI.consumeEnergyOrNotify(player, cost);
    }
}
