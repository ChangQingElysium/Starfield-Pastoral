package com.stardew.craft.gingerisland;

import com.stardew.craft.port.PortEntities;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.mine.MineStoneBlock;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.farm.FarmInstanceRegistry;
import com.stardew.craft.time.StardewTimeManager;
import com.stardew.craft.util.StardewDeterministicRandom;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.LevelTickEvent;

import java.util.UUID;
import java.util.function.Predicate;

/** The dry margins of the authored tide pools and the debris beach east of the river mouth. */
@EventBusSubscriber(modid = "stardewcraft")
public final class IslandWestShore {
    private static final int SURFACE = 60;
    private static final Shore MUSSELS = new Shore(112, 1911, 43, 8);
    private static final Shore POOLS = new Shore(85, 1909, 28, 16);
    // Source tide pools (20,71,28,16) intersect the weekly farm exclusion (31,3,77,70).
    private static final Shore WEEKLY_KEEP = new Shore(POOLS.x + 11, POOLS.z, 17, 2);
    private static boolean island(ServerLevel level) {
        return level.dimension() == ModDimensions.STARDEW_VALLEY || level.dimension() == IslandInstanceSlots.DIMENSION;
    }


    private IslandWestShore() {}

    public static boolean isMusselBeach(ServerLevel level, BlockPos pos) {
        return island(level) && MUSSELS.contains(pos.subtract(IslandInstanceSlots.translation(level,pos)));
    }

    public static boolean isHarvest(ServerLevel level, BlockPos pos, BlockState state) {
        return (isMusselBeach(level, pos) && state.is(ModBlocks.MINE_STONE_25.get())) || isTideForage(level, pos, state);
    }

    public static boolean isTideForage(ServerLevel level, BlockPos pos, BlockState state) {
        return island(level) && POOLS.contains(pos.subtract(IslandInstanceSlots.translation(level,pos))) && tideForage(state);
    }

    public static boolean canHarvest(ServerPlayer player, BlockPos pos) {
        return canHarvest(player, pos, false);
    }

    public static boolean canHarvest(ServerPlayer player, BlockPos pos, boolean notifyPlayer) {
        var level = player.serverLevel();
        var host = IslandWeather.host(level,pos).map(id -> FarmInstanceRegistry.get(level.getServer()).getFarmByInstanceId(id)).filter(IslandParrotWorks.WEST::completed)
                .map(com.stardew.craft.farm.FarmInstance::getInstanceId)
                .filter(farm -> belongsTo(level, pos, farm) && IslandContext.canModify(player, farm));
        if (host.isEmpty()) {
            if (notifyPlayer) com.stardew.craft.network.GlobalHudMessagePayload.sendTo(player,
                    net.minecraft.network.chat.Component.translatable("stardewcraft.farm.protected"));
            return false;
        }
        var storage = level.getServer().getCommandStorage();
        var key = ledger(host.get());
        int today = StardewTimeManager.get().getAbsoluteDay();
        if (storage.get(key).getInt("Day") >= today) return true;
        if (!PortEntities.canInteractWithBlock(player, pos, 0)) return false;
        var original = level.getBlockState(pos);
        // At minimum view distance the opposite shore can be outside the loaded square.
        // Read its few chunks on local interaction only. No ticking tickets are retained.
        var offset = IslandInstanceSlots.translation(level,pos);
        MUSSELS.shift(offset).loadForHarvest(level);
        POOLS.shift(offset).loadForHarvest(level);
        refresh(level,today,offset,host.get());
        if (storage.get(key).getInt("Day") >= today) return level.getBlockState(pos) == original;
        if (notifyPlayer) com.stardew.craft.network.GlobalHudMessagePayload.sendTo(player,
                net.minecraft.network.chat.Component.translatable("gui.stardewcraft.farm_mgmt.loading"));
        return false;
    }

    @SubscribeEvent
    public static void tick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !island(level) || level.getGameTime() % 20 != 0) return;
        int today = StardewTimeManager.get().getAbsoluteDay();
        var seen = new java.util.HashSet<BlockPos>();
        for (var player : level.players()) {
            var at = player.blockPosition();
            var offset = IslandInstanceSlots.translation(level,at);
            if (!at.closerThan(offset.offset(120,SURFACE,1917),44) || !seen.add(offset)) continue;
            IslandWeather.host(level,at).ifPresent(farm -> refresh(level,today,offset,farm));
        }
    }

    private static ResourceLocation ledger(UUID farm) {
        return new ResourceLocation("stardewcraft", "island_west_shore/" + farm);
    }

    static void refresh(ServerLevel level, int today) {
        IslandParrotWorks.WEST.farm(level).ifPresent(host -> refresh(level,today,BlockPos.ZERO,host.getInstanceId()));
    }

    private static void refresh(ServerLevel level, int today, BlockPos offset, UUID farm) {
        var owner = FarmInstanceRegistry.get(level.getServer()).getFarmByInstanceId(farm);
        if (owner == null || !IslandParrotWorks.WEST.completed(owner)) return;
        var musselArea = MUSSELS.shift(offset);
        var pools = POOLS.shift(offset);
        var weeklyKeep = WEEKLY_KEEP.shift(offset);
        var storage = level.getServer().getCommandStorage();
        var key = ledger(farm);
        var saved = storage.get(key);
        int lastDay = saved.contains("Day", Tag.TAG_INT) ? saved.getInt("Day") : 0;
        if (lastDay >= today || !musselArea.isLoaded(level) || !pools.isLoaded(level)) return;

        var next = saved.copy();
        int mussels = musselArea.count(level, state -> state.is(ModBlocks.MINE_STONE_25.get()));
        int forage = pools.count(level, IslandWestShore::tideForage);
        // Limit the work per batch, also when an old save is opened after a long absence.
        int through = Math.min(today, lastDay + 28);
        for (int day = lastDay + 1; day <= through; day++) {
            if (day % 7 == 0) {
                for (String entry : next.getAllKeys().stream().filter(k -> !k.equals("Day")).toList()) {
                    var pos = BlockPos.of(next.getLong(entry));
                    if (pools.contains(pos) && !weeklyKeep.contains(pos)
                            && tideForage(level.getBlockState(pos)) && belongsTo(level, pos, farm)) {
                        level.removeBlock(pos, false);
                        forage--;
                    }
                    next.remove(entry);
                }
            }
            int rolls = com.stardew.craft.manager.ArtifactSpotSpawnService.dailyPasses((day - 1) % 28 + 1, day, false);
            var random = StardewDeterministicRandom.create(level.getSeed(), day,
                    farm.getMostSignificantBits(), farm.getLeastSignificantBits(), 0x53484f52);
            for (int roll = 0; roll < rolls; roll++) {
                if (mussels < 10) {
                    var pos = musselArea.draw(random);
                    if (canSpawn(level, pos, farm)) {
                        var state = ModBlocks.MINE_STONE_25.get().defaultBlockState().setValue(MineStoneBlock.FACING,
                                random.nextInt(2) == 0 ? Direction.EAST : Direction.WEST);
                        if (level.setBlock(pos, state, Block.UPDATE_ALL)) mussels++;
                    }
                }
                if (forage < 5) {
                    var pos = pools.draw(random);
                    if (canSpawn(level, pos, farm)) {
                        var block = random.nextDouble() < .10 ? ModBlocks.FORAGE_SEA_URCHIN : ModBlocks.FORAGE_CORAL;
                        if (level.setBlock(pos, block.get().defaultBlockState(), Block.UPDATE_ALL)) {
                            next.putLong(Long.toString(pos.asLong()), pos.asLong());
                            forage++;
                        }
                    }
                }
            }
        }
        next.putInt("Day", through);
        storage.set(key, next);
    }

    private static boolean canSpawn(ServerLevel level, BlockPos pos, UUID farm) {
        return level.getBlockState(pos).isAir() && level.getBlockState(pos.above()).isAir()
                && level.getBlockState(pos.below()).is(BlockTags.SAND)
                && belongsTo(level, pos, farm)
                && level.isUnobstructed(null, Shapes.block().move(pos.getX(), pos.getY(), pos.getZ()));
    }

    private static boolean belongsTo(ServerLevel level, BlockPos pos, UUID farm) {
        return IslandWeather.host(level, pos).filter(farm::equals).isPresent();
    }

    private static boolean tideForage(BlockState state) {
        return state.is(ModBlocks.FORAGE_CORAL.get()) || state.is(ModBlocks.FORAGE_SEA_URCHIN.get());
    }

    private record Shore(int x, int z, int width, int depth) {
        Shore shift(BlockPos offset) {
            return offset.equals(BlockPos.ZERO) ? this : new Shore(x+offset.getX(), z+offset.getZ(), width, depth);
        }
        boolean contains(BlockPos pos) {
            return pos.getY() == SURFACE && pos.getX() >= x && pos.getX() < x + width
                    && pos.getZ() >= z && pos.getZ() < z + depth;
        }

        boolean isLoaded(ServerLevel level) {
            return level.hasChunksAt(new BlockPos(x, SURFACE, z), new BlockPos(x + width - 1, SURFACE, z + depth - 1));
        }

        void loadForHarvest(ServerLevel level) {
            if (isLoaded(level)) return;
            for (int cx = x >> 4; cx <= (x + width - 1) >> 4; cx++)
                for (int cz = z >> 4; cz <= (z + depth - 1) >> 4; cz++)
                    level.getChunk(cx, cz);
        }

        int count(ServerLevel level, Predicate<BlockState> type) {
            return (int) BlockPos.betweenClosedStream(x, SURFACE, z, x + width - 1, SURFACE, z + depth - 1)
                    .filter(pos -> type.test(level.getBlockState(pos))).count();
        }

        BlockPos draw(StardewDeterministicRandom random) {
            return new BlockPos(x + random.nextInt(width), SURFACE, z + random.nextInt(depth));
        }
    }
}
