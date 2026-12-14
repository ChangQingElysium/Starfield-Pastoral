package com.stardew.craft.forest;

import com.stardew.craft.port.PortEntities;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.farm.FarmInstanceRegistry;
import com.stardew.craft.server.PlayerScopedState;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ClientboundSectionBlocksUpdatePacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.ChunkWatchEvent;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.PlayerTickEvent;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = "stardewcraft")
public final class RaccoonStumpView {
    private static final Map<UUID, RaccoonStumpLayout> shown =
            PlayerScopedState.track("RaccoonStumpView.shown", new HashMap<>());
    private static final Map<UUID, UUID> viewedFarm =
            PlayerScopedState.track("RaccoonStumpView.farm", new HashMap<>());
    private static final ChunkPos[] siteChunks = {
            new ChunkPos(-9, 0), new ChunkPos(-8, 0), new ChunkPos(-9, 1), new ChunkPos(-8, 1)
    };
    public static final BlockPos BERRY_BUSH = new BlockPos(-127, 64, 18);
    private RaccoonStumpView() {}

    // Keep collision and client update hot paths independent of loading the building.
    public static boolean within(BlockPos p) {
        return p.getX() >= -141 && p.getX() <= -113 && p.getY() >= 63 && p.getY() <= 87
                && p.getZ() >= 1 && p.getZ() <= 20;
    }

    static RaccoonStumpLayout resolve(ServerPlayer p) {
        var key = FarmInstanceRegistry.get(p.server).getOwnerForPlayer(p.getUUID());
        if (key != null) {
            var family = RaccoonStump.family(p.server, key);
            if (family.contains("RepairDay")) return RaccoonStumpLayout.REPAIRED;
            if (family.contains("FallenDay")) return RaccoonStumpLayout.FALLEN;
        }
        return com.stardew.craft.time.StardewTimeManager.get().getCurrentSeason() == 3
                ? RaccoonStumpLayout.STANDING_WINTER : RaccoonStumpLayout.STANDING;
    }

    public static BlockState collision(ServerPlayer p, BlockPos pos, BlockState actual) {
        if (!within(pos) || p.level().dimension() != ModDimensions.STARDEW_VALLEY) return actual;
        var layout = shown.get(p.getUUID());
        return (layout == null ? resolve(p) : layout).project(pos, actual);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void use(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !within(event.getPos())) return;
        var actual = p.level().getBlockState(event.getPos());
        var projected = collision(p, event.getPos(), actual);
        if (projected != actual) {
            if (event.getHand() == net.minecraft.world.InteractionHand.MAIN_HAND
                    && projected.is(com.stardew.craft.block.ModBlocks.BERRY_BUSH.get()))
                gatherBerry(p, event.getPos());
            event.setCancellationResult(InteractionResult.CONSUME);
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void dig(PlayerInteractEvent.LeftClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !within(event.getPos())) return;
        var actual = p.level().getBlockState(event.getPos());
        if (collision(p, event.getPos(), actual) != actual) event.setCanceled(true);
    }

    public static boolean isBerryCell(BlockPos pos) {
        return pos.getY() >= BERRY_BUSH.getY() && pos.getY() <= BERRY_BUSH.getY()+1
                && Math.abs(pos.getX()-BERRY_BUSH.getX()) <= 1 && Math.abs(pos.getZ()-BERRY_BUSH.getZ()) <= 1;
    }

    static boolean gatherBerry(ServerPlayer p, BlockPos clicked) {
        if (p.isSpectator() || !PortEntities.canInteractWithBlock(p, clicked, 0)
                || !isBerryCell(clicked)
                || !collision(p, BERRY_BUSH, p.level().getBlockState(BERRY_BUSH)).is(com.stardew.craft.block.ModBlocks.BERRY_BUSH.get())) return false;
        var farm = FarmInstanceRegistry.get(p.server).getOwnerForPlayer(p.getUUID());
        if (farm == null) return false;
        var tag = RaccoonStump.family(p.server, farm);
        if (tag.contains("RepairDay")) return false;
        var clock = com.stardew.craft.time.StardewTimeManager.get();
        int day = clock.getAbsoluteDay();
        var berry = com.stardew.craft.block.nature.BerryBushBlock.getBloomBerry(clock.getCurrentSeason(), clock.getCurrentDay());
        var item = com.stardew.craft.block.nature.BerryBushBlock.berryItem(berry);
        if (item == null || tag.contains("BerryDay") && tag.getInt("BerryDay") == day
                || !com.stardew.craft.block.nature.BerryBushBlock.hasBerriesToday(BERRY_BUSH, berry, day)) return false;
        tag.putInt("BerryDay", day);
        com.stardew.craft.api.v1.farm.StardewFarmPersistentData.write(p.server, farm, RaccoonStump.FAMILY, tag);
        com.stardew.craft.block.nature.BerryBushBlock.giveHarvest(p.serverLevel(), BERRY_BUSH, p, item, false);
        for (var viewer : p.server.getPlayerList().getPlayers()) {
            if (viewer.level() == p.level() && farm.equals(FarmInstanceRegistry.get(p.server).getOwnerForPlayer(viewer.getUUID()))
                    && shown.containsKey(viewer.getUUID())) sendView(viewer, resolve(viewer));
        }
        return true;
    }

    private static void sendView(ServerPlayer player, RaccoonStumpLayout layout) {
        var owner = FarmInstanceRegistry.get(player.server).getOwnerForPlayer(player.getUUID());
        var tag = owner == null ? null : RaccoonStump.family(player.server, owner);
        int berryDay = tag != null && tag.contains("BerryDay") ? tag.getInt("BerryDay") : Integer.MIN_VALUE;
        PacketDistributor.sendToPlayer(player, new RaccoonStumpViewPayload(layout, berryDay));
    }

    private static void sync(ServerPlayer p, ChunkPos watched) {
        var layout = resolve(p);
        var owner = FarmInstanceRegistry.get(p.server).getOwnerForPlayer(p.getUUID());
        boolean switched = !java.util.Objects.equals(viewedFarm.put(p.getUUID(), owner), owner);
        boolean changed = shown.put(p.getUUID(), layout) != layout || switched;
        if (!changed && watched == null) return;
        sendView(p, layout);
        var level = p.serverLevel();
        for (var entry : RaccoonStumpLayout.sections.entrySet()) {
            var section = entry.getKey();
            var chunkPos = section.chunk();
            if (!chunkPos.equals(watched) && !(changed && p.serverLevel().getChunkSource().chunkMap.getPlayers(chunkPos, false).contains(p))) continue;
            var chunk = level.getChunkSource().getChunkNow(chunkPos.x, chunkPos.z);
            if (chunk == null) continue;
            p.connection.send(new ClientboundSectionBlocksUpdatePacket(section, entry.getValue(),
                    chunk.getSection(chunk.getSectionIndexFromSectionY(section.y()))));
            // Restoring the built house must also bring back its signs, banner and other live appearances.
            if (layout == RaccoonStumpLayout.REPAIRED) {
                for (short packed : entry.getValue()) {
                    var entity = chunk.getBlockEntity(section.relativeToBlockPos(packed));
                    if (entity == null) continue;
                    var update = entity.getUpdatePacket();
                    if (update != null) p.connection.send(update);
                }
            }
        }
    }

    @SubscribeEvent public static void watch(ChunkWatchEvent.Watch event) {
        var chunk = event.getPos();
        if (event.getLevel().dimension() == ModDimensions.STARDEW_VALLEY
                && chunk.x >= -9 && chunk.x <= -8 && chunk.z >= 0 && chunk.z <= 1)
            sync(event.getPlayer(), chunk);
    }

    @SubscribeEvent public static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || p.tickCount % 10 != 0
                || p.level().dimension() != ModDimensions.STARDEW_VALLEY) return;
        for (var chunk : siteChunks) {
            if (p.serverLevel().getChunkSource().chunkMap.getPlayers(chunk, false).contains(p)) {
                sync(p, null);
                return;
            }
        }
    }

    static void refreshFarm(ServerPlayer p) {
        if (p.level().dimension() == ModDimensions.STARDEW_VALLEY && shown.containsKey(p.getUUID())) sync(p, null);
    }
}
