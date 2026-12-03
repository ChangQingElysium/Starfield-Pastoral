package com.stardew.craft.festival.nightmarket;

import com.mojang.authlib.GameProfile;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.festival.*;
import com.stardew.craft.gametest.PetRefinementGameTests;
import com.stardew.craft.gingerisland.GingerIslandBlocks;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.time.StardewTimeManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ServerLevelData;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.HashMap;
import java.util.List;
import java.util.UUID;

@GameTestHolder("stardewcraft_night_market")
@PrefixGameTestTemplate(false)
public final class NightMarketMermaidGameTests {
    private static final BlockPos AT = NightMarketMermaidService.CABIN;
    private static final BlockPos DOOR = NightMarketMermaidService.DOOR;
    private static final BlockPos FIRST = NightMarketMermaidService.FIRST_SHELL;
    private static final List<Integer> TUNE = List.of(0,4,3,1,2);
    private NightMarketMermaidGameTests() {}

    @GameTest(template = "empty")
    public static void twoSpectatorsPlayInTheShip(GameTestHelper h) throws ReflectiveOperationException {
        try (var alias = new PetRefinementGameTests.FarmLevel(h)) {
            var level = h.getLevel();
            var storage = level.getServer().overworld().getDataStorage();
            var previous = FestivalWorldData.get(level);
            var clock = StardewTimeManager.get();
            var serverTime = (ServerLevelData)level.getLevelData();
            int year=clock.getCurrentYear(), season=clock.getCurrentSeason(), day=clock.getCurrentDay(), time=clock.getCurrentTime();
            long start=level.getGameTime();
            var before = new HashMap<BlockPos,BlockState>();
            try {
                storage.set("stardew_festival_world",new FestivalWorldData());
                clock.setCurrentYear(1); clock.setCurrentSeason(3); clock.setCurrentDay(16); clock.setCurrentTime(17*60);
                var def=FestivalRegistry.get("NightMarket").orElseThrow();
                var data=FestivalWorldData.get(level);
                var overlay=data.getOrCreateOverlayState(def.mapOverlayId());
                overlay.begin(def.id(),1,3,16,FestivalMapOverlayPhase.APPLIED);
                var base=new BlockPos(13,40,127);
                // An old map snapshot displaced a player's block when it filled the former interior with sand.
                overlay.setRuntimePatch(new FestivalMapPatch(def.mapOverlayId(),base,115,39,54,List.of(
                        new FestivalMapPatchEntry(AT.subtract(base), Blocks.EMERALD_BLOCK.defaultBlockState(), Blocks.SAND.defaultBlockState(),null,null))));
                data.getOrCreateSession(def,1,3,16).setPhase(FestivalSessionPhase.OPEN);
                for (var pos:BlockPos.betweenClosed(AT,AT.offset(8,7,11))) {
                    before.put(pos.immutable(),level.getBlockState(pos)); level.setBlock(pos,Blocks.SAND.defaultBlockState(),18);
                }
                before.put(DOOR,level.getBlockState(DOOR));level.setBlock(DOOR,Blocks.WARPED_DOOR.defaultBlockState(),18);
                NightMarketCabinUpgrade.apply(level);
                h.assertTrue(NightMarketMermaidService.ready(level),"No clear destination after installing ship");
                h.assertTrue(overlay.runtimePatch().entries().size()==864 &&
                        com.stardew.craft.port.PortJava.getFirst(overlay.runtimePatch().entries()).baseState().is(Blocks.EMERALD_BLOCK),"Cabin replaced the pier's restoration snapshot");
                var a=spectator(level,"FirstSpectator"); var b=spectator(level,"SecondSpectator");
                for (var visitor:List.of(a,b)) {
                    h.assertTrue(NightMarketMermaidService.canCross(visitor,true,false),"Door did not admit spectator");
                    visitor.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(NightMarketMermaidService.ARRIVAL));
                    NightMarketMermaidService.crossed(visitor,true);
                }
                for (int note:TUNE) strike(a,note);
                serverTime.setGameTime(start+1420);
                for (int n:List.of(0,4,3)) strike(a,n);
                for (int n:List.of(1,2)) strike(b,n);
                serverTime.setGameTime(start+1490);
                for (var visitor:List.of(a,b)) {
                    NightMarketMermaidService.update(visitor);
                    h.assertTrue(pearls(visitor)==0,"Premature or shared pearl");
                }
                for (int n:List.of(1,2)) strike(a,n);
                serverTime.setGameTime(start+1559);
                NightMarketMermaidService.update(a);h.assertTrue(pearls(a)==0,"Early reward");
                serverTime.setGameTime(start+1560);
                NightMarketMermaidService.update(a);h.assertTrue(pearls(a)==1 && pearls(b)==0,"Personal score/reward");
                TUNE.forEach(n->strike(a,n)); TUNE.forEach(n->strike(b,n));
                serverTime.setGameTime(start+1630);NightMarketMermaidService.update(a);NightMarketMermaidService.update(b);
                h.assertTrue(pearls(a)==1 && pearls(b)==1,"Each visitor can collect exactly once");
                a.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(NightMarketMermaidService.INNER_DOOR));NightMarketMermaidService.update(a);
                h.assertTrue(a.blockPosition().equals(NightMarketMermaidService.INNER_DOOR),"Legacy coordinate warp on threshold");
                clock.setCurrentTime(24*60+30);
                h.assertTrue(!NightMarketMermaidService.canCross(a,true,false) && NightMarketMermaidService.canCross(a,false,false),
                        "Only departure remains available after 00:30");
                NightMarketMermaidService.crossed(a,false);
                h.assertTrue(!a.getPersistentData().contains("StardewMermaidBoat"),"Spectator retained score on exit");
            } finally {
                before.forEach((p,s)->level.setBlock(p,s,18));
                storage.set("stardew_festival_world",previous);serverTime.setGameTime(start);
                clock.setCurrentYear(year);clock.setCurrentSeason(season);clock.setCurrentDay(day);clock.setCurrentTime(time);
            }
        }
        h.succeed();
    }

    /** Visit the ship through the real purchase-free entrance and play the physical notes for the veil recipe. */
    public static ItemStack collectForTailoring(GameTestHelper h,FakePlayer farmer) {
        var level=farmer.serverLevel();
        var saved=new HashMap<BlockPos,BlockState>();
        var serverTime=(ServerLevelData)level.getLevelData();
        long start=level.getGameTime();
        try {
            var floor=NightMarketMermaidService.ARRIVAL.below();
            for (var p:List.of(floor,floor.above(2),DOOR)) saved.put(p,level.getBlockState(p));
            level.setBlock(floor,ModBlocks.BLUE_PAINTED_PLANKS.get().defaultBlockState(),18);
            level.setBlock(floor.above(2),Blocks.AIR.defaultBlockState(),18);
            level.setBlock(DOOR,Blocks.WARPED_DOOR.defaultBlockState(),18);
            for(int i=0;i<5;i++){var pos=FIRST.east(i);saved.put(pos,level.getBlockState(pos));
                level.setBlock(pos,GingerIslandBlocks.get("ginger_island_shell_clam").defaultBlockState(),18);}
            h.assertTrue(NightMarketMermaidService.canCross(farmer,true,false),"Mermaid show is closed");
            farmer.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(NightMarketMermaidService.ARRIVAL));
            NightMarketMermaidService.crossed(farmer,true);
            serverTime.setGameTime(start+1420);TUNE.forEach(n->strike(farmer,n));
            serverTime.setGameTime(start+1490);NightMarketMermaidService.update(farmer);
            int slot=farmer.getInventory().findSlotMatchingItem(ModItems.PEARL.toStack());
            h.assertTrue(slot>=0,"No pearl after playing shells for the veil");
            return farmer.getInventory().removeItem(slot,1);
        } finally {
            farmer.getPersistentData().remove("StardewMermaidBoat");
            serverTime.setGameTime(start);saved.forEach((p,s)->level.setBlock(p,s,18));
        }
    }

    private static FakePlayer spectator(ServerLevel level,String name) {
        return new FakePlayer(level,new GameProfile(UUID.randomUUID(),name)) {
            @Override public void teleportTo(ServerLevel world,double x,double y,double z,float yaw,float pitch) {
                setServerLevel(world);setPos(x,y,z);
            }
        };
    }
    private static int pearls(FakePlayer p){return p.getInventory().countItem(ModItems.PEARL.get());}
    private static void strike(FakePlayer p,int n) {
        var key=FIRST.east(n);p.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(key.south().below()));hit(p,key);
    }
    private static void hit(FakePlayer player,BlockPos pos) {
        NightMarketMermaidService.use(new PlayerInteractEvent.RightClickBlock(player,InteractionHand.MAIN_HAND,pos,
                new BlockHitResult(Vec3.atCenterOf(pos), Direction.SOUTH,pos,false)));
    }
}
