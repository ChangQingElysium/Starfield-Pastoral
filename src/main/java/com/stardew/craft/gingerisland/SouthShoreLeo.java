package com.stardew.craft.gingerisland;

import com.stardew.craft.cutscene.server.EventSeenData;
import com.stardew.craft.sound.ModSounds;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.PlayerTickEvent;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

/** A personal, freely approached actor on the first visit to IslandSouth. */
@EventBusSubscriber(modid="stardewcraft")
public final class SouthShoreLeo {
    public static final Vec3 PEEK = new Vec3(196.5,62,1883.5);
    private static final String VISITED = "stardewcraft_visited_south_shore";
    private static final String START = "stardewcraft_shore_leo_start";

    private static final String TRAIL = "stardewcraft_shore_leo_treehouse_trail";

    public static boolean hasVisited(ServerPlayer player) {
        return player.getPersistentData().getBoolean(VISITED);
    }

    static void arrive(ServerPlayer p) {
        var tag=p.getPersistentData();
        if (tag.getBoolean(VISITED)) return;
        ShoreCrabVisits.firstLanding(p);
        tag.putBoolean(VISITED,true);
        com.stardew.craft.player.HatShopAchievements.reachedIslandSouth(p);
        tag.putBoolean(TRAIL,true);
        if (!HutFirstParrot.leoLivesOnIsland(p)
                && !EventSeenData.get(p.serverLevel()).hasSeen(p.getUUID(),HutFirstParrot.INTRO))
            tag.putLong(START,-1);
    }

    @SubscribeEvent public static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || p.tickCount%2!=0) return;
        var tag=p.getPersistentData();
        var level=p.serverLevel();
        if (!VolcanoPassages.portalWorld(level)) return;
        var offset = HutFirstParrot.offset(p);
        var local = p.position().subtract(Vec3.atLowerCornerOf(offset));
        // An existing save can already be on the quay when this first-visit event is installed.
        if (!tag.getBoolean(VISITED)
                && WillyDockLanding.FEET.closerToCenterThan(local,8) && VolcanoPassages.owner(level,p.blockPosition()).isPresent()) arrive(p);
        // Players who saw the old dead-end can see the corrected run once by revisiting the lookout.
        if (tag.getBoolean(VISITED) && !tag.getBoolean(TRAIL) && local.distanceToSqr(PEEK)<12*12) {
            tag.putBoolean(TRAIL,true);
            if (!HutFirstParrot.leoLivesOnIsland(p) && !EventSeenData.get(level).hasSeen(p.getUUID(),HutFirstParrot.INTRO)
                    && HutFirstParrot.owner(level,offset).filter(id -> !com.stardew.craft.mining.GoldenWalnutData.get(p.server,id).firstParrotFed()).isPresent())
                tag.putLong(START,-1);
        }
        if (!tag.contains(START)) return;
        long start=tag.getLong(START), now=level.getGameTime();
        if (HutFirstParrot.inside(p) || start>=0 && now-start>=LeoTreehouseTrail.END_TICK) {
            tag.remove(START);
            return;
        }
        Vec3 actor = start<0 ? PEEK : LeoTreehouseTrail.at(LeoTreehouseTrail.distance((now-start)/20.0));
        if (local.distanceToSqr(actor)>48*48) return;
        if (start>=0 && actor.z < 1829 && p.tickCount%10==0)
            com.stardew.craft.interior.door.TownDoorRuntime.openForNpc(level,LeoTreehouseDoor.OUTSIDE.offset(offset));
        double dx=local.x-PEEK.x, dz=local.z-PEEK.z;
        if (start<0 && dx*dx+dz*dz<=16 && Math.abs(p.getY()-PEEK.y)<4) {
            start=now;
            tag.putLong(START,start);
            p.playNotifySound(ModSounds.PARROT_SQUAWK.get(),SoundSource.NEUTRAL,.8F,1);
        } else if (p.tickCount%10!=0) return;
        PacketDistributor.sendToPlayer(p,new WillyDockNetwork.ShoreBoy(start));
    }
    private SouthShoreLeo() {}
}
