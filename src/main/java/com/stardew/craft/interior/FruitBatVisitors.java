package com.stardew.craft.interior;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.farm.FarmCaveChoice;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.LevelTickEvent;

@EventBusSubscriber(modid = StardewCraft.MODID)
public final class FruitBatVisitors {
    private static final Map<ServerLevel, Map<BlockPos, UUID>> ACTIVE = new WeakHashMap<>();

    @SubscribeEvent public static void tick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != ModDimensions.STARDEW_VALLEY
                || level.getGameTime() % 4 != 0) return;
        var occupied = new HashSet<BlockPos>();
        for (var player : level.players()) {
            if (player.isSpectator() || !player.isAlive()) continue;
            var farm = FarmCaveRuntime.farmAt(level, player.blockPosition());
            if (farm == null || farm.getCaveChoice() != FarmCaveChoice.FRUIT_BATS) continue;
            var room = FarmCaveData.get(level).find(farm.getInstanceId());
            if (room != null && room.installed() && FarmCaveLayout.contains(room.origin(), player.blockPosition()))
                occupied.add(room.origin());
        }
        var active = ACTIVE.computeIfAbsent(level, unused -> new HashMap<>());
        active.entrySet().removeIf(e -> {
            var roost = level.getEntity(e.getValue());
            if (occupied.contains(e.getKey()) && roost != null) return false;
            if (roost != null) roost.discard();
            return true;
        });
        for (var origin : occupied) {
            if (active.containsKey(origin) || !level.isPositionEntityTicking(origin)) continue;
            var roost = ModEntities.FRUIT_BAT_ROOST.get().create(level);
            if (roost == null) continue;
            roost.arrive(origin);
            if (level.addFreshEntity(roost)) active.put(origin, roost.getUUID());
        }
    }
    private FruitBatVisitors() {}
}
