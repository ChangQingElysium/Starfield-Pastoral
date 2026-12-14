package com.stardew.craft.blockentity;

import com.stardew.craft.model.AnimatedModel;
import com.stardew.craft.model.ModelAnimation;
import com.stardew.craft.block.utility.GarbageCanLootTable;
import com.stardew.craft.block.utility.TrashBinBlock;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.festival.desert.DesertFestivalMap;
import com.stardew.craft.festival.desert.DesertFestivalService;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.npc.runtime.TrashCanNpcReactionService;
import com.stardew.craft.player.PlayerDataEventHandler;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.player.PlayerStardewData;
import com.stardew.craft.sound.ModSounds;
import com.stardew.craft.time.StardewTimeManager;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * 垃圾桶方块实体 — 对齐原版 CheckGarbage / TryGetGarbageItem 逻辑。
 * <p>
 * 每日每桶限翻一次，掉落物通过 {@link GarbageCanLootTable} 计算。
 */
@SuppressWarnings("null")
public class TrashBinBlockEntity extends net.minecraft.world.level.block.entity.BlockEntity implements AnimatedModel {

    /** 上次被翻的绝对天数，-1 表示从未被翻过 */
    private int lastCheckedDay = -1;

    /** 盖子保持打开的倒计时（tick） */
    private int openTicks;

    /** 动画状态追踪 */

    public TrashBinBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.TRASH_BIN.get(), pos, state);
    }

    // ==================== 核心逻辑 ====================

    /**
     * 玩家右键翻垃圾桶。
     */
    public void checkGarbage(ServerPlayer player) {
        if (level == null || level.isClientSide) return;

        int today = getAbsoluteDay();
        if (lastCheckedDay == today) {
            // 今天已经翻过了 — 对齐原版 CheckedGarbage.Add(id) 返回 false 的行为
            return;
        }

        lastCheckedDay = today;
        openTicks = 40;
        setChanged();
        syncToClient();

        // 打开盖子动画
        setOpenState(true);

        // 播放翻垃圾桶声音
        level.playSound(null, worldPosition, ModSounds.TRASHCANLID.get(), SoundSource.BLOCKS, 0.7f, 1.0f);

        // 计算掉落
        PlayerStardewData data = PlayerDataManager.getPlayerData(player);
        double dailyLuck = data.getDailyLuck();
        int trashCansChecked = data.getTrashCansChecked();
        long daySeed = stableDaySeed(((ServerLevel) level).getSeed(), today);

        String namedCanId = level.dimension() == ModDimensions.STARDEW_VALLEY
                ? GarbageCanLootTable.namedCanId(worldPosition)
                : null;
        String canId = namedCanId != null
                ? namedCanId
                : worldPosition.getX() + "_" + worldPosition.getY() + "_" + worldPosition.getZ();
        GarbageCanLootTable.Result result = desertFestivalGarbageResult()
            ? new GarbageCanLootTable.Result(new ItemStack(ModItems.CALICO_EGG.get(), 5 + level.random.nextInt(4)), false, false)
            : GarbageCanLootTable.tryGetItem(canId, dailyLuck, trashCansChecked, daySeed, player);

        // 递增统计
        data.incrementTrashCansChecked();
        PlayerDataEventHandler.syncPlayerData(player, data);

        TrashCanNpcReactionService.reactToSearch(player, worldPosition);

        // 掉落物品
        if (result != null && !result.item().isEmpty()) {
            // Mega 音效
            if (result.isDoubleMegaSuccess()) {
                level.playSound(null, worldPosition, ModSounds.EXPLOSION.get(), SoundSource.BLOCKS, 0.5f, 1.0f);
            } else if (result.isMegaSuccess()) {
                level.playSound(null, worldPosition, ModSounds.CRIT.get(), SoundSource.BLOCKS, 0.5f, 1.0f);
            }

            // SDV AddToInventoryDirectly (Garbage Hat): straight into the inventory when it fits.
            if (result.addToInventoryDirectly()) {
                ItemStack direct = result.item().copy();
                if (player.getInventory().add(direct) && direct.isEmpty()) {
                    return;
                }
            }

            // 在垃圾桶上方生成物品实体
            double x = worldPosition.getX() + 0.5;
            double y = worldPosition.getY() + 1.2;
            double z = worldPosition.getZ() + 0.5;
            net.minecraft.world.entity.item.ItemEntity itemEntity =
                    new net.minecraft.world.entity.item.ItemEntity(level, x, y, z, result.item().copy());
            itemEntity.setDeltaMovement(0, 0.25, 0);
            itemEntity.setPickUpDelay(10);
            level.addFreshEntity(itemEntity);
        }
    }

    private boolean desertFestivalGarbageResult() {
        return level != null && level.dimension() == ModDimensions.STARDEW_VALLEY
                && DesertFestivalService.isFestivalOpen() && worldPosition.equals(DesertFestivalMap.tile(33, 8));
    }

    // ==================== Tick ====================

    public static void serverTick(Level level, BlockPos pos, BlockState state, TrashBinBlockEntity be) {
        if (be.openTicks > 0) {
            be.openTicks--;
        }
        if (be.openTicks == 0 && state.getValue(TrashBinBlock.OPEN)) {
            be.setOpenState(false);
            be.setChanged();
        }
    }

    // ==================== 状态管理 ====================

    private void setOpenState(boolean open) {
        if (level == null || level.isClientSide) return;
        BlockState state = getBlockState();
        if (!state.hasProperty(TrashBinBlock.OPEN)) return;
        if (state.getValue(TrashBinBlock.OPEN) == open) return;
        level.setBlock(worldPosition, state.setValue(TrashBinBlock.OPEN, open), 3);
    }

    private void syncToClient() {
        if (level == null || level.isClientSide) return;
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 11);
        if (level instanceof ServerLevel serverLevel) {
            serverLevel.getChunkSource().blockChanged(worldPosition);
        }
    }

    // ==================== 时间工具 ====================

    private static int getAbsoluteDay() {
        StardewTimeManager tm = StardewTimeManager.get();
        return (tm.getCurrentYear() - 1) * 112 + tm.getCurrentSeason() * 28 + tm.getCurrentDay();
    }

    private static long stableDaySeed(long saveSeed, int daysPlayed) {
        // SDV Utility.CreateDaySaveRandom: days played + save ID / 2 + call-specific salt.
        return daysPlayed + saveSeed / 2L;
    }

    // ==================== NBT ====================

    @Override
    protected void saveAdditional(CompoundTag tag) { net.minecraft.core.HolderLookup.Provider registries = com.stardew.craft.port.PortRegistries.lookup();
        super.saveAdditional(tag);
        tag.putInt("LastCheckedDay", lastCheckedDay);
        if (openTicks > 0) tag.putInt("OpenTicks", openTicks);
    }

    @Override
    public void load(CompoundTag tag) { net.minecraft.core.HolderLookup.Provider registries = com.stardew.craft.port.PortRegistries.lookup();
        super.load(tag);
        openTicks = com.stardew.craft.port.PortJava.clamp(tag.getInt("OpenTicks"), 0, 40);
        lastCheckedDay = tag.contains("LastCheckedDay") ? tag.getInt("LastCheckedDay") : -1;
    }

    @Override
    public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public CompoundTag getUpdateTag() { net.minecraft.core.HolderLookup.Provider registries = com.stardew.craft.port.PortRegistries.lookup();
        CompoundTag tag = super.getUpdateTag();
        saveAdditional(tag);
        return tag;
    }

    // ==================== Native model animation ====================

    @Override
    public ModelAnimation modelAnimation(boolean moving, float partialTick) {
        return getBlockState().getValue(TrashBinBlock.OPEN) ? ModelAnimation.hold("animation") : null;
    }

    @Override public int modelTransitionTicks() { return 0; }

    @SuppressWarnings("null")
    public AABB getRenderBoundingBox() {
        return new AABB(worldPosition).inflate(1.0);
    }
}
