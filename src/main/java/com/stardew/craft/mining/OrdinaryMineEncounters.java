package com.stardew.craft.mining;

import com.stardew.craft.core.ModMiningDimensions;
import com.stardew.craft.effect.ModMobEffects;
import com.stardew.craft.entity.monster.RoyalSerpentEntity;
import com.stardew.craft.event.MineMonsterSpawnHandler;
import com.stardew.craft.network.MineAtmospherePacket;
import com.stardew.craft.time.StardewTimeManager;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.LevelTickEvent;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;
import java.util.*;

/** MineShaft ten-minute flying encounters and 30..40-second swarm fog. */
@EventBusSubscriber(modid="stardewcraft")
public final class OrdinaryMineEncounters {
    private record Swarm(MineFloorData generation,long endsAt) {}
    private record SentAtmosphere(MineFloorAddress room, MineFloorData generation, Swarm swarm) {}
    private static final Map<ServerLevel,Map<MineFloorAddress,Swarm>> swarms=new WeakHashMap<>();
    private static final Map<ServerLevel,Long> lastTicks=new WeakHashMap<>();
    private static final Map<ServerPlayer,SentAtmosphere> sent=new WeakHashMap<>();

    public static void performTenMinuteUpdate(MinecraftServer server) {
        var level=server.getLevel(ModMiningDimensions.STARDEW_MINING);if(level==null)return;
        var manager=MineFloorDataManager.get(level);
        var current=swarms.computeIfAbsent(level,k->new HashMap<>());
        var occupied=new HashSet<MineFloorAddress>();
        for(var player:level.players()) occupied.add(MineFloorAddress.at(player.blockPosition()));
        for(var address:occupied) {
            int floor=address.number();
            if(floor<=0 || floor%5==0)continue;
            var data=manager.getFloorData(address);
            if(data==null || data.getGenerationVersion()!=OrdinaryMineRuntime.VERSION || data.isTreasureRoom() || current.containsKey(address))continue;
            var party=address.party(level);
            if(data.quarry()) {
                if(level.random.nextDouble()<.1 && level.getServer().getPlayerList().getPlayers().stream()
                        .noneMatch(p->p.hasEffect(ModMobEffects.AVOID_MONSTERS.get()))) spawnFlying(level,address,data);
                continue;
            }
            if(!MineMonsterSpawnHandler.isImplemented(flyingMonster(floor, data.difficulty()))
                    && !(floor>=171 && MineMonsterSpawnHandler.isImplemented("iridium_bat")))continue;
            if(level.random.nextDouble()>=.1 || (data.difficulty()==0
                    && party.stream().anyMatch(p->p.hasEffect(ModMobEffects.AVOID_MONSTERS.get()))))continue;
            if(floor>10 && !data.isMonsterArea() && level.random.nextDouble()<.11) {
                long end=StardewTimeManager.get().getSimulationGameTime()+(35+level.random.nextInt(11)-5)*20L;
                current.put(address,new Swarm(data,end));
            } else spawnFlying(level,address,data);
        }
    }

    @SubscribeEvent public static void tick(LevelTickEvent.Post event) {
        if(!(event.getLevel() instanceof ServerLevel level) || level.dimension()!=ModMiningDimensions.STARDEW_MINING)return;
        long now=StardewTimeManager.get().getSimulationGameTime();
        Long previous=lastTicks.put(level,now);
        boolean advanced=previous!=null && previous!=now;
        var current=swarms.computeIfAbsent(level,k->new HashMap<>());
        var manager=MineFloorDataManager.get(level);
        for(var iterator=current.entrySet().iterator();iterator.hasNext();) {
            var entry=iterator.next();var swarm=entry.getValue();var address=entry.getKey();
            long remaining=swarm.endsAt()-now;
            if(remaining<=0 || manager.getFloorData(address)!=swarm.generation() || swarm.generation().getGenerationVersion()!=OrdinaryMineRuntime.VERSION) { iterator.remove();continue; }
            // Original crosses a four-second boundary, stopping new spawns for its last five seconds.
            if(advanced && remaining>100 && (swarm.endsAt()-previous)/80 != remaining/80) spawnFlying(level,address,swarm.generation());
        }
        for(var p:level.players()) {
            var address=MineFloorAddress.at(p.blockPosition());
            var generation=manager.getFloorData(address);
            var swarm=current.get(address);
            var value=new SentAtmosphere(address,generation,swarm);
            if(value.equals(sent.get(p)) && !(swarm!=null && advanced && now%20==0)) continue;
            var atmosphere=generation==null || address.number()<=0
                    ? new MineAtmosphere(address.number(),false,false)
                    : generation.quarry() ? new MineAtmosphere(address.number(),false,generation.difficulty()>0,true)
                    : MineAtmosphere.forRoom(OrdinaryMineLayout.load(level,address),address.number(),generation.difficulty());
            PacketDistributor.sendToPlayer(p,new MineAtmospherePacket(address,atmosphere,
                    swarm==null?0:(int)Math.max(0,swarm.endsAt()-now)));
            sent.put(p,value);
        }
    }

    @SubscribeEvent public static void changedDimension(net.minecraftforge.event.entity.player.PlayerEvent.PlayerChangedDimensionEvent event) {
        if(event.getEntity() instanceof ServerPlayer player) sent.remove(player);
    }

    public static String flyingMonster(int floor) {
        return flyingMonster(floor, 0);
    }

    static String skullSerpent(int difficulty) { return difficulty > 0 ? RoyalSerpentEntity.ID : "serpent"; }

    static String flyingMonster(int floor, int difficulty) {
        if(floor>120)return skullSerpent(difficulty);
        if(floor<11 || floor==120)return "";
        if(floor<30)return difficulty>0?"blue_squid":"fly";
        if(floor<40)return floor>30?"bat":"";
        return floor<80?"frost_bat":"lava_bat";
    }
    static Mob spawnFlying(ServerLevel level,MineFloorAddress address,MineFloorData data) {
        int floor=address.number();
        String kind=data.quarry()?"haunted_skull":flyingMonster(floor, data.difficulty());if(kind.isEmpty())return null;
        if(floor>=171 && level.random.nextBoolean())kind="iridium_bat";
        if(!MineMonsterSpawnHandler.isImplemented(kind))return null;
        var layout=OrdinaryMineLayout.load(level,address);
        int x=0,z=0;
        switch(level.random.nextInt(4)) {
            case 0->x=level.random.nextInt(layout.width);
            case 1->{x=layout.width-1;z=level.random.nextInt(layout.depth);}
            case 2->{z=layout.depth-1;x=level.random.nextInt(layout.width);}
            case 3->z=level.random.nextInt(layout.depth);
        }
        // Preserve the source edge choice; physical fliers resolve a loaded interior air point at spawn.
        var p=layout.position(address,x,z);
        if(data.quarry()) {
            var players=level.players().stream().filter(player->MineFloorAddress.at(player.blockPosition()).equals(address)).toList();
            int edgeX=x,edgeZ=z;
            p=layout.cells.stream().filter(c->c.reachable() && c.solid())
                    .sorted(java.util.Comparator.comparingInt(c->Math.abs(c.x()-edgeX)+Math.abs(c.z()-edgeZ)))
                    .map(c->layout.position(address,c.x(),c.z()).above(2))
                    .filter(q->level.hasChunkAt(q) && level.isEmptyBlock(q)
                            && players.stream().noneMatch(player->player.distanceToSqr(Vec3.atCenterOf(q))<144)
                            && players.stream().anyMatch(player->player.distanceToSqr(Vec3.atCenterOf(q))<48*48))
                    .findFirst().orElse(null);
            if(p==null) return null;
        }
        var mob=MineMonsterSpawnHandler.spawnConfiguredMonster(level,kind,Vec3.atBottomCenterOf(p),0,com.stardew.craft.monster.MonsterSpawnContext.mine(level,address,data),
                m->{m.setPersistenceRequired();m.addTag(OrdinaryMineRuntime.MOB_TAG);m.addTag("sd_focused_on_farmers");});
        if(mob!=null) {
            data.addGeneratedMonster(mob.getUUID());MineFloorDataManager.get(level).setFloorData(address,data);
            if(data.quarry()) for(var player:level.players()) {
                if(MineFloorAddress.at(player.blockPosition()).equals(address))
                    player.playNotifySound(com.stardew.craft.sound.ModSounds.ROCK_GOLEM_HIT.get(),net.minecraft.sounds.SoundSource.HOSTILE,1,1);
            }
            if (mob instanceof com.stardew.craft.entity.monster.MineBatEntity bat) {
                bat.startPursuit();
                bat.playSound(com.stardew.craft.sound.ModSounds.BAT_SCREECH.get(), 1, 1);
            }
            if (mob instanceof com.stardew.craft.entity.monster.MineSerpentEntity) mob.playSound(com.stardew.craft.sound.ModSounds.SERPENT_DIE.get(), 1, 1);
            var target=level.getNearestPlayer(mob,64);if(target!=null)mob.setTarget(target);
        }
        return mob;
    }
}
