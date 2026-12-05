package com.stardew.craft.manager;

import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.decor.ScarecrowBlock;
import com.stardew.craft.blockentity.ScarecrowBlockEntity;
import com.stardew.craft.entity.passive.CrowEntity;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("stardewcraft_livestock")
@PrefixGameTestTemplate(false)
public final class CrowAttackGameTests {
    // Repeat one slot to force every draw onto the same root, including after its removal.
    private static void draw(GameTestHelper h, BlockPos pos, int slots) {
        CrowAttackScheduler.attack(h.getLevel(), ScarecrowManager.get(h.getLevel()),
                Collections.nCopies(slots, pos), new HashSet<>(Set.of(pos)), RandomSource.create(4096));
    }

    @GameTest(template = "empty", batch = "crow_field")
    public static void cropLossAndProtection(GameTestHelper h) {
        var level = h.getLevel();
        var pos = h.absolutePos(new BlockPos(2, 2, 2));
        var guard = pos.east(2);
        var index = ScarecrowManager.get(level);
        var scare = (ScarecrowBlock) ModBlocks.SCARECROW_0.get();
        int radius = scare.getRadius();
        h.assertTrue(ScarecrowBlock.protects(guard, guard.north(radius - 1), radius)
                && !ScarecrowBlock.protects(guard, guard.north(radius), radius), "Wrong protection boundary");
        level.setBlock(pos.below(), ModBlocks.FARMLAND.get().defaultBlockState(), 18);
        level.setBlock(pos, ModBlocks.PARSNIP_CROP.get().defaultBlockState(), 18);
        CropGrowthManager.get(level).addCrop(level, pos);
        level.setBlock(guard, scare.defaultBlockState(), 18);
        var be = (ScarecrowBlockEntity) level.getBlockEntity(guard);
        be.onLoad();
        draw(h, pos, 15);
        h.assertTrue(be.getCrowsScared() == 0, "Fewer than sixteen crops attracted a crow");
        draw(h, pos, 16);
        h.assertTrue(be.getCrowsScared() == 1 && !level.isEmptyBlock(pos), "Protection did not count once");
        level.removeBlock(guard, false);
        h.assertTrue(!index.snapshot().containsKey(guard), "Removed guard still registered");
        index.register(level, guard, radius);
        draw(h, pos, 64);
        draw(h, pos, 16);
        var birds = level.getEntitiesOfClass(CrowEntity.class, new AABB(pos).inflate(1));
        h.assertTrue(level.isEmptyBlock(pos) && birds.size() == 1, "One lost crop must produce exactly one bird");
        h.assertTrue(!index.snapshot().containsKey(guard), "Invalid guard survived lookup");
        birds.forEach(CrowEntity::discard);
        h.succeed();
    }
}
