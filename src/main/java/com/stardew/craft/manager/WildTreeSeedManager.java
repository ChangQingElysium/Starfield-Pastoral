package com.stardew.craft.manager;

import com.stardew.craft.item.ModItems;
import com.stardew.craft.time.StardewTimeManager;
import com.stardew.craft.tree.WildTrees;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 野生树“种子掉落/扩散”管理器（对齐 Stardew Valley Tree.cs 的核心行为）：
 * - 每天：成熟树按 SeedOnShakeChance 随机获得 hasSeed；并按 SeedSpreadChance 扩散生成新树苗
 * - 摇树：当天未摇过且 hasSeed=true 时，掉落 1 个对应树种子，并清空 hasSeed
 * - 砍树：由砍树事件按 SeedOnChopChance 掉落 1-2 个对应树种子（本类只提供映射/状态）
 *
 * 这里用 SavedData 持久化每棵成熟树的 hasSeed/wasShakenToday，避免 chunk unload 丢状态。
 */
public class WildTreeSeedManager extends SavedData {
	private static final String DATA_NAME = "stardew_wild_tree_seed_manager";
	private static final int SEASON_FALL = 2;

	private static final class Entry {
		final String treeId;
		boolean hasSeed;
		int lastSeedRollAbsDay;
		int lastShakenAbsDay;

		private Entry(String treeId) {
			this.treeId = treeId;
			this.hasSeed = false;
			this.lastSeedRollAbsDay = Integer.MIN_VALUE;
			this.lastShakenAbsDay = Integer.MIN_VALUE;
		}
	}

	private final Map<GlobalPos, Entry> entries = new ConcurrentHashMap<>();

	@SuppressWarnings("null")
	public static WildTreeSeedManager get(ServerLevel level) {
		return level.getDataStorage().computeIfAbsent(
				com.stardew.craft.port.PortSavedData.loader(new com.stardew.craft.port.PortSavedData.Factory<>(WildTreeSeedManager::new, WildTreeSeedManager::load, null)), com.stardew.craft.port.PortSavedData.constructor(new com.stardew.craft.port.PortSavedData.Factory<>(WildTreeSeedManager::new, WildTreeSeedManager::load, null)),
				DATA_NAME
		);
	}

	public void trackTree(ServerLevel level, BlockPos rootPos, WildTrees.Def def) {
		@SuppressWarnings("null")
		GlobalPos gp = GlobalPos.of(level.dimension(), rootPos.immutable());
		entries.computeIfAbsent(gp, k -> {
			setDirty();
			return new Entry(def.id());
		});
	}

	public void untrackTree(ServerLevel level, BlockPos rootPos) {
		@SuppressWarnings("null")
		GlobalPos gp = GlobalPos.of(level.dimension(), rootPos.immutable());
		if (entries.remove(gp) != null) {
			setDirty();
		}
	}

	/**
	 * 右键摇树：返回 true 表示本次“摇树动作”有效（会消耗今天的摇树机会）。
	 */
	public boolean shake(ServerLevel level, BlockPos rootPos, WildTrees.Def def, ServerPlayer player) {
		int absDay = getAbsDay();
		@SuppressWarnings("null")
		GlobalPos gp = GlobalPos.of(level.dimension(), rootPos.immutable());
		Entry entry = entries.computeIfAbsent(gp, k -> new Entry(def.id()));

		// 同一天只允许摇一次（对齐 wasShakenToday 防重复）
		if (entry.lastShakenAbsDay == absDay) {
			return false;
		}

		ensureRolledForDay(level, rootPos, def, entry, absDay);

		entry.lastShakenAbsDay = absDay;
		// 采集等级门槛：单人 >=1；多人允许 0 级拿到种子（对齐 SV 的 multiplayer 分支）。
		int foragingLevel = com.stardew.craft.player.PlayerStardewDataAPI.getSkillLevel(player, com.stardew.craft.player.SkillType.FORAGING);
		boolean canDropSeed = player.server.getPlayerList().getPlayerCount() > 1 || foragingLevel >= 1;
		if (entry.hasSeed && canDropSeed) {
			Item drop = getShakeDropItem(def);
			if (drop != null) {
				Block.popResource(level, rootPos, new ItemStack(drop, 1));
			}
			if (com.stardew.craft.player.PlayerStardewDataAPI.isSpecialOrderRuleActive(player, "DROP_QI_BEANS")
					&& level.random.nextBoolean()) {
				Block.popResource(level, rootPos, com.stardew.craft.specialorder.QiChallengeBeans.beanStack(player, 1));
			}
			entry.hasSeed = false;
		}

		setDirty();
		return true; // 不管是否掉落，摇过就算一次
	}

	/**
	 * 每日结算入口：刷新 hasSeed，并尝试扩散生成树苗。
	 */
	@SuppressWarnings("null")
	public void onNewDay(ServerLevel level, int absDay) {
		boolean changed = false;

		// 清理：树被砍/变更后，移除无效记录
		Iterator<Map.Entry<GlobalPos, Entry>> it = entries.entrySet().iterator();
		while (it.hasNext()) {
			Map.Entry<GlobalPos, Entry> e = it.next();
			GlobalPos gp = e.getKey();
			if (gp.dimension() != level.dimension()) {
				continue;
			}
			BlockPos pos = gp.pos();
			if (!com.stardew.craft.farm.FarmDailyProcessHelper.shouldProcessPosition(level, pos)) {
				continue;
			}
			if (!level.isLoaded(pos)) {
				continue;
			}
			WildTrees.Def def = findDefById(e.getValue().treeId);
			if (def == null) {
				it.remove();
				changed = true;
				continue;
			}
			BlockState treeState = level.getBlockState(pos);
			if (!def.isModernRoot(treeState)) {
				it.remove();
				changed = true;
			}
		}

		for (Map.Entry<GlobalPos, Entry> mapEntry : entries.entrySet()) {
			GlobalPos gp = mapEntry.getKey();
			if (gp.dimension() != level.dimension()) {
				continue;
			}
			BlockPos pos = gp.pos();
			if (!com.stardew.craft.farm.FarmDailyProcessHelper.shouldProcessPosition(level, pos)) {
				continue;
			}
			if (!level.isLoaded(pos)) {
				continue;
			}
			Entry entry = mapEntry.getValue();
			WildTrees.Def def = findDefById(entry.treeId);
			if (def == null) {
				continue;
			}

			// 仅对“完整树”（非树桩）进行每日种子/扩散。
			if (!isFullTree(level, pos, def)) {
				continue;
			}

			if (entry.lastSeedRollAbsDay != absDay) {
				entry.lastSeedRollAbsDay = absDay;
				entry.lastShakenAbsDay = Integer.MIN_VALUE;
				entry.hasSeed = level.random.nextFloat() < seedOnShakeChance(def);
				changed = true;
			}

			if (level.random.nextFloat() < seedSpreadChance(def)) {
				@SuppressWarnings("null")
				BlockPos target = pos.offset(Mth.nextInt(level.random, -3, 3), 0, Mth.nextInt(level.random, -3, 3));
				com.stardew.craft.farm.FarmInstance sourceFarm = farmAt(pos);
				// Tree.dayUpdate: mature trees only seed new trees on the Farm.
				if (sourceFarm != null && sourceFarm.contains(target)
						&& tryPlaceSapling(level, target, def, sourceFarm)) {
					TreeGrowthManager.get(level).addSapling(level, target);
					changed = true;
				}
			}
		}

		if (changed) {
			setDirty();
		}
	}

	private static boolean isFullTree(ServerLevel level, BlockPos rootPos, WildTrees.Def def) {
		return WildTrees.isModernCompleteTree(level, rootPos, def);
	}

	private static boolean tryPlaceSapling(ServerLevel level, BlockPos saplingPos, WildTrees.Def def,
			@javax.annotation.Nullable com.stardew.craft.farm.FarmInstance farm) {
		@SuppressWarnings("null")
		BlockState at = level.getBlockState(saplingPos);
		if (!at.isAir() || !at.getFluidState().isEmpty() || level.getBlockEntity(saplingPos) != null) {
			return false;
		}
		if (farm != null && !com.stardew.craft.farm.FarmDebrisPlacementRules.canPlaceYoungTree(
				level, farm, saplingPos)) return false;

		BlockPos groundPos = saplingPos.below();
		@SuppressWarnings("null")
		BlockState ground = level.getBlockState(groundPos);
		if (!isPlantableGround(ground)) {
			return false;
		}

		BlockState saplingState = def.sapling0().get().defaultBlockState();
		if (!saplingState.canSurvive(level, saplingPos)) {
			return false;
		}
		level.setBlock(saplingPos, saplingState, Block.UPDATE_ALL);
		return true;
	}

	@javax.annotation.Nullable
	private static com.stardew.craft.farm.FarmInstance farmAt(BlockPos pos) {
		com.stardew.craft.farm.FarmInstanceRegistry registry =
				com.stardew.craft.farm.FarmInstanceRegistry.get();
		java.util.UUID owner = registry.getOwnerAt(pos);
		if (owner == null) return null;
		com.stardew.craft.farm.FarmInstance farm = registry.getFarm(owner);
		return farm != null && farm.contains(pos) ? farm : null;
	}

	@SuppressWarnings("null")
	private static boolean isPlantableGround(BlockState state) {
		return com.stardew.craft.block.terrain.TerrainSoils.treeSeedGround(state);
	}

	private static float seedOnShakeChance(WildTrees.Def def) {
		return def.seedOnShakeChance();
	}

	private static float seedSpreadChance(WildTrees.Def def) {
		return def.seedSpreadChance();
	}

	private static void ensureRolledForDay(ServerLevel level, BlockPos rootPos, WildTrees.Def def, Entry entry, int absDay) {
		if (entry.lastSeedRollAbsDay == absDay) {
			return;
		}
		// 如果没走到换日结算（例如新加入的树），则在首次交互时补一次当天 roll。
		entry.lastSeedRollAbsDay = absDay;
		entry.hasSeed = level.random.nextFloat() < seedOnShakeChance(def);
	}

	public static Item getSeedItem(WildTrees.Def def) {
		return switch (def.id()) {
			case "oak" -> ModItems.ACORN.get();
			case "maple" -> ModItems.MAPLE_SEED.get();
			case "pine" -> ModItems.PINE_CONE.get();
			case "mahogany" -> ModItems.MAHOGANY_SEED.get();
			case "mushroom_tree" -> ModItems.MUSHROOM_TREE_SEED.get();
            case "green_rain_tree_10", "green_rain_tree_11", "green_rain_tree_12" -> ModItems.MOSSY_SEED.get();
			case "mystic_tree" -> null;
			default -> null;
		};
	}

	private static Item getShakeDropItem(WildTrees.Def def) {
		if (isLateFallMaple(def)) {
			var hazelnut = ModItems.VANILLA_CATEGORY_ITEMS.get("hazelnut");
			return hazelnut != null ? hazelnut.get() : null;
		}
		return getSeedItem(def);
	}

	private static boolean isLateFallMaple(WildTrees.Def def) {
		StardewTimeManager time = StardewTimeManager.get();
		return "maple".equals(def.id())
				&& time.getCurrentSeason() == SEASON_FALL
				&& time.getCurrentDay() >= 14;
	}

	private static WildTrees.Def findDefById(String id) {
		for (WildTrees.Def def : WildTrees.ALL) {
			if (def.id().equals(id)) {
				return def;
			}
		}
		return null;
	}

	private static int getAbsDay() {
		StardewTimeManager time = StardewTimeManager.get();
		int year = time.getCurrentYear();
		int season = time.getCurrentSeason();
		int day = time.getCurrentDay();
		return (year - 1) * (28 * 4) + season * 28 + day;
	}

	@SuppressWarnings("null")
	@Override
	public CompoundTag save(@SuppressWarnings("null") CompoundTag tag) { net.minecraft.core.HolderLookup.Provider provider = com.stardew.craft.port.PortRegistries.lookup();
		ListTag list = new ListTag();
		for (Map.Entry<GlobalPos, Entry> e : entries.entrySet()) {
			CompoundTag t = new CompoundTag();
			GlobalPos gp = e.getKey();
			t.putString("Dimension", gp.dimension().location().toString());
			t.put("Pos", com.stardew.craft.port.PortNbtUtils.writeBlockPos(gp.pos()));
			Entry v = e.getValue();
			t.putString("TreeId", v.treeId);
			t.putBoolean("HasSeed", v.hasSeed);
			t.putInt("LastSeedRoll", v.lastSeedRollAbsDay);
			t.putInt("LastShaken", v.lastShakenAbsDay);
			list.add(t);
		}
		tag.put("Trees", list);
		return tag;
	}

	public static WildTreeSeedManager load(CompoundTag tag, net.minecraft.core.HolderLookup.Provider provider) {
		WildTreeSeedManager data = new WildTreeSeedManager();
		ListTag list = tag.getList("Trees", Tag.TAG_COMPOUND);
		for (int i = 0; i < list.size(); i++) {
			CompoundTag t = list.getCompound(i);
			String dimStr = t.getString("Dimension");
			if (dimStr == null || dimStr.isBlank()) {
				continue;
			}
			@SuppressWarnings("null")
			ResourceKey<net.minecraft.world.level.Level> dim = ResourceKey.create(Registries.DIMENSION, new ResourceLocation(dimStr));
			BlockPos pos = com.stardew.craft.port.PortNbtUtils.readBlockPos(t, "Pos").orElse(BlockPos.ZERO);
			@SuppressWarnings("null")
			GlobalPos gp = GlobalPos.of(dim, pos);
			String treeId = t.getString("TreeId");
			Entry entry = new Entry(treeId);
			entry.hasSeed = t.getBoolean("HasSeed");
			entry.lastSeedRollAbsDay = t.getInt("LastSeedRoll");
			entry.lastShakenAbsDay = t.getInt("LastShaken");
			data.entries.put(gp, entry);
		}
		return data;
	}
}
