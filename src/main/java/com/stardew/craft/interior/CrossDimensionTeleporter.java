package com.stardew.craft.interior;

import com.stardew.craft.server.ServerScopedState;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.network.payload.NpcVisibilityPayload;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.network.ObjectDialogueService;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.player.PlayerStardewData;
import com.stardew.craft.warp.ModTeleport;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 跨维度传送工具：处理 Overworld ↔ Stardew Valley 巫师塔枢纽传送。
 * <p>
 * <b>Contract:</b> Mod code must teleport players via {@link com.stardew.craft.warp.ModTeleport},
 * not raw {@link ServerPlayer#teleportTo(ServerLevel, double, double, double, float, float)}.
 * Direct calls bypass the {@link #markSkipAutoTeleport} flag and will be redirected
 * to the farm spawn / current mine floor entrance by {@code DimensionEventHandler}
 * (which treats unmarked dim changes as vanilla sources — {@code /tp}, {@code /execute in},
 * respawn, etc.).
 */
@SuppressWarnings({"null", "unused"})
public final class CrossDimensionTeleporter {

    private static final String PLAYER_LAST_PORTAL_TICK = "stardewcraft_last_portal_tick";
    private static final long PORTAL_COOLDOWN_TICKS = 8L;

    /**
     * 跳过 DimensionEventHandler 自动传送的玩家集合。
     * 当 CrossDimensionTeleporter 主动传送玩家到星露谷维度时，
     * DimensionEventHandler 不应再覆盖传送目标。
     */
    private static final Set<UUID> SKIP_AUTO_TELEPORT = ServerScopedState.track("CrossDimensionTeleporter.SKIP_AUTO_TELEPORT", ConcurrentHashMap.newKeySet());

    // 巫师塔内部坐标（与 InteriorSubspaceManager 一致）
    private static final BlockPos WIZARD_TOWER_ORIGIN = BlockPos.ZERO;
    private static final BlockPos WIZARD_TOWER_INDOOR_SPAWN_OFFSET = new BlockPos(-178, 34, 63);

    // 星露谷维度的巫师塔室外坐标
    private static final BlockPos STARDEW_WIZARD_OUTDOOR_POS = new BlockPos(-179, 69, 51);

    private CrossDimensionTeleporter() {}

    /**
     * 供 DimensionEventHandler 调用：如果该玩家正在被 CrossDimensionTeleporter
     * 传送，则消耗标记并返回 true，表示不应覆盖传送目标。
     */
    public static boolean consumeSkipAutoTeleport(UUID uuid) {
        return SKIP_AUTO_TELEPORT.remove(uuid);
    }

    /** 外部调用：标记该玩家下次进入星露谷维度时跳过自动传送 */
    public static void markSkipAutoTeleport(UUID uuid) {
        SKIP_AUTO_TELEPORT.add(uuid);
    }

    /**
     * 记录玩家在主世界的位置，供返回时使用。
     */
    public static void overworldToWizardInterior(ServerPlayer player) {
        if (checkCooldown(player)) return;

        // 记录来源信息
        PlayerStardewData data = PlayerDataManager.getPlayerData(player);
        data.setOverworldReturnPos(player.blockPosition());
        data.setWizardSourceDimension(player.level().dimension());

        // 获取星露谷维度
        ServerLevel stardewLevel = player.server.getLevel(ModDimensions.STARDEW_VALLEY);
        if (stardewLevel == null) {
            StardewCraft.LOGGER.error("[WIZARD] Stardew Valley dimension not found!");
            return;
        }

        // 确保巫师塔内部已加载
        InteriorSubspaceManager.ensureLoaded(stardewLevel, "wizard_overworld_portal");

        BlockPos spawnAbs = WIZARD_TOWER_ORIGIN.offset(WIZARD_TOWER_INDOOR_SPAWN_OFFSET);

        // 传送前清理
        player.closeContainer();
        player.stopUsingItem();

        // 跨维度传送到巫师塔内部 — ModTeleport 自动跳过维度拦截
        ModTeleport.to(player, stardewLevel,
            spawnAbs.getX() + 0.5, spawnAbs.getY(), spawnAbs.getZ() + 0.5,
            180.0F, 0.0F);

        // 设置室内标志 + 夜视
        applyInteriorEnter(player);
        markCooldown(player);

        // 强制触发 NPC 系统初始化，确保巫师立刻出现
        com.stardew.craft.npc.NpcSystem.forceTickNow(stardewLevel);
        // A previous wizard cutscene may have been interrupted while its client-only
        // hide flag was active. Entering the tower is an authoritative recovery point:
        // reveal the real wizard before any new intro cutscene decides to hide it again.
        PacketDistributor.sendToPlayer(player, new NpcVisibilityPayload("wizard", false));

        StardewCraft.LOGGER.info("[WIZARD] {} teleported from overworld to wizard tower interior", player.getName().getString());
    }

    /**
     * 从巫师塔内部回到主世界。
     * 读取之前记录的主世界坐标。
     */
    public static void wizardInteriorToOverworld(ServerPlayer player) {
        if (checkCooldown(player)) return;

        PlayerStardewData data = PlayerDataManager.getPlayerData(player);
        BlockPos returnPos = data.getOverworldReturnPos();

        ServerLevel overworld = player.server.getLevel(Level.OVERWORLD);
        if (overworld == null) {
            StardewCraft.LOGGER.error("[WIZARD] Overworld dimension not found!");
            return;
        }

        if (returnPos == null) {
            StardewCraft.LOGGER.warn("[WIZARD] No overworld return pos recorded; canceling return teleport");
            return;
        }

        // 传送前清理
        player.closeContainer();
        player.stopUsingItem();

        ModTeleport.to(player, overworld,
            returnPos.getX() + 0.5, returnPos.getY(), returnPos.getZ() + 0.5,
            player.getYRot(), player.getXRot());

        // 清除室内标志
        applyInteriorExit(player);
        markCooldown(player);

        // 清理来源数据
        data.setWizardSourceDimension(null);

        StardewCraft.LOGGER.info("[WIZARD] {} teleported from wizard tower interior back to overworld at {}", player.getName().getString(), returnPos);
    }

    /**
     * 从巫师塔内部前往星露谷室外。
     * 玩家必须已有农场实例。
     */
    public static void wizardInteriorToStardewOutdoor(ServerPlayer player) {
        wizardInteriorToStardewOutdoor(player, false, false);
    }

    public static void wizardInteriorToStardewOutdoor(ServerPlayer player, boolean giveStarterItemsInInventory) {
        wizardInteriorToStardewOutdoor(player, giveStarterItemsInInventory, false);
    }

    /** Completion warp for a newly generated farm; manual portal cooldown must not suppress it. */
    public static void wizardInteriorToStardewOutdoorAfterFarmInitialization(ServerPlayer player) {
        wizardInteriorToStardewOutdoor(player, false, true);
    }

    private static void wizardInteriorToStardewOutdoor(ServerPlayer player,
                                                       boolean giveStarterItemsInInventory,
                                                       boolean ignoreCooldown) {
        if (!ignoreCooldown && checkCooldown(player)) return;

        ServerLevel stardewLevel = player.server.getLevel(ModDimensions.STARDEW_VALLEY);
        if (stardewLevel == null) {
            StardewCraft.LOGGER.error("[WIZARD] Stardew Valley dimension not found!");
            return;
        }

        // 传送前清理
        player.closeContainer();
        player.stopUsingItem();

        com.stardew.craft.farm.FarmInstanceRegistry registry = com.stardew.craft.farm.FarmInstanceRegistry.get();
        com.stardew.craft.farm.FarmInstance farm = registry.getFarmForPlayer(player.getUUID());
        if (farm == null) {
            ObjectDialogueService.show(player, Component.translatable("stardewcraft.farm.create_first"));
            StardewCraft.LOGGER.warn("[WIZARD] Refused Stardew outdoor teleport for {}: no personal farm",
                player.getName().getString());
            return;
        }
        if (!farm.isInitialized()
                || com.stardew.craft.farm.FarmInstanceInitializer
                        .isPreparing(farm)) {
            player.displayClientMessage(
                    Component.translatable(
                            "stardewcraft.farm.loading.subtitle"),
                    false);
            StardewCraft.LOGGER.info(
                    "[WIZARD] Delayed farm teleport for {} because farm preparation is still running",
                    player.getName().getString());
            return;
        }
        if (com.stardew.craft.farm.FarmInstanceInitializer
                .needsLightingRebuild(farm)) {
            if (!com.stardew.craft.farm.FarmInstanceInitializer
                    .tryBeginPreparation(farm)) {
                player.displayClientMessage(
                        Component.translatable(
                                "stardewcraft.farm.loading.subtitle"),
                        false);
                return;
            }
            player.displayClientMessage(
                    Component.translatable(
                            "stardewcraft.farm.loading.subtitle"),
                    false);
            final UUID playerId = player.getUUID();
            com.stardew.craft.farm.FarmInstanceInitializer
                    .prepareFarmForTeleport(stardewLevel, farm)
                    .thenAcceptAsync(ready -> {
                        ServerPlayer current = player.server
                                .getPlayerList().getPlayer(playerId);
                        if (current == null) return;
                        if (!ready) {
                            current.sendSystemMessage(
                                    Component.translatable(
                                            "stardewcraft.farm.loading.failed"));
                            return;
                        }
                        wizardInteriorToStardewOutdoor(
                                current,
                                giveStarterItemsInInventory,
                                true);
                    }, player.server);
            return;
        }

        BlockPos spawnTarget = farm.getSpawnPoint();
        StardewCraft.LOGGER.info("[WIZARD] {} teleporting to personal farm spawn at {}",
            player.getName().getString(), spawnTarget);

        ModTeleport.to(player, stardewLevel,
            spawnTarget.getX() + 0.5,
            spawnTarget.getY(),
            spawnTarget.getZ() + 0.5,
            180.0F, 0.0F);

        applyInteriorExit(player);
        markCooldown(player);

        // 首次传送到星露谷：给予新手工具六件套
        giveStarterToolsIfNeeded(player, giveStarterItemsInInventory);

        StardewCraft.LOGGER.info("[WIZARD] {} teleported from wizard tower interior to personal farm spawn", player.getName().getString());
    }

    /**
     * 智能出口：根据玩家来源维度决定传送目标。
     * - 如果来自主世界 → 回到主世界记录坐标
     * - 如果来自星露谷（或来源未知）→ 回到星露谷室外
     */
    public static void wizardInteriorSmartExit(ServerPlayer player) {
        PlayerStardewData data = PlayerDataManager.getPlayerData(player);
        ResourceKey<Level> sourceDim = data.getWizardSourceDimension();

        if (sourceDim != null && Level.OVERWORLD.equals(sourceDim)) {
            wizardInteriorToOverworld(player);
        } else {
            // 默认行为：回到星露谷室外（与现有 wizard_tower_exit 一致）
            // 不做跨维度传送，走原有 portal 系统处理
            // 这里不需要额外处理，因为原有 exit portal 仍然存在
        }
    }

    // ──── Internal helpers ────

    /**
     * 首次到达星露谷时在玩家面前放置一个装有初始物资的木箱。
     * 箱子面朝玩家，并发送 hint 提示"点击领取初始物资"。
     * 可从外部调用（如农场入口传送后）。
     */
    public static void giveStarterToolsIfNeeded(ServerPlayer player) {
        giveStarterToolsIfNeeded(player, false);
    }

    public static void giveStarterToolsIfNeeded(ServerPlayer player, boolean directToInventory) {
        PlayerStardewData data = PlayerDataManager.getPlayerData(player);
        if (data.isStarterToolsGiven()) {
            com.stardew.craft.inventory.FarmBackpack.storeOverflow(player);
            return;
        }
        boolean farmhand = com.stardew.craft.farm.FarmhandBed.isFarmhand(player);
        if (!com.stardew.craft.inventory.FarmBackpack.deliverStarter(player, createStarterTools(farmhand), directToInventory)) return;
        data.setStarterToolsGiven(true);
        if (farmhand) com.stardew.craft.farm.FarmhandBed.markReceived(data);
        sendStarterArrivalNotifications(player);
    }

    private static ItemStack[] createStarterTools(boolean farmhand) {
        java.util.List<ItemStack> starterItems = new java.util.ArrayList<>();
        starterItems.add(new ItemStack(ModItems.PICKAXE.get()));
        starterItems.add(new ItemStack(ModItems.AXE.get()));
        starterItems.add(new ItemStack(ModItems.HOE.get()));
        starterItems.add(new ItemStack(ModItems.WATERING_CAN.get()));
        starterItems.add(new ItemStack(ModItems.SCYTHE.get()));
        starterItems.add(new ItemStack(ModItems.PARSNIP_SEEDS.get(), 15));
        starterItems.add(new ItemStack(ModItems.MAILBOX.get()));
        // The host sleeps in the farmhouse; a farmhand's gift box brings the bed a cabin would have had.
        if (farmhand) starterItems.add(new ItemStack(ModItems.BED_1.get()));

        boolean isWinter = com.stardew.craft.time.StardewTimeManager.get().getCurrentSeason() == 3;
        if (isWinter) {
            starterItems.add(new ItemStack(ModItems.JUNIMO_GREENHOUSE_RUNE.get()));
        }
        return starterItems.toArray(ItemStack[]::new);
    }

    private static void sendStarterArrivalNotifications(ServerPlayer player) {
        player.server.execute(() ->
            player.server.execute(() -> {
                if (com.stardew.craft.time.StardewTimeManager.get().getCurrentSeason() == 3) {
                    sendRuneAnnouncement(player);
                }
                OrangeSisterWelcomeService.scheduleIfEligible(player);
            })
        );
    }

    /**
     * 冬季新玩家到达时的温室符文公告。
     */
    private static void sendRuneAnnouncement(ServerPlayer player) {
        ObjectDialogueService.show(player, java.util.List.of(
                Component.empty()
                        .append(Component.translatable("stardewcraft.welcome.rune.title"))
                        .append("\n\n")
                        .append(Component.translatable("stardewcraft.welcome.rune.line1")),
                Component.empty()
                        .append(Component.translatable("stardewcraft.welcome.rune.line2"))
                        .append("\n")
                        .append(Component.translatable("stardewcraft.welcome.rune.line3"))
                        .append("\n")
                        .append(Component.translatable("stardewcraft.welcome.rune.line4")),
                Component.empty()
                        .append(Component.translatable("stardewcraft.welcome.rune.line5"))
                        .append("\n")
                        .append(Component.translatable("stardewcraft.welcome.rune.line6"))
                        .append("\n")
                        .append(Component.translatable("stardewcraft.welcome.rune.line7")),
                Component.translatable("stardewcraft.welcome.rune.closing")
        ));
    }

    private static boolean checkCooldown(ServerPlayer player) {
        long now = player.serverLevel().getGameTime();
        long last = player.getPersistentData().getLong(PLAYER_LAST_PORTAL_TICK);
        return now - last < PORTAL_COOLDOWN_TICKS;
    }

    private static void markCooldown(ServerPlayer player) {
        player.getPersistentData().putLong(PLAYER_LAST_PORTAL_TICK, player.serverLevel().getGameTime());
    }

    private static void applyInteriorEnter(ServerPlayer player) {
        com.stardew.craft.event.InteriorPortalInteractionEvents.markInteriorEnter(player);
    }

    private static void applyInteriorExit(ServerPlayer player) {
        com.stardew.craft.event.InteriorPortalInteractionEvents.clearInteriorState(player);
    }
}
