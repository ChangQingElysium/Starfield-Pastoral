package com.stardew.craft.gingerisland;

import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.farm.FarmInstance;
import com.stardew.craft.time.StardewTimeManager;
import com.stardew.craft.util.StardewDeterministicRandom;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.LevelTickEvent;

/** IslandNorthCave1 has forced indoor forage and a permanent summer season. */
@EventBusSubscriber(modid = "stardewcraft")
public final class ProfessorCaveForage {
    private static final BlockPos MIN = new BlockPos(147, 50, 1815);
    private static final BlockPos MAX = new BlockPos(161, 50, 1823);
    private static final List<Supplier<? extends Block>> MUSHROOMS = List.of(ModBlocks.FORAGE_CHANTERELLE,
            ModBlocks.FORAGE_COMMON_MUSHROOM, ModBlocks.FORAGE_RED_MUSHROOM, ModBlocks.FORAGE_PURPLE_MUSHROOM);

    public static boolean mushroom(ServerLevel level, BlockPos pos, BlockState state) {
        return pos.getY() == MIN.getY() && ProfessorCave.indoors(level, pos)
                && MUSHROOMS.stream().anyMatch(block -> state.is(block.get()));
    }

    public static boolean mayPick(ServerPlayer player) {
        var work = IslandParrotWorks.DIG_SITE;
        var level = player.serverLevel();
        var farm = level.dimension() == IslandInstanceSlots.DIMENSION ? work.farmAt(level, player.blockPosition()) : work.farm(level);
        return farm.filter(work::completed).filter(ProfessorCave::open)
                .filter(candidate -> IslandContext.canModify(player, candidate.getInstanceId())).isPresent();
    }

    @SubscribeEvent
    public static void tick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.getGameTime() % 20 != 0) return;
        if (level.dimension() == ModDimensions.STARDEW_VALLEY) {
            tick(level, BlockPos.ZERO);
            return;
        }
        if (level.dimension() != IslandInstanceSlots.DIMENSION) return;
        var sites = IslandInstanceSlots.get(level.getServer());
        var seen = new java.util.HashSet<BlockPos>();
        for (var player : level.players()) {
            var at = player.blockPosition();
            var offset = IslandInstanceSlots.translation(level, at);
            // Slot 0 has a zero offset, so ownership (not the offset) identifies a site.
            if (sites.owner(at).isEmpty() || !seen.add(offset)) continue;
            tick(level, offset);
        }
    }

    private static void tick(ServerLevel level, BlockPos offset) {
        if (!level.hasNearbyAlivePlayer(156 + offset.getX(), 54 + offset.getY(), 1824 + offset.getZ(), 20)
                || !level.hasChunksAt(MIN.offset(offset), MAX.offset(offset))) return;
        var work = IslandParrotWorks.DIG_SITE;
        var farm = level.dimension() == IslandInstanceSlots.DIMENSION ? work.farmAt(level, MIN.offset(offset)) : work.farm(level);
        farm.filter(work::completed).filter(ProfessorCave::open)
                .ifPresent(host -> refresh(level, host, StardewTimeManager.get().getAbsoluteDay(), offset));
    }

    static void refresh(ServerLevel level, FarmInstance farm, int today) {
        refresh(level, farm, today, BlockPos.ZERO);
    }

    /** Saved sites are real positions in the copy that the farm owns. */
    private static void refresh(ServerLevel level, FarmInstance farm, int today, BlockPos offset) {
        var storage = level.getServer().getCommandStorage();
        var id = farm.getInstanceId();
        var key = new ResourceLocation("stardewcraft", "north_cave_mushrooms/" + id);
        var saved = storage.get(key);
        int last = saved.getInt("Day");
        if (last >= today) return;
        var entries = saved.getCompound("Sites").copy();
        for (var site : List.copyOf(entries.getAllKeys())) {
            var pos = BlockPos.of(Long.parseLong(site));
            if (!level.getBlockState(pos).is(MUSHROOMS.get(entries.getInt(site)).get())) entries.remove(site);
        }
        // Sunday's clear makes all missed days before the latest Sunday irrelevant.
        for (int day = Math.max(last + 1, today - today % 7); day <= today; day++) {
            if (day % 7 == 0) {
                for (var site : entries.getAllKeys()) level.removeBlock(BlockPos.of(Long.parseLong(site)), false);
                entries = new CompoundTag();
            }
            int passes = 1 + (day % 7 == 0 ? 2 : 0) + (day % 28 == 1 ? 1 : 0) + (day < 4 ? 1 : 0);
            for (int i = 0; i < passes && entries.size() < 6; i++) {
                // GameLocation.spawnObjects creates a fresh day/save generator on every invocation.
                var random = StardewDeterministicRandom.create(day, level.getSeed(), id.getLeastSignificantBits());
                int slots = Math.min(6 - entries.size(), 1 + random.nextInt(4));
                for (int n = 0; n < slots; n++) place(level, random, entries, offset);
            }
        }
        var result = saved.copy();
        result.putInt("Day", today);
        result.put("Sites", entries);
        storage.set(key, result);
    }

    private static void place(ServerLevel level, StardewDeterministicRandom random, CompoundTag entries, BlockPos offset) {
        for (int attempt = 0; attempt < 11; attempt++) {
            var pos = MIN.offset(random.nextInt(MAX.getX() - MIN.getX() + 1), 0, random.nextInt(MAX.getZ() - MIN.getZ() + 1)).offset(offset);
            if (pos.equals(Fizz.STAND.offset(offset)) || !level.isEmptyBlock(pos) || !level.getBlockState(pos.below()).is(ModBlocks.MINE_EARTH_DARK_LOOSE_SOIL.get())
                    || !level.isUnobstructed(null, Shapes.block().move(pos.getX(), pos.getY(), pos.getZ()))) continue;
            int variant = random.nextInt(MUSHROOMS.size());
            if (random.nextDouble() < .9 && level.setBlock(pos, MUSHROOMS.get(variant).get().defaultBlockState(), Block.UPDATE_ALL)) {
                entries.putInt(Long.toString(pos.asLong()), variant);
                return;
            }
        }
    }

    private ProfessorCaveForage() {}
}
