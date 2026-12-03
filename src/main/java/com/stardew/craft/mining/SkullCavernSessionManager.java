package com.stardew.craft.mining;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.core.ModMiningDimensions;
import com.stardew.craft.block.ModBlocks;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.level.BlockEvent;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 骷髅矿洞会话管理器
 * <p>
 * SDV 原版：每次离开骷髅矿后，所有楼层(121+)重置，下次进入从 121 重新开始。
 * 保留断线玩家的当日楼层；全员真正离开后使现有楼层失效，下次进入重建。
 */
@EventBusSubscriber(modid = StardewCraft.MODID)
public class SkullCavernSessionManager {

    private static final Map<UUID,Integer> playersInSkullCavern = new ConcurrentHashMap<>();
    private static final String CRAFTED_STAIRS = "stardewcraft_skull_stairs_used";
    private static int sessionDeepestFloor = 121;

    /** 玩家进入骷髅矿（从入口或 /tp 命令触发） */
    public static void onPlayerEnter(ServerPlayer player) {
        int wing = MineFloorAddress.at(player.blockPosition()).wing();
        playersInSkullCavern.put(player.getUUID(), wing);
        StardewCraft.LOGGER.info("[SKULL] Player {} entered skull cavern, active={}",
                player.getName().getString(), playersInSkullCavern.size());
    }

    /** 更新当前会话的最深层 */
    public static void updateDeepestFloor(int floor) {
        if (floor > sessionDeepestFloor) {
            sessionDeepestFloor = floor;
        }
    }

    /** 玩家离开骷髅矿 */
    public static void onPlayerLeave(ServerPlayer player, ServerLevel miningLevel) {
        Integer wing = playersInSkullCavern.remove(player.getUUID());
        player.removeEffect(com.stardew.craft.effect.ModMobEffects.CALICO_STATUE_SPEED.get());
        if (wing == null) return;
        if (com.stardew.craft.festival.desert.DesertFestivalMineService.isActive())
            com.stardew.craft.festival.desert.DesertFestivalMineService.leaveFarmRun(player, playersInSkullCavern.keySet());
        player.getPersistentData().remove(CRAFTED_STAIRS);
        StardewCraft.LOGGER.info("[SKULL] Player {} left skull cavern, remaining={}",
                player.getName().getString(), playersInSkullCavern.size());

        if (miningLevel.players().stream().filter(p->p!=player)
                .map(p->MineFloorAddress.at(p.blockPosition())).noneMatch(f->f.wing()==wing && f.number()>120)
                && OrdinaryMineProgress.get(miningLevel).deepestDisconnectedByWing(com.stardew.craft.time.StardewTimeManager.get().getAbsoluteDay())
                        .getOrDefault(wing,0)<=120) {
            resetSession(miningLevel,wing);
            if (wing == 0) com.stardew.craft.festival.desert.DesertFestivalMineService.resetCurrentRun(miningLevel);
        }
    }

    /** 检查玩家是否在骷髅矿会话中 */
    public static boolean isPlayerInSkullCavern(UUID uuid) {
        return playersInSkullCavern.containsKey(uuid);
    }

    public static int getCraftedStaircasesUsed(ServerPlayer player) {
        return player.getPersistentData().getInt(CRAFTED_STAIRS);
    }

    /** Keep prior layout bounds until the next generation removes its old geometry. */
    private static void resetSession(ServerLevel miningLevel,int wing) {
        StardewCraft.LOGGER.info("[SKULL] All players left, resetting session (floors 121-{})",
                sessionDeepestFloor);

        MineFloorDataManager manager = MineFloorDataManager.get(miningLevel);
        // Preserve the old layout bounds so regeneration removes its entire footprint.
        for(var floor:manager.floorAddresses()) if(floor.wing()==wing && floor.number()>120) {
            var data=manager.getFloorData(floor);
            data.setGenerationVersion(0);
            manager.setFloorData(floor,data);
        }

        sessionDeepestFloor = 121;
        StardewCraft.LOGGER.info("[SKULL] Session reset complete");
    }

    // ═══════════ Event Listeners ═══════════

    @SubscribeEvent(priority = net.minecraftforge.eventbus.api.EventPriority.LOWEST)
    public static void onLadderPlaced(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level)
                || level.dimension() != ModMiningDimensions.STARDEW_MINING
                || !(event.getEntity() instanceof ServerPlayer player)
                || !event.getPlacedBlock().is(ModBlocks.MINE_LADDER.get())) {
            return;
        }
        var pos = event.getPos();
        var floor = MineFloorAddress.at(pos);
        var manager = MineFloorDataManager.get(level);
        var data = manager.getFloorData(floor);
        if (data != null) {
            data.setLadderFound(true);
            data.setLadderPos(pos.immutable());
            manager.setFloorData(floor, data);
        }
        recordCraftedStaircasePlaced(player);
    }

    private static void recordCraftedStaircasePlaced(ServerPlayer player) {
        MiningPlayerData mining = MiningDataManager.getPlayerData(player);
        if (mining.getCurrentFloor() > 120) {
            // SDV Object.cs increments numberOfCraftedStairsUsedThisRun as soon as
            // placement successfully creates the ladder, not when it is clicked.
            player.getPersistentData().putInt(CRAFTED_STAIRS, getCraftedStaircasesUsed(player) + 1);
        }
    }

    @SubscribeEvent
    public static void onDimensionChange(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer sp)) return;

        // 离开矿井维度
        if (event.getFrom().equals(ModMiningDimensions.STARDEW_MINING)) {
            if (playersInSkullCavern.containsKey(sp.getUUID())) {
                ServerLevel miningLevel = sp.server.getLevel(ModMiningDimensions.STARDEW_MINING);
                if (miningLevel != null) {
                    onPlayerLeave(sp, miningLevel);
                }
            }
        }
    }

    @SubscribeEvent
    public static void onPlayerLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer sp)) return;
        if (!playersInSkullCavern.containsKey(sp.getUUID())) return;

        playersInSkullCavern.remove(sp.getUUID());
    }

    @SubscribeEvent
    public static void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer sp)) return;
        if (!playersInSkullCavern.containsKey(sp.getUUID())) return;

        // 死亡复活后离开骷髅矿
        ServerLevel miningLevel = sp.server.getLevel(ModMiningDimensions.STARDEW_MINING);
        if (miningLevel != null) {
            onPlayerLeave(sp, miningLevel);
        }
    }
}
