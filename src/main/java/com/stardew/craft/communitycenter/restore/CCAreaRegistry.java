package com.stardew.craft.communitycenter.restore;

import com.stardew.craft.interior.InteriorSubspaceManager;
import net.minecraft.core.BlockPos;

import javax.annotation.Nullable;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/**
 * 社区中心各区域的坐标注册表。
 * <p>
 * 室内按原版 {@code CommunityCenter} 地图 1 格 = 1 方块重搭（2026-11-30）：结构内 x = 原版格 x，z = 原版格 y，地面 y = 0，
 * 所以区域边界、卷轴位置直接用原版 {@code CommunityCenter.getAreaBounds} / {@code getNotePosition} 的格坐标。
 * 运行时加上 CC 原点即得世界坐标。
 */
@SuppressWarnings("null")
public final class CCAreaRegistry {

    private CCAreaRegistry() {}

    /** Junimo 小屋入口位置（相对结构原点）——原版废墟大厅左上角的小屋，门口一格。 */
    public static final BlockPos JUNIMO_HUT_ENTRANCE_OFFSET = new BlockPos(25, 1, 11);   // 小屋门在 (25,10)，门前一格

    // ── 区域定义 ──

    public record AreaBounds(
        /** 区域ID (0=Pantry, 1=CraftsRoom, 2=FishTank, 3=BoilerRoom, 4=Vault, 5=Bulletin) */
        int areaId,
        /** 区域最小角（相对 schem 原点），null 表示无独立区域 */
        @Nullable BlockPos boundsMin,
        /** 区域最大角（相对 schem 原点），null 表示无独立区域 */
        @Nullable BlockPos boundsMax,
        /** JunimoNote 方块放置位置（相对 schem 原点） */
        BlockPos noteOffset
    ) {
        /** 此区域是否有独立的房间边界（用于分步修复） */
        public boolean hasRoomBounds() {
            return boundsMin != null && boundsMax != null;
        }

        /** 获取 JunimoNote 在服务端远坐标系的绝对位置 (默认使用全局 CC_ORIGIN) */
        public BlockPos noteWorldPos() {
            return InteriorSubspaceManager.CC_ORIGIN.offset(noteOffset);
        }

        /** 获取 JunimoNote 在指定 CC 原点下的绝对位置 */
        public BlockPos noteWorldPos(BlockPos ccOrigin) {
            return ccOrigin.offset(noteOffset);
        }

        /** 获取区域最小角在服务端远坐标系的绝对位置 */
        @Nullable
        public BlockPos boundsMinWorld() {
            return boundsMin == null ? null : InteriorSubspaceManager.CC_ORIGIN.offset(boundsMin);
        }

        /** 获取区域最小角在指定 CC 原点下的绝对位置 */
        @Nullable
        public BlockPos boundsMinWorld(BlockPos ccOrigin) {
            return boundsMin == null ? null : ccOrigin.offset(boundsMin);
        }

        /** 获取区域最大角在服务端远坐标系的绝对位置 */
        @Nullable
        public BlockPos boundsMaxWorld() {
            return boundsMax == null ? null : InteriorSubspaceManager.CC_ORIGIN.offset(boundsMax);
        }

        /** 获取区域最大角在指定 CC 原点下的绝对位置 */
        @Nullable
        public BlockPos boundsMaxWorld(BlockPos ccOrigin) {
            return boundsMax == null ? null : ccOrigin.offset(boundsMax);
        }
    }

    private static final Map<Integer, AreaBounds> AREAS = new HashMap<>();

    static {
        // 原版 getAreaBounds(x, y, w, h) → 结构内 min (x, 0, y)、max (x + w - 1, 高, y + h - 1)；getNotePosition → (x, 1, y)
        put(0, 0, 0, 22, 11, 14, 5);     // 茶水间 + 储物间
        put(1, 0, 12, 21, 17, 14, 23);   // 工艺室
        put(2, 35, 4, 9, 9, 40, 10);     // 鱼缸（大厅右上）
        put(3, 52, 9, 16, 12, 63, 15);   // 卷轴在锅炉正前方的空地
        put(4, 45, 0, 15, 9, 55, 6);     // 金库
        put(5, 22, 13, 28, 9, 46, 11);   // 布告栏（大厅下半 + 东走廊口）
    }

    private static void put(int area, int x, int y, int w, int h, int noteX, int noteY) {
        AREAS.put(area, new AreaBounds(area,
            new BlockPos(x, 0, y),
            new BlockPos(x + w - 1, InteriorSubspaceManager.CC_HEIGHT - 1, y + h - 1),
            new BlockPos(noteX, 1, noteY)));
    }

    public static final Map<Integer, AreaBounds> ALL_AREAS = Collections.unmodifiableMap(AREAS);

    @Nullable
    public static AreaBounds getArea(int areaId) {
        return AREAS.get(areaId);
    }

    /** 判断一个服务端远坐标是否在 CC 结构范围内 */
    public static boolean isInsideCC(BlockPos worldPos) {
        BlockPos origin = InteriorSubspaceManager.CC_ORIGIN;
        int rx = worldPos.getX() - origin.getX();
        int ry = worldPos.getY() - origin.getY();
        int rz = worldPos.getZ() - origin.getZ();
        return rx >= 0 && rx < InteriorSubspaceManager.CC_WIDTH
            && ry >= 0 && ry < InteriorSubspaceManager.CC_HEIGHT
            && rz >= 0 && rz < InteriorSubspaceManager.CC_LENGTH;
    }
}
