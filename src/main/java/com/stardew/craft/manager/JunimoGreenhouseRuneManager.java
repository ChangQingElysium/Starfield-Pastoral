package com.stardew.craft.manager;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.block.utility.JunimoGreenhouseRuneBlock;
import com.stardew.craft.farming.SeasonLocationRules;
import com.stardew.craft.time.StardewTimeManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.event.level.ChunkEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

@EventBusSubscriber(modid = StardewCraft.MODID)
public class JunimoGreenhouseRuneManager extends SavedData {
    private static final String DATA_NAME = "stardew_junimo_greenhouse_rune";
    private static final int HORIZONTAL_RANGE = 3;
    private static final int VERTICAL_RANGE = 2;
    private final Map<GlobalPos, Integer> runes = new HashMap<>();
    // Old saves recorded no dimension. Only a matching physical rune can claim an old record.
    private final Map<BlockPos, Integer> legacy = new HashMap<>();
    private static boolean seasonRuleRegistered;

    public void addRune(ServerLevel level, BlockPos pos, int season) {
        runes.put(GlobalPos.of(level.dimension(), pos.immutable()), season);
        setDirty();
    }

    public void removeRune(ServerLevel level, BlockPos pos) {
        if (runes.remove(GlobalPos.of(level.dimension(), pos)) != null) setDirty();
    }

    public static boolean isInRuneRange(Level level, BlockPos pos) {
        if (level instanceof ServerLevel server) {
            for (var rune : get(server).runes.keySet()) {
                if (rune.dimension().equals(level.dimension()) && isNearby(rune.pos(), pos)
                        && (!level.hasChunkAt(rune.pos()) || isRune(level.getBlockState(rune.pos())))) return true;
            }
            return false;
        }
        for (var cell : BlockPos.betweenClosed(pos.offset(-HORIZONTAL_RANGE, -VERTICAL_RANGE, -HORIZONTAL_RANGE),
                pos.offset(HORIZONTAL_RANGE, VERTICAL_RANGE, HORIZONTAL_RANGE))) {
            if (level.isLoaded(cell) && isRune(level.getBlockState(cell))) return true;
        }
        return false;
    }

    private static boolean isNearby(BlockPos rune, BlockPos pos) {
        return Math.abs(pos.getX() - rune.getX()) <= HORIZONTAL_RANGE
                && Math.abs(pos.getZ() - rune.getZ()) <= HORIZONTAL_RANGE
                && Math.abs(pos.getY() - rune.getY()) <= VERTICAL_RANGE;
    }

    private static boolean isRune(BlockState state) {
        return state.getBlock() instanceof JunimoGreenhouseRuneBlock;
    }

    public Set<BlockPos> getAllRunePositions() {
        var positions = new HashSet<>(legacy.keySet());
        runes.keySet().forEach(rune -> positions.add(rune.pos()));
        return Set.copyOf(positions);
    }

    /** End protection everywhere before growing crops. Sleeping chunks lose the physical rune on load. */
    public void removeExpiredRunes(ServerLevel level, int currentSeason) {
        if (legacy.values().removeIf(season -> season != currentSeason)) setDirty();
        var expired = new ArrayList<GlobalPos>();
        runes.forEach((pos, season) -> { if (season != currentSeason) expired.add(pos); });
        for (var rune : expired) {
            runes.remove(rune);
            var world = level.getServer().getLevel(rune.dimension());
            if (world != null && world.hasChunkAt(rune.pos()) && isRune(world.getBlockState(rune.pos()))) {
                world.removeBlock(rune.pos(), false);
            }
        }
        if (!expired.isEmpty()) setDirty();
    }

    @SubscribeEvent
    public static void onChunkLoad(ChunkEvent.Load event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !(event.getChunk() instanceof LevelChunk chunk)) return;
        var sections = chunk.getSections();
        for (int i = 0; i < sections.length; i++) {
            if (!sections[i].maybeHas(JunimoGreenhouseRuneManager::isRune)) continue;
            int section = i;
            level.getServer().tell(new TickTask(level.getServer().getTickCount() + 1, () -> {
                if (level.getChunkSource().getChunkNow(chunk.getPos().x, chunk.getPos().z) == chunk) {
                    get(level).reconcileSection(level, chunk, section, StardewTimeManager.get().getCurrentSeason());
                }
            }));
        }
    }

    private void reconcileSection(ServerLevel level, LevelChunk chunk, int index, int currentSeason) {
        var section = chunk.getSections()[index];
        int baseY = chunk.getMinBuildHeight() + index * 16;
        for (int x = 0; x < 16; x++) for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) {
            if (!isRune(section.getBlockState(x, y, z))) continue;
            var pos = new BlockPos(chunk.getPos().getMinBlockX() + x, baseY + y, chunk.getPos().getMinBlockZ() + z);
            var key = GlobalPos.of(level.dimension(), pos);
            Integer savedSeason = runes.get(key);
            if (savedSeason == null) savedSeason = legacy.get(pos);
            if (savedSeason == null || savedSeason != currentSeason) level.removeBlock(pos, false);
            else if (!runes.containsKey(key)) addRune(level, pos, savedSeason);
        }
    }

    public static void registerSeasonRule() {
        if (seasonRuleRegistered) return;
        SeasonLocationRules.registerIgnoreSeasonsRule(JunimoGreenhouseRuneManager::isInRuneRange);
        seasonRuleRegistered = true;
    }

    @Override
    public CompoundTag save(CompoundTag tag) { net.minecraft.core.HolderLookup.Provider provider = com.stardew.craft.port.PortRegistries.lookup();
        ListTag list = new ListTag();
        runes.forEach((pos, season) -> {
            var entry = entry(pos.pos(), season);
            entry.putString("Dimension", pos.dimension().location().toString());
            list.add(entry);
        });
        legacy.forEach((pos, season) -> list.add(entry(pos, season)));
        tag.put("Runes", list);
        return tag;
    }

    private static CompoundTag entry(BlockPos pos, int season) {
        var tag = new CompoundTag();
        tag.put("Pos", com.stardew.craft.port.PortNbtUtils.writeBlockPos(pos));
        tag.putInt("Season", season);
        return tag;
    }

    public static JunimoGreenhouseRuneManager load(CompoundTag tag, HolderLookup.Provider provider) {
        var manager = new JunimoGreenhouseRuneManager();
        for (var raw : tag.getList("Runes", Tag.TAG_COMPOUND)) {
            var entry = (CompoundTag) raw;
            var pos = com.stardew.craft.port.PortNbtUtils.readBlockPos(entry, "Pos");
            if (pos.isEmpty() || !entry.contains("Season", Tag.TAG_INT)) continue;
            int season = entry.getInt("Season");
            if (!entry.contains("Dimension")) manager.legacy.put(pos.get(), season);
            else {
                var id = ResourceLocation.tryParse(entry.getString("Dimension"));
                if (id != null) manager.runes.put(GlobalPos.of(ResourceKey.create(Registries.DIMENSION, id), pos.get()), season);
            }
        }
        return manager;
    }

    public static JunimoGreenhouseRuneManager get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(
                com.stardew.craft.port.PortSavedData.loader(new com.stardew.craft.port.PortSavedData.Factory<>(JunimoGreenhouseRuneManager::new, JunimoGreenhouseRuneManager::load, null)), com.stardew.craft.port.PortSavedData.constructor(new com.stardew.craft.port.PortSavedData.Factory<>(JunimoGreenhouseRuneManager::new, JunimoGreenhouseRuneManager::load, null)), DATA_NAME);
    }
}
