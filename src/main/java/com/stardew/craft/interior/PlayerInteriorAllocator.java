package com.stardew.craft.interior;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.communitycenter.state.RoomRestoration;
import com.stardew.craft.mining.StructureLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.*;

/**
 * 为每位玩家分配独立的 Community Center 和 Greenhouse 室内坐标。
 * <p>
 * 每位玩家获得唯一的 playerIndex，CC/GH 结构分别以固定步幅沿 Z 轴偏移放置。
 * 结构在玩家首次进入时按需加载。
 */
public class PlayerInteriorAllocator extends SavedData {

    private static final String DATA_NAME = "stardew_player_interior_alloc";

    // CC: 结构 70 × 6 × 30（旧格局 23 × 8 × 69），128 步幅留有余量
    static final int CC_Z_STRIDE = 128;
    /** CC 室内格局版本：1 = 旧的 23 × 69 房间串，2 = 按原版地图 1:1 重搭（2026-11-30），3 = 加环境光。低于当前的已放置室内在下次进门时清掉重放。 */
    static final int CC_LAYOUT_VERSION = 17;   // 3：加顶棚下的环境光；4：废弃大厅陈设；5：按 MC 建筑重新设计（大厅 6 格高、柱梁窗灯）；6：地板款式写进方块实体；7：贴墙亮窗、柱子去重；8：杂草只用草丛款、补光；9：柱子改成梁柱框架；10：其余房间废弃陈设；11：新做的废弃陈设接入；12：坏锅炉；13：换格局时不掉落、清掉落物；14：保险柜重做成 4×2×3；15：高大陈设可顶替顶棚下的隐形光源；16：让出的光源挪到家具正前方；17：修复区域时摆回修复态陈设
    /** 旧、新两种格局合起来的体积，换格局时整块清空。 */
    private static final int CC_CLEAR_X = 70, CC_CLEAR_Y = 9, CC_CLEAR_Z = 69;
    // Greenhouse: 室内较小，64 步幅
    static final int GH_Z_STRIDE = 64;
    // Farm Cave: schem 9×6×10，32 步幅绰绰有余
    static final int CAVE_Z_STRIDE = 32;

    private final Map<UUID, Integer> playerIndices = new HashMap<>();
    private int nextIndex = 0;

    /** 已放置 CC 结构的玩家集合 */
    // A parallel row preserves the allocated center and its contents on mixed-route older saves.
    private static final int WAREHOUSE_OFFSET_X = -160;
    private final Set<UUID> warehousePlaced = new HashSet<>();
    private static final int WAREHOUSE_LAYOUT_VERSION = 2;
    private final Map<UUID, Integer> warehouseVersion = new HashMap<>();
    private final Set<UUID> ccPlaced = new HashSet<>();
    /** 已放置 CC 结构的格局版本（没有记录 = 1，旧格局） */
    private final Map<UUID, Integer> ccLayout = new HashMap<>();
    /** 已放置温室室内结构的玩家集合 */
    private static final int GREENHOUSE_LAYOUT = 4;
    private final Map<UUID, Integer> greenhouseLayouts = new HashMap<>();
    private final Set<UUID> ghPlaced = new HashSet<>();
    /** 已放置农场洞穴室内结构的玩家集合 */
    private final Set<UUID> cavePlaced = new HashSet<>();

    // ── 静态访问 ──

    public static PlayerInteriorAllocator get(ServerLevel level) {
        ServerLevel overworld = level.getServer().overworld();
        return overworld.getDataStorage().computeIfAbsent(
            com.stardew.craft.port.PortSavedData.loader(new com.stardew.craft.port.PortSavedData.Factory<>(PlayerInteriorAllocator::new, PlayerInteriorAllocator::load)), com.stardew.craft.port.PortSavedData.constructor(new com.stardew.craft.port.PortSavedData.Factory<>(PlayerInteriorAllocator::new, PlayerInteriorAllocator::load)),
            DATA_NAME
        );
    }

    // ── 坐标计算 ──

    /** 社区中心按农场共享：室内以农场键分配。 */
    private static UUID ccKey(UUID playerUUID) {
        return com.stardew.craft.communitycenter.state.CommunityCenterOwnership.key(playerUUID);
    }

    /** 获取指定玩家所属农场的 CC 室内原点 */
    public BlockPos getCCOrigin(UUID playerUUID) {
        int index = getOrAllocateIndex(ccKey(playerUUID));
        return InteriorSubspaceManager.CC_ORIGIN.offset(0, 0, index * CC_Z_STRIDE);
    }

    /** 获取指定玩家的温室室内原点 */
    public BlockPos getGreenhouseOrigin(UUID playerUUID) {
        int index = getOrAllocateIndex(playerUUID);
        return InteriorSubspaceManager.GREENHOUSE_INTERIOR_ORIGIN.offset(0, 0, index * GH_Z_STRIDE);
    }

    /** 获取指定玩家的农场洞穴室内原点 */
    public BlockPos getLegacyCaveOrigin(UUID playerUUID) {
        int index = getOrAllocateIndex(playerUUID);
        return InteriorSubspaceManager.LEGACY_FARM_CAVE_INTERIOR_ORIGIN.offset(0, 0, index * CAVE_Z_STRIDE);
    }

    private int getOrAllocateIndex(UUID playerUUID) {
        Integer idx = playerIndices.get(playerUUID);
        if (idx != null) return idx;

        idx = nextIndex++;
        playerIndices.put(playerUUID, idx);
        setDirty();
        StardewCraft.LOGGER.info("[INTERIOR-ALLOC] Allocated interior index {} for player {}", idx, playerUUID);
        return idx;
    }

    // ── 结构加载 ──

    /**
     * 确保指定玩家的 CC 结构已加载。首次调用时放置 schem + 生成出口交互实体 + 放置 JunimoNote。
     *
     * @return 该玩家的 CC 原点
     */
    public BlockPos ensureCCLoaded(ServerLevel level, UUID playerUUID) {
        UUID key = ccKey(playerUUID);
        BlockPos origin = getCCOrigin(key);
        if (ccPlaced.contains(key) && ccLayout.getOrDefault(key, 1) < CC_LAYOUT_VERSION) {
            // 旧格局：清掉整块再按新格局放，已完成的区域照常还原。
            clearCCVolume(level, origin);
            ccPlaced.remove(key);
            StardewCraft.LOGGER.info("[INTERIOR-ALLOC] CC layout upgraded to v{} for farm {}", CC_LAYOUT_VERSION, key);
        }
        if (!ccPlaced.contains(key)) {
            boolean ok = StructureLoader.loadAndPlaceWithResult(
                level, InteriorSubspaceManager.CC_RUINS_PATH, origin);
            if (ok) {
                com.stardew.craft.communitycenter.restore.CommunityCenterRuinsLayout.furnish(level, origin);
                ccPlaced.add(key);
                ccLayout.put(key, CC_LAYOUT_VERSION);
                setDirty();
                // 旧档合并后，农场的室内可能第一次放置，但区域早已修复。
                restoreCompletedAreas(level, key, origin);
                // 放置 JunimoNote
                com.stardew.craft.communitycenter.JunimoNotePlacer.ensureJunimoNotes(level, key, origin);
                // 强制加载区块
                forceChunksForCC(level, origin, true);
                StardewCraft.LOGGER.info("[INTERIOR-ALLOC] CC structure loaded for player {} at {}", playerUUID, origin);
            } else {
                StardewCraft.LOGGER.error("[INTERIOR-ALLOC] Failed to load CC for player {} at {}", playerUUID, origin);
            }
        }
        // This is deliberately outside the first-placement branch: old saves may already have a
        // CC allocation whose exit was erased by the final refurbished structure restore.
        if (ccPlaced.contains(key)) {
            InteriorSubspaceManager.ensureCommunityCenterExitPortal(level, origin);
        }
        return origin;
    }

    @Nullable
    public BlockPos ensureWarehouseLoaded(ServerLevel level, UUID player) {
        UUID owner = ccKey(player);
        BlockPos origin = getCCOrigin(owner).offset(WAREHOUSE_OFFSET_X, 0, 0);
        boolean oldRoom = warehousePlaced.contains(owner);
        if (!oldRoom) {
            if (!StructureLoader.loadAndPlaceWithResult(level,
                    "data/stardewcraft/structures/interior/community_center_warehouse.schem", origin)) return null;
            com.stardew.craft.communitycenter.restore.CommunityCenterRuinsLayout.placeBrokenBoiler(level, origin);
            com.stardew.craft.communitycenter.restore.CommunityCenterRefurbishedLayout.furnish(level, origin,
                    new BlockPos(59, 1, 13), new BlockPos(61, 3, 17));
            warehousePlaced.add(owner);
            setDirty();
        }
        int version = warehouseVersion.getOrDefault(owner, 0);
        if (version < 1) {
            com.stardew.craft.communitycenter.restore.JojaWarehouseFinish.apply(level, origin, oldRoom);
        }
        if (version < WAREHOUSE_LAYOUT_VERSION) {
            if (oldRoom) com.stardew.craft.communitycenter.restore.JojaWarehouseFinish.updateColdRoom(level, origin);
            warehouseVersion.put(owner, WAREHOUSE_LAYOUT_VERSION);
            setDirty();
        }
        InteriorSubspaceManager.ensureCommunityCenterExitPortal(level, origin);
        return origin;
    }

    /** 清空一个 CC 槽位（旧、新格局的并集），换格局前调用。 */
    private static void clearCCVolume(ServerLevel level, BlockPos origin) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        var air = net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
        // 多格家具拆掉一格时会把整件当掉落物弹出来（旧档换格局时地上冒出过一只迷你小屋），所以关掉掉落再清
        com.stardew.craft.block.decor.MapDecorStaticBlock.runWithDropsSuppressed(() -> {
            for (int x = 0; x < CC_CLEAR_X; x++) {
                for (int y = -1; y < CC_CLEAR_Y; y++) {
                    for (int z = 0; z < CC_CLEAR_Z; z++) {
                        p.set(origin.getX() + x, origin.getY() + y, origin.getZ() + z);
                        if (!level.getBlockState(p).isAir()) {
                            level.removeBlockEntity(p);
                            level.setBlock(p, air, 2 | 16);
                        }
                    }
                }
            }
        });
        var box = new net.minecraft.world.phys.AABB(origin.getX(), origin.getY() - 1, origin.getZ(),
                origin.getX() + CC_CLEAR_X, origin.getY() + CC_CLEAR_Y, origin.getZ() + CC_CLEAR_Z);
        for (var item : level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, box)) item.discard();
    }

    private static void restoreCompletedAreas(ServerLevel level, UUID key, BlockPos origin) {
        var ccData = com.stardew.craft.communitycenter.state.CommunityCenterSavedData.get();
        for (int areaId = 0; areaId <= 5; areaId++) {
            // Deposits can be complete before the corresponding scene actually replaces the room.
            if (ccData.isAreaComplete(key, areaId) && !RoomRestoration.needsRepair(key, areaId)) {
                com.stardew.craft.communitycenter.restore.AreaRestoreHandler.restoreArea(level, areaId, origin);
            }
        }
        if (ccData.areAllAreasComplete(key) && !RoomRestoration.pending(key)) {
            com.stardew.craft.communitycenter.restore.AreaRestoreHandler.restoreAllRemaining(level, origin);
        }
    }

    /**
     * 确保指定玩家的温室室内结构已加载。
     *
     * @return 该玩家的温室原点
     */
    public BlockPos ensureGreenhouseLoaded(ServerLevel level, UUID playerUUID) {
        BlockPos origin = getGreenhouseOrigin(playerUUID);
        if (!ghPlaced.contains(playerUUID)) {
            boolean ok = StructureLoader.loadAndPlaceWithResult(
                level, InteriorSubspaceManager.GREENHOUSE_INTERIOR_PATH, origin);
            if (ok) {
                ghPlaced.add(playerUUID);
                greenhouseLayouts.put(playerUUID, GREENHOUSE_LAYOUT);
                setDirty();
                spawnGHExitPortals(level, origin);
                forceChunksForGH(level, origin, true);
                StardewCraft.LOGGER.info("[INTERIOR-ALLOC] Greenhouse interior loaded for player {} at {}", playerUUID, origin);
            } else {
                StardewCraft.LOGGER.error("[INTERIOR-ALLOC] Failed to load greenhouse for player {} at {}", playerUUID, origin);
            }
        }
        if (ghPlaced.contains(playerUUID)) {
            com.stardew.craft.greenhouse.GreenhouseBuildings.migrateInteriorSoil(level, origin);
            upgradeGreenhouse(level, playerUUID, origin);
        }
        return origin;
    }

    private void upgradeGreenhouse(ServerLevel level, UUID owner, BlockPos origin) {
        int previous = greenhouseLayouts.getOrDefault(owner, 0);
        if (previous >= GREENHOUSE_LAYOUT) return;
        com.stardew.craft.greenhouse.GreenhouseInteriorUpgrade.apply(level, origin, previous);
        greenhouseLayouts.put(owner, GREENHOUSE_LAYOUT);
        setDirty();
    }

    /**
     * 确保指定玩家的农场洞穴室内结构已加载。
     *
     * @return 新洞穴已就绪时返回 origin；加载中或失败返回 null，调用者不得传送。
     */
    @Nullable
    public BlockPos ensureCaveLoaded(ServerLevel level, UUID playerUUID) {
        var farm=com.stardew.craft.farm.FarmInstanceRegistry.get().getFarm(playerUUID);
        if(farm==null)return null;
        FarmCaveRuntime.request(level,farm);
        return FarmCaveRuntime.ready(level,farm)?FarmCaveRuntime.origin(level,farm):null;
    }

    public BlockPos getCaveOrigin(UUID owner) {
        var server=net.minecraftforge.server.ServerLifecycleHooks.getCurrentServer();
        var level=server==null?null:server.getLevel(com.stardew.craft.core.ModDimensions.STARDEW_VALLEY);
        var farm=com.stardew.craft.farm.FarmInstanceRegistry.get().getFarm(owner);
        return level!=null && farm!=null?FarmCaveRuntime.origin(level,farm):getLegacyCaveOrigin(owner);
    }

    /**
     * 布局版本变更后重新加载所有已分配的 per-player 结构。
     * 由 {@link InteriorSubspaceManager#ensureLoaded} 在静态结构加载后调用。
     */
    public void reloadAllPlaced(ServerLevel level) {
        for (UUID uuid : new ArrayList<>(ccPlaced)) {
            // 旧档里农场成员各自的室内已不再使用，不重建也不常驻加载。
            if (!uuid.equals(ccKey(uuid))) continue;
            BlockPos origin = getCCOrigin(uuid);
            clearCCVolume(level, origin);
            StructureLoader.loadAndPlaceWithResult(level, InteriorSubspaceManager.CC_RUINS_PATH, origin);
            com.stardew.craft.communitycenter.restore.CommunityCenterRuinsLayout.furnish(level, origin);
            ccLayout.put(uuid, CC_LAYOUT_VERSION);
            // 重新应用已完成区域的 refurbished 方块
            restoreCompletedAreas(level, uuid, origin);
            InteriorSubspaceManager.ensureCommunityCenterExitPortal(level, origin);
            com.stardew.craft.communitycenter.JunimoNotePlacer.ensureJunimoNotes(level, uuid, origin);
            forceChunksForCC(level, origin, true);
        }
        for (UUID uuid : new ArrayList<>(ghPlaced)) {
            BlockPos origin = getGreenhouseOrigin(uuid);
            upgradeGreenhouse(level, uuid, origin);
            spawnGHExitPortals(level, origin);
            forceChunksForGH(level, origin, true);
        }
        // Caves have their own versioned, non-destructive migration. Never replay the old schem.
        StardewCraft.LOGGER.info("[INTERIOR-ALLOC] Reloaded {} CC + {} GH per-player structures",
            ccPlaced.size(), ghPlaced.size());
    }

    // ── 坐标查询 ──

    /** 判断世界坐标是否在任意玩家的 CC 室内区域内 */
    public boolean isInsideAnyCC(BlockPos worldPos) {
        return findCCOwner(worldPos) != null;
    }

    public void finishWarehouseOnLogin(ServerLevel level, UUID player, BlockPos pos) {
        UUID owner = ccKey(player);
        if (warehousePlaced.contains(owner) && warehouseVersion.getOrDefault(owner, 0) < WAREHOUSE_LAYOUT_VERSION
                && isInsideWarehouse(pos) && pos.getZ() >= getCCOrigin(owner).getZ()
                && pos.getZ() < getCCOrigin(owner).getZ() + InteriorSubspaceManager.CC_LENGTH) {
            ensureWarehouseLoaded(level, player);
        }
    }

    public boolean isInsideWarehouse(BlockPos pos) {
        var base = InteriorSubspaceManager.CC_ORIGIN.offset(WAREHOUSE_OFFSET_X, 0, 0);
        int x = pos.getX() - base.getX();
        int y = pos.getY() - base.getY();
        int z = pos.getZ() - base.getZ();
        if (x < 0 || x >= InteriorSubspaceManager.CC_WIDTH || y < 0 || y > InteriorSubspaceManager.CC_HEIGHT
                || z < 0 || z % CC_Z_STRIDE >= InteriorSubspaceManager.CC_LENGTH) return false;
        return warehousePlaced.stream().anyMatch(owner -> playerIndices.get(owner) == z / CC_Z_STRIDE);
    }

    /** 查找世界坐标所属的 CC 玩家 UUID，不在任何 CC 内返回 null */
    @Nullable
    public UUID findCCOwner(BlockPos worldPos) {
        BlockPos ccBase = InteriorSubspaceManager.CC_ORIGIN;
        int rx = worldPos.getX() - ccBase.getX();
        int ry = worldPos.getY() - ccBase.getY();
        int rz = worldPos.getZ() - ccBase.getZ();
        // X/Y 范围检查（CC 结构 70 × 6 × 30，上下各留一格余量）
        if (rx < 0 || rx >= InteriorSubspaceManager.CC_WIDTH || ry < -1 || ry > InteriorSubspaceManager.CC_HEIGHT || rz < 0) return null;
        // 由 Z 偏移反推 playerIndex
        int candidateIndex = rz / CC_Z_STRIDE;
        int localZ = rz - candidateIndex * CC_Z_STRIDE;
        if (localZ < 0 || localZ >= InteriorSubspaceManager.CC_LENGTH) return null;
        // 反查 UUID
        for (var entry : playerIndices.entrySet()) {
            if (entry.getValue() == candidateIndex && ccPlaced.contains(entry.getKey())) {
                // 旧档成员各自的室内也归到其农场。
                return ccKey(entry.getKey());
            }
        }
        return null;
    }

    private static final int GH_SLOT_X = 64;
    private static final int GH_SLOT_Y = 64;

    /** Client chunk meshes share the same local bed mask across all farm slots. */
    public static boolean isGreenhouseBedSurface(BlockPos pos) {
        var origin = InteriorSubspaceManager.GREENHOUSE_INTERIOR_ORIGIN;
        int z = pos.getZ() - origin.getZ();
        int x = pos.getX() - origin.getX();
        return pos.getY() == origin.getY() && x >= 0 && x < GH_SCHEM_X && z >= 0
                && com.stardew.craft.greenhouse.GreenhouseInteriorCache.get().isPlantingBed(x, z % GH_Z_STRIDE);
    }

    /** 判断世界坐标是否在任意玩家的温室室内区域内 */
    public boolean isInsideAnyGreenhouse(BlockPos worldPos) {
        return findGreenhouseOwner(worldPos) != null;
    }

    /** 查找世界坐标所属的温室玩家 UUID */
    @Nullable
    public UUID findGreenhouseOwner(BlockPos worldPos) {
        BlockPos ghBase = InteriorSubspaceManager.GREENHOUSE_INTERIOR_ORIGIN;
        int rx = worldPos.getX() - ghBase.getX();
        int ry = worldPos.getY() - ghBase.getY();
        int rz = worldPos.getZ() - ghBase.getZ();
        if (rx < 0 || rx >= GH_SLOT_X || ry < 0 || ry >= GH_SLOT_Y || rz < 0) return null;
        int candidateIndex = rz / GH_Z_STRIDE;
        int localZ = rz - candidateIndex * GH_Z_STRIDE;
        if (localZ < 0 || localZ >= GH_Z_STRIDE) return null;
        for (var entry : playerIndices.entrySet()) {
            if (entry.getValue() == candidateIndex && ghPlaced.contains(entry.getKey())) {
                return entry.getKey();
            }
        }
        return null;
    }

    /**
     * 根据世界坐标反推出该格子所在的温室槽位 origin。
     * 仅做几何换算，不要求该槽位已经绑定到某个玩家。
     */
    @Nullable
    public BlockPos findGreenhouseOrigin(BlockPos worldPos) {
        BlockPos ghBase = InteriorSubspaceManager.GREENHOUSE_INTERIOR_ORIGIN;
        int rx = worldPos.getX() - ghBase.getX();
        int ry = worldPos.getY() - ghBase.getY();
        int rz = worldPos.getZ() - ghBase.getZ();
        if (rx < 0 || rx >= GH_SLOT_X || ry < 0 || ry >= GH_SLOT_Y || rz < 0) {
            return null;
        }
        int candidateIndex = rz / GH_Z_STRIDE;
        int localZ = rz - candidateIndex * GH_Z_STRIDE;
        if (localZ < 0 || localZ >= GH_Z_STRIDE) {
            return null;
        }
        return ghBase.offset(0, 0, candidateIndex * GH_Z_STRIDE);
    }

    /** CC 是否已为指定玩家放置 */
    public boolean isCCPlaced(UUID playerUUID) {
        return ccPlaced.contains(ccKey(playerUUID));
    }

    /** 温室是否已为指定玩家放置 */
    public boolean isGHPlaced(UUID playerUUID) {
        return ghPlaced.contains(playerUUID);
    }

    /** 洞穴是否已为指定玩家放置 */
    public boolean isLegacyCavePlaced(UUID playerUUID) { return cavePlaced.contains(playerUUID); }

    public boolean isCavePlaced(UUID owner) {
        var server=net.minecraftforge.server.ServerLifecycleHooks.getCurrentServer();
        var level=server==null?null:server.getLevel(com.stardew.craft.core.ModDimensions.STARDEW_VALLEY);
        var farm=com.stardew.craft.farm.FarmInstanceRegistry.get().getFarm(owner);
        return level!=null && farm!=null && FarmCaveRuntime.installed(level,farm);
    }

    public Set<UUID> getPlayersWithCC() {
        return Collections.unmodifiableSet(ccPlaced);
    }

    public Set<UUID> getPlayersWithGreenhouse() {
        return Collections.unmodifiableSet(ghPlaced);
    }

    public Set<UUID> getPlayersWithCave() {
        return Collections.unmodifiableSet(cavePlaced);
    }

    /** Removes private spaces allocated to a synthetic debug-farm owner. */
    public void removeDebugOwner(ServerLevel level, UUID owner) {
        Integer index=playerIndices.remove(owner);if(index==null)return;
        warehouseVersion.remove(owner);
        if (warehousePlaced.remove(owner)) {
            var origin = InteriorSubspaceManager.CC_ORIGIN.offset(WAREHOUSE_OFFSET_X, 0, index * CC_Z_STRIDE);
            clear(level, origin, 70, 8, 30);
        }
        if(ccPlaced.remove(owner)) {
            BlockPos origin=InteriorSubspaceManager.CC_ORIGIN.offset(0,0,index*CC_Z_STRIDE);
            clear(level,origin,CC_CLEAR_X,CC_CLEAR_Y,CC_CLEAR_Z);forceChunksForCC(level,origin,false);
        }
        if(ghPlaced.remove(owner)) {
            BlockPos origin=InteriorSubspaceManager.GREENHOUSE_INTERIOR_ORIGIN.offset(0,0,index*GH_Z_STRIDE);
            clear(level,origin,GH_SCHEM_X,64,GH_Z_STRIDE);forceChunksForGH(level,origin,false);
        }
        if(cavePlaced.remove(owner)) {
            BlockPos origin=InteriorSubspaceManager.LEGACY_FARM_CAVE_INTERIOR_ORIGIN.offset(0,0,index*CAVE_Z_STRIDE);
            clear(level,origin,9,6,10);releaseLegacyCaveChunks(level,origin);
        }
        setDirty();
    }

    private static void clear(ServerLevel level,BlockPos origin,int width,int height,int length) {
        for(BlockPos pos:BlockPos.betweenClosed(origin,origin.offset(width-1,height-1,length-1))) {
            if(!level.getBlockState(pos).isAir())level.setBlock(pos,net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(),
                    net.minecraft.world.level.block.Block.UPDATE_CLIENTS
                            |net.minecraft.world.level.block.Block.UPDATE_KNOWN_SHAPE
                            |net.minecraft.world.level.block.Block.UPDATE_SUPPRESS_DROPS);
        }
    }

    public void setAllGreenhouseChunksForced(ServerLevel level, boolean force) {
        for (UUID uuid : ghPlaced) {
            forceChunksForGH(level, getGreenhouseOrigin(uuid), force);
        }
    }

    /** 查找世界坐标所属的洞穴玩家 UUID，不在任何洞穴内返回 null */
    @Nullable
    public UUID findCaveOwner(BlockPos worldPos) {
        var server=net.minecraftforge.server.ServerLifecycleHooks.getCurrentServer();
        var level=server==null?null:server.getLevel(com.stardew.craft.core.ModDimensions.STARDEW_VALLEY);
        var farm=level==null?null:FarmCaveRuntime.farmAt(level,worldPos);
        return farm!=null?farm.getOwnerUUID():findLegacyCaveOwner(worldPos);
    }

    @Nullable
    public UUID findLegacyCaveOwner(BlockPos worldPos) {
        BlockPos base = InteriorSubspaceManager.LEGACY_FARM_CAVE_INTERIOR_ORIGIN;
        int rx = worldPos.getX() - base.getX();
        int ry = worldPos.getY() - base.getY();
        int rz = worldPos.getZ() - base.getZ();
        if (rx < 0 || rx >= 9
                || ry >= 6
                || rz < 0) return null;
        int candidateIndex = rz / CAVE_Z_STRIDE;
        int localZ = rz - candidateIndex * CAVE_Z_STRIDE;
        if (localZ < 0 || localZ >= 10) return null;
        for (var entry : playerIndices.entrySet()) {
            if (entry.getValue() == candidateIndex && cavePlaced.contains(entry.getKey())) {
                return entry.getKey();
            }
        }
        return null;
    }

    // ── 交互实体生成 ──

    private void spawnGHExitPortals(ServerLevel level, BlockPos origin) {
        com.stardew.craft.greenhouse.GreenhouseBuildings.installInteriorDoor(level, origin);
    }

    // ── 区块强制加载 ──

    // CC schem 尺寸 23x8x69 → 需要 min(0,0)~max(22,68) 的 chunk 范围
    private static final int CC_SCHEM_X = 70;   // 新格局 70 宽；z 仍按旧格局 69 长覆盖，换格局时旧块所在区块也能加载
    private static final int CC_SCHEM_Z = 69;
    // Shipped GH schematic is 19x11x20; keep its complete planting area loaded.
    private static final int GH_SCHEM_X = 19;
    private static final int GH_SCHEM_Z = 20;

    private void forceChunksForCC(ServerLevel level, BlockPos origin, boolean force) {
        forceChunksForRegion(level, origin, CC_SCHEM_X, CC_SCHEM_Z, force);
    }

    private void forceChunksForGH(ServerLevel level, BlockPos origin, boolean force) {
        forceChunksForRegion(level, origin, GH_SCHEM_X, GH_SCHEM_Z, force);
    }

    public void releaseLegacyCaveChunks(ServerLevel level,BlockPos origin) {
        forceChunksForRegion(level,origin,9,10,false);
    }

    private void forceChunksForRegion(ServerLevel level, BlockPos origin, int sizeX, int sizeZ, boolean force) {
        int minCX = origin.getX() >> 4;
        int maxCX = (origin.getX() + sizeX - 1) >> 4;
        int minCZ = origin.getZ() >> 4;
        int maxCZ = (origin.getZ() + sizeZ - 1) >> 4;
        for (int cx = minCX; cx <= maxCX; cx++) {
            for (int cz = minCZ; cz <= maxCZ; cz++) {
                level.setChunkForced(cx, cz, force);
                if (force) level.getChunk(cx, cz);
            }
        }
    }

    // ── 持久化 ──

    public static PlayerInteriorAllocator load(CompoundTag tag, HolderLookup.Provider provider) {
        PlayerInteriorAllocator alloc = new PlayerInteriorAllocator();
        alloc.nextIndex = tag.getInt("nextIndex");

        ListTag players = tag.getList("players", Tag.TAG_COMPOUND);
        for (int i = 0; i < players.size(); i++) {
            CompoundTag entry = players.getCompound(i);
            UUID uuid = entry.getUUID("uuid");
            int index = entry.getInt("index");
            alloc.playerIndices.put(uuid, index);
            if (entry.contains("warehouseVersion")) alloc.warehouseVersion.put(uuid, entry.getInt("warehouseVersion"));
            else if (entry.getBoolean("warehouseFinished")) alloc.warehouseVersion.put(uuid, 1);
            if (entry.getBoolean("warehousePlaced")) alloc.warehousePlaced.add(uuid);
            if (entry.getBoolean("ccPlaced")) alloc.ccPlaced.add(uuid);
            if (entry.contains("ccLayout")) alloc.ccLayout.put(uuid, entry.getInt("ccLayout"));
            if (entry.contains("greenhouseLayout")) alloc.greenhouseLayouts.put(uuid, entry.getInt("greenhouseLayout"));
            else if (entry.getBoolean("glazedGreenhouse")) alloc.greenhouseLayouts.put(uuid, 1);
            if (entry.getBoolean("ghPlaced")) alloc.ghPlaced.add(uuid);
            if (entry.getBoolean("cavePlaced")) alloc.cavePlaced.add(uuid);
        }
        return alloc;
    }

    @Override
    public @Nonnull CompoundTag save(@Nonnull CompoundTag tag) { net.minecraft.core.HolderLookup.Provider provider = com.stardew.craft.port.PortRegistries.lookup();
        tag.putInt("nextIndex", nextIndex);

        ListTag players = new ListTag();
        for (var entry : playerIndices.entrySet()) {
            CompoundTag entryTag = new CompoundTag();
            entryTag.putUUID("uuid", entry.getKey());
            entryTag.putInt("index", entry.getValue());
            int version = warehouseVersion.getOrDefault(entry.getKey(), 0);
            entryTag.putBoolean("warehouseFinished", version >= 1);
            if (version > 0) entryTag.putInt("warehouseVersion", version);
            entryTag.putBoolean("warehousePlaced", warehousePlaced.contains(entry.getKey()));
            entryTag.putBoolean("ccPlaced", ccPlaced.contains(entry.getKey()));
            if (ccLayout.containsKey(entry.getKey())) entryTag.putInt("ccLayout", ccLayout.get(entry.getKey()));
            if (greenhouseLayouts.containsKey(entry.getKey())) entryTag.putInt("greenhouseLayout", greenhouseLayouts.get(entry.getKey()));
            entryTag.putBoolean("ghPlaced", ghPlaced.contains(entry.getKey()));
            entryTag.putBoolean("cavePlaced", cavePlaced.contains(entry.getKey()));
            players.add(entryTag);
        }
        tag.put("players", players);
        return tag;
    }
}
