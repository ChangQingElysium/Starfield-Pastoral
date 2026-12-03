package com.stardew.craft.communitycenter.restore;

import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.communitycenter.block.CommunityBulletinBoardBlock;
import com.stardew.craft.communitycenter.block.CommunityFishTankBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * 废弃社区中心大厅的陈设（第 1 批）。室内按原版地图 1 格 = 1 方块，所以这里的格坐标直接照原版
 * {@code CommunityCenter_Ruins} 地图逐格读：x = 原版格 x，z = 原版格 y，地面上一格 y = 1。
 * <p>
 * 多格家具用方块自己的放置逻辑（主格 + {@link MapDecorStaticBlock#placeExtensions}），朝南 = 正面朝大厅。
 * 结构放下后调用一次；修复区域时由 {@link AreaRestoreHandler} 按修复结构整块替换。
 */
public final class CommunityCenterRuinsLayout {
    private CommunityCenterRuinsLayout() {}

    /** 原版废墟大厅地上的杂草（第二版减到一半；小屋两侧各一丛）：{x, z, 款式} */
    private static final int[][] WEEDS = {
        {23, 10, 0}, {27, 10, 0}, {36, 8, 0}, {34, 13, 0}, {36, 13, 0}, {39, 14, 0}, {28, 16, 0},
        {40, 16, 0}, {42, 16, 0}, {41, 17, 0}, {40, 19, 0}, {23, 19, 0}, {25, 19, 0},
        {2, 12, 0}, {3, 13, 0}, {4, 12, 0},                                   // 茶水间下面走廊西头
        {46, 6, 0}, {47, 7, 0}, {48, 6, 0}, {50, 7, 0}, {57, 7, 0}, {59, 7, 0}};   // 金库   // 只用草丛款；另两款是白绒球

    public static void furnish(ServerLevel level, BlockPos origin) {
        // 北墙：壁炉连星牌（31..34，贴着墙里的砖烟囱；大厅 6 格高，5 格高的壁炉正好放下）、鱼缸（38..43，正面在第 9 行）。窗是建筑里的真窗。
        decor(level, origin, ModBlocks.COMMUNITY_FIREPLACE.get(), 34, 1, 8);
        place(level, origin, ModBlocks.COMMUNITY_FISH_TANK.get().defaultBlockState()
                .setValue(CommunityFishTankBlock.REPAIRED, false), 43, 1, 9);
        // 墙上藤蔓：壁炉东边一条，从墙裙爬到檐下
        for (int y = 2; y <= 5; y++) {
            level.setBlock(origin.offset(36, y, 8), Blocks.VINE.defaultBlockState().setValue(VineBlock.NORTH, true), 2 | 16);
        }
        // 左上角的祝尼魔小屋（门朝南）
        decor(level, origin, ModBlocks.JUNIMO_HUT_DECOR.get(), 25, 1, 9);
        // 东走廊北墙下的破布告栏
        var board = (CommunityBulletinBoardBlock) ModBlocks.COMMUNITY_BULLETIN_BOARD.get();
        BlockPos boardRoot = origin.offset(46, 1, 11);
        var ruined = board.defaultBlockState().setValue(CommunityBulletinBoardBlock.FACING, Direction.SOUTH)
                .setValue(CommunityBulletinBoardBlock.PHASE, CommunityBulletinBoardBlock.Phase.RUINED);
        if (level.setBlock(boardRoot, ruined, 2 | 16)) board.setPhase(level, boardRoot, CommunityBulletinBoardBlock.Phase.RUINED);
        // 左下：地上摊开的书、便笺、纸，墙边一只木桶
        decor(level, origin, ModBlocks.CC_FLOOR_BOOK.get(), 22, 1, 16);
        decor(level, origin, ModBlocks.CC_FLOOR_PAD.get(), 23, 1, 17);
        decor(level, origin, ModBlocks.CC_FLOOR_SHEET.get(), 24, 1, 17);
        // 北墙两端开间钉了木板的窗（窗台抬到 3，西边压在小屋上方，东边在鱼缸上方）
        decor(level, origin, ModBlocks.CC_BOARDED_WINDOW.get(), 24, 4, 8);   // 小屋顶占到 3，西边这扇抬到 4
        decor(level, origin, ModBlocks.CC_BOARDED_WINDOW.get(), 41, 3, 8);
        decor(level, origin, ModBlocks.BARREL.get(), 22, 1, 18);
        // ── 其余房间（照原版 CommunityCenter_Ruins 逐格读；锅炉房管道之后再补） ──
        // 茶水间：北墙钉板窗、窗下散架的桌子、东北角地上的木板、西北角木桶、东墙木桶
        decor(level, origin, ModBlocks.CC_BOARDED_WINDOW.get(), 5, 2, 4);
        decor(level, origin, ModBlocks.CC_BROKEN_TABLE.get(), 5, 1, 4);
        decor(level, origin, ModBlocks.CC_FLOOR_PLANKS.get(), 8, 1, 4);
        decor(level, origin, ModBlocks.BARREL.get(), 1, 1, 4);
        decor(level, origin, ModBlocks.BARREL.get(), 9, 1, 9);
        // 储物间：靠北墙的积灰空书架、门边木桶、东南角小桶
        decor(level, origin, ModBlocks.CC_EMPTY_BOOKSHELF.get(), 14, 1, 4);
        decor(level, origin, ModBlocks.BARREL.get(), 12, 1, 4);
        decor(level, origin, ModBlocks.BARREL.get(), 18, 1, 6);
        // 工艺室：东北角空书架、地上两捆柴
        decor(level, origin, ModBlocks.CC_EMPTY_BOOKSHELF.get(), 17, 1, 18);
        decor(level, origin, ModBlocks.WOOD_BUNDLE.get(), 10, 1, 26);
        decor(level, origin, ModBlocks.WOOD_BUNDLE.get(), 12, 1, 27);
        // 金库：西开间钉板窗、窗下散架的桌子和地上的木板、北墙上的藤
        decor(level, origin, ModBlocks.CC_BOARDED_WINDOW.get(), 47, 2, 4);
        decor(level, origin, ModBlocks.CC_BROKEN_TABLE.get(), 48, 1, 5);
        decor(level, origin, ModBlocks.CC_FLOOR_PLANKS.get(), 47, 1, 6);
        // 金库东半：贴北墙的坏保险柜（原版 x54..57，4 宽 2 深 3 高，主格在东南角；随区 4 完成自动转成关门态）
        place(level, origin, ModBlocks.SAFE_BOX.get().defaultBlockState()
                .setValue(com.stardew.craft.communitycenter.block.VaultSafeBlock.LEGACY, false)
                .setValue(com.stardew.craft.communitycenter.block.VaultSafeBlock.PHASE,
                        com.stardew.craft.communitycenter.block.VaultSafeBlock.Phase.BROKEN), 57, 1, 5);
        // 东走廊：北墙上挂歪的照片（两根梁柱之间）
        decor(level, origin, ModBlocks.CC_WALL_PHOTO.get(), 52, 2, 11);
        for (int y = 2; y <= 3; y++) {
            level.setBlock(origin.offset(51, y, 4), Blocks.VINE.defaultBlockState().setValue(VineBlock.NORTH, true), 2 | 16);
        }
        // 锅炉房：北墙圆通风口、地上两处木板、东北角木桶、楼梯口泥地上的小蘑菇
        // 坏锅炉（重做的三态锅炉，废弃相）：贴北墙，2 宽 2 深 3 高，主格在东南角
        placeBrokenBoiler(level, origin);
        decor(level, origin, ModBlocks.CC_ROUND_VENT.get(), 65, 2, 13);
        decor(level, origin, ModBlocks.CC_FLOOR_PLANKS.get(), 64, 1, 13);
        decor(level, origin, ModBlocks.CC_FLOOR_PLANKS.get(), 65, 1, 19);
        decor(level, origin, ModBlocks.BARREL.get(), 66, 1, 14);
        for (int z = 17; z <= 18; z++) {
            BlockPos p = origin.offset(58, 1, z);
            if (level.getBlockState(p).isAir()) level.setBlock(p, ModBlocks.FORAGE_COMMON_MUSHROOM.get().defaultBlockState(), 2 | 16);
        }

        var weeds = ModBlocks.WILD_WEEDS.get().defaultBlockState();
        var variant = weeds.getBlock().getStateDefinition().getProperty("variant");
        for (int[] w : WEEDS) {
            BlockPos p = origin.offset(w[0], 1, w[1]);
            var state = variant instanceof net.minecraft.world.level.block.state.properties.IntegerProperty ip ? weeds.setValue(ip, w[2]) : weeds;
            if (level.getBlockState(p).isAir()) level.setBlock(p, state, 2 | 16);
        }
    }

    public static void placeBrokenBoiler(ServerLevel level, BlockPos origin) {
        place(level, origin, ModBlocks.BOILER_DECOR.get().defaultBlockState()
                .setValue(com.stardew.craft.communitycenter.block.CommunityBoilerBlock.LEGACY, false)
                .setValue(com.stardew.craft.communitycenter.block.CommunityBoilerBlock.PHASE,
                        com.stardew.craft.communitycenter.block.CommunityBoilerBlock.Phase.BROKEN), 63, 1, 14);
    }

    private static void decor(ServerLevel level, BlockPos origin, Block block, int x, int y, int z) {
        place(level, origin, block.defaultBlockState(), x, y, z);
    }

    /** 主格放在 (x, y, z)，朝南；其余格交给方块自己展开。主格以外有东西就不放，免得压坏墙。 */
    private static void place(ServerLevel level, BlockPos origin, BlockState base, int x, int y, int z) {
        place(level, origin, base, x, y, z, Direction.SOUTH);
    }

    static void place(ServerLevel level, BlockPos origin, BlockState base, int x, int y, int z, Direction facing) {
        if (!(base.getBlock() instanceof MapDecorStaticBlock decor)) {
            level.setBlock(origin.offset(x, y, z), base, 2 | 16);
            return;
        }
        BlockPos main = origin.offset(x, y + decor.placementAnchorYOffset(), z);   // 往下伸的模型（书架）主格抬起来，底贴地
        BlockState state = base.setValue(MapDecorStaticBlock.FACING, facing)
                .setValue(MapDecorStaticBlock.PART, MapDecorStaticBlock.Part.MAIN);
        var displaced = new java.util.ArrayList<BlockPos>();
        for (BlockPos p : decor.placementPositions(main, facing)) {
            var there = level.getBlockState(p);
            if (there.is(Blocks.LIGHT)) displaced.add(p.immutable());   // 顶棚下的隐形光源可以让位（高大件会伸到那一层）
            else if (!there.isAir()) return;
        }
        var lights = displaced.stream().map(level::getBlockState).toList();
        displaced.forEach(p -> level.setBlock(p, Blocks.AIR.defaultBlockState(), 2 | 16));
        level.setBlock(main, state, 2 | 16);
        decor.placeExtensions(level, main, state);
        // 让出来的光源挪到家具正前方第一格空处（不碰保险柜开门要用的格子：那些格此刻是空的，但门开时才占）
        for (int i = 0; i < displaced.size(); i++) {
            for (int step = 1; step <= 3; step++) {
                BlockPos q = displaced.get(i).relative(facing, step);
                if (level.getBlockState(q).isAir() && !reservedForDoor(decor, main, q, facing)) { level.setBlock(q, lights.get(i), 2 | 16); break; }
            }
        }
    }

    private static boolean reservedForDoor(MapDecorStaticBlock decor, BlockPos main, BlockPos q, Direction facing) {
        return decor instanceof com.stardew.craft.communitycenter.block.VaultSafeBlock safe
                && safe.placementPositions(main, facing, com.stardew.craft.communitycenter.block.VaultSafeBlock.Phase.OPEN).contains(q);
    }
}
