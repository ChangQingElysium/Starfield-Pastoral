package com.stardew.craft.farm;

import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.building.HutchBasinBlock;
import com.stardew.craft.entity.ModEntities;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("stardewcraft_slime_corner")
@PrefixGameTestTemplate(false)
public final class HutchManagerGameTests {
    @GameTest(template = "flight_room", timeoutTicks = 200)
    public static void ledgerReadsOnlyThisRoomAndReflectsChanges(GameTestHelper h) {
        var level = h.getLevel();
        var origin = h.absolutePos(new BlockPos(1, 2, 1));
        var room = new SlimeHutchRoom(UUID.randomUUID(), 0, origin, SlimeHutchRoom.CURRENT_VERSION, 1, 0);
        var basin = origin.offset(16, 1, 3);
        var ball = origin.offset(4, 1, 3);
        var filled = ModBlocks.HUTCH_BASIN.get().defaultBlockState().setValue(HutchBasinBlock.FILLED, true);
        h.succeedWhen(() -> {
            h.assertTrue(room.occupantsLoaded(level), "Waiting for the whole room");
            var before = room.overview(level);
            var slime = ModEntities.GREEN_SLIME.get().create(level);
            var oldBasin = level.getBlockState(basin);
            var oldBall = level.getBlockState(ball);
            try {
                slime.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(origin.offset(3, 1, 3)));
                level.addFreshEntity(slime);
                level.setBlock(basin, filled, 2);
                level.setBlock(ball, ModBlocks.HUTCH_SLIME_BALL.get().defaultBlockState(), 2);
                h.assertTrue(room.overview(level).equals(new SlimeHutchRoom.Overview(
                        before.population() + 1, 1, before.balls() + 1, false)), "Wrong live hutch counts");
                slime.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(origin.west()));
                level.setBlock(basin, filled.setValue(HutchBasinBlock.FILLED, false), 2);
                level.removeBlock(ball, false);
                h.assertTrue(room.overview(level).equals(before), "Departed slime, empty trough or collected ball still counted");
            } finally {
                slime.discard();
                level.setBlock(basin, oldBasin, 2);
                level.setBlock(ball, oldBall, 2);
            }
        });
    }
}
