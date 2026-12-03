package com.stardew.craft.gingerisland;

import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.desert.DesertConstants;
import com.stardew.craft.festival.FestivalRegistry;
import com.stardew.craft.network.payload.DesertBusFadePayload;
import com.stardew.craft.time.StardewTimeManager;
import com.stardew.craft.warp.ModTeleport;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.event.entity.player.PlayerEvent;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.PlayerTickEvent;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid="stardewcraft")
final class IslandReturnBoat {
    static final String QUESTION = "ginger.boat.return_question";
    private static final Map<ServerPlayer, UUID> aboard = new WeakHashMap<>();
    private static final Map<ServerPlayer, Long> sailing = new WeakHashMap<>();
    private static final BlockPos DOCK = new BlockPos(64,28,134);

    static boolean onBoat(ServerPlayer p) {
        boolean instanced=p.level().dimension()==IslandInstanceSlots.DIMENSION;
        if ((!instanced && p.level().dimension()!=ModDimensions.STARDEW_VALLEY) || p.isSpectator() || !p.isAlive()) return false;
        var worldFeet=BlockPos.containing(p.getX(),p.getY()-.01,p.getZ());
        if (instanced && IslandInstanceSlots.get(p.server).owner(worldFeet).isEmpty()) return false;
        var at=instanced ? IslandInstanceSlots.local(worldFeet) : worldFeet;
        if (at.getY()<59 || at.getY()>66 || at.getZ()<1916 || at.getZ()>1932 || at.getX()<165 || at.getX()>172) return false;
        var floor = p.level().getBlockState(worldFeet);
        if (at.getX()==172) return at.getZ()>=1920 && at.getZ()<=1922 && floor.is(Blocks.SPRUCE_SLAB);
        return p.onGround() && (floor.is(net.minecraft.tags.BlockTags.PLANKS) || floor.is(net.minecraft.tags.BlockTags.LOGS)
                || floor.is(net.minecraft.tags.BlockTags.WOODEN_SLABS) || floor.is(net.minecraft.tags.BlockTags.WOODEN_STAIRS));
    }

    @SubscribeEvent public static void tick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        var depart = sailing.get(p);
        if (depart != null) {
            if (p.serverLevel().getGameTime()<depart) return;
            sailing.remove(p);
            boolean landed=false;
            try {
                landed=onBoat(p) && land(p);
            } finally { WillyDockNetwork.finishBoatFade(p,landed); }
            return;
        }
        if (!onBoat(p)) { aboard.remove(p); return; }
        if (!aboard.containsKey(p)) {
            UUID nonce = UUID.randomUUID();
            aboard.put(p,nonce);
            PacketDistributor.sendToPlayer(p,new WillyDockNetwork.Offer(nonce,QUESTION));
        }
    }

    static boolean accept(ServerPlayer p,UUID nonce) {
        if (!nonce.equals(aboard.get(p))) return false;
        if (onBoat(p) && sailing.putIfAbsent(p,p.serverLevel().getGameTime()+12)==null)
            PacketDistributor.sendToPlayer(p,new DesertBusFadePayload((byte)0,10));
        return true;
    }

    private static boolean land(ServerPlayer p) {
        var level = p.serverLevel();
        if (level.dimension()==IslandInstanceSlots.DIMENSION) {
            var origin=p.getPersistentData().getString("IslandBoatMainland");
            level=origin.equals(net.minecraft.world.level.Level.OVERWORLD.location().toString())
                    ? p.server.overworld() : p.server.getLevel(ModDimensions.STARDEW_VALLEY);
            if (level==null) return false;
        }
        var date = StardewTimeManager.get();
        String festival = FestivalRegistry.activeFestivals().stream()
                .filter(f -> f.isDate(date.getCurrentSeason(),date.getCurrentDay()))
                .map(f -> f.locationKey()).filter(k -> k.equals("Town") || k.equals("Beach")).findFirst().orElse("");
        BlockPos target = switch (festival) {
            case "Town" -> DesertConstants.TOWN_RETURN_ARRIVAL;
            case "Beach" -> new BlockPos(40,64,15);
            default -> WillyDockService.fixed(p) ? DOCK : WillyDockRooms.OUTSIDE;
        };
        level.getChunkAt(target);
        if (target.equals(DOCK)) level.getChunkAt(WillyDockService.MACHINE);
        if (!WillyRepairNight.safeFeet(level,target)) { GingerIslandArrivalService.unavailable(p); return false; }
        if (target.equals(DOCK)) {
            if (!WillyDockRooms.enter(p,level,target,WillyDockRooms.OUTSIDE)) { GingerIslandArrivalService.unavailable(p); return false; }
        } else ModTeleport.to(p,level,target,festival.equals("Town") ? 90F : 180F,0);
        return p.blockPosition().equals(target);
    }

    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent e) {
        aboard.remove(e.getEntity()); sailing.remove(e.getEntity());
    }
    private IslandReturnBoat() {}
}
