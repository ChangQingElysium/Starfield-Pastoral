package com.stardew.craft.shop;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.entity.npc.CamelMerchantEntity;
import com.stardew.craft.entity.npc.DesertTraderCamel;
import com.stardew.craft.network.payload.OpenShopScreenPayload;
import com.stardew.craft.player.PlayerStardewDataAPI;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.ServerTickEvent;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;

/**
 * 维护平日商帐、窗口商人及围栏内的骆驼。
 * <ul>
 *   <li>位置固定，朝南（yaw=0），无 AI、不可移动、不可受伤、不可消失。</li>
 *   <li>每存档持久化管理，玩家靠近时确保唯一实例。</li>
 *   <li>右键交互不会触发原版交易，直接打开 ShopRegistry "DesertTrade"。</li>
 *   <li>多人服务器安全：所有逻辑均运行在服务端单线程内。</li>
 * </ul>
 */
@EventBusSubscriber(modid = StardewCraft.MODID)
@SuppressWarnings("null")
public final class CamelMerchantEvents {
    /** 实体持久化标签：用于识别本模组生成的商人实体，方便清理重复。 */
    private static final String MARKER_TAG = "stardewcraft_camel_merchant";

    /** 固定位置（沙漠骆驼商人）。 */
    public static final BlockPos POS = new BlockPos(-193, 64, -185);

    /** 朝南，yaw=0；MC 中南方向 = +Z。 */
    private static final float FACING_YAW = 0.0f;

    /** 维持频率：每 40 tick (=2 秒) 巡检一次，足够轻量。 */
    private static final int CHECK_INTERVAL_TICKS = 40;

    /** 重复实体清理 / 位置矫正的检测半径（方块）。 */
    private static final double SCAN_RADIUS = 6.0;

    /**
     * 商人区域（Desert.cs 33,20 起 13x5 格禁放、13x6 格清理）。该比例由商人精灵位置 tile(41,22) 与骆驼实体
     * 位置推断，属近似换算，而非逐格对应。
     */
    private static final int ZONE_MIN_DX = -13;
    private static final int ZONE_MAX_DX = 7;
    private static final int ZONE_MIN_DZ = -4;
    private static final int ZONE_MAX_DZ = 4;
    private static final int ZONE_CLEAN_MAX_DZ = 5;

    private static int tickCounter = 0;
    private static int lastCleanDay = Integer.MIN_VALUE;

    private CamelMerchantEvents() {}

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (++tickCounter < CHECK_INTERVAL_TICKS) return;
        tickCounter = 0;

        ServerLevel level = event.getServer().getLevel(ModDimensions.STARDEW_VALLEY);
        if (level == null) return;
        if (level.players().isEmpty()) return;
        if (com.stardew.craft.time.StardewTimePauseService.isPaused(event.getServer())) return;

        loadSpawnChunk(level);
        ensureSingleEntity(level);
        dailyZoneCleanup(level);
    }

    /** Desert.IsTravelingDesertMerchantHere：冬季 15-17 日商人不在。 */
    public static boolean isMerchantHere() {
        var time = com.stardew.craft.time.StardewTimeManager.get();
        return !(time.getCurrentSeason() == 3 && time.getCurrentDay() >= 15 && time.getCurrentDay() <= 17);
    }

    /** Desert.isTilePlaceable：商人区域禁止放置。 */
    public static boolean isMerchantZone(BlockPos pos) {
        int dx = pos.getX() - POS.getX();
        int dz = pos.getZ() - POS.getZ();
        return dx >= ZONE_MIN_DX && dx <= ZONE_MAX_DX && dz >= ZONE_MIN_DZ && dz <= ZONE_MAX_DZ;
    }

    /** Desert.DayUpdate：每天清除商人区域内遗留的掉落物。 */
    private static void dailyZoneCleanup(ServerLevel level) {
        var site = POS;
        int day = com.stardew.craft.time.StardewTimeManager.get().getAbsoluteDay();
        if (day == lastCleanDay) return;
        lastCleanDay = day;
        AABB zone = new AABB(site.getX() + ZONE_MIN_DX, site.getY() - 4, site.getZ() + ZONE_MIN_DZ,
                site.getX() + ZONE_MAX_DX + 1, site.getY() + 16, site.getZ() + ZONE_CLEAN_MAX_DZ + 1);
        for (var item : level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, zone)) {
            item.discard();
        }
    }

    private static void loadSpawnChunk(ServerLevel level) {
        int chunkX = POS.getX() >> 4;
        int chunkZ = POS.getZ() >> 4;
        level.setChunkForced(chunkX, chunkZ, true);
        level.getChunk(chunkX, chunkZ);
    }

    private static void ensureStallCamel(ServerLevel level) {
        var site = POS;
        // The tether and hooves share the exact pivot used in the reviewed camp assembly.
        double x = site.getX() + .5 - 91 / 16.0, z = site.getZ() + .5 - 3.5 / 16.0;
        var nearby = level.getEntitiesOfClass(DesertTraderCamel.class, new AABB(POS).inflate(10));
        var camel = nearby.isEmpty() ? ModEntities.DESERT_TRADER_CAMEL.get().create(level) : com.stardew.craft.port.PortJava.getFirst(nearby);
        if (camel == null) return;
        for (int i = 1; i < nearby.size(); i++) nearby.get(i).discard();
        if (nearby.isEmpty() || camel.distanceToSqr(x, site.getY(), z) > .0001 || camel.getYRot() != 90)
            camel.moveTo(x, site.getY(), z, 90, 0);
        camel.setYBodyRot(90);
        camel.setYHeadRot(90);
        if (nearby.isEmpty()) level.addFreshEntity(camel);
    }

    private static void ensureSingleEntity(ServerLevel level) {
        var site = POS;
        CamelMerchantManager mgr = CamelMerchantManager.get(level);
        DesertTraderCampSite.update(level, mgr);
        // A FULL chunk can have its block data before the saved entities have arrived.
        if (!level.isPositionEntityTicking(site) || !level.areEntitiesLoaded(new net.minecraft.world.level.ChunkPos(site).toLong())) return;
        ensureStallCamel(level);

        // 冬季 15-17 日商人不在：移除实体，不重建。
        if (!isMerchantHere()) {
            for (CamelMerchantEntity e : level.getEntitiesOfClass(
                    CamelMerchantEntity.class, new AABB(site).inflate(SCAN_RADIUS),
                    e -> e.getTags().contains(MARKER_TAG))) {
                e.discard();
            }
            mgr.clear();
            return;
        }

        // 0. 清理旧存档遗留的占位实体（任何带 MARKER_TAG 但不是 CamelMerchantEntity 的实体，
        //    例如此前用 Villager 实现时留下的村民）。
        AABB cleanupBox = new AABB(site).inflate(SCAN_RADIUS);
        List<Entity> legacy = level.getEntitiesOfClass(
                Entity.class, cleanupBox,
                e -> e.getTags().contains(MARKER_TAG) && !(e instanceof CamelMerchantEntity));
        for (Entity e : legacy) {
            e.discard();
        }

        // 1. 取出当前管理实体
        CamelMerchantEntity managed = null;
        if (mgr.getVillagerUuid() != null) {
            Entity e = level.getEntity(mgr.getVillagerUuid());
            if (e instanceof CamelMerchantEntity cm && cm.isAlive()) {
                managed = cm;
            }
        }

        // 2. 清理重复（同区域内带 MARKER_TAG 但不是 managed 的）
        AABB scanBox = new AABB(site).inflate(SCAN_RADIUS);
        List<CamelMerchantEntity> nearby = level.getEntitiesOfClass(
                CamelMerchantEntity.class, scanBox,
                e -> e.getTags().contains(MARKER_TAG));

        if (managed == null && !nearby.isEmpty()) {
            managed = nearby.get(0);
            mgr.setVillagerUuid(managed.getUUID());
        }

        for (CamelMerchantEntity e : nearby) {
            if (!e.getUUID().equals(managed.getUUID())) {
                e.discard();
            }
        }

        // 3. 不存在则重建
        if (managed == null) {
            managed = spawnNewEntity(level);
            if (managed == null) {
                return;
            }
            mgr.setVillagerUuid(managed.getUUID());
        }

        // 4. 维持状态
        forceHoldPose(managed);
    }

    private static CamelMerchantEntity spawnNewEntity(ServerLevel level) {
        var site = POS;
        CamelMerchantEntity e = ModEntities.CAMEL_MERCHANT.get().create(level);
        if (e == null) return null;

        e.moveTo(site.getX() + 0.5, site.getY(), site.getZ() + 0.5, FACING_YAW, 0.0f);
        e.setYHeadRot(FACING_YAW);
        e.setYBodyRot(FACING_YAW);

        e.setNoAi(true);
        e.setInvulnerable(true);
        e.setPersistenceRequired();
        e.setSilent(true);
        e.setCustomName(Component.translatable("entity.stardewcraft.camel_merchant"));
        e.setCustomNameVisible(false);
        e.addTag(MARKER_TAG);

        if (!level.addFreshEntity(e)) {
            return null;
        }
        return e;
    }

    public static void forceCheckNow(ServerLevel level) {
        if (level == null) {
            return;
        }
        loadSpawnChunk(level);
        ensureSingleEntity(level);
    }

    /** 每个 tick 强制把实体锁死在固定位置/朝向 + 各种状态位上，防止任何外力扰动。 */
    private static void forceHoldPose(CamelMerchantEntity e) {
        var site = POS;
        if (e.isCustomNameVisible()) e.setCustomNameVisible(false);
        if (!e.isNoAi()) e.setNoAi(true);
        if (!e.isInvulnerable()) e.setInvulnerable(true);
        if (!e.isSilent()) e.setSilent(true);
        if (!e.isPersistenceRequired()) e.setPersistenceRequired();
        if (!e.getTags().contains(MARKER_TAG)) e.addTag(MARKER_TAG);

        double dx = e.getX() - (site.getX() + 0.5);
        double dy = e.getY() - site.getY();
        double dz = e.getZ() - (site.getZ() + 0.5);
        if (dx * dx + dy * dy + dz * dz > 1.0e-4) {
            e.teleportTo(site.getX() + 0.5, site.getY(), site.getZ() + 0.5);
        }
        if (Math.abs(e.getYRot() - FACING_YAW) > 0.01f
                || Math.abs(e.getYHeadRot() - FACING_YAW) > 0.01f) {
            e.setYRot(FACING_YAW);
            e.setYHeadRot(FACING_YAW);
            e.setYBodyRot(FACING_YAW);
        }
        e.setDeltaMovement(0, 0, 0);
        e.hasImpulse = false;
    }

    // -------------------- 交互：打开沙漠骆驼商人商店 --------------------

    private static final ShopCounterFront CUSTOMERS = ShopCounterFront.southOf(POS.south(), 2, 3);

    public static boolean canTrade(ServerPlayer player) {
        return CUSTOMERS.contains(player) && isMerchantHere();
    }

    public static void openDesertTradeShop(ServerPlayer player) {
        if (!canTrade(player)) return;
        ShopRegistry.ShopDefinition shop = ShopRegistry.get("DesertTrade");
        if (shop == null) return;

        int money = PlayerStardewDataAPI.getMoney(player);
        List<ShopItemEntry> items = ShopRegistry.getFilteredItemsForPlayer("DesertTrade", shop, player);

        OpenShopScreenPayload payload = new OpenShopScreenPayload(
            "DesertTrade",
            money,
            items,
            shop.ownerNpcId(),
            shop.ownerDialogue(),
            new java.util.ArrayList<>(shop.acceptedSellTypes())
        );
        PacketDistributor.sendToPlayer(player, payload);
    }
}
