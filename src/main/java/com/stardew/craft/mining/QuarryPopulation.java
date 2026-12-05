package com.stardew.craft.mining;

import com.stardew.craft.player.PlayerStardewDataAPI;
import com.stardew.craft.sound.ModSounds;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.ClipContext;
import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.monster.MonsterSpawnContext;
import com.stardew.craft.monster.StardewMonsterEntity;
import com.stardew.craft.time.StardewTimeManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** MineShaft.getMonsterForThisLevel uses source tile coordinates, not distance along the route. */
public final class QuarryPopulation {
    private static final String DAY="StardewQuarryDay";
    private static final AABB CAVE=new AABB(124,69,-254,206,80,-146);
    private QuarryPopulation() {}

    public static boolean canTarget(StardewMonsterEntity mob,Player player) {
        return !mob.getPersistentData().contains(DAY) || QuarryMineGround.inside(player.level(),player.blockPosition());
    }

    public static boolean expired(StardewMonsterEntity mob) {
        var tag=mob.getPersistentData();
        return tag.contains(DAY) && tag.getInt(DAY)!=StardewTimeManager.get().getAbsoluteDay();
    }

    static void populate(ServerLevel level,int day,QuarryStones stones,boolean spawnMobs) {
        var rng=RandomSource.create(level.getSeed() ^ (day*0x9e3779b97f4a7c15L) ^ 77377L);
        var spots=new BlockPos[80*105/100];
        for (int i=0;i<spots.length;i++) spots[i]=new BlockPos(rng.nextInt(80),0,rng.nextInt(105));
        double chance=rng.nextInt(10,30)/50.0;
        double luck=level.players().stream().filter(p->QuarryMineGround.inside(level,p.blockPosition()))
                .mapToDouble(PlayerStardewDataAPI::getDailyLuck).average().orElse(0);
        if (spawnMobs) for (var mob:level.getEntitiesOfClass(StardewMonsterEntity.class,CAVE,
                m->m.getPersistentData().contains(DAY))) mob.discard();
        // adjustLevelChances sets the quarry's Stone-tile chance back to .02
        // after the buff check. Repellent still suppresses other tiles and reinforcements.
        boolean otherTiles=spawnMobs && !repelled(level);
        var nodes=new LinkedHashMap<BlockPos,OrdinaryMinePopulation.Node>();
        for (int x=0;x<80;x++) for (int z=0;z<105;z++) {
            var pos=new BlockPos(125+x,71,z-253);
            if (!QuarryMineGround.stoneTile(pos.below())) {
                if (otherTiles && QuarryMineGround.contains(level,pos.below()) && rng.nextDouble()<.02
                        && level.isEmptyBlock(pos) && level.isEmptyBlock(pos.above()))
                    spawnLocal(level,pos,spots,day,rng);
                continue;
            }
            if (!QuarryStones.free(level,pos)) continue;
            if (rng.nextDouble()<chance) {
                var node=QuarryStones.select(new BlockPos(x,0,z),spots,
                        nodes.containsKey(pos.west()) || nodes.containsKey(pos.north()),luck,rng);
                if (node!=null) nodes.put(pos,node);
            } else if (rng.nextDouble()<.02 && pos.distSqr(QuarryMine.ENTRY)>25) {
                if (spawnMobs) spawnLocal(level,pos,spots,day,rng);
            } else if (rng.nextDouble()<.005) {
                // North-west anchor. The other three cells are later in source column order.
                stones.clump(level,pos,rng.nextBoolean());
            }
        }
        // Clear irregular pockets before committing blocks, including the occasional monster pocket.
        int tries=nodes.size()>35 ? nodes.size()/35 : 0;
        for (int i=0;i<tries && !nodes.isEmpty();i++) {
            var center=new ArrayList<>(nodes.keySet()).get(rng.nextInt(nodes.size()));
            int radius=rng.nextInt(3,8)/2;
            boolean pocket=rng.nextDouble()<.1;
            for (int dx=-radius;dx<radius;dx++) for (int dz=-radius;dz<radius;dz++) {
                var pos=center.offset(dx,0,dz);
                if (nodes.remove(pos)!=null && pocket && rng.nextDouble()<.12 && spawnMobs)
                    spawnLocal(level,pos,spots,day,rng);
            }
        }
        nodes.forEach((pos,node)->stones.place(level,pos,node));
        stones.clusters(level,luck,rng);
    }

    private static boolean repelled(ServerLevel level) {
        return level.getServer().getPlayerList().getPlayers().stream()
                .anyMatch(p->p.hasEffect(com.stardew.craft.effect.ModMobEffects.AVOID_MONSTERS.get()));
    }

    private static void spawnLocal(ServerLevel level,BlockPos pos,BlockPos[] spots,int day,RandomSource rng) {
        if (pos.distSqr(QuarryMine.ENTRY)<=25) return;
        var tile=new BlockPos(pos.getX()-125,0,pos.getZ()+253);
        boolean copper=false;
        for (var spot:spots) if (spot.distSqr(tile)<16) { copper=true;break; }
        var mob=create(level,tile.getX(),tile.getZ(),copper,rng);
        var shape=level.getBlockState(pos).getCollisionShape(level,pos);
        double rise=shape.isEmpty()?0:shape.max(Direction.Axis.Y);
        add(level,mob,Vec3.atBottomCenterOf(pos).add(0,rise,0),day);
    }

    private static boolean add(ServerLevel level,StardewMonsterEntity mob,Vec3 pos,int day) {
        mob.setPos(pos);
        mob.getPersistentData().putInt(DAY,day);
        mob.setPersistenceRequired();
        return level.noCollision(mob,mob.getBoundingBox()) && level.addFreshEntity(mob);
    }

    public static void tenMinutes(ServerLevel level) {
        if (level==null) return;
        var party=level.players().stream().filter(p->!p.isSpectator() && QuarryMineGround.inside(level,p.blockPosition())).toList();
        if (party.isEmpty()) return;
        var mine=QuarryMine.get(level);
        mine.ensurePopulation(level);
        if (level.random.nextDouble()<.1 && !repelled(level)) reinforce(level,party,level.random);
    }

    // Source bats enter from outside the viewport. Solid MC mountain walls would trap them.
    // Walk the connected air above the nodes and prefer a bend hidden from every farmer.
    static boolean reinforce(ServerLevel level,java.util.List<? extends Player> party,RandomSource rng) {
        var origin=party.get(rng.nextInt(party.size())).blockPosition().atY(73);
        var queue=new java.util.ArrayDeque<BlockPos>();
        var seen=new java.util.HashSet<BlockPos>();
        queue.add(origin);
        seen.add(origin);
        BlockPos best=null;
        double score=-1;
        while (!queue.isEmpty()) {
            var pos=queue.remove();
            for (var dir:Direction.Plane.HORIZONTAL) {
                var next=pos.relative(dir);
                if (!seen.add(next) || next.distSqr(origin)>28*28 || !level.hasChunkAt(next)
                        || !QuarryMineGround.contains(level,next.atY(70)) || !level.isEmptyBlock(next)) continue;
                queue.add(next);
            }
            var center=Vec3.atCenterOf(pos);
            if (party.stream().anyMatch(p->p.distanceToSqr(center)<12*12)) continue;
            boolean hidden=party.stream().allMatch(p->level.clip(new ClipContext(p.getEyePosition(),center,
                    ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p)).getType()!=net.minecraft.world.phys.HitResult.Type.MISS);
            if (!hidden && party.stream().anyMatch(p->p.distanceToSqr(center)<20*20)) continue;
            double weight=(hidden?2:0)+rng.nextDouble();
            if (weight>score) { best=pos; score=weight; }
        }
        if (best==null) return false;
        var skull=ModEntities.HAUNTED_SKULL.get().create(level);
        skull.initialize(MonsterSpawnContext.capture(level,MonsterSpawnContext.Source.WORLD,77377));
        skull.addTag("sd_focused_on_farmers");
        if (!add(level,skull,Vec3.atBottomCenterOf(best),StardewTimeManager.get().getAbsoluteDay())) return false;
        for (var player:party) player.playNotifySound(ModSounds.ROCK_GOLEM_HIT.get(),SoundSource.HOSTILE,1,1);
        return true;
    }

    static StardewMonsterEntity create(ServerLevel level,int x,int z,boolean copper,RandomSource rng) {
        var context=MonsterSpawnContext.capture(level,MonsterSpawnContext.Source.WORLD,77377);
        if (z>59) {
            var slime=ModEntities.SLUDGE.get().create(level);
            slime.initialize(context);
            slime.quarryMineral(copper);
            return slime;
        }
        if (z<51 && x>=70) {
            var skeleton=(rng.nextBoolean()?ModEntities.SKELETON:ModEntities.SKELETON_MAGE).get().create(level);
            skeleton.initialize(new MonsterSpawnContext(MonsterSpawnContext.Source.ORDINARY_MINE,77377,
                    context.bottomReached(),null,0,rng.nextInt(1,3)));
            return skeleton;
        }
        var skull=ModEntities.HAUNTED_SKULL.get().create(level);
        skull.initialize(context);
        if (z>=51) skull.addTag("sd_focused_on_farmers");
        return skull;
    }
}
