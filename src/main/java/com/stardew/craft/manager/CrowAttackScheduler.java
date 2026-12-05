package com.stardew.craft.manager;

import com.stardew.craft.api.v1.agriculture.StardewCropRemovalCause;
import com.stardew.craft.api.v1.agriculture.StardewCropRuntime;
import com.stardew.craft.api.v1.agriculture.StardewCropState;
import com.stardew.craft.block.crop.StardewCropBlock;
import com.stardew.craft.entity.passive.CrowEntity;
import com.stardew.craft.farm.FarmInstance;
import com.stardew.craft.farm.FarmDailyProcessHelper;
import com.stardew.craft.farm.FarmInstanceRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Farm.addCrows counts all planted roots. Only phase two and later can be eaten.
 * The crop registry supplies the sampling pool, including roots eaten earlier this morning.
 * Those slots still cost an attempt but cannot produce a second bird.
 */
public final class CrowAttackScheduler {
    private CrowAttackScheduler() {}

    public static void processOvernight(ServerLevel stardewLevel) {
        if (stardewLevel == null) return;

        FarmInstanceRegistry registry = FarmInstanceRegistry.get();
        CropGrowthManager cropMgr = CropGrowthManager.get(stardewLevel);
        ScarecrowManager scareMgr = ScarecrowManager.get(stardewLevel);
        net.minecraft.util.RandomSource rng = stardewLevel.random;

        // 提前快照所有作物位置
        List<GlobalPos> allCrops = cropMgr.getAllCropPositions();
        if (allCrops.isEmpty()) return;

        for (FarmInstance farm : registry.getAllFarms()) {
            if (!FarmDailyProcessHelper.shouldProcessFarm(stardewLevel, farm)) continue;

            // Farm.addCrows：potentialCrows 按农场内全部有作物的格数计，目标需 phase>1（currentPhase>1）
            List<BlockPos> allInFarm = new ArrayList<>();
            Set<BlockPos> midGrowth = new HashSet<>();
            for (GlobalPos gp : allCrops) {
                if (!gp.dimension().equals(stardewLevel.dimension())) continue;
                BlockPos p = gp.pos();
                if (!farm.contains(p)) continue;
                StardewCropState crop = StardewCropRuntime.inspect(stardewLevel, p);
                if (crop == null || !crop.root().equals(p)) {
                    continue;
                }
                allInFarm.add(p);
                CropGrowthManager.CropGrowthState st = cropMgr.getState(stardewLevel, p);
                boolean coreMidGrowth = st != null && st.phase > 1;
                boolean addonMidGrowth =
                        !(stardewLevel.getBlockState(p).getBlock()
                                instanceof StardewCropBlock)
                                && crop.visualStage() > 1;
                if (coreMidGrowth || addonMidGrowth) midGrowth.add(p);
            }
            attack(stardewLevel, scareMgr, allInFarm, midGrowth, rng);
        }
    }

    static void attack(ServerLevel level, ScarecrowManager scarecrows, List<BlockPos> slots,
                       Set<BlockPos> eligible, net.minecraft.util.RandomSource random) {
        int attempts = Math.min(4, slots.size() / 16);
        for (int i = 0; i < attempts && !eligible.isEmpty(); i++) {
            if (random.nextDouble() >= 0.30) continue;
            for (int draw = 0; draw < 10; draw++) {
                BlockPos target = slots.get(random.nextInt(slots.size()));
                if (!eligible.contains(target)) continue;
                if (scarecrows.repel(level, target)) break;
                eligible.remove(target);
                if (StardewCropRuntime.remove(level, target, StardewCropRemovalCause.CROW)) {
                    CrowEntity.spawnAt(level, target);
                }
                break;
            }
        }
    }
}
