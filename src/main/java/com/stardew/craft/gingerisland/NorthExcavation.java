package com.stardew.craft.gingerisland;

import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.mine.MineStoneBlock;
import com.stardew.craft.block.nature.WildWeedsBlock;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.farm.FarmInstanceRegistry;
import com.stardew.craft.mining.MineStoneMining;
import com.stardew.craft.time.StardewTimeManager;
import com.stardew.craft.util.StardewDeterministicRandom;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Random;
import java.util.Set;

/** Island_N Back.Diggable minus Buildings, projected from the professor's cave onto the two sand banks. */
@EventBusSubscriber(modid = "stardewcraft")
public final class NorthExcavation {
    private static final int X = 138, Z = 1827, Y = 62;
    private static final String[] GROUND = {
        "######################", "###.....####....######", "##.....#####......####",
        "......#####.........##", "#.....#####.........##", "#.....#####.........##",
        "#.....####..........##", "#.....####..........##", "#.....####............",
        "#.....####............", "#.....#####...........", "#.....#####...........",
        "#.....######..........", "#......#####.........#", "#.......####........##",
        "#.......####........##", "#.......####........##", "#......#####......####",
        "#......###############", "......################"
    };
    private static final int[][] CLAY = {{18,49},{15,54},{21,52},{18,61},{23,57},{9,63},{7,51},{7,57}};
    private static final String[] ROCK = {"32","38","40","42"};
    private static final Set<String> COUNTED = Set.of("816","817","818","819","32","38","40","42");

    private NorthExcavation() {}

    public static boolean ground(BlockPos pos) {
        int x = pos.getX()-X, z = pos.getZ()-Z;
        return pos.getY()==Y && x>=0 && x<22 && z>=0 && z<20 && GROUND[z].charAt(x)=='.';
    }

    /** Source x=4..25 projects from the west edge of the excavation. IslandNorth owns the location check. */
    public static boolean persistentSpot(BlockPos marker) {
        return marker.getX() < X + 22;
    }

    public static boolean bridgeFixed(ServerLevel level) {
        return IslandParrotWorks.DIG_SITE.completed(level);
    }

    public static boolean bridgeFixed(ServerLevel level, BlockPos at) {
        return IslandWeather.host(level,at).map(id -> FarmInstanceRegistry.get(level.getServer()).getFarmByInstanceId(id))
                .filter(IslandParrotWorks.DIG_SITE::completed).isPresent();
    }

    public static boolean canHarvest(ServerPlayer player) {
        var work = IslandParrotWorks.DIG_SITE;
        return IslandWeather.host(player.serverLevel(),player.blockPosition()).map(id -> FarmInstanceRegistry.get(player.server).getFarmByInstanceId(id)).filter(work::completed)
                .filter(farm -> IslandContext.canModify(player, farm.getInstanceId())).isPresent();
    }

    public static boolean resource(Level level, BlockPos pos, BlockState state) {
        if (level.dimension()!=ModDimensions.STARDEW_VALLEY && level.dimension()!=IslandInstanceSlots.DIMENSION) return false;
        var offset = IslandInstanceSlots.translation(level,pos);
        var local = pos.subtract(offset);
        if (level instanceof ServerLevel server && local.getX()>=X-8 && local.getX()<=X+29
                && local.getZ()>=Z-8 && local.getZ()<=Z+27 && local.getY()>=Y && local.getY()<=Y+20) {
            var tree = com.stardew.craft.tree.prefab.PrefabTreeRegistry.get(server).getByMember(pos);
            if (tree!=null && tree.species().equals("mahogany") && ground(tree.root().subtract(offset))) return true;
        }
        if (!ground(local)) return false;
        return state.getBlock() instanceof MineStoneBlock stone && COUNTED.contains(stone.sourceId())
                || state.is(ModBlocks.WILD_WEEDS.get()) || state.is(ModBlocks.WILD_MAHOGANY_SAPLING0.get())
                || state.is(ModBlocks.WILD_MAHOGANY_SAPLING1.get());
    }

    @SubscribeEvent
    public static void tick(com.stardew.craft.port.net.neoforged.neoforge.event.tick.LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.getGameTime()%20!=0
                || level.dimension()!=ModDimensions.STARDEW_VALLEY && level.dimension()!=IslandInstanceSlots.DIMENSION) return;
        var seen = new HashSet<BlockPos>();
        for (var player : level.players()) {
            var at = player.blockPosition();
            var offset = IslandInstanceSlots.translation(level,at);
            if (!"IslandNorth".equals(IslandClimate.authoredCoast(level,at)) || !seen.add(offset)) continue;
            if (!level.hasChunksAt(offset.offset(X,Y,Z),offset.offset(X+21,Y,Z+19))) continue;
            IslandWeather.host(level,at).ifPresent(farm -> refresh(level,offset,farm));
        }
    }

    static void refresh(ServerLevel level, BlockPos offset, java.util.UUID farm) {
        var storage=level.getServer().getCommandStorage();
        var key=new ResourceLocation("stardewcraft","north_excavation/"+farm);
        var saved=storage.get(key);
        int today=StardewTimeManager.get().getAbsoluteDay();
        if (saved.contains("day") && saved.getInt("day")>=today) return;
        // Limit catch-up work per tick after a long absence. No chunks are kept ticking.
        int day=saved.contains("day") ? saved.getInt("day")+1 : today;
        int passes=saved.contains("day") ? 1 : 40;
        for (int i=0;i<passes;i++) update(level,day,offset);
        var next=saved.copy();
        next.putInt("day",day);
        storage.set(key,next);
    }

    private static boolean open(ServerLevel level, BlockPos p) {
        return ground(p.subtract(IslandInstanceSlots.translation(level,p))) && level.getBlockState(p.below()).is(ModBlocks.SAND.get())
                && level.isEmptyBlock(p) && level.isEmptyBlock(p.above())
                && level.getEntitiesOfClass(net.minecraft.world.entity.Entity.class,new AABB(p),e->e.isAlive()).isEmpty();
    }

    private static void update(ServerLevel level, int day, BlockPos offset) {
        var random=level.getRandom();
        var daily=StardewDeterministicRandom.create(day,level.getServer().overworld().getSeed()/2,78);
        int count=0, weeds=0;
        for (var p:BlockPos.betweenClosed(offset.offset(X,Y,Z),offset.offset(X+21,Y,Z+19))) {
            var state=level.getBlockState(p);
            if (state.is(ModBlocks.ARTIFACT_SPOT.get()) || state.getBlock() instanceof MineStoneBlock stone
                    && COUNTED.contains(stone.sourceId())) count++;
            if (state.is(ModBlocks.WILD_WEEDS.get())) weeds++;
        }
        if (count>=60 && weeds>=100) return;
        boolean first=true;
        int attempts=count<60 ? 20 : daily.nextInt(4);
        for (int i=0;i<attempts;i++) {
            var pos=offset.offset(X+random.nextInt(22),Y,Z+random.nextInt(20));
            int[] center=count<60 ? CLAY[daily.nextInt(CLAY.length)] : null;
            if (!open(level,pos)) continue;
            if (count>=60) weed(level,pos,daily.nextInt(3));
            else if (first || random.nextDouble()<.3) {
                stone(level,pos,random.nextBoolean()?"816":"817",4);
                first=false;
            } else if (random.nextDouble()<.1) com.stardew.craft.manager.ArtifactSpotSpawnService.place(level,pos,false);
            else if (random.nextDouble()<.06) {
                com.stardew.craft.manager.TreeGrowthManager.get(level).plantSprout(level,pos);
            } else if (random.nextDouble()<.2) {
                var origin=offset.offset(X+center[0]-4,Y,Z+center[1]-47);
                if (open(level,origin)) clayCluster(level,origin,2+random.nextInt(3));
            } else if (random.nextDouble()<.25) weed(level,pos,daily.nextInt(3));
            else stone(level,pos,ROCK[daily.nextInt(4)],2);
        }
    }

    private static void stone(ServerLevel level,BlockPos pos,String id,int health) {
        level.setBlockAndUpdate(pos,MineStoneMining.stateForSource(id,health).orElseThrow());
    }

    static void weed(ServerLevel level,BlockPos pos,int variant) {
        level.setBlockAndUpdate(pos,ModBlocks.WILD_WEEDS.get().defaultBlockState()
                .setValue(WildWeedsBlock.SEASON,1).setValue(WildWeedsBlock.VARIANT,variant));
    }

    private static void clayCluster(ServerLevel level,BlockPos origin,int remaining) {
        var offset = IslandInstanceSlots.translation(level,origin);
        for (int piece=0;piece<remaining;piece++) {
            var queue = new ArrayDeque<BlockPos>();
            var seen = new HashSet<BlockPos>();
            queue.add(origin);
            seen.add(origin);
            for (int tries=0;tries<100 && !queue.isEmpty();tries++) {
                var pos = queue.remove();
                if (open(level,pos)) {
                    stone(level,pos,"818",4);
                    break;
                }
                var directions = Direction.Plane.HORIZONTAL.shuffledCopy(level.random);
                for (var direction : directions) {
                    var neighbor = pos.relative(direction);
                    if (ground(neighbor.subtract(offset)) && seen.add(neighbor)) queue.add(neighbor);
                }
            }
        }
    }

    private static final BlockPos PAN_MIN = new BlockPos(138,61,1825);
    private static final int PAN_WIDTH = 11, PAN_LENGTH = 25;

    public static boolean panWater(BlockPos p) {
        return p != null && p.getY() == PAN_MIN.getY() && p.getX() >= PAN_MIN.getX()
                && p.getX() < PAN_MIN.getX()+PAN_WIDTH && p.getZ() >= PAN_MIN.getZ() && p.getZ() < PAN_MIN.getZ()+PAN_LENGTH;
    }

    /** A player can see or use the river from either bank, including the south bend past the diggable ground. */
    public static boolean onPanBank(BlockPos feet) {
        return feet.getY() >= 60 && feet.getY() <= 65
                && feet.getX() >= PAN_MIN.getX()-4 && feet.getX() < PAN_MIN.getX()+PAN_WIDTH+4
                && feet.getZ() >= PAN_MIN.getZ()-4 && feet.getZ() < PAN_MIN.getZ()+PAN_LENGTH+4;
    }

    /** The west stream occupies the low shelf. Only near-bank, open water can glint. */
    public static BlockPos panPoint(ServerLevel level, Random r) {
        return panPoint(level, r, BlockPos.ZERO);
    }

    /** {@code site} is the farm instance offset from the authored island (ZERO for the authored copy). */
    public static BlockPos panPoint(ServerLevel level, Random r, BlockPos site) {
        for (int i=0;i<3;i++) {
            var pos=PAN_MIN.offset(site).offset(r.nextInt(PAN_WIDTH),0,r.nextInt(PAN_LENGTH));
            if (!level.hasChunkAt(pos) || !level.getFluidState(pos).is(FluidTags.WATER)
                    || !level.isEmptyBlock(pos.above())) continue;
            for (var direction:Direction.Plane.HORIZONTAL) {
                var bank=pos.relative(direction);
                if (level.hasChunkAt(bank) && level.getBlockState(bank).isFaceSturdy(level,bank,Direction.UP)
                        && level.getFluidState(bank).isEmpty()) return pos;
            }
        }
        return null;
    }
}
