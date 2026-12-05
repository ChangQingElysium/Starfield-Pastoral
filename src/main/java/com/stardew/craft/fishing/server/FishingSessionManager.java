package com.stardew.craft.fishing.server;

import com.stardew.craft.festival.nightmarket.NightMarketSubmarineService;
import com.stardew.craft.gingerisland.StardropPool;
import com.stardew.craft.gingerisland.IslandFishingWalnuts;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.Config;
import com.stardew.craft.fishing.TreasureChestMenu;
import com.stardew.craft.fishpond.service.FishPondHusbandry;
import com.stardew.craft.enchantment.StardewEnchantments;
import com.stardew.craft.item.tool.FishingRodItem;
import com.stardew.craft.fishing.network.FishingCatchVisualPayload;
import com.stardew.craft.fishing.network.FishingFailVisualPayload;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.player.PlayerStardewDataAPI;
import com.stardew.craft.player.SkillType;
import com.stardew.craft.sound.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.phys.Vec3;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public final class FishingSessionManager {
	private static final Map<MinecraftServer, FishingSessionManager> BY_SERVER = new ConcurrentHashMap<>();

	public static FishingSessionManager get(MinecraftServer server) {
		return BY_SERVER.computeIfAbsent(server, FishingSessionManager::new);
	}

	public static void tickAllServers() {
		for (FishingSessionManager mgr : BY_SERVER.values()) {
			mgr.tick();
		}
	}

	public static void tickServer(MinecraftServer server) {
		FishingSessionManager manager = BY_SERVER.get(server);
		if (manager != null) manager.tick();
	}

	private final Map<UUID, FishingSession> sessionsByPlayer = new HashMap<>();
	private final Map<UUID, RodUse> usesByPlayer = new HashMap<>();
    private final Map<UUID, PendingLaunch> pendingLaunches = new HashMap<>();
    private record PendingLaunch(FishingHook hook, long at, float yaw, float pitch) {}

	private record RodUse(UUID id, int slot, ItemStack rod, ServerLevel level) {
		boolean matches(ServerPlayer player) {
			return player.isAlive() && !player.isSpectator() && player.serverLevel() == level
					&& player.getInventory().selected == slot && player.getMainHandItem() == rod
					&& !rod.isEmpty() && player.getOffhandItem().isEmpty();
		}
	}

	public UUID useId(ServerPlayer player) {
		RodUse use = usesByPlayer.get(player.getUUID());
		return use == null ? new UUID(0, 0) : use.id();
	}

	public boolean hasValidUse(ServerPlayer player) {
		RodUse use = usesByPlayer.get(player.getUUID());
		return use != null && use.matches(player);
	}

	public void prepareUse(ServerPlayer player, UUID id) {
		if (!isHoldingStardewFishingRod(player) || getState(player) != null || player.isUsingItem()) {
			PacketDistributor.sendToPlayer(player, new com.stardew.craft.fishing.network.FishingUsePayload(id, false));
			return;
		}
		cancel(player);
		usesByPlayer.put(player.getUUID(), new RodUse(id, player.getInventory().selected, player.getMainHandItem(), player.serverLevel()));
		FishingPresentationEvents.phase(player, id, com.stardew.craft.fishing.FishingPresentationPhase.CHARGE, -1);
	}

	public void cancelIfInvalid(ServerPlayer player) {
		if (usesByPlayer.containsKey(player.getUUID()) && !hasValidUse(player)) cancel(player);
	}

	private final Map<UUID, PendingTreasureChest> pendingTreasureByPlayer = new HashMap<>();
	private final com.stardew.craft.fishing.data.TreasureLootManager lootManager = createLootManager();
	private final MinecraftServer server;

	private record PendingTreasureChest(long chestId, List<ItemStack> loot, boolean golden) {
	}

	private FishingSessionManager(MinecraftServer server) {
		this.server = Objects.requireNonNull(server, "server");
	}

	public boolean start(ServerPlayer player, float castPower01) {
		if (festivalBlocksFishing(player) || railroadWinterBlocksFishing(player)
                || (NightMarketSubmarineService.inOpenCabin(player) && !NightMarketSubmarineService.fishingAllowed(player.serverLevel()))) {
			return false;
		}
		if (!com.stardew.craft.festival.fair.FairFishingGameService.canStartFishingCast(player)) {
			return false;
		}
		if (!com.stardew.craft.festival.FestivalOfIceService.canStartFishingCast(player)) {
			return false;
		}
		if (!isHoldingStardewFishingRod(player) || !hasValidUse(player)) {
			return false;
		}

		UUID playerId = player.getUUID();
		FishingSession existing = sessionsByPlayer.get(playerId);
		if (existing != null && existing.state() != FishingSession.State.DONE) {
			return false;
		}

		// Stardew Valley timing (StardewValley.Tools.FishingRod.calculateTimeUntilFishingBite)
		ItemStack rod = getRodFromPlayer(player);
		int fishingLevel = StardewEnchantments.effectiveFishingLevel(player, rod);
		RandomSource random = player.getRandom();
		final int minFishingBiteTimeMs = 600;
		final int maxFishingBiteTimeMs = 30000;
		int ticksUntilBite;

		if (rod != null && rod.getItem() instanceof com.stardew.craft.item.tool.FishingRodItem fishingRodItem) {
			// Spinner & Dressed Spinner: reduce the MAX bite time by 5s/10s each (stackable).
			int reductionTimeMs = 0;
			reductionTimeMs += com.stardew.craft.item.tool.FishingRodItem.countTackle(rod, "stardewcraft:dressed_spinner") * 10000;
			reductionTimeMs += com.stardew.craft.item.tool.FishingRodItem.countTackle(rod, "stardewcraft:spinner") * 5000;

			int maxExclusiveMs = Math.max(minFishingBiteTimeMs, maxFishingBiteTimeMs - 250 * fishingLevel - reductionTimeMs);
			int timeMs;
			if (maxExclusiveMs <= minFishingBiteTimeMs) {
				timeMs = minFishingBiteTimeMs;
			} else {
				timeMs = minFishingBiteTimeMs + random.nextInt(maxExclusiveMs - minFishingBiteTimeMs);
			}

			// SV: first cast is faster (we don't model nibble loops, so treat casts as "first").
			timeMs = (int) (timeMs * 0.75f);

			// SV: any bait halves the bite time, with additional multipliers for specific baits.
			ItemStack baitStack = fishingRodItem.getAttachmentsForTooltip(rod).bait();
			if (!baitStack.isEmpty()) {
				timeMs = (int) (timeMs * 0.5f);
				if (com.stardew.craft.item.tool.FishingRodItem.hasBait(rod, "stardewcraft:wild_bait")
						|| com.stardew.craft.item.tool.FishingRodItem.hasBait(rod, "stardewcraft:challenge_bait")) {
					timeMs = (int) (timeMs * 0.75f);
				} else if (com.stardew.craft.item.tool.FishingRodItem.hasBait(rod, "stardewcraft:deluxe_bait")) {
					timeMs = (int) (timeMs * 0.66f);
				}
			}

			timeMs = Math.max(500, timeMs);
			ticksUntilBite = Math.max(10, (int) Math.ceil(timeMs / 50.0));
		} else {
			// Fallback: if something goes wrong, keep a sane default.
			ticksUntilBite = 20 * 2;
		}

		// Placeholder pos/depth; the session will update them once the hook actually lands in water.
		FishingSession session = new FishingSession(useId(player), player.blockPosition(), 1, ticksUntilBite);
		session.setCastFromDryLand(FishingWaterDepthService.isDryLandCastOrigin(player));

		// Keep vanilla hook physics; the native rig owns rendering and releases it at the cast keyframe.
		FishingHook hook = spawnVanillaHook(player, castPower01);
		if (hook != null) {
			session.setHookEntityId(hook.getId());
            pendingLaunches.put(playerId, new PendingLaunch(hook, player.level().getGameTime()+7, player.getYRot(), player.getXRot()));
		}

		sessionsByPlayer.put(playerId, session);
		FishingPresentationEvents.phase(player, session.id(), com.stardew.craft.fishing.FishingPresentationPhase.CAST, -1);
		com.stardew.craft.player.PlayerDataManager.getPlayerData(player)
				.incrementStat("timesFished", 1);
		return true;
	}

	private static ItemStack getRodFromPlayer(ServerPlayer player) {
		ItemStack main = player.getMainHandItem();
		if (com.stardew.craft.festival.fair.FairFishingGameService.isFishingGameActive(player)) {
			if (com.stardew.craft.festival.fair.FairFishingGameService.isUsableFishingGameRod(player, main)) {
				return main;
			}
			return ItemStack.EMPTY;
		}
		if (com.stardew.craft.festival.FestivalOfIceService.isFishingContestActive(player)) {
			return com.stardew.craft.festival.FestivalOfIceService.isUsableFishingContestRod(player, main) ? main : ItemStack.EMPTY;
		}
		return FishingRodItem.findRod(player);
	}

	@SuppressWarnings("null")
	public boolean tryStartMinigame(ServerPlayer player) {
		if (festivalBlocksFishing(player)) {
			cancel(player);
			return false;
		}
		FishingSession session = sessionsByPlayer.get(player.getUUID());
		if (session == null) {
			return false;
		}
		if (session.state() != FishingSession.State.BITE_READY) {
			return false;
		}
		if (!isHoldingStardewFishingRod(player) || !hasValidUse(player)) {
			return false;
		}
		if (!isHookAlive(player.serverLevel(), session)) {
			return false;
		}

		// Resolve the shared quota on the server at the accepted reel, so two bites can compete for the fifth.
		var walnut = StardropPool.Catch.EMPTY;
		boolean pool = session.stardropPoolBite();
		if (!com.stardew.craft.festival.ActiveFestivalHandlers.isParticipant(player)) {
			walnut = pool ? StardropPool.reel(player, session.bobberPos()) : IslandFishingWalnuts.reel(player, session.bobberPos());
		}
		if (walnut == StardropPool.Catch.DROPPED || pool && walnut == StardropPool.Catch.EMPTY) {
			retrieve(player);
			return true;
		}
		if (session.skipMinigame() || walnut == StardropPool.Catch.CAUGHT) {
			finishInstantCatch(player, session, walnut == StardropPool.Catch.CAUGHT);
			return true;
		}
		if (!Config.ENABLE_FISHING_MINIGAME.get()) {
			session.startMinigame(-1);
			// The server already rolled treasure at bite time; skipping the UI also collects that chest.
			handleResult(player, session.id(), true, 1.0f, session.hasTreasure(), 1, true, session.caughtFishSize());
			return true;
		}

		// Play the "hooked" animation first, then open the minigame.
		// Match FishingCatchVisuals HOOKED popup duration (450ms) => 9 ticks.
		final int hookedAnimTicks = 9;
		session.startHookedAnim(hookedAnimTicks);
		FishingPresentationEvents.phase(player, session.id(), com.stardew.craft.fishing.FishingPresentationPhase.HOOK, session.hookEntityId());
		PacketDistributor.sendToPlayer(player, new com.stardew.craft.fishing.network.FishingHookedAnimPayload(session.id(), hookedAnimTicks));
		player.serverLevel().playSound(null, player.blockPosition(), ModSounds.FISH_HIT.get(), net.minecraft.sounds.SoundSource.PLAYERS, 1.0f, 1.0f);
		return true;
	}

	@SuppressWarnings("null")
	public boolean tryPullFishPondCatch(ServerPlayer player) {
		if (festivalBlocksFishing(player)) {
			cancel(player);
			return false;
		}
		FishingSession session = sessionsByPlayer.get(player.getUUID());
		if (session == null || session.state() != FishingSession.State.WAITING_BITE) {
			return false;
		}
		if (!hasValidUse(player) || !isHookAlive(player.serverLevel(), session)) {
			return false;
		}

		ItemStack fish = FishPondHusbandry.pullFishForFishingRod(player.serverLevel(), session.bobberPos());
		if (fish.isEmpty()) {
			return false;
		}

		giveOrDrop(player, fish);

		player.playNotifySound(ModSounds.PULL_ITEM_FROM_WATER.get(), net.minecraft.sounds.SoundSource.PLAYERS, 1.0f, 1.0f);
		player.playNotifySound(ModSounds.DWOP.get(), net.minecraft.sounds.SoundSource.PLAYERS, 1.0f, 1.0f);

		PacketDistributor.sendToPlayer(player, catchVisual(player, session, fish, true));

		cleanupHook(player.serverLevel(), session);
		session.finish();
		sessionsByPlayer.remove(player.getUUID());
		clearAllRodCastFlags(player);
		return true;
	}

	@SuppressWarnings({ "null", "unused" })
	private boolean startMinigameNow(ServerPlayer player, FishingSession session) {
		// 进入小游戏（原版没有倒计时；这里用 -1 表示不超时）。
		session.startMinigame(-1);
		
		// 计算渔具效果（星露谷原版逻辑）
		ItemStack rod = getRodFromPlayer(player);
		int barSizeBonus = 0;  // 浮标大小加成（像素）
		float escapeLossPerTick = 0.003f;
		int barbedHookCount = 0;
		int leadBobberCount = 0;
		int corkBobberCount = 0;
		int treasureHunterCount = 0;
		boolean hasSonarBobber = false;
		String sonarFishItemId = "";
		
		if (rod != null && rod.getItem() instanceof FishingRodItem rodItem) {
			// Cork Bobber: 每个+24像素（可叠加）
			corkBobberCount = FishingRodItem.countTackle(rod, "stardewcraft:cork_bobber");
			barSizeBonus += corkBobberCount * 24;

			// Deluxe Bait: +12像素（原版 BobberBar 构造直接加）
			if (FishingRodItem.hasBait(rod, "stardewcraft:deluxe_bait")) {
				barSizeBonus += 12;
			}

			// Trap Bobber (SV): reduction starts at 0.003 and decreases by 0.001, then halves each extra.
			// Clamp minimum to 0.001.
			int trapBobberCount = FishingRodItem.countTackle(rod, "stardewcraft:trap_bobber");
			float reduction = 0.003f;
			float amount = 0.001f;
			for (int i = 0; i < trapBobberCount; i++) {
				reduction -= amount;
				amount /= 2f;
				if (reduction < 0.001f) {
					reduction = 0.001f;
					break;
				}
			}
			escapeLossPerTick = reduction;

			// Barbed Hook & Lead Bobber counts (client-side physics)
			barbedHookCount = FishingRodItem.countTackle(rod, "stardewcraft:barbed_hook");
			leadBobberCount = FishingRodItem.countTackle(rod, "stardewcraft:lead_bobber");
			treasureHunterCount = FishingRodItem.countTackle(rod, "stardewcraft:treasure_hunter");

			// Sonar Bobber: shows hooked fish before it's caught
			hasSonarBobber = FishingRodItem.hasTackle(rod, "stardewcraft:sonar_bobber");
			if (hasSonarBobber) {
				ItemStack planned = session.plannedCatch();
				if (planned != null && !planned.isEmpty()) {
					sonarFishItemId = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(planned.getItem()).toString();
				}
			}
		}
		if (rod != null && rod.getItem() instanceof FishingRodItem rodItem
				&& rodItem.getTier() == FishingRodItem.RodTier.TRAINING_ROD) {
			int fishingLevel = StardewEnchantments.effectiveFishingLevel(player, rod);
			if (fishingLevel < 5) {
				barSizeBonus += 40 - fishingLevel * 8;
			}
			escapeLossPerTick = 0.002f;
		}

		int minigameDifficulty = session.difficulty();
		float minigameEscapeLossPerTick = escapeLossPerTick;
		if (PlayerStardewDataAPI.consumeBlessingOfWatersUse(player)) {
			if (minigameDifficulty > 20) {
				minigameDifficulty = session.isPlannedCatchLegendaryFish()
						? Math.round(minigameDifficulty * 0.75f)
						: Math.round(minigameDifficulty / 2.0f);
			}
			minigameEscapeLossPerTick *= 0.5f;
		}
		boolean firstCatch = PlayerStardewDataAPI.getData(player).getDistinctFishCaughtCount() == 0;
		float initialCatchProgress = firstCatch ? 0.1f : 0.3f;
		if (firstCatch && minigameDifficulty < 50) {
			minigameDifficulty = 50;
		}
		session.setMinigameDifficulty(minigameDifficulty);
		boolean loseProgressOutsideBar = !firstCatch
				|| com.stardew.craft.festival.fair.FairFishingGameService.isFishingGameActive(player)
				|| com.stardew.craft.festival.FestivalOfIceService.isFishingContestActive(player);

		FishingPresentationEvents.phase(player, session.id(), com.stardew.craft.fishing.FishingPresentationPhase.MINIGAME, session.hookEntityId());
		PacketDistributor.sendToPlayer(player, new com.stardew.craft.fishing.network.StartMinigamePayload(
				session.id(),
				minigameDifficulty,
				session.motionTypeId(),
				session.isPlannedCatchLegendaryFish(),
				session.ticksUntilTimeout(),
				session.hasTreasure(),
				session.isGoldenTreasure(),
				hasSonarBobber,
				sonarFishItemId,
				barSizeBonus,
				minigameEscapeLossPerTick,
				barbedHookCount,
				leadBobberCount,
				treasureHunterCount,
				session.minFishSize(),
				session.maxFishSize(),
				session.caughtFishSize(),
				initialCatchProgress,
				loseProgressOutsideBar
		));
		return true;
	}

	@SuppressWarnings("null")
	private void finishInstantCatch(ServerPlayer player, FishingSession session, boolean islandWalnut) {
		// Mirror the "caught" branch but without minigame, treasure, or tackle durability consumption.
		ItemStack rod = getRodFromPlayer(player);
		boolean fairFishingGame = com.stardew.craft.festival.fair.FairFishingGameService.isFishingGameActive(player);
		boolean iceFishingContest = com.stardew.craft.festival.FestivalOfIceService.isFishingContestActive(player);
		boolean festivalFishingGame = fairFishingGame || iceFishingContest;
		ItemStack caughtStack = islandWalnut ? new ItemStack(com.stardew.craft.item.ModItems.GOLDEN_WALNUT.get())
				: session.plannedCatch();
		if (caughtStack == null || caughtStack.isEmpty()) {
			caughtStack = new ItemStack(com.stardew.craft.item.ModItems.TRASH.get());
		}

		if (!festivalFishingGame && !islandWalnut) {
			if (caughtStack.getItem() instanceof com.stardew.craft.gingerisland.CalderaPaintingItem painting) {
				painting.receiveFromLake(player, caughtStack);
			} else {
				com.stardew.craft.fishing.FishingPaintings.received(player, caughtStack);
				giveOrDrop(player, caughtStack);
			}
		}

		player.playNotifySound(ModSounds.PULL_ITEM_FROM_WATER.get(), net.minecraft.sounds.SoundSource.PLAYERS, 1.0f, 1.0f);
		player.playNotifySound(ModSounds.DWOP.get(), net.minecraft.sounds.SoundSource.PLAYERS, 1.0f, 1.0f);

		PacketDistributor.sendToPlayer(player, catchVisual(player, session, caughtStack, false));

		if (fairFishingGame) {
			com.stardew.craft.festival.fair.FairFishingGameService.onFishingCatch(player, false, 0, false);
		} else if (iceFishingContest) {
			com.stardew.craft.festival.FestivalOfIceService.onFishingCatch(player, session.bobberPos(), false);
		} else {
			spawnVanillaExperienceOrb(player, vanillaInstantCatchExperience(session.difficulty()));
			// SV: non-fish items grant 3 fishing XP.
			PlayerStardewDataAPI.addExperience(player, SkillType.FISHING, 3);
		}

		if (!festivalFishingGame) {
			// Consume bait on success, but do NOT consume tackle durability for junk/catchables.
			com.stardew.craft.item.tool.FishingRodItem.consumeBait(player, rod);
		}

		cleanupHook(player.serverLevel(), session);
		session.finish();
		sessionsByPlayer.remove(player.getUUID());
		clearAllRodCastFlags(player);
	}

	public boolean isResolvingCatch(ServerPlayer player) {
		var state = getState(player);
		return state == FishingSession.State.HOOKED_ANIM || state == FishingSession.State.MINIGAME
				|| pendingTreasureByPlayer.containsKey(player.getUUID());
	}

	public FishingSession.State getState(ServerPlayer player) {
		FishingSession session = sessionsByPlayer.get(player.getUUID());
		if (session == null) {
			return null;
		}
		if (session.state() == FishingSession.State.DONE) {
			return null;
		}
		return session.state();
	}

	/** Voluntary empty retrieval retains the use identity until the presentation ends or equipment changes. */
	public void retrieve(ServerPlayer player) {
        if (pendingLaunches.containsKey(player.getUUID())) { cancel(player); return; }
		FishingSession session = sessionsByPlayer.remove(player.getUUID());
		if (session == null) return;
		FishingPresentationEvents.phase(player, session.id(), com.stardew.craft.fishing.FishingPresentationPhase.RETRIEVE, session.hookEntityId());
		cleanupHook(player.serverLevel(), session);
		session.finish();
		clearAllRodCastFlags(player);
	}

	public boolean cancel(ServerPlayer player) {
		PendingLaunch pending = pendingLaunches.remove(player.getUUID());
        if (pending != null) pending.hook().discard();
        RodUse use = usesByPlayer.remove(player.getUUID());
		FishingSession session = sessionsByPlayer.remove(player.getUUID());
		if (session != null) {
			cleanupHook(use == null ? player.serverLevel() : use.level(), session);
			session.finish();
		}
		if (use != null || session != null) {
			FishingPresentationEvents.phase(player, use != null ? use.id() : session.id(), com.stardew.craft.fishing.FishingPresentationPhase.STOP, -1);
			if (player.getUseItem().getItem() instanceof FishingRodItem) player.stopUsingItem();
			clearAllRodCastFlags(player);
			PacketDistributor.sendToPlayer(player, new com.stardew.craft.fishing.network.FishingUsePayload(
					use != null ? use.id() : session.id(), false));
		}
		// Rewards are already earned. Interrupting the presentation delivers them without reopening a menu.
		givePendingTreasure(player);
		return use != null || session != null;
	}

	private void givePendingTreasure(ServerPlayer player) {
		PendingTreasureChest pending = pendingTreasureByPlayer.remove(player.getUUID());
		if (pending != null) for (ItemStack stack : pending.loot()) giveOrDrop(player, stack);
	}

	private static void giveOrDrop(ServerPlayer player, ItemStack stack) {
		ItemStack remainder = stack.copy();
		player.getInventory().add(remainder);
		// Direct inventory insertion does not emit ItemEntityPickupEvent. Like SDV's
		// onItemCollected, only count the items actually received; overflow counts on pickup.
		int received = stack.getCount() - remainder.getCount();
		if (received > 0) {
			com.stardew.craft.specialorder.SpecialOrderManager.recordItemReceived(player, stack, received);
		}
		if (!remainder.isEmpty()) player.drop(remainder, false);
	}

	@SuppressWarnings("null")
	public void openPendingTreasureChest(ServerPlayer player, long chestId) {
		if (!hasValidUse(player)) {
			givePendingTreasure(player);
			return;
		}
		PendingTreasureChest pending = pendingTreasureByPlayer.get(player.getUUID());
		if (pending == null || pending.chestId() != chestId) {
			return;
		}

		pendingTreasureByPlayer.remove(player.getUUID());
		SimpleContainer container = new SimpleContainer(36);
		for (int i = 0; i < Math.min(36, pending.loot().size()); i++) {
			container.setItem(i, pending.loot().get(i).copy());
		}

		player.openMenu(new SimpleMenuProvider(
				(menuId, inv, p) -> new TreasureChestMenu(menuId, inv, container, pending.golden()),
				pending.golden()
						? net.minecraft.network.chat.Component.translatable("stardewcraft.treasure.golden.title")
						: net.minecraft.network.chat.Component.translatable("stardewcraft.treasure.title")
		));
	}

	@SuppressWarnings("null")
	public void handleResult(ServerPlayer player, UUID sessionId, boolean success, float catchProgress,
							 boolean treasureCaught, int numCaught, boolean perfect, int caughtFishSize) {
		if (festivalBlocksFishing(player)) {
			cancel(player);
			return;
		}
		if (!isHoldingStardewFishingRod(player)) {
			// 只允许手持本模组钓竿的玩家结算小游戏，防止伪包/换手作弊。
			success = false;
		}

		if (!Float.isFinite(catchProgress)) {
			success = false;
			catchProgress = -1f;
		}

		FishingSession session = sessionsByPlayer.get(player.getUUID());
		if (session == null) {
			return;
		}
		if (!session.id().equals(sessionId)) {
			return;
		}
		if (!hasValidUse(player)) {
			cancel(player);
			return;
		}
		if (session.state() != FishingSession.State.MINIGAME) {
			return;
		}

		// Stardew: distanceFromCatching >= 1 => caught; <= 0 => escaped.
		boolean caught = success && catchProgress >= 1.0f;
		if (caught) {
			session.applyFinalCaughtFishSize(caughtFishSize);
		}
		
		// 获取鱼竿（用于消耗鱼饵和渔具）
		ItemStack rod = getRodFromPlayer(player);
		boolean fairFishingGame = com.stardew.craft.festival.fair.FairFishingGameService.isFishingGameActive(player);
		boolean iceFishingContest = com.stardew.craft.festival.FestivalOfIceService.isFishingContestActive(player);
		boolean festivalFishingGame = fairFishingGame || iceFishingContest;
		boolean hasWildBait = rod != null && !rod.isEmpty() && com.stardew.craft.item.tool.FishingRodItem.hasBait(rod, "stardewcraft:wild_bait");
		boolean hasChallengeBait = rod != null && !rod.isEmpty() && com.stardew.craft.item.tool.FishingRodItem.hasBait(rod, "stardewcraft:challenge_bait");
		
		if (caught) {
			// SV: Wild Bait can catch 2 fish (25% + dailyLuck/2).
			int finalNumCaught = 1;
			if (hasChallengeBait) {
				finalNumCaught = Mth.clamp(numCaught, 1, 3);
			} else if (hasWildBait) {
				double dailyLuck = PlayerStardewDataAPI.getDailyLuck(player);
				double chance = 0.25 + dailyLuck / 2.0;
				chance = Mth.clamp(chance, 0.0, 1.0);
				if (player.getRandom().nextDouble() < chance) {
					finalNumCaught = 2;
				}
			}

			ItemStack fish = session.plannedCatch();
			boolean hasPlannedCatch = !fish.isEmpty();
			boolean ornateNecklace = fish.is(com.stardew.craft.item.ModItems.ORNATE_NECKLACE.get());
			if (ornateNecklace) {
				// Quest catches are never duplicated by Wild/Challenge Bait.
				finalNumCaught = 1;
			}
			if (fish.isEmpty()) {
				// 如果plannedCatch为空（理论上不应该发生），给玩家垃圾而不是COD
				StardewCraft.LOGGER.warn("Player {} caught fish but plannedCatch is empty! Giving trash.", player.getName().getString());
				fish = new ItemStack(com.stardew.craft.item.ModItems.TRASH.get());
			} else if (!ornateNecklace) {
				int qualityBobberCount = rod == null ? 0
						: FishingRodItem.countTackle(rod, "stardewcraft:quality_bobber");
				boolean trainingRod = rod != null && rod.getItem() instanceof FishingRodItem fishingRodItem2
						&& fishingRodItem2.getTier() == FishingRodItem.RodTier.TRAINING_ROD;
				int fishQuality = FishingQualityCalculator.finalQuality(
						session.initialQuality(), qualityBobberCount, trainingRod, perfect);
				
				// 使用QualityHelper设置品质
				com.stardew.craft.item.quality.QualityHelper.setQuality(fish, fishQuality);
			}

			if (hasPlannedCatch && !ornateNecklace) {
				@SuppressWarnings("null")
				String itemId = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(fish.getItem()).toString();
				if (fairFishingGame) {
					com.stardew.craft.festival.fair.FairFishingGameService.onFishingCatch(
						player,
						true,
						fairFishingScoreSize(session),
						perfect
					);
				} else if (iceFishingContest) {
					com.stardew.craft.festival.FestivalOfIceService.onFishingCatch(player, session.bobberPos(), true);
				} else {
					FishingCatchProgress.record(player, fish, finalNumCaught);
				}
			}
			boolean awardTroutDerbyTag = !festivalFishingGame && com.stardew.craft.festival.trout.TroutDerbyService.shouldAwardGoldenTag(
					player, fish, finalNumCaught);
			
			// Give multiple fish if applicable.
			if (!festivalFishingGame) {
				int remaining = finalNumCaught;
				while (remaining > 0) {
					int give = Math.min(Math.max(1, fish.getMaxStackSize()), remaining);
					giveOrDrop(player, fish.copyWithCount(give));
					remaining -= give;
				}
				if (ornateNecklace) {
					com.stardew.craft.quest.StardewQuestEvents.fireItemReceived(
							player, "stardewcraft:ornate_necklace", 1);
				}
			}

			// 处理宝箱战利品（在鱼动画之前发送，让客户端知道有宝箱）
			if (!festivalFishingGame && session.hasTreasure() && treasureCaught) {
				generateAndGiveTreasure(player, session, awardTroutDerbyTag);
			} else if (awardTroutDerbyTag) {
				com.stardew.craft.festival.trout.TroutDerbyService.awardGoldenTagWithoutTreasure(player);
			}

			// Success SFX: 使用 playNotifySound 确保玩家自己能听到
			player.playNotifySound(ModSounds.PULL_ITEM_FROM_WATER.get(), net.minecraft.sounds.SoundSource.PLAYERS, 1.0f, 1.0f);
			player.playNotifySound(ModSounds.DWOP.get(), net.minecraft.sounds.SoundSource.PLAYERS, 1.0f, 1.0f);
			// 喜庆音效 - 钓鱼成功时播放
			player.playNotifySound(ModSounds.JINGLE1.get(), net.minecraft.sounds.SoundSource.PLAYERS, 0.8f, 1.0f);

			// Client-side post-catch visuals (SV-style popup then item-activation).
			PacketDistributor.sendToPlayer(player, catchVisual(player, session, fish, true));
			
			if (!festivalFishingGame) {
				// FishingRod.cs L1190: max(1,(quality+1)*3+difficulty/3), treasure +1.2x, perfect +1.4x, boss fish x5.
				int svQuality = hasPlannedCatch && !ornateNecklace
						? com.stardew.craft.item.quality.QualityHelper.getQuality(fish) : 0;
				if (svQuality >= com.stardew.craft.item.quality.QualityHelper.IRIDIUM) {
					svQuality = 4;
				}
				int baseExp = Math.max(1, (svQuality + 1) * 3 + session.minigameDifficulty() / 3);
				if (treasureCaught) {
					baseExp += (int) (baseExp * 1.2f);
				}
				if (perfect) {
					baseExp += (int) (baseExp * 1.4f);
				}
				if (session.isPlannedCatchLegendaryFish()) {
					baseExp *= 5;
				}
				spawnVanillaExperienceOrb(player, vanillaFishingExperience(session.difficulty(), treasureCaught));
				PlayerStardewDataAPI.addExperience(player, SkillType.FISHING, baseExp);
			}

				if (!festivalFishingGame) {
					// 消耗鱼饵（成功时消耗 1；若有 Preserving 则 50% 概率不消耗）
					com.stardew.craft.item.tool.FishingRodItem.consumeBait(player, rod);

					// SV: junk/non-fish catchables don't consume tackle durability.
				if (!session.skipMinigame()) {
					com.stardew.craft.item.tool.FishingRodItem.consumeTackleDurability(player, rod);
				}
			}
		} else {
			// SV: escaping grants no fishing experience.
			// Client-side failure feedback (short visual).
			FishingPresentationEvents.phase(player, session.id(), com.stardew.craft.fishing.FishingPresentationPhase.FAIL, session.hookEntityId(), FishingPresentationEvents.position(player, Vec3.atCenterOf(session.bobberPos())), ItemStack.EMPTY, false);
			PacketDistributor.sendToPlayer(player, new FishingFailVisualPayload(session.id()));

			if (!festivalFishingGame) {
				// 失败时也消耗鱼饵与渔具（SV：若有 Preserving 则 50% 概率保留；Deluxe Bait 不影响消耗）
				com.stardew.craft.item.tool.FishingRodItem.consumeBait(player, rod);
				// SV doDoneFishing: an escape also wears the tackle (escapes only happen in the minigame, never junk).
				com.stardew.craft.item.tool.FishingRodItem.consumeTackleDurability(player, rod);
			}
		}

		// Avoid leaving the vanilla hook/line around after the result.
		cleanupHook(player.serverLevel(), session);
		session.finish();
		sessionsByPlayer.remove(player.getUUID());
		clearAllRodCastFlags(player);
	}

	private static FishingCatchVisualPayload catchVisual(ServerPlayer player, FishingSession session, ItemStack stack, boolean fish) {
		var hook = player.serverLevel().getEntity(session.hookEntityId());
		Vec3 origin = hook == null ? Vec3.atCenterOf(session.bobberPos()) : hook.position();
		origin = FishingPresentationEvents.position(player, origin);
		FishingPresentationEvents.phase(player, session.id(), com.stardew.craft.fishing.FishingPresentationPhase.CATCH, session.hookEntityId(), origin, stack, fish);
		return new FishingCatchVisualPayload(session.id(), stack.copy(), fish, origin.x, origin.y, origin.z);
	}

	private static int fairFishingScoreSize(FishingSession session) {
		return Math.max(1, session.caughtFishSize());
	}

	private static int vanillaInstantCatchExperience(int difficulty) {
		return Mth.clamp(1 + difficulty / 40, 1, 4);
	}

	private static int vanillaFishingExperience(int difficulty, boolean treasureCaught) {
		int bonus = treasureCaught ? 1 : 0;
		return Mth.clamp(1 + difficulty / 25 + bonus, 1, 6);
	}

	private static void spawnVanillaExperienceOrb(ServerPlayer player, int amount) {
		if (amount <= 0) {
			return;
		}
		ExperienceOrb.award(player.serverLevel(), Vec3.atCenterOf(player.blockPosition()), amount);
	}

	@SuppressWarnings("null")
	private void tick() {
		// Check equipment even when Stardew time is paused, including before the hook exists.
		for (UUID id : List.copyOf(usesByPlayer.keySet())) {
			ServerPlayer player = getAnyPlayer(id);
			if (player != null) { cancelIfInvalid(player); FishingPresentationEvents.tick(player); }
		}
		// Auto-hook can finish an instant catch during iteration.
		for (Map.Entry<UUID, FishingSession> entry : new ArrayList<>(sessionsByPlayer.entrySet())) {
			UUID playerId = entry.getKey();
			FishingSession session = entry.getValue();
			ServerPlayer player = getAnyPlayer(playerId);
			if (player == null) {
                PendingLaunch pending = pendingLaunches.remove(playerId);
                if (pending != null) pending.hook().discard();
				RodUse use = usesByPlayer.remove(playerId);
				if (use != null) cleanupHook(use.level(), session);
				sessionsByPlayer.remove(playerId, session);
				continue;
			}
			ServerLevel level = player.serverLevel();
			if (festivalBlocksFishing(player)) {
				cancel(player);
				continue;
			}
			if (com.stardew.craft.time.StardewTimePauseService.shouldPauseLevel(level)) {
				continue;
			}
			if (!isHoldingStardewFishingRod(player)) {
				// 玩家不再持竿（切换物品/死亡等）：直接取消会话。
				cancel(player);
				continue;
			}
			PendingLaunch launch = pendingLaunches.get(playerId);
            if (launch != null) {
                if (level.getGameTime() < launch.at()) continue;
                pendingLaunches.remove(playerId);
                var release=com.stardew.craft.fishing.FishingCastPose.release(player.getXRot(),player.getMainArm()==net.minecraft.world.entity.HumanoidArm.LEFT);
                double yaw=Math.toRadians(180-player.getYRot());
                launch.hook().setPos(player.getX()+release.x*Math.cos(yaw)+release.z*Math.sin(yaw),player.getY()+release.y-.14,player.getZ()-release.x*Math.sin(yaw)+release.z*Math.cos(yaw));
                // Follow turning during the wind-up without rolling gameplay RNG a second time.
                var previousAim=new org.joml.Matrix4f().rotateY((float)Math.toRadians(-launch.yaw())).rotateX((float)Math.toRadians(launch.pitch()));
                var aim=new org.joml.Matrix4f().rotateY((float)Math.toRadians(-player.getYRot())).rotateX((float)Math.toRadians(player.getXRot())).mul(previousAim.invert());
                var velocity=launch.hook().getDeltaMovement();var redirected=aim.transformDirection(new org.joml.Vector3f((float)velocity.x,(float)velocity.y,(float)velocity.z));
                launch.hook().setDeltaMovement(redirected.x,redirected.y,redirected.z);
                level.addFreshEntity(launch.hook());
                FishingPresentationEvents.launched(player, launch.hook());
                level.playSound(null, player.blockPosition(), ModSounds.CAST.get(), net.minecraft.sounds.SoundSource.PLAYERS, 1.0f, 1.0f);
            }
            if (!isHookAlive(level, session)) {
				cancel(player);
				continue;
			}
			RandomSource random = player.getRandom();
			FishingSession.State before = session.state();
			boolean stillActive = session.tick(player, level, random);
			if (!stillActive) {
				cancel(player);
				continue;
			}

			if (before == FishingSession.State.WAITING_BITE && session.state() == FishingSession.State.BITE_READY) {
				if (StardewEnchantments.has(getRodFromPlayer(player), StardewEnchantments.AUTO_HOOK)) {
					tryStartMinigame(player);
					continue;
				}
				// Bite prompt: show a clear visual cue (exclamation + bobber dip) without chat spam.
				int hookId = session.hookEntityId();
				FishingPresentationEvents.phase(player, session.id(), com.stardew.craft.fishing.FishingPresentationPhase.BITE, hookId);
				PacketDistributor.sendToPlayer(player, new com.stardew.craft.fishing.network.FishingBitePromptPayload(session.id(), hookId, 10));
				level.playSound(null, player.blockPosition(), pickFishBiteChime(player), net.minecraft.sounds.SoundSource.PLAYERS, 1.0f, 1.0f);
			}
			if (session.state() == FishingSession.State.HOOKED_ANIM && session.ticksUntilTimeout() <= 0) {
				startMinigameNow(player, session);
			}
			if (session.state() == FishingSession.State.DONE) {
				cancel(player);
			}
		}
	}

	/** Railroad.isTileFishable: the railroad pond cannot be fished while IsWinterHere(). */
	private static boolean railroadWinterBlocksFishing(ServerPlayer player) {
		if (com.stardew.craft.time.StardewTimeManager.get().getCurrentSeason() != 3) {
			return false;
		}
		return com.stardew.craft.api.v1.world.StardewLocations
				.hierarchy(player.level().dimension().location(), player.blockPosition()).stream()
				.anyMatch(location -> "railroad".equalsIgnoreCase(location.ledgerId())
						|| location.aliases().stream().anyMatch("railroad"::equalsIgnoreCase));
	}

	private static boolean festivalBlocksFishing(ServerPlayer player) {
		return com.stardew.craft.festival.ActiveFestivalHandlers.blocksFishingDuringActiveFestival(player);
	}

	private void clearAllRodCastFlags(ServerPlayer player) {
		// Ensure we don't leave the client in a stuck "cast" model state.
		boolean hadAny = false;
		var inv = player.getInventory();
		for (ItemStack s : inv.items) {
			if (s != null && !s.isEmpty() && s.getItem() instanceof com.stardew.craft.item.tool.FishingRodItem) {
				hadAny |= com.stardew.craft.item.tool.FishingRodItem.isCastActive(s);
				com.stardew.craft.item.tool.FishingRodItem.setCastActive(s, false);
			}
		}
		for (ItemStack s : inv.offhand) {
			if (s != null && !s.isEmpty() && s.getItem() instanceof com.stardew.craft.item.tool.FishingRodItem) {
				hadAny |= com.stardew.craft.item.tool.FishingRodItem.isCastActive(s);
				com.stardew.craft.item.tool.FishingRodItem.setCastActive(s, false);
			}
		}
		ItemStack main = player.getMainHandItem();
		if (!main.isEmpty() && main.getItem() instanceof com.stardew.craft.item.tool.FishingRodItem) {
			hadAny |= com.stardew.craft.item.tool.FishingRodItem.isCastActive(main);
			com.stardew.craft.item.tool.FishingRodItem.setCastActive(main, false);
		}
		ItemStack off = player.getOffhandItem();
		if (!off.isEmpty() && off.getItem() instanceof com.stardew.craft.item.tool.FishingRodItem) {
			hadAny |= com.stardew.craft.item.tool.FishingRodItem.isCastActive(off);
			com.stardew.craft.item.tool.FishingRodItem.setCastActive(off, false);
		}
		if (hadAny) {
			com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(player, new com.stardew.craft.fishing.network.FishingRodCastStatePayload(useId(player), false));
		}
	}

	private static net.minecraft.sounds.SoundEvent pickFishBiteChime(ServerPlayer player) {
		// Stardew: Farmer.PlayFishBiteChime() picks one of 4 variants (fishBite or fishBite_alternate_0..2).
		// We emulate the variety deterministically per-player to keep it stable across a session.
		int idx = Math.floorMod(player.getUUID().hashCode(), 4);
		return switch (idx) {
			case 1 -> ModSounds.FISH_BITE_ALTERNATE_0.get();
			case 2 -> ModSounds.FISH_BITE_ALTERNATE_1.get();
			case 3 -> ModSounds.FISH_BITE_ALTERNATE_2.get();
			default -> ModSounds.FISH_BITE.get();
		};
	}

	private static boolean isHookAlive(ServerLevel level, FishingSession session) {
		int id = session.hookEntityId();
		if (id < 0) {
			return true;
		}
		var e = level.getEntity(id);
		if (e == null || !e.isAlive()) {
			session.setHookEntityId(-1);
			return false;
		}
		return true;
	}

	private static void cleanupHook(ServerLevel level, FishingSession session) {
		int id = session.hookEntityId();
		if (id < 0) {
			return;
		}
		var e = level.getEntity(id);
		if (e != null) {
			e.discard();
		}
		session.setHookEntityId(-1);
	}

	private static FishingHook spawnVanillaHook(ServerPlayer player, float castPower01) {
		ServerLevel level = player.serverLevel();
		try {
			// 1.20+ 常见构造：FishingHook(Player, Level, luck, lure)
			@SuppressWarnings("null")
			FishingHook hook = new FishingHook(player, level, 0, 0);
			// === SDV FishingRod cast distance formula ===
			// distance(px) = max(128, castingPower * (getAddedDistance + 4) * 64)
			// 1 tile = 64px ≈ 1 MC block. getAddedDistance:
			//   level 0  -> 0 (max 4 tiles)
			//   level 1  -> 1 (max 5 tiles)
			//   level 4  -> 2 (max 6 tiles)
			//   level 8  -> 3 (max 7 tiles)
			//   level 15 -> 4 (max 8 tiles)
			int fishingLevel = StardewEnchantments.effectiveFishingLevel(player, getRodFromPlayer(player));
			int addedDistance;
			if (fishingLevel >= 15) addedDistance = 4;
			else if (fishingLevel >= 8) addedDistance = 3;
			else if (fishingLevel >= 4) addedDistance = 2;
			else if (fishingLevel >= 1) addedDistance = 1;
			else addedDistance = 0;
			float targetTiles = Math.max(2f, Mth.clamp(castPower01, 0f, 1f) * (addedDistance + 4));
			// MC FishingHook with shootFromRotation: empirically ~4.5 blocks per unit of velocity
			// at level horizon. Calibrate so targetTiles maps directly to blocks of horizontal travel.
			float velocity = Mth.clamp(targetTiles / 4.5f, 0.45f, 2.0f);
			hook.shootFromRotation(player, player.getXRot(), player.getYRot(), 0.0F, velocity, 1.0F);
			// Approved cast_release at 0.35 s. The physical hook starts at the visible bobber,
            // retaining the existing power/skill velocity and vanilla flight/collision.
            double yaw = Math.toRadians(180-player.getYRot());
            var release = com.stardew.craft.fishing.FishingCastPose.release(player.getXRot(),player.getMainArm()==net.minecraft.world.entity.HumanoidArm.LEFT);
            double x=release.x,z=release.z;
            hook.setPos(player.getX()+x*Math.cos(yaw)+z*Math.sin(yaw), player.getY()+release.y-.14,
                    player.getZ()-x*Math.sin(yaw)+z*Math.cos(yaw));
            return hook;
		} catch (Throwable t) {
			StardewCraft.LOGGER.error("Failed to spawn vanilla FishingHook", t);
			return null;
		}
	}

	private static boolean isHoldingStardewFishingRod(ServerPlayer player) {
		return player.getOffhandItem().isEmpty() && !getRodFromPlayer(player).isEmpty();
	}

	private ServerPlayer getAnyPlayer(UUID playerId) {
		return server.getPlayerList().getPlayer(playerId);
	}

	/**
	 * 生成并给予玩家宝箱战利品 - 通过打开UI显示
	 */
	@SuppressWarnings("null")
	private void generateAndGiveTreasure(ServerPlayer player, FishingSession session, boolean includeTroutDerbyTag) {
		com.stardew.craft.fishing.data.TreasureLootManager lootMgr = getLootManager();
		int fishingLevel = StardewEnchantments.effectiveFishingLevel(player, getRodFromPlayer(player));
		double dailyLuck = PlayerStardewDataAPI.getDailyLuck(player);
		int luckBuffLevel = Math.max(0, PlayerStardewDataAPI.getLuckBuffLevel(player));
		double adjustedLuck = dailyLuck + 0.01D * luckBuffLevel;

		java.util.List<ItemStack> loot;
		if (com.stardew.craft.festival.desert.DesertFestivalWillyFishingService.shouldForceGoldenBobberTreasure(player)) {
			loot = new java.util.ArrayList<>();
			loot.add(com.stardew.craft.item.ModItems.GOLDEN_BOBBER.get().getDefaultInstance());
		} else {
			loot = lootMgr.generateTreasure(
					fishingLevel,
					session.isGoldenTreasure(),
					player.getRandom(),
					session.waterDepth(),
					adjustedLuck,
					dailyLuck,
					player
			);
			com.stardew.craft.fishing.data.FishingTreasurePoolData.appendLoot(
					loot, player, fishingLevel, session.isGoldenTreasure(), session.waterDepth(), player.getRandom());
		}
		com.stardew.craft.book.BookPowerEffects.tryAddRoeTreasure(
				PlayerDataManager.getPlayerData(player), loot, session.plannedCatch(), player.getRandom());
		com.stardew.craft.book.BookAcquisitionService.recordFishingTreasureAndMaybeAddRoeBook(
				player, loot, player.getRandom());
		if (includeTroutDerbyTag) {
			loot.add(com.stardew.craft.festival.trout.TroutDerbyService.createGoldenTagStack());
		}

		// 保存战利品到session
		session.setTreasureLoot(loot);

		long chestId = player.server.getTickCount() * 100000L + Math.floorMod(player.getId(), 100000);
		givePendingTreasure(player);
		pendingTreasureByPlayer.put(player.getUUID(), new PendingTreasureChest(chestId, loot, session.isGoldenTreasure()));

		// 发送开箱提示到客户端：客户端只播放动画并在结束后请求服务端打开容器。
		com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(
				player, 
				new com.stardew.craft.network.payload.OpenTreasureChestPayload(session.id(), chestId, session.isGoldenTreasure())
		);

		// 播放宝箱打开音效
		player.playNotifySound(ModSounds.NEW_ARTIFACT.get(), net.minecraft.sounds.SoundSource.PLAYERS, 1.0f, 1.0f);
		StardewCraft.LOGGER.info("Player {} opened treasure chest with {} items (golden={})",
				player.getName().getString(), loot.size(), session.isGoldenTreasure());
	}

	/**
	 * 获取宝箱战利品管理器（需要从服务器资源管理器获取）
	 */
	private com.stardew.craft.fishing.data.TreasureLootManager getLootManager() {
		return lootManager;
	}

	private com.stardew.craft.fishing.data.TreasureLootManager createLootManager() {
		com.stardew.craft.fishing.data.TreasureLootManager manager = new com.stardew.craft.fishing.data.TreasureLootManager();
		manager.loadFromBundledData();
		return manager;
	}

	/**
	 * Called on player logout to clean up any active session and pending treasure.
	 * Prevents memory leaks from UUID-keyed maps accumulating entries.
	 */
	public static void onPlayerLogout(ServerPlayer player) {
		FishingSessionManager mgr = BY_SERVER.get(player.getServer());
		if (mgr != null) {
			mgr.cancel(player);
			mgr.pendingTreasureByPlayer.remove(player.getUUID());
		}
	}

	/**
	 * Called when a server stops to remove its entry from BY_SERVER.
	 */
	public static void onServerStopped(MinecraftServer server) {
		BY_SERVER.remove(server);
	}
}
