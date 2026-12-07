package com.stardew.craft.communitycenter.quarry;

import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.gingerisland.WillyRepairNight;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.event.level.ChunkWatchEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.PlayerTickEvent;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Projects the deck to each farm’s players, including the matching server collision shape. */
@EventBusSubscriber(modid = "stardewcraft")
public final class QuarryBridgeView {
    private static final ChunkPos CHUNK = new ChunkPos(new BlockPos(138, 80, -117));
    private record BridgeView(boolean intact, int finishedRows) {}

    private static final Map<UUID, BridgeView> shown = new HashMap<>();
    private QuarryBridgeView() {}

    private static boolean intact(ServerPlayer player) {
        return QuarryBridge.open(player) && !WillyRepairNight.watchingBridge(player);
    }

    public static boolean inBreak(BlockPos pos) {
        int z = pos.getZ();
        if (pos.getY() != 80 || z < -119 || z > -115) return false;
        int first = z == -118 || z == -115 ? 134 : 135;
        int last = z == -116 || z == -119 ? 142 : 141;
        return pos.getX() >= first && pos.getX() <= last;
    }

    private static BlockState timber(BlockPos pos, BlockState actual, boolean intact) {
        boolean edge = pos.getZ() == -119 || pos.getZ() == -115;
        return !intact && actual.is(edge ? Blocks.STRIPPED_OAK_WOOD : Blocks.OAK_PLANKS)
                ? Blocks.AIR.defaultBlockState() : actual;
    }

    public static BlockState collision(ServerPlayer player, BlockPos pos, BlockState actual) {
        if (player.level().dimension() != ModDimensions.STARDEW_VALLEY) return actual;
        return timber(pos, actual, intact(player));
    }

    public static BlockState interactionView(ServerPlayer player, BlockPos pos, BlockState actual) {
        if (!inBreak(pos) || player.level().dimension() != ModDimensions.STARDEW_VALLEY) return actual;
        var view = shown.get(player.getUUID());
        return timber(pos, actual, intact(player) || WillyRepairNight.watchingBridge(player)
                && view != null && pos.getZ() + 119 < view.finishedRows());
    }

    private static void send(ServerPlayer player, boolean intact, int finishedRows) {
        // Individual ends of the transverse deck boards and the longitudinal edge beams.
        for (int z = -119; z <= -115; z++) {
            for (int x = 134; x <= 142; x++) {
                BlockPos pos = new BlockPos(x, 80, z);
                if (!inBreak(pos)) continue;
                var actual = player.level().getBlockState(pos);
                player.connection.send(new ClientboundBlockUpdatePacket(pos,
                        timber(pos, actual, intact || z + 119 < finishedRows)));
            }
        }
        shown.put(player.getUUID(), new BridgeView(intact, finishedRows));
    }

    @SubscribeEvent public static void watch(ChunkWatchEvent.Watch event) {
        if (CHUNK.equals(event.getPos()) && event.getLevel().dimension() == ModDimensions.STARDEW_VALLEY)
            send(event.getPlayer(), intact(event.getPlayer()), 0);
    }

    @SubscribeEvent public static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)
                || player.level().dimension() != ModDimensions.STARDEW_VALLEY) return;
        QuarryAccessManager.enforce(player);
        if (player.tickCount % 10 != 0 || !com.stardew.craft.interior.door.CabinDoorViews.contains(player, CHUNK)) return;
        boolean intact = intact(player);
        var view = shown.get(player.getUUID());
        if (view == null || view.intact() != intact) send(player, intact, 0);
    }

    /** Lay the five existing timber rows into this viewer’s crossing during the overnight shot. */
    public static void layTimber(ServerPlayer viewer, int sceneAge) {
        if (sceneAge >= 45 && sceneAge <= 125 && (sceneAge - 45) % 20 == 0)
            send(viewer, false, 1 + (sceneAge - 45) / 20);
    }

    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        shown.remove(event.getEntity().getUUID());
    }
}
