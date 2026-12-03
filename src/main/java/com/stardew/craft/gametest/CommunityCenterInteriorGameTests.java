package com.stardew.craft.gametest;

import com.stardew.craft.block.utility.FlooringBlock;
import com.stardew.craft.block.utility.WallpaperBlock;
import com.stardew.craft.communitycenter.restore.CCAreaRegistry;
import com.stardew.craft.interior.InteriorSubspaceManager;
import com.stardew.craft.mining.StructureLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 社区中心室内按原版地图 1:1 重搭（第 1 批）：结构能放下，出生点、出口、卷轴、小屋入口都落在地面上，墙 4 格高、带顶棚。
 */
@GameTestHolder("stardewcraft_cc_interior")
@PrefixGameTestTemplate(false)
public final class CommunityCenterInteriorGameTests {
    private CommunityCenterInteriorGameTests() {}

    private static boolean isFloor(GameTestHelper helper, BlockPos pos) {
        var state = helper.getLevel().getBlockState(pos);
        return state.getBlock() instanceof FlooringBlock || state.is(com.stardew.craft.block.ModBlocks.DIRT.get());
    }

    private static void assertStandable(GameTestHelper helper, BlockPos origin, BlockPos offset, String what) {
        BlockPos p = origin.offset(offset);
        helper.assertTrue(isFloor(helper, p.below()), what + " has no floor under it: " + helper.getLevel().getBlockState(p.below()));
        helper.assertTrue(helper.getLevel().getBlockState(p).isAir() && helper.getLevel().getBlockState(p.above()).isAir(),
                what + " is not open: " + helper.getLevel().getBlockState(p));
    }

    @GameTest(templateNamespace = "stardewcraft_cc_interior", template = "arena", timeoutTicks = 200)
    public static void ruinsInteriorMatchesOriginalGrid(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos origin = helper.absolutePos(new BlockPos(0, 12, 0));
        helper.assertTrue(StructureLoader.loadAndPlaceWithResult(level, InteriorSubspaceManager.CC_RUINS_PATH, origin),
                "Ruins structure failed to place");

        assertStandable(helper, origin, InteriorSubspaceManager.CC_INDOOR_SPAWN_OFFSET, "Spawn");
        assertStandable(helper, origin, InteriorSubspaceManager.CC_INDOOR_SPAWN_OFFSET.east(), "Spawn (second stair column)");
        assertStandable(helper, origin, InteriorSubspaceManager.CC_INDOOR_EXIT_PORTAL_OFFSET, "Exit stair");
        helper.assertTrue(level.getBlockState(origin.offset(32, 1, 24)).getBlock() instanceof DoorBlock
                && level.getBlockState(origin.offset(33, 2, 24)).getBlock() instanceof DoorBlock, "Entrance door missing");

        for (var area : CCAreaRegistry.ALL_AREAS.values()) {
            assertStandable(helper, origin, area.noteOffset(), "Junimo note of area " + area.areaId());
        }
        assertStandable(helper, origin, CCAreaRegistry.JUNIMO_HUT_ENTRANCE_OFFSET, "Junimo hut entrance");

        // 大厅北墙 (28, 7)（30 是梁端的柱）：6 格高（墙纸 5 格 + 檐梁），底一格是第 0 段；大厅顶棚在 y = 7，走廊顶棚在 y = 5
        for (int y = 1; y <= 5; y++) {
            var wall = level.getBlockState(origin.offset(28, y, 7));
            helper.assertTrue(wall.getBlock() instanceof WallpaperBlock, "Lobby wall missing at height " + y + ": " + wall);
            if (y == 1) helper.assertTrue(wall.getValue(WallpaperBlock.SEGMENT) == 0, "Wall base is not segment 0");
        }
        helper.assertTrue(level.getBlockState(origin.offset(30, 7, 12)).is(Blocks.SPRUCE_PLANKS), "Ceiling missing over the lobby");
        helper.assertTrue(level.getBlockState(origin.offset(30, 6, 12)).isAir() || level.getBlockState(origin.offset(30, 6, 12)).is(Blocks.STRIPPED_DARK_OAK_LOG), "Lobby is not 6 tall");
        helper.assertTrue(level.getBlockState(origin.offset(10, 5, 12)).is(Blocks.SPRUCE_PLANKS) || level.getBlockState(origin.offset(10, 5, 12)).is(Blocks.STRIPPED_DARK_OAK_LOG), "Hall ceiling missing");
        helper.assertTrue(level.getBlockState(origin.offset(31, 5, 7)).is(Blocks.BRICKS), "Chimney breast missing");
        assertStandable(helper, origin, new BlockPos(30, 1, 8), "Lobby north row");

        // 房间之间的通道：西走廊 ↔ 大厅、东走廊 ↔ 金库、东走廊 ↔ 锅炉房楼梯
        assertStandable(helper, origin, new BlockPos(21, 1, 12), "West hall to lobby");
        assertStandable(helper, origin, new BlockPos(50, 1, 9), "East hall to vault");
        assertStandable(helper, origin, new BlockPos(55, 1, 15), "East hall to boiler stairs");

        InteriorSubspaceManager.ensureCommunityCenterExitPortal(level, origin);
        helper.assertTrue(!level.getBlockState(origin.offset(32, 1, 23)).isAir() && !level.getBlockState(origin.offset(33, 2, 23)).isAir(),
                "Exit trigger not placed on the last stair");

        for (BlockPos p : BlockPos.betweenClosed(origin.offset(-1, -1, -1), origin.offset(70, 7, 30))) {
            level.setBlock(p, Blocks.AIR.defaultBlockState(), 2 | 16);
        }
        helper.succeed();
    }

    /** 修复态：整座翻新后陈设全部放得下（不压墙、不互相挤），每件都落成，金库门洞不被办公桌堵。 */
    @GameTest(templateNamespace = "stardewcraft_cc_interior", template = "arena", timeoutTicks = 200)
    public static void refurbishedAndRuinsFurnishingAllFit(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos origin = helper.absolutePos(new BlockPos(0, 12, 0));
        helper.assertTrue(StructureLoader.loadAndPlaceWithResult(level, InteriorSubspaceManager.CC_REFURBISHED_PATH, origin),
                "Refurbished structure failed to place");
        int[] r = com.stardew.craft.communitycenter.restore.CommunityCenterRefurbishedLayout.furnish(level, origin, null, null);
        helper.assertTrue(r[0] == r[1], "Refurbished pieces placed " + r[0] + "/" + r[1] + " (see log for the misses)");
        helper.assertTrue(level.getBlockState(origin.offset(49, 1, 7)).is(com.stardew.craft.block.ModBlocks.CC_OFFICE_DESK.get())
                && level.getBlockState(origin.offset(46, 1, 6)).is(com.stardew.craft.block.ModBlocks.CC_OFFICE_DESK.get()), "Desk not four cells");
        for (int z = 8; z <= 10; z++) helper.assertTrue(level.getBlockState(origin.offset(50, 1, z)).isAir(), "Vault doorway blocked at z " + z);
        helper.succeed();
    }

    /** 事件 611439 的室内段：每个站位和走位目标脚下是地板、身上两格是空的（废弃态陈设摆好之后）。命令本身在客户端执行，这里不建。 */
    @GameTest(templateNamespace = "stardewcraft_cc_interior", template = "arena", timeoutTicks = 200)
    public static void lewisTourInteriorMarksAreWalkable(GameTestHelper helper) throws Exception {
        var level = helper.getLevel();
        BlockPos origin = helper.absolutePos(new BlockPos(0, 12, 0));
        helper.assertTrue(StructureLoader.loadAndPlaceWithResult(level, InteriorSubspaceManager.CC_RUINS_PATH, origin), "Ruins structure failed to place");
        com.stardew.craft.communitycenter.restore.CommunityCenterRuinsLayout.furnish(level, origin);
        try (var stream = CommunityCenterInteriorGameTests.class.getResourceAsStream("/data/stardewcraft/cutscene_events/lewis_cc_tour.json")) {
            var event = com.google.gson.JsonParser.parseReader(new java.io.InputStreamReader(stream, java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
            var queue = new java.util.ArrayDeque<com.google.gson.JsonObject>();
            event.getAsJsonArray("commands").forEach(e -> queue.add(e.getAsJsonObject()));
            int marks = 0;
            while (!queue.isEmpty()) {
                var command = queue.poll();
                if (command.has("commands")) command.getAsJsonArray("commands").forEach(e -> queue.add(e.getAsJsonObject()));
                var kind = command.get("cmd").getAsString();
                if (!(kind.equals("spawn_actor") || kind.equals("move_actor") || kind.equals("spawn_entity"))
                        || !command.has("anchor") || !"cc_interior".equals(command.get("anchor").getAsString())) continue;
                BlockPos feet = BlockPos.containing(origin.getX() + command.get("x").getAsDouble(), origin.getY() + command.get("y").getAsDouble(),
                        origin.getZ() + command.get("z").getAsDouble());
                helper.assertTrue(isFloor(helper, feet.below()), kind + " mark has no floor at " + feet.subtract(origin));
                helper.assertTrue(level.getBlockState(feet).getCollisionShape(level, feet).isEmpty()
                        && level.getBlockState(feet.above()).getCollisionShape(level, feet.above()).isEmpty(), kind + " mark blocked at " + feet.subtract(origin) + ": " + level.getBlockState(feet));
                marks++;
            }
            helper.assertTrue(marks >= 12, "Too few interior marks checked: " + marks);
        }
        helper.succeed();
    }
}
