package com.stardew.craft.entity.passive;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.time.StardewTimeManager;
import com.stardew.craft.weather.WeatherManager;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.LevelTickEvent;

@EventBusSubscriber(modid=StardewCraft.MODID)
public final class FrogHabitat {
    private static final Map<ServerLevel,Map<OutdoorHabitat,Optional<UUID>>> VISITS = new WeakHashMap<>();

    @SubscribeEvent public static void tick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel world) || world.dimension()!=ModDimensions.STARDEW_VALLEY || world.getGameTime()%4!=0) return;
        var visits = VISITS.computeIfAbsent(world,unused -> new HashMap<>());
        var present = new HashSet<OutdoorHabitat>();
        for (var player : world.players()) {
            if (player.isSpectator() || !player.isAlive()) continue;
            var area = OutdoorHabitat.at(world,player.blockPosition());
            if (area==null || area.place()==null) continue;
            String place = area.place().id().getPath();
            if (!place.equals("forest") && !place.equals("mountain")) continue;
            present.add(area);
            visits.computeIfAbsent(area,unused -> {
                if (StardewTimeManager.get().getCurrentSeason()==3 || !WeatherManager.isRaining(world,player.blockPosition())
                        || !world.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING)) return Optional.empty();
                var box = area.boxes().stream().filter(b -> b.contains(player.blockPosition())).findFirst().orElse(null);
                if (box == null) return Optional.empty();
                for (int i=0; i<3; i++) {
                    int x = world.random.nextIntBetweenInclusive(box.min().getX(),box.max().getX());
                    int z = world.random.nextIntBetweenInclusive(box.min().getZ(),box.max().getZ());
                    if (!world.isPositionEntityTicking(new BlockPos(x,64,z))) continue;
                    var water = world.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,new BlockPos(x,0,z)).below();
                    int side = world.random.nextBoolean() ? 1 : -1;
                    var bank = shore(world,water,side);
                    if (bank != null && area.contains(world,bank)) return Optional.ofNullable(spawn(world,bank,-side,true));
                }
                return Optional.empty();
            });
        }
        visits.entrySet().removeIf(entry -> {
            if (present.contains(entry.getKey())) return false;
            entry.getValue().map(world::getEntity).ifPresent(e -> e.discard());
            return true;
        });
    }

    static BlockPos shore(ServerLevel world,BlockPos water,int side) {
        if (!openWater(world,water) || !openWater(world,water.north())) return null;
        for (int i=1; i<=10; i++) {
            var next=water.offset(side*i,0,0);
            if (!world.isPositionEntityTicking(next)) return null;
            if (openWater(world,next)) continue;
            for (int dy=0; dy<=2; dy++) if (RabbitHabitat.passable(world,next.above(dy))) return next.above(dy);
            return null;
        }
        return null;
    }

    private static boolean openWater(ServerLevel world,BlockPos p) {
        return world.isPositionEntityTicking(p) && world.getFluidState(p).is(FluidTags.WATER)
                && world.getBlockState(p).getCollisionShape(world,p).isEmpty() && world.getBlockState(p.above()).isAir();
    }

    public static void afterCut(ServerLevel world,BlockPos pos,Player player,RandomSource random) {
        if (player == null || player.isCreative() || world.dimension()!=ModDimensions.STARDEW_VALLEY
                && !com.stardew.craft.gingerisland.IslandClimate.contains(world.dimension(),pos)) return;
        if (com.stardew.craft.api.v1.world.StardewLocations.find(world,pos).map(place -> place.indoor()).orElse(false)) return;
        if (world.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING)
                && random.nextFloat()<.02F) spawn(world,pos,pos.getX()+.0625 < player.getX() ? -1 : 1,false);
    }

    static UUID spawn(ServerLevel world,BlockPos pos,int direction,boolean shore) {
        var frog = ModEntities.WILD_FROG.get().create(world);
        if (frog == null) return null;
        frog.arrive(pos,direction,shore);
        return world.addFreshEntity(frog) ? frog.getUUID() : null;
    }

    private FrogHabitat() {}
}
