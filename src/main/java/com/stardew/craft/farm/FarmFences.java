package com.stardew.craft.farm;

import com.stardew.craft.block.decor.FarmFenceGateBlock;
import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.block.decor.RuralFenceBlock;
import com.stardew.craft.block.decor.RuralFenceBlock.Material;
import com.stardew.craft.building.runtime.BuildingProtection;
import com.stardew.craft.core.FarmAreaResolver;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.time.StardewTimeManager;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

/** Player-built outdoor fence posts. Town railings and schematic cells have no wear record. */
public final class FarmFences {
    private record Post(Material material, boolean gate, long renewedAt, double lifetime) {
        double health(long wear) { return lifetime - (wear - renewedAt) / 1440.0; }
        int condition(long wear) {
            if (health(wear) <= 1) return RuralFenceBlock.BROKEN;
            return wear - renewedAt >= 720 ? RuralFenceBlock.WORN : RuralFenceBlock.FRESH;
        }
    }
    private final Map<BlockPos, Post> posts = new LinkedHashMap<>();
    private long wearMinutes;
    private long lastUpdate = -1;
    private int repairedDay = -1;

    public boolean repaired(int day) { return repairedDay == day; }

    private static FarmInstance at(ServerLevel level, BlockPos pos) {
        if (level.dimension() != ModDimensions.STARDEW_VALLEY) return null;
        var farm = FarmAreaResolver.getFarmAt(pos);
        return farm != null && farm.contains(pos) ? farm : null;
    }

    private static void dirty(ServerLevel level) { FarmInstanceRegistry.get(level.getServer()).setDirty(); }

    public static void placed(ServerLevel level, BlockPos pos, BlockState state) {
        var farm = at(level, pos);
        if (farm == null || BuildingProtection.protects(level,pos)
                || !FarmChoreTiles.outdoors(level, farm, pos)) return;
        var fences = farm.fences();
        Post post;
        if (state.getBlock() instanceof FarmFenceGateBlock) {
            post = new Post(Material.GATE, true, fences.wearMinutes, Material.GATE.health * 4);
        } else if (state.getBlock() instanceof RuralFenceBlock block && block.material() != Material.DECORATIVE) {
            post = fences.renew(block.material(), false, level.random, false);
        } else return;
        fences.posts.put(pos.immutable(), post);
        dirty(level);
    }

    public static boolean convertToGate(ServerLevel level, BlockPos pos, BlockState gate) {
        if (BuildingProtection.protects(level, pos) || BuildingProtection.protects(level, pos.above())
                || !gate.canSurvive(level,pos)) return false;
        var farm = at(level, pos);
        var old = farm == null ? null : farm.fences().posts.get(pos);
        if (old != null) {
            int condition = old.condition(farm.fences().wearMinutes);
            gate = gate.setValue(RuralFenceBlock.CONDITION, condition);
        }
        if (!level.setBlockAndUpdate(pos, gate)) return false;
        if (old == null) placed(level,pos,gate);
        else {
            farm.fences().posts.put(pos.immutable(), new Post(old.material, true, old.renewedAt, old.lifetime));
            dirty(level);
        }
        return true;
    }

    public static void removed(ServerLevel level, BlockPos pos) {
        var farm = at(level, pos);
        if (farm != null && farm.fences().posts.remove(pos) != null) dirty(level);
    }

    private Post renew(Material material, boolean gate, RandomSource random, boolean manual) {
        double adjustment = gate ? 0 : manual ? material.minRepairAdjustment
                + random.nextFloat() * (material.maxRepairAdjustment - material.minRepairAdjustment)
                : (random.nextInt(201) - 100) / 100.0;
        return new Post(material, gate, wearMinutes, (material.health + adjustment) * 2);
    }

    private static boolean matches(BlockState state, Post post) {
        if (post.gate) return state.getBlock() instanceof FarmFenceGateBlock;
        return state.getBlock() instanceof RuralFenceBlock block && block.material() == post.material
                && state.getValue(MapDecorStaticBlock.PART) == MapDecorStaticBlock.Part.MAIN;
    }

    public static boolean manualRepair(ServerLevel level, BlockPos pos) {
        var farm = at(level,pos);
        if (farm == null || BuildingProtection.protects(level,pos)) return false;
        var fences = farm.fences();
        var post = fences.posts.get(pos);
        if (post == null || !matches(level.getBlockState(pos),post) || post.health(fences.wearMinutes) > 1) return false;
        fences.reset(level,pos,post,true);
        dirty(level);
        return true;
    }

    public static boolean repairGate(ServerLevel level, BlockPos pos, ItemStack stack) {
        var farm = at(level,pos);
        if (farm == null) return false;
        var post = farm.fences().posts.get(pos);
        if (post == null || !post.gate) return false;
        var repairItem = switch (post.material) {
            case WOOD -> ModItems.WOOD_FENCE.get();
            case HARDWOOD -> ModItems.HARDWOOD_FENCE.get();
            case STONE -> ModItems.STONE_FENCE.get();
            case IRON -> ModItems.IRON_FENCE.get();
            default -> ModItems.FARM_GATE.get();
        };
        return stack.is(repairItem) && manualRepair(level,pos);
    }

    private void reset(ServerLevel level, BlockPos pos, Post old, boolean manual) {
        posts.put(pos, renew(old.material, old.gate, level.random, manual));
        updateCondition(level,pos,level.getBlockState(pos),RuralFenceBlock.FRESH);
    }

    private static void updateCondition(ServerLevel level, BlockPos pos, BlockState state, int condition) {
        if (state.getBlock() instanceof FarmFenceGateBlock gate) gate.setCondition(level,pos,state,condition);
        else ((RuralFenceBlock)state.getBlock()).setCondition(level,pos,state,condition);
    }

    public static void passTime(ServerLevel level, int minutes) {
        if (level == null || minutes <= 0) return;
        var clock = StardewTimeManager.get();
        int time = clock.getCurrentTime();
        long stamp = (long)clock.getAbsoluteDay()*1600 + time/10*10;
        for (var farm : FarmInstanceRegistry.get(level.getServer()).getAllFarms()) {
            var fences = farm.fences();
            if (fences.posts.isEmpty() || fences.lastUpdate == stamp || !FarmDailyProcessHelper.shouldProcessFarm(level,farm)) continue;
            fences.lastUpdate = stamp;
            boolean decay = !farm.hasActiveGoldClock();
            long before = fences.wearMinutes;
            if (decay) fences.wearMinutes += minutes;
            boolean removalWindow = decay && (time <= 370 || time > 1080);
            // Expiration can remove both halves and call back into the registry.
            for (var entry : List.copyOf(fences.posts.entrySet())) {
                var pos = entry.getKey();
                var post = entry.getValue();
                boolean expired = removalWindow && post.health(fences.wearMinutes) <= -1;
                // Bring a distant post into sync only when its block state actually changes.
                if (post.condition(before) != post.condition(fences.wearMinutes) || expired || level.hasChunkAt(pos))
                    fences.refresh(level,pos,post,expired);
            }
            dirty(level);
        }
    }

    private void refresh(ServerLevel level, BlockPos pos, Post post, boolean removeExpired) {
        var state = level.getBlockState(pos);
        if (matches(state, post) && !removeExpired && state.getValue(RuralFenceBlock.CONDITION) == post.condition(wearMinutes)) return;
        if (!matches(state, post) || BuildingProtection.protects(level, pos)) {
            posts.remove(pos);
            return;
        }
        if (removeExpired && post.health(wearMinutes) <= -1) {
            MapDecorStaticBlock.runWithDropsSuppressed(() -> level.removeBlock(pos,false));
            return;
        }
        updateCondition(level,pos,state,post.condition(wearMinutes));
    }

    public boolean repairNearby(ServerLevel level, FarmInstance farm, int day) {
        if (repaired(day) || posts.isEmpty()) return false;
        var candidates = new LinkedHashSet<BlockPos>();
        for (var pos : posts.keySet()) {
            if (FarmChoreTiles.outdoors(level, farm, pos)) candidates.add(pos);
        }
        if (candidates.isEmpty()) return false;
        FarmChoreTiles.visit(level, farm, FarmChoreTiles.Kind.OBJECT, candidates::add);
        var objects = new ArrayList<>(candidates);
        // The original selects from all objects, with replacement, up to fifty times.
        for (int i=0; i<Math.min(50,objects.size()); i++) {
            var anchor = objects.get(level.random.nextInt(objects.size()));
            var picked = posts.get(anchor);
            if (picked == null) continue;
            if (!validForRepair(level,anchor,picked)) continue;
            for (var entry : List.copyOf(posts.entrySet())) {
                var pos = entry.getKey();
                int dx = pos.getX()-anchor.getX(), dz = pos.getZ()-anchor.getZ();
                if (dx >= -10 && dx < 10 && dz >= -10 && dz < 10 && candidates.contains(pos) && validForRepair(level,pos,entry.getValue()))
                    reset(level,pos,entry.getValue(),false);
            }
            repairedDay = day;
            dirty(level);
            return true;
        }
        return false;
    }

    private boolean validForRepair(ServerLevel level, BlockPos pos, Post post) {
        // Only load registered posts inside the selected household's patch.
        var state = level.getBlockState(pos);
        if (!matches(state,post) || BuildingProtection.protects(level,pos)) {
            posts.remove(pos);
            dirty(level);
            return false;
        }
        return true;
    }

    CompoundTag save() {
        var tag = new CompoundTag();
        tag.putLong("WearMinutes",wearMinutes);
        tag.putLong("LastUpdate",lastUpdate);
        tag.putInt("RepairedDay",repairedDay);
        var list = new ListTag();
        posts.forEach((pos,post) -> {
            var item = new CompoundTag();
            item.putLong("Pos",pos.asLong());
            item.putString("Material", post.material.name());
            item.putBoolean("Hardwood",post.material == Material.HARDWOOD);
            item.putBoolean("Gate",post.gate);
            item.putDouble("Lifetime",post.lifetime);
            item.putLong("RenewedAt",post.renewedAt);
            list.add(item);
        });
        tag.put("Posts",list);
        return tag;
    }

    static FarmFences load(CompoundTag tag) {
        var result = new FarmFences();
        if (!tag.contains("Posts",Tag.TAG_LIST)) return result;
        result.wearMinutes = tag.getLong("WearMinutes");
        result.lastUpdate = tag.getLong("LastUpdate");
        result.repairedDay = tag.getInt("RepairedDay");
        for (var element : tag.getList("Posts",Tag.TAG_COMPOUND)) {
            var entry = (CompoundTag)element;
            Material material = switch (entry.getString("Material")) {
                case "STONE" -> Material.STONE;
                case "WOOD" -> Material.WOOD;
                case "HARDWOOD" -> Material.HARDWOOD;
                case "IRON" -> Material.IRON;
                case "GATE" -> Material.GATE;
                default -> entry.getBoolean("Hardwood") ? Material.HARDWOOD : Material.WOOD;
            };
            result.posts.put(BlockPos.of(entry.getLong("Pos")), new Post(material, entry.getBoolean("Gate"),
                    entry.getLong("RenewedAt"), entry.getDouble("Lifetime")));
        }
        return result;
    }
}
