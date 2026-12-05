package com.stardew.craft.communitycenter;

import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.communitycenter.block.JunimoNoteBlock;
import com.stardew.craft.communitycenter.restore.CCAreaRegistry;
import com.stardew.craft.communitycenter.state.CommunityCenterProgress;
import com.stardew.craft.communitycenter.cutscene.CutscenePayload;
import com.stardew.craft.communitycenter.data.BundleAreaVisibility;
import com.stardew.craft.communitycenter.state.CommunityCenterSavedData;
import com.stardew.craft.interior.PlayerInteriorAllocator;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * 负责在 CC 结构加载后放置 / 移除 JunimoNote 方块。
 * <p>
 * SDV parity: JunimoNote 按区域解锁顺序分批出现，由
 * {@link CommunityCenterProgress#shouldNoteAppearInArea(int)} 控制。
 * 未解锁的区域不会放置 note 方块。
 */
@SuppressWarnings("null")
public final class JunimoNotePlacer {

    private JunimoNotePlacer() {}

    // The shared blocks must be usable even if a spectator disconnects during the reveal.
    // Only a newly crossed threshold gets a camera cue. Loading a room is silent.
    public static void afterDonation(ServerLevel level, UUID farmer, BlockPos origin) {
        ensureJunimoNotes(level, farmer, origin);
        int count = CommunityCenterSavedData.get(level).numberOfCompleteBundles(farmer);
        var rooms = PlayerInteriorAllocator.get(level);
        for (int area = 0; area < 6; area++) {
            if (BundleAreaVisibility.unlocked(area, count - 1)
                    || !CommunityCenterProgress.shouldNoteAppearInArea(area, farmer)) continue;
            BlockPos pos = CCAreaRegistry.getArea(area).noteWorldPos(origin);
            var cue = new CutscenePayload(CutscenePayload.TYPE_NOTE, CutscenePayload.PHASE_APPEAR, area, pos);
            for (var viewer : level.players()) {
                UUID owner = rooms.findCCOwner(viewer.blockPosition());
                if (owner != null && origin.equals(rooms.getCCOrigin(owner))) PacketDistributor.sendToPlayer(viewer, cue);
            }
        }
    }

    /**
     * 为指定玩家的 CC 实例放置/移除 JunimoNote 方块。
     *
     * @param level      服务端维度
     * @param player     玩家 UUID (用于查询进度)
     * @param ccOrigin   该玩家的 CC 原点
     * @return list of area IDs for newly placed notes (empty if none)
     */
    public static List<Integer> ensureJunimoNotes(ServerLevel level, UUID player, BlockPos ccOrigin) {
        List<Integer> newlyPlaced = new ArrayList<>();

        for (var entry : CCAreaRegistry.ALL_AREAS.entrySet()) {
            int areaId = entry.getKey();
            CCAreaRegistry.AreaBounds bounds = entry.getValue();
            BlockPos worldPos = bounds.noteWorldPos(ccOrigin);

            // Older layouts could write the boiler scroll over the boiler's main block.
            if (areaId == 3) {
                BlockPos old = ccOrigin.offset(63, 1, 14);
                BlockState oldState = level.getBlockState(old);
                if (oldState.getBlock() instanceof JunimoNoteBlock && oldState.getValue(JunimoNoteBlock.AREA) == 3) {
                    level.removeBlock(old, false);
                    if (!com.stardew.craft.communitycenter.state.CommunityCenterSavedData.get(level).isAreaComplete(player, areaId)) {
                        com.stardew.craft.communitycenter.restore.CommunityCenterRuinsLayout.placeBrokenBoiler(level, ccOrigin);
                    }
                }
            }

            // A rebuilt area-five board owns its attached note; never overwrite it with a loose scroll.
            BlockState current = level.getBlockState(worldPos);
            if (areaId == 5 && current.getBlock() instanceof com.stardew.craft.communitycenter.block.CommunityBulletinBoardBlock board) {
                BlockPos root = board.findMainPos(level, worldPos, current);
                if (root != null) {
                    board.setPhase(level, root, com.stardew.craft.communitycenter.block.CommunityBulletinBoardBlock.phaseForOwner(level, player));
                    continue;
                }
            }

            boolean shouldExist = CommunityCenterProgress.shouldNoteAppearInArea(areaId, player);

            if (shouldExist) {
                // 未完成且已解锁：放置 note 方块
                BlockState noteState = ModBlocks.JUNIMO_NOTE.get()
                        .defaultBlockState()
                        .setValue(JunimoNoteBlock.AREA, areaId);
                BlockState existing = level.getBlockState(worldPos);
                if (!(existing.getBlock() instanceof JunimoNoteBlock)) {
                    level.setBlock(worldPos, noteState, 2);
                    newlyPlaced.add(areaId);
                }
            } else {
                // 已完成或未解锁：如果 note 方块还在，移除它
                BlockState existing = level.getBlockState(worldPos);
                if (existing.getBlock() instanceof JunimoNoteBlock) {
                    level.removeBlock(worldPos, false);
                }
            }
        }

        return newlyPlaced;
    }
}
