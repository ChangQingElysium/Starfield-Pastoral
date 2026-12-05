package com.stardew.craft.tree.prefab;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * 每个维度持久化的预制树登记表。
 *
 * <p>用 {@link PrefabTreeInstance#members()} 记录每棵树占用的所有方块坐标，供：
 * <ul>
 *   <li>破坏保护：落在某棵树 members 内、且非树根的方块不可被普通破坏；</li>
 *   <li>砍伐：长按树根时整树倒下（移除全部 members）。</li>
 * </ul>
 *
 * <p>内存里额外维护 member->instance 的反查索引，破坏事件里 O(1) 命中。
 */
public final class PrefabTreeRegistry extends SavedData {
	private static final String DATA_NAME = "stardew_prefab_trees";

	private int lastMossDay;
    private int siteDay;
    private final Set<BlockPos> visitedSites = new HashSet<>();

    public boolean hasTriedSite(int day, BlockPos pos) {
        return siteDay == day && visitedSites.contains(pos);
    }

    public void recordSite(int day, BlockPos pos) {
        if (day != siteDay) {
            siteDay = day;
            visitedSites.clear();
        }
        visitedSites.add(pos.immutable());
        setDirty();
    }

    private final Set<BlockPos> changingRoots = new HashSet<>();
    private final Set<BlockPos> seasonalRoots = new HashSet<>();

    public void reconcileTreeSeason(ServerLevel level, int season, net.minecraft.world.level.ChunkPos loaded) {
        for (var root : Set.copyOf(seasonalRoots)) {
            if (loaded != null && (Math.abs((root.getX() >> 4) - loaded.x) > 1 || Math.abs((root.getZ() >> 4) - loaded.z) > 1)) continue;
            var tree = getByRoot(root);
            if (tree == null || tree.conversionDay != 0) continue;
            if (tree.species().equals("green_rain_tree_10")) {
                boolean bare = PrefabGreenRain.leaflessSeason(level, root, season);
                if (tree.leafless != bare) PrefabGreenRain.changeOakSeason(level, this, tree, bare);
                continue;
            }
            if (tree.felled() && !tree.winterDormant) continue;
            boolean winter = com.stardew.craft.gingerisland.IslandClimate.seasonAt(level, root, season) == 3
                    && !com.stardew.craft.greenhouse.GreenhouseManager.isInGreenhouseInterior(level, root);
            if (winter != tree.winterDormant) PrefabGreenRain.changeFernSeason(level, this, tree, winter);
        }
    }

    public void trackConversion(PrefabTreeInstance tree, int day, int variant, boolean removeAfterRain) {
        tree.conversionDay = day;
        tree.originalVariant = variant;
        tree.removeAfterRain = removeAfterRain;
        changingRoots.add(tree.root());
        setDirty();
    }

    void finishConversion(PrefabTreeInstance tree) {
        tree.conversionDay = 0;
        changingRoots.remove(tree.root());
        setDirty();
    }

    public void reconcileGreenRain(ServerLevel level, int rainDay, net.minecraft.world.level.ChunkPos loaded) {
        for (var pos : Set.copyOf(changingRoots)) {
            if (loaded != null && (Math.abs((pos.getX() >> 4) - loaded.x) > 1 || Math.abs((pos.getZ() >> 4) - loaded.z) > 1)) continue;
            var tree = getByRoot(pos);
            if (tree != null) PrefabGreenRain.reconcile(level, this, tree, rainDay);
        }
    }
    private final Map<Long, Set<BlockPos>> pendingMoss = new HashMap<>();

    public void updateMossForDay(ServerLevel level, int day, int season) {
        if (lastMossDay == day) return;
        lastMossDay = day;
        setDirty();
        for (var tree : byRoot.values()) {
            if (!com.stardew.craft.block.tree.TreeMoss.supports(tree.species())) continue;
            var root = tree.root();
            if (!com.stardew.craft.farm.FarmDailyProcessHelper.isSettlingPosition(level, root)) continue;
            boolean greenhouse = com.stardew.craft.greenhouse.GreenhouseManager.isInGreenhouseInterior(level, root);
            boolean localWinter = com.stardew.craft.gingerisland.IslandClimate.seasonAt(level, root, season) == 3;
            if ((!localWinter || greenhouse) && tree.growthStage < 15 && level.random.nextFloat() < .2f)
                tree.growthStage++;
            boolean accelerated = season != 3 && (permanentGreenTree(tree) || hasMossyNeighbour(root));
            if (accelerated && level.random.nextBoolean()) tree.growthStage = Math.min(15, tree.growthStage + 1);
            if (!greenhouse && (localWinter || tree.felled())) {
                if (tree.mossy) setMoss(level, tree, false);
            } else if (!tree.mossy && !tree.felled() && tree.growthStage >= 14) {
                boolean rain = com.stardew.craft.weather.WeatherManager.isRaining(level, root);
                float chance = rain ? .2f : season == 1 ? .033f : .1f;
                if (accelerated && level.random.nextBoolean()) chance += .1f;
                if (level.random.nextFloat() < chance) setMoss(level, tree, true);
            }
            if (com.stardew.craft.weather.GreenRainTrees.canGrowAt(level, root)) {
                bloomTree(level, tree, day);
            }
        }
    }

    /** Recover only complete imported trees when their last neighbouring chunk becomes available. */
    public void recoverMapTrees(ServerLevel level, net.minecraft.world.level.chunk.LevelChunk chunk, int day) {
        for (var be : chunk.getBlockEntities().values()) {
            if (!(be instanceof com.stardew.craft.blockentity.NewTreePartBlockEntity)) continue;
            var root = be.getBlockPos();
            if (byRoot.containsKey(root)) continue;
            var def = com.stardew.craft.tree.WildTrees.findByModernRoot(be.getBlockState());
            if (def == null || !com.stardew.craft.block.tree.TreeMoss.supports(def.id())
                    || !com.stardew.craft.weather.GreenRainTrees.canGrowAt(level, root)) continue;
            var tree = PrefabTreeManager.restoreMatchingTree(level, this, root, def, root);
            if (tree != null && lastMossDay == day) bloomTree(level, tree, day);
        }
    }

    private void bloomTree(ServerLevel level, PrefabTreeInstance tree, int day) {
        if (!tree.mossy && level.random.nextBoolean()) setMoss(level, tree, true);
        if ((tree.species().equals("oak") || tree.species().equals("maple")) && level.random.nextFloat() < .75f)
            trackConversion(tree, day, tree.variant(), false);
    }

    private static boolean permanentGreenTree(PrefabTreeInstance tree) {
        return tree.conversionDay == 0 && (tree.species().equals("green_rain_tree_10") || tree.species().equals("green_rain_tree_11"));
    }

    private boolean hasMossyNeighbour(BlockPos root) {
        for (int x = -2; x <= 2; x++)
            for (int z = -2; z <= 2; z++)
                for (int y = -2; y <= 2; y++) {
                    var nearby = byRoot.get(root.offset(x, y, z));
                    if (nearby != null && nearby.mossy && permanentGreenTree(nearby)) return true;
                }
        return false;
    }

    public boolean takeMoss(ServerLevel level, BlockPos clicked, int harvested) {
        var tree = getByMember(clicked);
        if (tree == null || !tree.mossy) return false;
        tree.growthStage = 12 - harvested;
        setMoss(level, tree, false);
        return true;
    }

    private void setMoss(ServerLevel level, PrefabTreeInstance tree, boolean mossy) {
        tree.mossy = mossy;
        setDirty();
        for (BlockPos pos : tree.members()) {
            int cx = pos.getX() >> 4, cz = pos.getZ() >> 4;
            if (level.getChunkSource().getChunkNow(cx, cz) != null) applyMoss(level, pos, tree);
            else pendingMoss.computeIfAbsent(net.minecraft.world.level.ChunkPos.asLong(cx, cz), key -> new HashSet<>()).add(pos);
        }
    }

    public void refreshMossChunk(ServerLevel level, long chunk) {
        var pending = pendingMoss.remove(chunk);
        if (pending == null) return;
        for (BlockPos pos : pending) {
            var tree = getByMember(pos);
            if (tree != null) applyMoss(level, pos, tree);
        }
        setDirty();
    }

    private static void applyMoss(ServerLevel level, BlockPos pos, PrefabTreeInstance tree) {
        var state = level.getBlockState(pos);
        var moss = com.stardew.craft.block.tree.TreeMoss.MOSSY;
        if (!state.hasProperty(moss) || state.getValue(moss) == tree.mossy) return;
        var def = com.stardew.craft.tree.WildTrees.findByModernPart(state);
        if (def != null && def.id().equals(tree.species())) {
            level.setBlock(pos, state.setValue(moss, tree.mossy), net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
        }
    }

    private final Map<BlockPos, PrefabTreeInstance> byRoot = new HashMap<>();
	private final Map<BlockPos, PrefabTreeInstance> byMember = new HashMap<>();

	@SuppressWarnings("null")
	public static PrefabTreeRegistry get(ServerLevel level) {
		return level.getDataStorage().computeIfAbsent(
				com.stardew.craft.port.PortSavedData.loader(new com.stardew.craft.port.PortSavedData.Factory<>(PrefabTreeRegistry::new, PrefabTreeRegistry::load, null)), com.stardew.craft.port.PortSavedData.constructor(new com.stardew.craft.port.PortSavedData.Factory<>(PrefabTreeRegistry::new, PrefabTreeRegistry::load, null)),
				DATA_NAME);
	}

	private void index(PrefabTreeInstance instance) {
		byRoot.put(instance.root(), instance);
        if (instance.species().equals("green_rain_tree_12") || instance.species().equals("green_rain_tree_10")) seasonalRoots.add(instance.root());
        if (instance.conversionDay != 0) changingRoots.add(instance.root());
		for (BlockPos pos : instance.members()) {
			byMember.put(pos, instance);
		}
	}

	public void register(BlockPos root, String species, int variant, Set<BlockPos> members) {
        seasonalRoots.remove(root);
		changingRoots.remove(root);
		PrefabTreeInstance existing = byRoot.remove(root.immutable());
		if (existing != null) {
			for (BlockPos pos : existing.members()) {
				byMember.remove(pos);
			}
		}
		PrefabTreeInstance instance = PrefabTreeInstance.ofMembers(root, species, variant, members);
		index(instance);
		setDirty();
	}

    void replaceSeasonalMembers(PrefabTreeInstance tree, Set<BlockPos> members, boolean bare) {
        for (var pos : tree.members()) byMember.remove(pos, tree);
        tree.members().clear();
        tree.members().addAll(members);
        tree.leafless = bare;
        index(tree);
        setDirty();
    }

	public PrefabTreeInstance getByMember(BlockPos pos) {
		return byMember.get(pos);
	}

    public java.util.List<PrefabTreeInstance> treesWithin(java.util.function.Predicate<BlockPos> area) {
        return byRoot.values().stream().filter(tree -> area.test(tree.root())).toList();
    }

    public long countRoots(java.util.function.Predicate<BlockPos> area) {
        return byRoot.keySet().stream().filter(area).count();
    }

	public PrefabTreeInstance getByRoot(BlockPos pos) {
		return byRoot.get(pos);
	}

	public boolean isMember(BlockPos pos) {
		return byMember.containsKey(pos);
	}

	/** 砍倒后：实例转为树桩状态（members 只剩树根）。 */
    public void markFelled(PrefabTreeInstance instance) {
        markFelled(instance, Set.of(instance.root()));
    }

    void markFelled(PrefabTreeInstance instance, Set<BlockPos> stump) {
		for (BlockPos pos : instance.members()) {
			byMember.remove(pos);
		}
		instance.markFelled();
		instance.members().addAll(stump);
        for (var pos : stump) byMember.put(pos, instance);
		setDirty();
	}

	public void unregister(PrefabTreeInstance instance) {
        seasonalRoots.remove(instance.root());
		changingRoots.remove(instance.root());
		byRoot.remove(instance.root());
		for (BlockPos pos : instance.members()) {
			byMember.remove(pos);
		}
		setDirty();
	}

	@SuppressWarnings("null")
	@Override
	public CompoundTag save(@SuppressWarnings("null") CompoundTag tag) { net.minecraft.core.HolderLookup.Provider provider = com.stardew.craft.port.PortRegistries.lookup();
		ListTag list = new ListTag();
		for (PrefabTreeInstance instance : byRoot.values()) {
			CompoundTag t = new CompoundTag();
			t.putLong("Root", instance.root().asLong());
			t.putString("Species", instance.species());
			t.putInt("Variant", instance.variant());
			t.putBoolean("Felled", instance.felled());
            if (instance.leafless) t.putBoolean("Leafless", true);
            if (instance.winterDormant) t.putBoolean("WinterDormant", true);
			t.putBoolean("Moss", instance.mossy);
            t.putInt("GrowthStage", instance.growthStage);
            if (instance.conversionDay != 0) {
                t.putInt("ConversionDay", instance.conversionDay);
                t.putInt("OriginalVariant", instance.originalVariant);
                t.putBoolean("RemoveAfterRain", instance.removeAfterRain);
            }
			t.putInt("BombDamage", instance.bombDamage());
			long[] members = new long[instance.members().size()];
			int i = 0;
			for (BlockPos pos : instance.members()) {
				members[i++] = pos.asLong();
			}
			t.putLongArray("Members", members);
			list.add(t);
		}
		tag.put("Trees", list);
        tag.putInt("LastMossDay", lastMossDay);
        tag.putInt("GreenRainSiteDay", siteDay);
        tag.putLongArray("GreenRainSites", visitedSites.stream().mapToLong(BlockPos::asLong).toArray());
        tag.putLongArray("PendingMoss", pendingMoss.values().stream().flatMap(Set::stream).mapToLong(BlockPos::asLong).toArray());
		return tag;
	}

	public static PrefabTreeRegistry load(CompoundTag tag, HolderLookup.Provider provider) {
		PrefabTreeRegistry data = new PrefabTreeRegistry();
		ListTag list = tag.getList("Trees", Tag.TAG_COMPOUND);
		for (int i = 0; i < list.size(); i++) {
			CompoundTag t = list.getCompound(i);
			BlockPos root = BlockPos.of(t.getLong("Root"));
			String species = t.getString("Species");
			int variant = t.getInt("Variant");
			boolean felled = t.getBoolean("Felled");
			Set<BlockPos> members = new HashSet<>();
			for (long packed : t.getLongArray("Members")) {
				members.add(BlockPos.of(packed));
			}
			members.add(root);
			var instance = new PrefabTreeInstance(root, species, variant, members, felled);
            instance.leafless = t.getBoolean("Leafless");
            instance.winterDormant = felled && t.getBoolean("WinterDormant");
			instance.setBombDamage(t.getInt("BombDamage"));
			instance.mossy = t.getBoolean("Moss");
            if (t.contains("GrowthStage", Tag.TAG_INT)) instance.growthStage = com.stardew.craft.port.PortJava.clamp(t.getInt("GrowthStage"), 5, 15);
            instance.conversionDay = t.getInt("ConversionDay");
            instance.originalVariant = t.getInt("OriginalVariant");
            instance.removeAfterRain = t.getBoolean("RemoveAfterRain");
			data.index(instance);
		}
        data.lastMossDay = tag.getInt("LastMossDay");
        data.siteDay = tag.getInt("GreenRainSiteDay");
        for (long packed : tag.getLongArray("GreenRainSites")) data.visitedSites.add(BlockPos.of(packed));
        for (long packed : tag.getLongArray("PendingMoss")) {
            var pos = BlockPos.of(packed);
            data.pendingMoss.computeIfAbsent(new net.minecraft.world.level.ChunkPos(pos).toLong(), key -> new HashSet<>()).add(pos);
        }
        return data;
	}
}
