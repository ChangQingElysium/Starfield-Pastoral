package com.stardew.craft.entity.passive;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.api.v1.world.StardewLocation;
import com.stardew.craft.api.v1.world.StardewLocations;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.entity.ModEntities;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.LevelTickEvent;

/** One Beach.resetLocalState flock shared by all visitors to the public shore. */
@EventBusSubscriber(modid = StardewCraft.MODID)
public final class BeachGulls {
    static final ResourceLocation BEACH = new ResourceLocation(StardewCraft.MODID, "beach");
    private static final int WIDTH = 104, DEPTH = 50;
    private static final int[][] CLUSTER = {{0, 0}, {1, 0}, {-1, 0}, {0, 1}, {0, -1}};
    private static final Map<ServerLevel, BeachGulls> VISITS = new WeakHashMap<>();
    private final List<BlockPos> pending = new ArrayList<>();
    private final List<UUID> members = new ArrayList<>();

    BeachGulls(StardewLocation beach, RandomSource random) {
        int count = random.nextInt(6), x = random.nextInt(WIDTH), z = random.nextIntBetweenInclusive(12, DEPTH - 1);
        int centerX = column(x, WIDTH, beach.min().getX(), beach.max().getX());
        int centerZ = column(z, DEPTH, beach.min().getZ(), beach.max().getZ());
        for (int i = 0; i < count; i++) {
            int dx = CLUSTER[i][0], dz = CLUSTER[i][1];
            if (eligibleCell(x + dx, z + dz)) pending.add(new BlockPos(centerX + dx, beach.min().getY(), centerZ + dz));
        }
    }

    static boolean eligibleCell(int x, int z) {
        return x >= 0 && x < WIDTH && z >= 0 && z < DEPTH && (x < 23 || x > 46);
    }

    static int column(int tile, int sourceSize, int min, int max) {
        return min + (2 * tile + 1) * (max - min + 1) / (2 * sourceSize);
    }

    static boolean onBeach(ServerLevel world, StardewLocation beach, BlockPos pos) {
        if (pos.getX() < beach.min().getX() || pos.getX() > beach.max().getX()
                || pos.getZ() < beach.min().getZ() || pos.getZ() > beach.max().getZ() || pos.getY() < beach.min().getY()) return false;
        var here = StardewLocations.find(world, pos);
        if (here.isEmpty() && pos.getY() > beach.max().getY()) {
            here = StardewLocations.find(world, pos.atY(beach.max().getY()));
        }
        return here.filter(p -> !p.indoor() && StardewLocations.isWithin(p.id(), BEACH)).isPresent();
    }

    record Surface(Vec3 feet, boolean water) {}

    static Surface surface(ServerLevel world, int x, int z) {
        int y = world.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1;
        var pos = new BlockPos(x, y, z);
        var state = world.getBlockState(pos);
        var fluid = state.getFluidState();
        boolean water = fluid.is(FluidTags.WATER) && state.getCollisionShape(world,pos).isEmpty();
        boolean shore = state.is(BlockTags.SAND) || state.is(BlockTags.PLANKS) || state.is(BlockTags.LOGS);
        if (!(water || shore && Block.isFaceFull(state.getCollisionShape(world, pos), net.minecraft.core.Direction.UP))) return null;
        var feet = new Vec3(x + .5, water ? y + (double)fluid.getHeight(world, pos) : y + 1, z + .5);
        var bounds = new AABB(feet.x-.25, feet.y+.01, feet.z-.25, feet.x+.25, feet.y+.8, feet.z+.25);
        return !world.getBlockCollisions(null, bounds).iterator().hasNext()
                ? new Surface(feet, water) : null;
    }

    private void spawnLoaded(ServerLevel world, StardewLocation beach) {
        var spots = pending.iterator();
        while (spots.hasNext()) {
            var pos = spots.next();
            if (!world.isPositionEntityTicking(pos)) continue;
            spots.remove();
            var site = surface(world, pos.getX(), pos.getZ());
            if (site == null || site.feet.y > beach.max().getY()+1 || !onBeach(world, beach, BlockPos.containing(site.feet))
                    || site.water && world.random.nextBoolean()) continue;
            var bird = ModEntities.COASTAL_GULL.get().create(world);
            if (bird == null) continue;
            bird.arrive(site);
            if (world.addFreshEntity(bird)) members.add(bird.getUUID());
        }
    }

    @SubscribeEvent
    public static void tick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel world) || world.dimension() != ModDimensions.STARDEW_VALLEY) return;
        var beach = StardewLocations.get(BEACH).orElse(null);
        var visit = VISITS.get(world);
        if (beach == null || !world.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING)
                || world.players().stream().noneMatch(p -> !p.isSpectator() && p.isAlive() && onBeach(world, beach, p.blockPosition()))) {
            if (visit != null) {
                VISITS.remove(world);
                for (UUID id : visit.members) {
                    if (world.getEntity(id) instanceof CoastalGull bird) bird.discard();
                }
            }
            return;
        }
        if (visit == null) {
            visit = new BeachGulls(beach, world.random);
            VISITS.put(world, visit);
        }
        if (!visit.pending.isEmpty()) visit.spawnLoaded(world, beach);
    }
}
