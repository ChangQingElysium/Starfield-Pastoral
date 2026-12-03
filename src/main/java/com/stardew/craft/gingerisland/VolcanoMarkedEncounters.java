package com.stardew.craft.gingerisland;

import com.stardew.craft.event.MineMonsterSpawnHandler;
import java.util.ArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

/** Source cyan marks are sampled without replacement. Never reroll a blocked candidate. */
final class VolcanoMarkedEncounters {
    private VolcanoMarkedEncounters() {}

    static void spawn(ServerLevel level, BlockPos origin, int floor, String plan, RandomSource rng, int day) {
        var points=new ArrayList<>(VolcanoDailyPieces.plan(plan).cyan());
        for (int i=0;i<7 && !points.isEmpty();i++) {
            var point=origin.offset(points.remove(rng.nextInt(points.size())));
            if (!level.getBlockState(point).isAir() || !level.getBlockState(point.above()).isAir()
                    || !level.getBlockState(point.below()).isFaceSturdy(level,point.below(),net.minecraft.core.Direction.UP)
                    || VolcanoEncounters.occupied(level,point)) continue;
            String kind=null;
            if (rng.nextDouble() <= .25) {
                for (int trial=0;trial<20;trial++) {
                    var candidate=point.offset(rng.nextInt(-10,11),0,rng.nextInt(-10,11));
                    if (!VolcanoPassages.inside(candidate,origin) || !openPool(level,candidate)) continue;
                    point=candidate;
                    kind="lava_lurk";
                    break;
                }
            }
            if (kind==null) kind=rng.nextDouble()<=.2 ? "hot_head" : "tiger_slime";
            MineMonsterSpawnHandler.spawnConfiguredMonster(level,kind,Vec3.atBottomCenterOf(point),rng.nextFloat()*360,floor,mob->{
                mob.getPersistentData().putInt(VolcanoEncounters.BORN_DAY,day);
                mob.getPersistentData().putInt("VolcanoFloor",floor);
                mob.setPersistenceRequired();
            });
        }
    }
    static boolean openPool(ServerLevel level,BlockPos feet) {
        for(int x=-1;x<=1;x++) for(int z=-1;z<=1;z++){
            var at=feet.offset(x,-1,z);
            if(!level.hasChunkAt(at) || !level.getFluidState(at).is(FluidTags.LAVA) || !level.getBlockState(at.above()).isAir())return false;
        }
        return true;
    }
}
