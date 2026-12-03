package com.stardew.craft.gingerisland;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.mining.GoldenWalnutData;
import com.stardew.craft.world.PlayerAreaEvictionService;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.LevelTickEvent;

/** IslandSouth's sprite 555 and its main northern exit, on the builder's continuous sand path. */
@EventBusSubscriber(modid = StardewCraft.MODID)
public final class NorthTurtlePassage {
    static final String KEY = "IslandSouth.north_turtle";
    private static final UUID ACTOR = UUID.nameUUIDFromBytes(KEY.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    static final BlockPos FEET = new BlockPos(175, 60, 1873);
    static final BlockPos SOUTH_EXIT = new BlockPos(175, 60, 1876);

    private NorthTurtlePassage() {}

    @SubscribeEvent
    public static void tick(LevelTickEvent.Post event) {
        if (event.getLevel() instanceof ServerLevel sites && sites.dimension() == IslandInstanceSlots.DIMENSION) {
            if (sites.getGameTime() % 5 != 0) return;
            var seen = new java.util.HashSet<BlockPos>();
            for (var player : sites.players()) {
                var offset = IslandInstanceSlots.translation(sites, player.blockPosition());
                var at = FEET.offset(offset);
                if (!seen.add(at) || !sites.isPositionEntityTicking(at) || !sites.areEntitiesLoaded(ChunkPos.asLong(at))) continue;
                VolcanoPassages.owner(sites,at).ifPresent(farm -> {
                    var id = UUID.nameUUIDFromBytes((KEY + "/" + farm).getBytes(java.nio.charset.StandardCharsets.UTF_8));
                    reconcileActor(sites,at,id,open(GoldenWalnutData.get(sites.getServer(),farm),sites.getGameTime()));
                });
            }
            return;
        }
        if (!(event.getLevel() instanceof ServerLevel level)
                || !(level.dimension().equals(ModDimensions.STARDEW_VALLEY) || level.dimension().equals(Level.OVERWORLD))) return;
        boolean actorLoaded = level.isPositionEntityTicking(FEET) && level.areEntitiesLoaded(ChunkPos.asLong(FEET));
        if (!actorLoaded && level.players().stream().noneMatch(NorthTurtlePassage::nearPassage)) return;

        var farm = VolcanoPassages.owner(level);
        if (farm.isEmpty() && level.dimension() == Level.OVERWORLD) return;
        boolean open = unlocked(level);
        if (actorLoaded && farm.isPresent() && level.dimension() == ModDimensions.STARDEW_VALLEY && level.getGameTime() % 40 == 0)
            AuthoredEastJungle.retireBeachSamples(level);
        if (actorLoaded) reconcileActor(level, FEET, ACTOR, open);

        // The legacy workshop uses the surface guard only when it has an island owner.
        if (!open && level.dimension() == Level.OVERWORLD)
            for (var player : level.players()) enforceSurface(player);
    }

    static boolean unlocked(ServerLevel level) {
        return VolcanoPassages.owner(level)
                .map(farm -> open(GoldenWalnutData.get(level.getServer(),farm),level.getGameTime()))
                .orElse(false);
    }

    static boolean enforceSurface(ServerPlayer player) {
        if (!nearPassage(player)) return false;
        boolean inside = obstructed(player.position());
        if (inside && player.isFallFlying()) player.stopFallFlying();
        if (inside && player.isPassenger()) player.stopRiding();
        return PlayerAreaEvictionService.enforce(player, KEY, inside, Vec3.atBottomCenterOf(SOUTH_EXIT), null);
    }

    private static boolean nearPassage(ServerPlayer player) {
        return obstructed(player.position()) || FEET.closerToCenterThan(player.position(), 12);
    }

    static boolean open(GoldenWalnutData data, long now) {
        // The payer can disconnect or leave the hut before the three-second feeding finishes.
        data.finishFirstParrot(now);
        return data.firstParrotFed();
    }

    static boolean obstructed(Vec3 position) {
        double x = position.x, z = position.z;
        if (z < 1760 || z >= 1873.5) return false;
        // The river bends west of the usual northern footprint at the excavation.
        if (NorthDigSiteBridge.locked(position)) return true;
        if (z < 1832) return x >= 124 && x < 208;
        if (z < 1861) return x >= 158 && x < 207;
        return x >= 158 && x < 201;
    }

    static void reconcileActor(ServerLevel level, BlockPos feet, UUID actorId, boolean open) {
        var existing = level.getEntity(actorId);
        if (existing != null) {
            if (open && existing instanceof GiantTurtleEntity turtle && KEY.equals(turtle.gateKey())) turtle.discard();
            return;
        }
        if (open || !level.getBlockState(feet.below()).isFaceSturdy(level, feet.below(), Direction.UP)) return;
        var bounds = GiantTurtleBounds.at(feet.getX() + .5, feet.getY(), feet.getZ() + .5, 0);
        if (level.getBlockCollisions(null, bounds).iterator().hasNext()) return;
        var turtle = ModEntities.GINGER_GIANT_TURTLE.get().create(level);
        if (turtle == null) return;
        turtle.setUUID(actorId);
        turtle.setGateKey(KEY);
        turtle.moveTo(feet.getX() + .5, feet.getY(), feet.getZ() + .5, 0, 0);
        level.addFreshEntity(turtle);
    }
}
