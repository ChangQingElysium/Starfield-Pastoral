package com.stardew.craft.communitycenter.restore;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.communitycenter.block.CommunityBoilerBlock;
import com.stardew.craft.communitycenter.block.CommunityFishTankBlock;
import com.stardew.craft.communitycenter.block.VaultSafeBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.DirectionalPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

import javax.annotation.Nullable;
import java.util.List;
import java.util.function.Supplier;

/**
 * 修复后的社区中心陈设（第 1 批，2026-12-01）。结构翻新只换建筑方块（家具位是空气），所以每修好一区，
 * {@link AreaRestoreHandler} 换完方块后调本类：主格落在这次翻新范围里的陈设放回去。
 * <p>
 * 位置照原版 {@code CommunityCenter_Refurbished} 逐件读（x = 原版格 x，z = 原版格 y，地面上一格 y = 1），
 * 原版平面放不下 / 会堵门的地方按 MC 空间挪过：办公桌让开金库门洞、保险柜门前不铺地毯、管道不挡锅炉房楼梯口。
 * 朝向写的是“正面朝哪边”：贴北墙的朝南，贴南墙的朝北，贴西墙的朝东，贴东墙的朝西。
 * 本类自己的装饰件（MapDecorStaticBlock 本身）直接按主格 + 展开放，挂墙件可以离地；
 * 其余家具（沙发、椅子、冰箱、柜子……）走物品放置，让每种方块按自己的多格规则摆，颜色另写进状态。
 */
public final class CommunityCenterRefurbishedLayout {
    private CommunityCenterRefurbishedLayout() {}

    private static final Direction N = Direction.NORTH, S = Direction.SOUTH, E = Direction.EAST, W = Direction.WEST;
    /** 沙发 / 凳子 / 坐垫的颜色下标（WoodenChestColorPalette）：黑 0、蓝 1、青 3、绿 5、橙 8、红 10、粉 12、棕 9。 */
    private static final int KEEP = -1;

    private record Piece(Supplier<? extends Block> block, int x, int y, int z, Direction facing, int color) {}

    private static Piece p(Supplier<? extends Block> b, int x, int y, int z, Direction f) { return new Piece(b, x, y, z, f, KEEP); }
    private static Piece p(Supplier<? extends Block> b, int x, int y, int z, Direction f, int color) { return new Piece(b, x, y, z, f, color); }

    private static final List<Piece> PIECES = List.of(
        // ── 大厅：北墙西段棕榈、红沙发、高书架，壁炉边柴堆；鱼缸边小桌、墙上船锚 ──
        p(ModBlocks.COMMUNITY_FIREPLACE, 34, 1, 8, S),
        p(ModBlocks.COMMUNITY_FISH_TANK, 43, 1, 9, S),
        p(ModBlocks.STUDIO_POTTED_PALM, 22, 1, 8, S),
        p(ModBlocks.SOFA, 23, 1, 8, S, 10), p(ModBlocks.SOFA, 24, 1, 8, S, 10),
        p(ModBlocks.BOOKSHELF_TALL_1, 26, 1, 8, S),
        p(ModBlocks.CUSHION, 23, 1, 10, S, 3),
        p(ModBlocks.CARPET_13, 25, 1, 10, S),
        p(ModBlocks.WOOD_BUNDLE, 30, 1, 8, S),
        p(ModBlocks.OAK_TABLE, 36, 1, 8, S),
        p(ModBlocks.CC_SHIP_ANCHOR, 39, 3, 8, S),
        p(ModBlocks.CARPET_2, 40, 1, 11, S),
        // 中间红毯（carpet_17）、西墙矮书柜和长条柜、落地灯、粉凳、绿大毯
        p(ModBlocks.CARPET_17, 32, 1, 14, S),
        p(ModBlocks.SHORT_BOOKCASE, 22, 1, 15, E),
        p(ModBlocks.DRESSER_1, 22, 1, 17, E),
        p(ModBlocks.FLOOR_LAMP, 22, 1, 20, E),
        p(ModBlocks.STOOL, 27, 1, 16, S, 12),
        p(ModBlocks.CARPET_19, 25, 1, 19, S),
        // 东南：黑扶手椅、蓝沙发、床头柜、东墙长条柜、落地灯、长盆栽
        p(ModBlocks.SOFA, 36, 1, 20, N, 0),
        p(ModBlocks.SOFA, 40, 1, 18, N, 1), p(ModBlocks.SOFA, 41, 1, 18, N, 1),
        p(ModBlocks.OAK_BEDSIDE_CABINET, 38, 1, 18, N),
        p(ModBlocks.DRESSER_2, 43, 1, 16, W),
        p(ModBlocks.FLOOR_LAMP, 43, 1, 19, W),
        p(ModBlocks.LONG_POTTED_PLANT, 41, 1, 21, N),
        // ── 茶水间：北墙一排厨房（垃圾桶、柜台、炉灶、水槽、冰箱），上面敞口搁板和小画；中间餐桌四把椅子 ──
        p(ModBlocks.POTTED_PLANT_1, 1, 1, 4, S),
        p(ModBlocks.CC_INDOOR_TRASH_BIN, 2, 1, 4, S),
        p(ModBlocks.KITCHEN_COUNTER, 3, 1, 4, S), p(ModBlocks.KITCHEN_COUNTER, 4, 1, 4, S), p(ModBlocks.KITCHEN_COUNTER, 5, 1, 4, S),
        p(ModBlocks.CC_STOVE, 6, 1, 4, S),
        p(ModBlocks.SINK_4, 7, 1, 4, S),
        p(ModBlocks.FRIDGE, 9, 1, 4, S),
        p(ModBlocks.CC_OPEN_SHELF, 3, 3, 4, S),
        p(ModBlocks.CC_SMALL_PAINTING, 8, 3, 4, S),
        p(ModBlocks.OAK_TABLE, 4, 1, 8, S), p(ModBlocks.OAK_TABLE, 6, 1, 8, S),
        p(ModBlocks.DINING_CHAIR_WOOD, 4, 1, 7, S, 1), p(ModBlocks.DINING_CHAIR_WOOD, 6, 1, 7, S, 1),
        p(ModBlocks.DINING_CHAIR_WOOD, 4, 1, 9, N, 1), p(ModBlocks.DINING_CHAIR_WOOD, 6, 1, 9, N, 1),
        // 储物间：五斗柜（原版的食品陈列柜，超市货架两格高会顶到灯）、碗橱柜、木桶、西边一摞蔬果箱
        p(ModBlocks.DRESSER_3, 14, 1, 4, S),
        p(ModBlocks.CC_HUTCH, 17, 1, 4, S),
        p(ModBlocks.BARREL, 18, 1, 6, W),
        p(ModBlocks.SHOP_CRATE_FRUIT_1, 12, 1, 5, E), p(ModBlocks.SHOP_CRATE_FRUIT_3, 12, 1, 6, E), p(ModBlocks.SHOP_CRATE_FRUIT_5, 12, 1, 7, E),
        // ── 工艺室：北墙打字机书桌、画架、墙上瓶罐柜、床头柜；西墙柴堆、凳子、地球仪、盆栽、毛线柜 ──
        p(ModBlocks.OAK_TABLE, 13, 1, 18, S),
        p(ModBlocks.CC_TYPEWRITER, 13, 2, 18, S),
        p(ModBlocks.EASEL, 16, 1, 18, S),
        p(ModBlocks.CC_JAR_CABINET, 18, 3, 18, S),
        p(ModBlocks.OAK_BEDSIDE_CABINET, 19, 1, 18, S),
        p(ModBlocks.STUDIO_PAINT_PANS, 19, 1, 20, W),
        p(ModBlocks.CUSHION, 10, 1, 20, S, 8),
        p(ModBlocks.WOOD_BUNDLE, 8, 1, 18, E),
        p(ModBlocks.STOOL, 8, 1, 20, E, 9),
        p(ModBlocks.GLOBE, 8, 1, 22, E),
        p(ModBlocks.POTTED_PLANT_3, 8, 1, 24, E),
        p(ModBlocks.YARN_CABINET, 8, 1, 26, E),
        // 南墙纺车、杂物矮架、小凳；中间手工桌和木椅；东边红扶手椅、落地灯
        p(ModBlocks.CC_SPINNING_WHEEL, 9, 1, 28, N),
        p(ModBlocks.CC_SPOOL_SHELF, 13, 1, 28, N),
        p(ModBlocks.STOOL, 11, 1, 27, N, 9),
        p(ModBlocks.OAK_TABLE, 15, 1, 25, S),
        p(ModBlocks.CHAIR_1, 13, 1, 25, E),
        p(ModBlocks.CHAIR_1, 16, 1, 27, N),
        p(ModBlocks.SOFA, 19, 1, 24, W, 10),
        p(ModBlocks.FLOOR_LAMP, 19, 1, 27, W),
        // ── 金库：西边办公桌（门洞以西，桌后皮椅）、北墙两只文件柜和上面的帆船画（原版位置是两扇窗，挪到窗西边）、保险柜、盆栽、木桶、绿脚凳 ──
        p(ModBlocks.CC_OFFICE_DESK, 49, 1, 7, S),
        p(ModBlocks.CC_OFFICE_CHAIR, 48, 1, 5, S),
        p(ModBlocks.STUDIO_POTTED_PALM, 46, 1, 4, S),
        p(ModBlocks.CC_FILING_CABINET, 50, 1, 4, S), p(ModBlocks.CC_FILING_CABINET_NOTES, 51, 1, 4, S),
        p(ModBlocks.CC_SHIP_PAINTING, 51, 3, 4, S),
        p(ModBlocks.SAFE_BOX, 57, 1, 5, S),
        p(ModBlocks.POTTED_PLANT_1, 58, 1, 4, S), p(ModBlocks.BARREL, 59, 1, 4, S),
        p(ModBlocks.STOOL, 51, 1, 6, S, 5),
        // ── 锅炉房：锅炉、东北角三只煤槽、铲子；西边一根卧地粗管（北头法兰 → 分支进锅炉 → 压力表 → 南头端帽），
        //    贴西墙一根细管（上墙 → 阀门），都不挡楼梯口 (57..58, 17..19) ──
        p(ModBlocks.BOILER_DECOR, 63, 1, 14, S),
        p(ModBlocks.CC_COAL_BIN, 65, 1, 13, S), p(ModBlocks.CC_COAL_BIN, 66, 1, 15, W), p(ModBlocks.CC_COAL_BIN, 66, 1, 17, W),
        p(ModBlocks.LEANING_SHOVEL, 61, 1, 13, S),
        p(ModBlocks.CC_PIPE_THICK_FLANGE, 60, 1, 13, N),
        p(ModBlocks.CC_PIPE_THICK_BRANCH, 60, 1, 14, N),
        p(ModBlocks.CC_PIPE_THIN_STRAIGHT, 61, 1, 14, E),
        p(ModBlocks.CC_PIPE_THICK_STRAIGHT, 60, 1, 15, N),
        p(ModBlocks.CC_PIPE_THICK_GAUGE, 60, 1, 16, N),
        p(ModBlocks.CC_PIPE_THICK_CAP, 60, 1, 17, S),
        p(ModBlocks.CC_PIPE_THIN_RISER, 59, 1, 13, N),
        p(ModBlocks.CC_PIPE_THIN_VERTICAL, 59, 2, 13, N), p(ModBlocks.CC_PIPE_THIN_VERTICAL, 59, 3, 13, N),
        p(ModBlocks.CC_PIPE_THIN_VALVE, 59, 1, 14, N),
        p(ModBlocks.CC_PIPE_THIN_STRAIGHT, 59, 1, 15, N),
        p(ModBlocks.CC_PIPE_THIN_RISER, 59, 1, 16, S),
        p(ModBlocks.CC_PIPE_THIN_VERTICAL, 59, 2, 16, N), p(ModBlocks.CC_PIPE_THIN_VERTICAL, 59, 3, 16, N)
    );

    /** 放回主格在 [min, max]（结构内坐标，含两端）里的陈设；null = 全部。返回 {放成, 应放}。 */
    public static int[] furnish(ServerLevel level, BlockPos origin, @Nullable BlockPos min, @Nullable BlockPos max) {
        int placed = 0, wanted = 0;
        for (Piece piece : PIECES) {
            if (min != null && (piece.x < min.getX() || piece.x > max.getX() || piece.z < min.getZ() || piece.z > max.getZ())) continue;
            wanted++;
            if (place(level, origin, piece)) placed++;
            else StardewCraft.LOGGER.warn("[CC] refurbished piece not placed: {} at ({},{},{})", piece.block.get(), piece.x, piece.y, piece.z);
        }
        StardewCraft.LOGGER.info("[CC] refurbished furnish {}/{}", placed, wanted);
        return new int[]{placed, wanted};
    }

    private static boolean place(ServerLevel level, BlockPos origin, Piece piece) {
        Block block = piece.block.get();
        BlockPos pos = origin.offset(piece.x, piece.y, piece.z);
        if (level.getBlockState(pos).is(block)) return true;        // 已经在（两次修复重叠）
        BlockState base = block.defaultBlockState();
        if (block == ModBlocks.COMMUNITY_FISH_TANK.get()) base = base.setValue(CommunityFishTankBlock.REPAIRED, true);
        if (block instanceof CommunityBoilerBlock) base = base.setValue(CommunityBoilerBlock.LEGACY, false).setValue(CommunityBoilerBlock.PHASE, CommunityBoilerBlock.Phase.RUNNING);
        if (block instanceof VaultSafeBlock) base = base.setValue(VaultSafeBlock.LEGACY, false).setValue(VaultSafeBlock.PHASE, VaultSafeBlock.Phase.CLOSED);
        boolean ok;
        if (block.getClass() == MapDecorStaticBlock.class || block == ModBlocks.CC_SHIP_ANCHOR.get()
                || block instanceof CommunityBoilerBlock || block instanceof VaultSafeBlock
                || block instanceof CommunityFishTankBlock) {
            var decor = (MapDecorStaticBlock) block;
            BlockPos main = pos.above(decor.placementAnchorYOffset());
            BlockState state = base.setValue(MapDecorStaticBlock.FACING, piece.facing).setValue(MapDecorStaticBlock.PART, MapDecorStaticBlock.Part.MAIN);
            var lights = new java.util.ArrayList<BlockPos>();
            for (BlockPos c : decor.placementPositions(main, piece.facing)) {
                var there = level.getBlockState(c);
                if (there.is(net.minecraft.world.level.block.Blocks.LIGHT)) lights.add(c.immutable());   // 顶棚下的隐形光源让位，挪到正前方
                else if (!there.isAir()) return false;
            }
            var lightStates = lights.stream().map(level::getBlockState).toList();
            lights.forEach(c -> level.setBlock(c, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2 | 16));
            ok = level.setBlock(main, state, 2 | 16) && decor.placeExtensions(level, main, state);
            var door = block instanceof VaultSafeBlock safe ? safe.placementPositions(main, piece.facing, VaultSafeBlock.Phase.OPEN) : java.util.Set.<BlockPos>of();
            for (int i = 0; i < lights.size(); i++) for (int step = 1; step <= 3; step++) {
                BlockPos q = lights.get(i).relative(piece.facing, step);
                if (level.getBlockState(q).isAir() && !door.contains(q)) { level.setBlock(q, lightStates.get(i), 2 | 16); break; }
            }
        } else if (block.asItem() instanceof BlockItem item) {
            var ctx = new DirectionalPlaceContext(level, pos, piece.facing.getOpposite(), new ItemStack(item), Direction.UP);
            ok = item.place(ctx).consumesAction();
        } else {
            ok = level.setBlock(pos, base, 2 | 16);
        }
        if (ok && piece.color != KEEP) {
            BlockState now = level.getBlockState(pos);
            if (now.getBlock().getStateDefinition().getProperty("color") instanceof IntegerProperty color && color.getPossibleValues().contains(piece.color))
                level.setBlock(pos, now.setValue(color, piece.color), 2 | 16);
        }
        return ok;
    }
}
