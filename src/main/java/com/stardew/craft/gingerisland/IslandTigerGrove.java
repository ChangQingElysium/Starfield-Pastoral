package com.stardew.craft.gingerisland;

import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.entity.monster.GreenSlimeEntity;
import com.stardew.craft.mining.GoldenWalnutData;
import com.stardew.craft.monster.MonsterFactory;
import com.stardew.craft.monster.MonsterSpawnContext;
import com.stardew.craft.time.StardewTimeManager;
import com.stardew.craft.util.StardewDeterministicRandom;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.LevelTickEvent;

import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** The population belongs to the grove's farm and date, even while individual slimes are unloaded. */
@EventBusSubscriber(modid = "stardewcraft")
public final class IslandTigerGrove {
    static final BlockPos START = new BlockPos(100, 63, 1862);
    private static final int WIDTH = 19;
    private static final int DEPTH = 8;
    static final BlockPos END = START.offset(WIDTH - 1, 0, DEPTH - 1);
    private static final BlockPos CENTER = START.offset(WIDTH / 2, 0, DEPTH / 2);
    static final String WALNUT = "TigerSlimeNut";
    private static final String OWNER = "StardewTigerGroveFarm";
    private static final String DATE = "StardewTigerGroveDay";

    private IslandTigerGrove() {}

    @SubscribeEvent
    public static void tick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.getGameTime() % 20 != 0) return;
        if (level.dimension().equals(ModDimensions.STARDEW_VALLEY)) {
            if (level.hasNearbyAlivePlayer(CENTER.getX() + .5, CENTER.getY(), CENTER.getZ() + .5, 40)) refresh(level);
        } else if (level.dimension().equals(IslandInstanceSlots.DIMENSION)) {
            var seen = new HashSet<BlockPos>();
            for (var player : level.players()) {
                var offset = IslandInstanceSlots.translation(level, player.blockPosition());
                if (IslandInstanceSlots.get(level.getServer()).owner(player.blockPosition()).isEmpty() || !seen.add(offset)) continue;
                var center = CENTER.offset(offset);
                if (level.hasNearbyAlivePlayer(center.getX() + .5, center.getY(), center.getZ() + .5, 40)) refresh(level, offset);
            }
        }
    }

    static void refresh(ServerLevel level) {
        if (!level.dimension().equals(ModDimensions.STARDEW_VALLEY)) return;
        refresh(level, BlockPos.ZERO);
    }

    private static void refresh(ServerLevel level, BlockPos offset) {
        var start = START.offset(offset);
        if (!level.hasChunkAt(start) || !level.hasChunkAt(END.offset(offset))
                || !ready(level, start) || !ready(level, END.offset(offset))) return;
        var owner = (level.dimension() != IslandInstanceSlots.DIMENSION ? IslandParrotWorks.WEST.farm(level) : IslandContext.farm(level, start))
                .filter(IslandParrotWorks.WEST::completed);
        if (owner.isEmpty()) return;
        // The grove clue fitting still addresses the authored copy only.
        if (level.dimension().equals(ModDimensions.STARDEW_VALLEY)) IslandBuriedTreasure.fitGroveClue(level);
        if (level.getDifficulty() == Difficulty.PEACEFUL) return;
        UUID farm = owner.get().getInstanceId();
        int day = StardewTimeManager.get().getAbsoluteDay();
        if (state(level, farm).getInt("Day") >= day) return;

        var cohort = new Cohort(farm, day);
        var members = new LinkedHashSet<UUID>();
        var chosen = new HashSet<BlockPos>();
        var random = StardewDeterministicRandom.create(level.getSeed(), day, farm.getMostSignificantBits(),
                farm.getLeastSignificantBits(), 12);
        var context = MonsterSpawnContext.capture(level, MonsterSpawnContext.Source.WORLD, 1);
        for (int i = 0; i < 5; i++) {
            var pos = start.offset(random.nextInt(WIDTH), 0, random.nextInt(DEPTH));
            if (!chosen.add(pos) || !level.isEmptyBlock(pos) || !level.isEmptyBlock(pos.above())
                    || !level.getBlockState(pos.below()).is(ModBlocks.GRASS_BLOCK.get())
                    || IslandWeather.host(level, pos).filter(farm::equals).isEmpty()
                    || VolcanoEncounters.occupied(level, pos)) continue;

            var slime = ModEntities.TIGER_SLIME.get().create(level);
            if (slime == null) continue;
            slime.moveTo(pos.getX() + .5, pos.getY(), pos.getZ() + .5, level.getRandom().nextFloat() * 360, 0);
            slime.initialize(context);
            if (!level.noCollision(slime, slime.getBoundingBox()) || level.containsAnyLiquid(slime.getBoundingBox())) continue;
            cohort.mark(slime);
            if (MonsterFactory.add(level, slime)) members.add(slime.getUUID());
        }
        save(level, cohort, members);
    }

    public static boolean expired(GreenSlimeEntity slime) {
        if (!(slime.level() instanceof ServerLevel level)) return false;
        var entry = cohort(slime);
        return entry != null && (!level.dimension().equals(ModDimensions.STARDEW_VALLEY)
                && !level.dimension().equals(IslandInstanceSlots.DIMENSION)
                || entry.day != StardewTimeManager.get().getAbsoluteDay());
    }

    /** Keep the native mating behavior and enroll children in the same day's population. */
    public static boolean mayMate(GreenSlimeEntity first, GreenSlimeEntity second) {
        return java.util.Objects.equals(cohort(first), cohort(second));
    }

    public static void offspringAdded(GreenSlimeEntity parent, GreenSlimeEntity child, ServerLevel level) {
        var entry = cohort(parent);
        if (entry == null || expired(parent)) return;
        var members = members(level, entry);
        if (!members.contains(parent.getUUID())) return;
        entry.mark(child);
        members.add(child.getUUID());
        save(level, entry, members);
    }

    public static void onFinalDeath(GreenSlimeEntity slime, DamageSource source) {
        var entry = cohort(slime);
        if (entry == null || !(slime.level() instanceof ServerLevel level) || expired(slime)) return;
        var members = members(level, entry);
        if (!members.remove(slime.getUUID())) return;
        save(level, entry, members);

        if (!(source.getEntity() instanceof ServerPlayer) && !(slime.getKillCredit() instanceof ServerPlayer)) return;
        var spot = slime.blockPosition();
        var walnuts = GoldenWalnutData.get(level.getServer(), entry.farm);
        if (members.isEmpty() && walnuts.limitedDrops(WALNUT) == 0
                && WalnutDebris.tryReward(level, spot, 1, Optional.of(entry.farm))) {
            walnuts.reserveLimitedDrop(WALNUT, 1);
        }
    }

    private static boolean ready(ServerLevel level, BlockPos pos) {
        return level.isPositionEntityTicking(pos) && level.areEntitiesLoaded(ChunkPos.asLong(pos));
    }

    private static Cohort cohort(GreenSlimeEntity slime) {
        var data = slime.getPersistentData();
        return data.hasUUID(OWNER) ? new Cohort(data.getUUID(OWNER), data.getInt(DATE)) : null;
    }

    private static CompoundTag state(ServerLevel level, UUID farm) {
        return level.getServer().getCommandStorage().get(key(farm));
    }

    private static Set<UUID> members(ServerLevel level, Cohort cohort) {
        var state = state(level, cohort.farm);
        var members = new LinkedHashSet<UUID>();
        if (state.getInt("Day") == cohort.day) {
            for (var id : state.getList("Alive", Tag.TAG_INT_ARRAY)) members.add(NbtUtils.loadUUID(id));
        }
        return members;
    }

    private static void save(ServerLevel level, Cohort cohort, Set<UUID> members) {
        var state = new CompoundTag();
        state.putInt("Day", cohort.day);
        var ids = new ListTag();
        members.forEach(id -> ids.add(NbtUtils.createUUID(id)));
        state.put("Alive", ids);
        level.getServer().getCommandStorage().set(key(cohort.farm), state);
    }

    private static ResourceLocation key(UUID farm) {
        return new ResourceLocation("stardewcraft", "tiger_grove/" + farm);
    }

    private record Cohort(UUID farm, int day) {
        void mark(GreenSlimeEntity slime) {
            slime.getPersistentData().putUUID(OWNER, farm);
            slime.getPersistentData().putInt(DATE, day);
            slime.setPersistenceRequired();
        }
    }
}
