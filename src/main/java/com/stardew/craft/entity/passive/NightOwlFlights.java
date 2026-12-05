package com.stardew.craft.entity.passive;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.cutscene.server.ServerCutsceneTracker;
import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.time.StardewTimeManager;
import com.stardew.craft.weather.WeatherManager;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.LevelTickEvent;

@EventBusSubscriber(modid = StardewCraft.MODID)
public final class NightOwlFlights {
    private static final Map<ServerLevel, Map<OutdoorHabitat, Long>> VISITS = new WeakHashMap<>();

    static boolean dark(int season, int minutes) {
        return minutes >= 60 * (season == 2 ? 19 : season == 3 ? 17 : 20);
    }

    @SubscribeEvent
    public static void tick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != ModDimensions.STARDEW_VALLEY
                || level.getGameTime() % 5 != 0) return;
        var clock = StardewTimeManager.get();
        long slot = clock.getAbsoluteDay() * 256L + clock.getCurrentTime() / 10;
        var visitors = new LinkedHashMap<OutdoorHabitat, ServerPlayer>();
        var previous = VISITS.computeIfAbsent(level, unused -> new HashMap<>());
        for (var player : level.players()) {
            if (player.isSpectator() || !player.isAlive()) continue;
            var habitat = OutdoorHabitat.at(level, player.blockPosition());
            if (habitat == null) continue;
            visitors.putIfAbsent(habitat, null);
            if (!ServerCutsceneTracker.isActive(player.getUUID()) && !WeatherManager.isRaining(level, player.blockPosition())) {
                visitors.putIfAbsent(habitat, player);
            }
        }
        previous.keySet().retainAll(visitors.keySet());
        for (var entry : visitors.entrySet()) {
            var habitat = entry.getKey();
            var visit = GroundBirdFlocks.visit(previous, habitat, slot);
            var viewer = entry.getValue();
            if (visit == GroundBirdFlocks.Opportunity.NONE || viewer == null || !dark(clock.getCurrentSeason(), clock.getCurrentTime())
                    || !level.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING) || level.random.nextDouble() >= .01) continue;
            var boxes = habitat.boxes();
            var bounds = boxes.stream().map(b -> new AABB(b.min(), b.max().offset(1, 1, 1))).reduce(AABB::minmax).orElseThrow();
            if (OutdoorHabitat.aboveCritterLimit(level, bounds, p -> habitat.contains(level,p), clock.getCurrentSeason())) continue;
            // Geometry can contain detached outdoor areas. Start at the north edge of the occupied component.
            var map = boxes.stream().filter(b -> b.contains(viewer.blockPosition())).findFirst().orElse(null);
            if (map == null || map.max().getX() - map.min().getX() < 2) continue;
            int x = level.random.nextIntBetweenInclusive(map.min().getX() + 1, map.max().getX() - 1);
            var start = new BlockPos(x, viewer.getBlockY(), map.min().getZ() - 2);
            if (!level.isPositionEntityTicking(start) || WeatherManager.isRaining(level, start)) continue;
            var owl = ModEntities.NIGHT_OWL.get().create(level);
            if (owl != null) {
                owl.enter(habitat, map, viewer.blockPosition(), x);
                level.addFreshEntity(owl);
            }
        }
    }

    private NightOwlFlights() {}
}
