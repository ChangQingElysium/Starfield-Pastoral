package com.stardew.craft.minecart;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.entity.minecart.MinecartStationEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.AABB;

import javax.annotation.Nonnull;
import java.util.List;

/**
 * 矿车站点实体和轨道的初始化 manager。幂等；版本号不匹配时会清掉旧实体再重放。
 *
 * <p>站点位置（实体坐标）：
 * <ul>
 *   <li>Town: (123, 64, 26) @ STARDEW_VALLEY</li>
 *   <li>Mines: 由批准的 earth_lobby 结构安放站点与轨道</li>
 *   <li>Bus: (-76, 64, -70) @ STARDEW_VALLEY</li>
 *   <li>Quarry: (187, 81, -141) @ STARDEW_VALLEY</li>
 * </ul>
 */
@SuppressWarnings("null")
public class MinecartStationManager extends SavedData {

    private static final String DATA_NAME = "stardew_minecart_stations";

    /** 改站点坐标或铁轨范围后 +1，老存档会清旧实体再重放。 */
    private static final int CURRENT_VERSION = 5;

    /** 模型默认是东西朝向；旋转 90 度后统一为南北朝向。 */
    private static final float STATION_Y_ROT = 90.0F;

    private static final BlockPos TOWN_STATION = new BlockPos(123, 64, 26);
    private static final BlockPos BUS_STATION = new BlockPos(-76, 64, -70);
    private static final BlockPos QUARRY_STATION = new BlockPos(187, 81, -141);

    private int placedVersion = 0;

    public MinecartStationManager() {}

    public void resetForMigration() {
        placedVersion = 0;
        setDirty();
    }

    public static MinecartStationManager get(ServerLevel level) {
        ServerLevel overworld = level.getServer().getLevel(Level.OVERWORLD);
        if (overworld == null) return new MinecartStationManager();
        return overworld.getDataStorage().computeIfAbsent(com.stardew.craft.port.PortSavedData.loader(factory()), com.stardew.craft.port.PortSavedData.constructor(factory()), DATA_NAME);
    }

    /** Surface stations only; the mine station is part of the authored lobby. */
    public void ensurePlaced(MinecraftServer server) {
        if (placedVersion >= CURRENT_VERSION) return;

        ServerLevel sdv = server.getLevel(ModDimensions.STARDEW_VALLEY);
        if (sdv == null) return;
        sdv.getChunk(QUARRY_STATION.getX() >> 4, QUARRY_STATION.getZ() >> 4);
        if (!repairQuarryPowerUnit(sdv, QUARRY_STATION.east())) {
            StardewCraft.LOGGER.warn("[MINECART] Quarry power unit is obstructed; retaining migration version for retry");
            return;
        }

        StardewCraft.LOGGER.info("[MINECART] Placing stations + rails (oldVersion={}, newVersion={})",
                placedVersion, CURRENT_VERSION);

        // 清除旧实体（版本迁移时防残留）
        removeAllStationsIn(sdv);

        // 地表三个站点实体
        spawnStation(sdv, TOWN_STATION, "town");
        // Mine station and its approved rails are owned by the lobby structure.
        spawnStation(sdv, BUS_STATION, "bus");
        spawnStation(sdv, QUARRY_STATION, "quarry");

        placedVersion = CURRENT_VERSION;
        setDirty();
        StardewCraft.LOGGER.info("[MINECART] Station setup complete.");
    }

    private void spawnStation(ServerLevel level, BlockPos pos, String stationId) {
        level.getChunk(pos.getX() >> 4, pos.getZ() >> 4);
        MinecartStationEntity e = new MinecartStationEntity(level, pos, stationId);
        e.setYRot(STATION_Y_ROT);
        level.addFreshEntity(e);
    }

    /** Replace only the four authored legacy cells; preserve containers and edited scenery. */
    public static boolean repairQuarryPowerUnit(ServerLevel level, BlockPos anchor) {
        var block = com.stardew.craft.block.ModBlocks.MINECART_POWER_UNIT.get();
        var facing = net.minecraft.core.Direction.NORTH;
        var main = block.defaultBlockState().setValue(com.stardew.craft.block.decor.MapDecorStaticBlock.FACING, facing);
        var old = java.util.Map.of(
                anchor, net.minecraft.world.level.block.Blocks.POLISHED_ANDESITE.defaultBlockState(),
                anchor.above(), net.minecraft.world.level.block.Blocks.LEVER.defaultBlockState()
                        .setValue(net.minecraft.world.level.block.LeverBlock.FACE, net.minecraft.world.level.block.state.properties.AttachFace.FLOOR),
                anchor.east(), net.minecraft.world.level.block.Blocks.LIGHTNING_ROD.defaultBlockState()
                        .setValue(net.minecraft.world.level.block.LightningRodBlock.FACING, net.minecraft.core.Direction.EAST),
                anchor.east(2), net.minecraft.world.level.block.Blocks.POLISHED_ANDESITE_STAIRS.defaultBlockState()
                        .setValue(net.minecraft.world.level.block.StairBlock.FACING, net.minecraft.core.Direction.WEST));
        var before = new java.util.LinkedHashMap<BlockPos, net.minecraft.world.level.block.state.BlockState>();
        for (var pos : old.keySet()) {
            if (!level.hasChunkAt(pos)) return false;
            before.put(pos, level.getBlockState(pos));
        }
        // The approved NORTH model is exactly two cells wide and one cell high/deep.
        for (var pos : java.util.List.of(anchor, anchor.east())) {
            if (!level.hasChunkAt(pos)) return false;
            var here = level.getBlockState(pos);
            boolean owned = here.is(block) && anchor.equals(block.findMainPos(level, pos, here));
            if (level.getBlockEntity(pos) != null || (!owned && !here.isAir() && !here.equals(old.get(pos)))) return false;
            before.putIfAbsent(pos, here);
        }
        final boolean[] placed = {false};
        com.stardew.craft.block.decor.MapDecorStaticBlock.runWithDropsSuppressed(() -> {
            old.forEach((pos, expected) -> {
                if (level.getBlockEntity(pos) == null && level.getBlockState(pos).equals(expected))
                    level.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 18);
            });
            placed[0] = (level.getBlockState(anchor).equals(main) || level.setBlock(anchor, main, 18))
                    && block.placeExtensions(level, anchor, main);
            if (!placed[0]) before.forEach((pos, state) -> level.setBlock(pos, state, 18));
        });
        return placed[0];
    }

    private void removeAllStationsIn(ServerLevel level) {
        // 扫一大块区域把现有 MinecartStationEntity 全部 discard — 简单粗暴但重放只发生在版本迁移。
        AABB box = new AABB(-2000, -100, -2000, 2000, 200, 2000);
        List<MinecartStationEntity> existing =
                level.getEntitiesOfClass(MinecartStationEntity.class, box, e -> true);
        for (MinecartStationEntity e : existing) {
            e.discard();
        }
    }

    // ── NBT ──

    @Override
    @Nonnull
    public CompoundTag save(@Nonnull CompoundTag tag) { net.minecraft.core.HolderLookup.Provider registries = com.stardew.craft.port.PortRegistries.lookup();
        tag.putInt("PlacedVersion", placedVersion);
        return tag;
    }

    private static MinecartStationManager load(CompoundTag tag, HolderLookup.Provider provider) {
        MinecartStationManager m = new MinecartStationManager();
        m.placedVersion = tag.getInt("PlacedVersion");
        return m;
    }

    public static com.stardew.craft.port.PortSavedData.Factory<MinecartStationManager> factory() {
        return new com.stardew.craft.port.PortSavedData.Factory<>(MinecartStationManager::new, MinecartStationManager::load);
    }
}
