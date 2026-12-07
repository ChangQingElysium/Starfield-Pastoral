package com.stardew.craft.communitycenter.quarry;

import com.stardew.craft.blockentity.PortalTriggerBlockEntity;
import com.stardew.craft.client.ClientPlayerDataCache;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.gingerisland.WillyRepairNight;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Block;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nonnull;

/** Opens the old map partition at the timber bridge and retires legacy crossing triggers. */
@SuppressWarnings("null")
public class QuarryAccessManager extends SavedData {
    private static final String DATA_NAME = "stardew_quarry_access";
    private static final int CURRENT_VERSION = 5;

    // ── 采石场区域（与 QuarrySpawnService 保持一致） ──
    public static final int QUARRY_MIN_X = 155;
    public static final int QUARRY_MAX_X = 194;
    public static final int QUARRY_MIN_Z = -140;
    public static final int QUARRY_MAX_Z = -101;

    // Includes the east bridge landing, the minecart station, and the rim outside the spawn grid.
    private static final int ACCESS_MIN_X = 144;
    private static final int ACCESS_MAX_X = 198;
    private static final int ACCESS_MIN_Z = -146;
    private static final int ACCESS_MAX_Z = -96;
    private static final int ACCESS_MIN_Y = 64;

    static boolean insideAccessArea(BlockPos pos) {
        return pos.getX() >= ACCESS_MIN_X && pos.getX() <= ACCESS_MAX_X
                && pos.getZ() >= ACCESS_MIN_Z && pos.getZ() <= ACCESS_MAX_Z
                && pos.getY() >= ACCESS_MIN_Y;
    }

    public static boolean deniesAccess(ServerPlayer player, BlockPos pos) {
        return insideAccessArea(pos) && player.level().dimension() == ModDimensions.STARDEW_VALLEY
                && !QuarryBridge.open(player);
    }

    public static boolean blocksMovement(Entity mover, BlockPos pos) {
        if (!insideAccessArea(pos)
                || pos.getX() != ACCESS_MIN_X && pos.getX() != ACCESS_MAX_X
                && pos.getZ() != ACCESS_MIN_Z && pos.getZ() != ACCESS_MAX_Z && pos.getY() != ACCESS_MIN_Y
                || mover == null || mover.level().dimension() != ModDimensions.STARDEW_VALLEY) {
            return false;
        }
        Entity rider = mover instanceof Player ? mover : mover.getControllingPassenger();
        if (rider instanceof ServerPlayer player) return !QuarryBridge.open(player);
        return rider instanceof Player player && player.isLocalPlayer()
                && !ClientPlayerDataCache.quarryBridgeOpen();
    }

    static void enforce(ServerPlayer player) {
        if (!deniesAccess(player, player.blockPosition())) return;
        if (player.isPassenger()) player.stopRiding();
        if (player.isFallFlying()) player.stopFallFlying();
        var westBank = WillyRepairNight.BRIDGE_WATCH;
        player.teleportTo(player.serverLevel(), westBank.getX() + .5, westBank.getY(), westBank.getZ() + .5,
                player.getYRot(), player.getXRot());
        player.setDeltaMovement(Vec3.ZERO);
        player.fallDistance = 0;
        player.hurtMarked = true;
    }

    /** 判断坐标是否在采石场矩形内（忽略 Y，整个立方柱都算采石场，保证挖深也能操作）。 */
    public static boolean isInQuarryArea(BlockPos pos) {
        int x = pos.getX();
        int z = pos.getZ();
        return x >= QUARRY_MIN_X && x <= QUARRY_MAX_X
                && z >= QUARRY_MIN_Z && z <= QUARRY_MAX_Z;
    }

    /** 上次已应用的放置版本。0 = 从未放置。 */
    private int placedVersion = 0;

    public QuarryAccessManager() {}

    public static QuarryAccessManager get(ServerLevel level) {
        ServerLevel overworld = level.getServer().getLevel(net.minecraft.world.level.Level.OVERWORLD);
        if (overworld == null) return new QuarryAccessManager();
        return overworld.getDataStorage().computeIfAbsent(com.stardew.craft.port.PortSavedData.loader(factory()), com.stardew.craft.port.PortSavedData.constructor(factory()), DATA_NAME);
    }

    public void resetForMigration() {
        placedVersion = 0;
        setDirty();
    }

    public static boolean isLegacyTrigger(String target) {
        return "quarry_entrance".equals(target) || "quarry_exit".equals(target);
    }

    public void migrateBridge(ServerLevel level) {
        if (placedVersion >= CURRENT_VERSION || !ModDimensions.STARDEW_VALLEY.equals(level.dimension())) return;
        level.getChunkAt(new BlockPos(138, 80, -117));

        // Clear only the old partition inside the bridge's width. Leave the lower map boundary in place.
        for (BlockPos pos : BlockPos.betweenClosed(138, 67, -119, 138, 85, -115)) {
            if (level.getBlockState(pos).is(Blocks.BARRIER)) level.removeBlock(pos, false);
        }
        for (int x : new int[]{137, 139}) {
            for (BlockPos pos : BlockPos.betweenClosed(x, 81, -119, x, 83, -115)) {
                if (level.getBlockEntity(pos) instanceof PortalTriggerBlockEntity trigger
                        && isLegacyTrigger(trigger.getTargetId())) {
                    level.setBlock(pos, trigger.replacedState(), Block.UPDATE_ALL);
                }
            }
        }
        placedVersion = CURRENT_VERSION;
        setDirty();
    }

    // ── NBT ──

    @Override
    @Nonnull
    public CompoundTag save(@Nonnull CompoundTag tag) { net.minecraft.core.HolderLookup.Provider registries = com.stardew.craft.port.PortRegistries.lookup();
        tag.putInt("PlacedVersion", placedVersion);
        return tag;
    }

    private static QuarryAccessManager load(CompoundTag tag, HolderLookup.Provider provider) {
        QuarryAccessManager manager = new QuarryAccessManager();
        if (tag.contains("PlacedVersion")) {
            manager.placedVersion = tag.getInt("PlacedVersion");
        } else if (tag.contains("Placed")) {
            // 旧存档兼容：老 Placed=true 视为版本 1（即当前实现的首个版本）
            manager.placedVersion = tag.getBoolean("Placed") ? 1 : 0;
        }
        return manager;
    }

    public static com.stardew.craft.port.PortSavedData.Factory<QuarryAccessManager> factory() {
        return new com.stardew.craft.port.PortSavedData.Factory<>(QuarryAccessManager::new, QuarryAccessManager::load);
    }
}
