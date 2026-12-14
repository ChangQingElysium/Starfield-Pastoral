package com.stardew.craft.gingerisland;

import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.core.ModDimensions;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.mining.GoldenWalnutData;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.player.PlayerStardewData;
import com.stardew.craft.secretnote.SecretNoteRegistry;
import com.stardew.craft.time.StardewTimeManager;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Authored hoe marks with farm-wide walnuts and per-reader journal treasure. */
public final class IslandBuriedTreasure {
    static final BlockPos GROVE = new BlockPos(107, 62, 1863);
    private record Journal(int number, String flag, Supplier<? extends Item> item) {
        boolean read(PlayerStardewData data) {
            var id = SecretNoteRegistry.byVanillaNumber(number);
            return id != null && data.hasSeenSecretNote(id.toString());
        }

        boolean unclaimed(PlayerStardewData data) {
            return !data.hasMailFlag(flag) && !data.hasMailFlagForTomorrow(flag);
        }
    }

    private enum Route { WEST, NORTH, DIG_SITE, RESORT }

    private record Site(String key, Journal journal, Route route) {
        Site(String key, Journal journal) { this(key, journal, Route.WEST); }
        static Site north(int x, int y, Route route) { return new Site("Buried_IslandNorth_" + x + "_" + y, null, route); }
        Site(int x, int y) { this("Buried_IslandWest_" + x + "_" + y, null); }
        boolean hasNut(GoldenWalnutData data) {
            return journal == null ? !data.isCollected(key) : data.limitedDrops(key) == 0;
        }
    }

    static final BlockPos VOLCANO_PALM = new BlockPos(165, 61, 1808);
    private static final BlockPos FLOWERS = new BlockPos(142,62,1863);
    private static final BlockPos DOTS = new BlockPos(185,61,1853);
    private static final BlockPos PEBBLES = new BlockPos(152,65,1818);
    private static final BlockPos NORTH_FLOWERS = new BlockPos(176,61,1852);
    private static final Map<BlockPos,Site> SITES = Map.ofEntries(
            Map.entry(VOLCANO_PALM, new Site("Island_N_BuriedTreasureNut",
                    new Journal(1010, "Island_N_BuriedTreasure", ModItems.OSTRICH_EGG), Route.NORTH)),
            Map.entry(new BlockPos(85,59,1922), new Site(21,81)),
            Map.entry(new BlockPos(119,59,1920), new Site(62,76)),
            Map.entry(GROVE, new Site(39,24)),
            Map.entry(FLOWERS, new Site(88,14)),
            Map.entry(new BlockPos(103,59,1914), new Site(43,74)),
            Map.entry(new BlockPos(92,59,1915), new Site(30,75)),
            Map.entry(new BlockPos(79,59,1884), new Site("Island_W_BuriedTreasureNut",
                    new Journal(1004,"Island_W_BuriedTreasure",ModItems.QUALITY_BOBBER))),
            Map.entry(new BlockPos(157,59,1910), new Site("Island_W_BuriedTreasureNut2",
                    new Journal(1006,"Island_W_BuriedTreasure2",ModItems.PEARL))),
            Map.entry(DOTS, Site.north(57,79,Route.NORTH)),
            Map.entry(PEBBLES, Site.north(19,39,Route.DIG_SITE)),
            Map.entry(new BlockPos(153,61,1787), Site.north(19,13,Route.NORTH)),
            Map.entry(new BlockPos(185,61,1794), Site.north(54,21,Route.NORTH)),
            Map.entry(NORTH_FLOWERS, Site.north(42,77,Route.NORTH)),
            Map.entry(new BlockPos(194,61,1827), Site.north(62,54,Route.NORTH)),
            Map.entry(NorthMarsupial.DIG, new Site(NorthMarsupial.SOURCE, null, Route.NORTH)),
            Map.entry(new BlockPos(226,59,1890), new Site("Buried_IslandSouthEast_25_17", null, Route.RESORT)));

    /** The two flat clue models cover the exact ground tile that the hoe must hit. */
    private static boolean island(Level level) {
        return level.dimension() == ModDimensions.STARDEW_VALLEY || level.dimension() == IslandInstanceSlots.DIMENSION;
    }

    /** Authored coordinates of a position on any island copy. */
    private static BlockPos local(Level level, BlockPos pos) {
        return pos.subtract(IslandInstanceSlots.translation(level, pos));
    }

    public static BlockPos target(Level level, BlockPos hit) {
        if (!island(level)) return hit;
        var soil = local(level, hit.below());
        if (soil.equals(DOTS) && level.getBlockState(hit).is(GingerIslandBlocks.get("ginger_island_sand_dots"))
                || soil.equals(PEBBLES) && level.getBlockState(hit).is(GingerIslandBlocks.get("ginger_buried_pebble_ring"))) return hit.below();
        return hit;
    }

    private IslandBuriedTreasure() {}

    // A grass patch frames the center with room to aim from the southern path in the tiger grove. Never restore the clue over later edits.
    static void fitGroveClue(ServerLevel level) {
        var storage = level.getServer().getCommandStorage();
        var id = ResourceLocation.fromNamespaceAndPath("stardewcraft","west_grove_walnut_clue");
        if (storage.get(id).getBoolean("fitted")) return;
        var grass = Blocks.SHORT_GRASS.defaultBlockState();
        var plants = new java.util.LinkedHashMap<BlockPos,BlockState>();
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
            var ground = GROVE.offset(x,0,z);
            if (!level.hasChunkAt(ground) || !level.getBlockState(ground).is(ModBlocks.GRASS_BLOCK.get())) return;
            var pos = ground.above();
            if (x == 0 && z >= 0) {
                if (!level.isEmptyBlock(pos)) return;
                continue;
            }
            if (!level.isEmptyBlock(pos) && level.getBlockState(pos) != grass) return;
            plants.put(pos,grass);
        }
        plants.forEach((pos,state) -> level.setBlock(pos,state,Block.UPDATE_CLIENTS));
        var marker = new net.minecraft.nbt.CompoundTag();
        marker.putBoolean("fitted",true);
        storage.set(id,marker);
    }

    public static boolean isSite(Level level, BlockPos pos, BlockState state) {
        if (!island(level)) return false;
        pos = local(level, pos);
        if (!SITES.containsKey(pos)) return false;
        if (pos.equals(GROVE)) return state.is(ModBlocks.GRASS_BLOCK.get());
        if (pos.equals(FLOWERS) || pos.equals(DOTS) || pos.equals(PEBBLES) || pos.equals(NORTH_FLOWERS)) return state.is(ModBlocks.DIRT.get());
        return state.is(Blocks.SUSPICIOUS_SAND) || state.is(Blocks.SAND) || state.is(ModBlocks.SAND.get());
    }

    private static Optional<java.util.UUID> unlockedFarm(ServerLevel level, BlockPos pos) {
        var route = SITES.get(local(level, pos)).route();
        if (route == Route.NORTH || route == Route.DIG_SITE) {
            return IslandWeather.host(level, pos).filter(id ->
                    NorthTurtlePassage.open(GoldenWalnutData.get(level.getServer(), id), level.getGameTime())
                    && (route != Route.DIG_SITE || IslandParrotWorks.DIG_SITE.completedAt(level, pos)));
        }
        var work = route == Route.RESORT ? IslandParrotWorks.RESORT : IslandParrotWorks.WEST;
        return work.farmAt(level, pos).filter(work::completed).map(com.stardew.craft.farm.FarmInstance::getInstanceId);
    }

    public static boolean canDig(ServerPlayer player, BlockPos pos) {
        var level = player.serverLevel();
        var site = island(level) ? SITES.get(local(level, pos)) : null;
        if (player.isSpectator() || site == null || !isSite(level,pos,level.getBlockState(pos))
                || !target(level, pos.above()).equals(pos) && !level.getBlockState(pos.above()).getCollisionShape(level,pos.above()).isEmpty()) return false;
        var host = unlockedFarm(level, pos);
        if (host.isEmpty() || !IslandContext.canModify(player, host.get())) return false;
        var data = PlayerDataManager.getPlayerData(player);
        var journal = site.journal;
        if (journal != null && !journal.read(data)) return false;
        return site.hasNut(GoldenWalnutData.get(player.server, host.get()))
                || journal != null && journal.unclaimed(data);
    }

    public static boolean dig(ServerPlayer player, BlockPos pos) {
        if (!canDig(player,pos)) return false;
        var level = player.serverLevel();
        var site = SITES.get(local(level, pos));
        var farm = unlockedFarm(level, pos).orElseThrow();
        var nuts = GoldenWalnutData.get(player.server, farm);
        var journal = site.journal;
        boolean produced = false;
        if (site.hasNut(nuts) && WalnutDebris.tryReward(level,pos.above(),1,Optional.of(farm))) {
            if (journal == null) nuts.markCollectedNut(site.key);
            else nuts.reserveLimitedDrop(site.key,1);
            if (local(level, pos).equals(NorthMarsupial.DIG)) NorthMarsupial.startled(level, farm);
            produced = true;
        }
        var data = PlayerDataManager.getPlayerData(player);
        if (journal != null && journal.unclaimed(data)) {
            var prize = new ItemEntity(level,pos.getX()+.5,pos.getY()+1.2,pos.getZ()+.5,new ItemStack(journal.item.get()));
            prize.setDefaultPickUpDelay();
            if (level.addFreshEntity(prize)) {
                data.addMailFlagForTomorrow(journal.flag, StardewTimeManager.get().getAbsoluteDay());
                produced = true;
            }
        }
        if (produced) {
            level.levelEvent(2001,pos,Block.getId(level.getBlockState(pos)));
            level.playSound(null,pos,SoundEvents.HOE_TILL,SoundSource.BLOCKS,1,1);
        }
        return produced;
    }
}
