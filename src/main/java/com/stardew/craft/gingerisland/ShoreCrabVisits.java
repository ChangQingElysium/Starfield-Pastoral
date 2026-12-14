package com.stardew.craft.gingerisland;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.entity.ModEntities;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.LevelTickEvent;

@EventBusSubscriber(modid = StardewCraft.MODID)
public final class ShoreCrabVisits {
    private static final String SEEN = "stardewcraft_visited_shore_crabs";
    static final List<BlockPos> DOCK = List.of(new BlockPos(58,28,134), new BlockPos(65,28,135));
    static final List<BlockPos> SOUTH = List.of(new BlockPos(201,60,1907), new BlockPos(175,60,1911),
            new BlockPos(175,60,1913), new BlockPos(193,60,1908));
    private static final Map<ServerLevel, Map<Area, Visit>> VISITS = new WeakHashMap<>();
    private static final Map<ServerPlayer, Boolean> FIRST_LANDING = new WeakHashMap<>();

    private record Area(boolean island, BlockPos offset) {
        static Area at(ServerPlayer viewer) {
            var level = viewer.serverLevel();
            var pos = viewer.blockPosition();
            if (WillyDockRooms.inBounds(pos, WillyDockRooms.MIN) && WillyDockRooms.site(level))
                return new Area(false, BlockPos.ZERO);
            if ("IslandSouth".equals(IslandClimate.authoredCoast(level, pos)))
                return new Area(true, IslandInstanceSlots.translation(level, pos));
            if (level.dimension() == Level.OVERWORLD && "IslandSouth".equals(IslandClimate.authoredCoast(pos))
                    && WillyDockLanding.recordedOwner(level).isPresent()) return new Area(true, BlockPos.ZERO);
            return null;
        }
    }

    static void firstLanding(ServerPlayer player) {
        if (!player.getPersistentData().getBoolean(SEEN)) FIRST_LANDING.put(player, true);
    }

    static int roll(boolean island, RandomSource random) {
        if (island) return random.nextDouble() < .25 ? 1 : 0;
        int west = random.nextDouble() < .10 ? 1 : 0;
        return west | (random.nextDouble() < .10 ? 2 : 0);
    }

    private static final class Visit {
        int selected, attempted;
        final UUID[] animals = new UUID[4];
        Visit(int selected) { this.selected = selected; }

        void spawnAvailable(ServerLevel level, Area area) {
            var sites = area.island ? SOUTH : DOCK;
            for (int i = 0; i < sites.size(); i++) {
                int bit = 1 << i;
                if ((selected & bit) == 0 || (attempted & bit) != 0) continue;
                var feet = sites.get(i).offset(area.offset);
                if (!level.isPositionEntityTicking(feet)) continue;
                attempted |= bit;
                if (!level.getBlockState(feet.below()).isFaceSturdy(level, feet.below(), Direction.UP)
                        || !level.getFluidState(feet).isEmpty()) continue;
                var crab = ModEntities.SHORE_CRAB.get().create(level);
                if (crab == null) continue;
                crab.arrive(feet);
                if (level.noCollision(crab) && level.addFreshEntity(crab)) animals[i] = crab.getUUID();
            }
        }
        void clear(ServerLevel level) {
            for (var id : animals) {
                var crab = id == null ? null : level.getEntity(id);
                if (crab != null) crab.discard();
            }
        }
    }

    @SubscribeEvent public static void tick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.getGameTime() % 4 != 0) return;
        Map<Area, Boolean> present = new HashMap<>();
        for (var viewer : level.players()) {
            if (!viewer.isAlive() || viewer.isSpectator()) continue;
            Area area = Area.at(viewer);
            if (area == null) continue;
            boolean first = false;
            if (area.island) {
                boolean arrival = FIRST_LANDING.remove(viewer) != null;
                var tag = viewer.getPersistentData();
                if (!tag.getBoolean(SEEN)) {
                    first = arrival || !SouthShoreLeo.hasVisited(viewer);
                    tag.putBoolean(SEEN, true);
                }
            }
            present.merge(area, first, Boolean::logicalOr);
        }
        var visits = VISITS.computeIfAbsent(level, unused -> new HashMap<>());
        visits.entrySet().removeIf(entry -> {
            if (present.containsKey(entry.getKey())) return false;
            entry.getValue().clear(level);
            return true;
        });
        if (!level.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING)) return;
        present.forEach((area, first) -> {
            var visit = visits.computeIfAbsent(area, key -> new Visit(roll(key.island, level.random)));
            if (first) visit.selected = 15;
            visit.spawnAvailable(level, area);
        });
    }
    private ShoreCrabVisits() {}
}
