package com.stardew.craft.festival.nightmarket;

import com.mojang.authlib.GameProfile;
import com.stardew.craft.festival.*;
import com.stardew.craft.player.PlayerStardewDataAPI;
import com.stardew.craft.time.StardewTimeManager;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.ServerLevelData;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import java.util.UUID;

@GameTestHolder("stardewcraft_submarine")
@PrefixGameTestTemplate(false)
public final class SubmarineVoyageGameTests {
    @GameTest(templateNamespace = "stardewcraft_submarine", template = "empty")
    public static void twoPassengersTakeTheSameVoyage(GameTestHelper h) throws ReflectiveOperationException {
        try (var alias = new com.stardew.craft.gametest.PetRefinementGameTests.FarmLevel(h)) {
            exercise(h, h.getLevel());
        }
        h.succeed();
    }

    private static void exercise(GameTestHelper h, ServerLevel level) {
        var clock = StardewTimeManager.get();
        var serverClock = (ServerLevelData)h.getLevel().getServer().overworld().getLevelData();
        int year = clock.getCurrentYear(), season = clock.getCurrentSeason(), day = clock.getCurrentDay(), hour = clock.getCurrentTime();
        long start = level.getGameTime();
        var storage = level.getServer().overworld().getDataStorage();
        var previous = FestivalWorldData.get(level);
        var rim = NightMarketSubmarineService.POOL_MIN.west();
        var last = NightMarketSubmarineService.POOL_MIN.offset(11, 0, 4);
        var pilotLight = NightMarketSubmarineService.PILOT_LIGHT;
        var oldLight = level.getBlockState(pilotLight);
        var before = new java.util.HashMap<BlockPos,net.minecraft.world.level.block.state.BlockState>();
        var payer = passenger(level,"TestSkipper");
        var guest = passenger(level,"TestGuest");
        try {
            var deck = NightMarketSubmarineService.DECK;
            before.put(deck, level.getBlockState(deck));
            level.setBlock(deck, com.stardew.craft.block.ModBlocks.SUBMARINE_HULL.get("side").get().defaultBlockState(), 2);
            for (var pos : BlockPos.betweenClosed(NightMarketSubmarineService.POOL_MIN.below(),last.below())) {
                before.put(pos.immutable(),level.getBlockState(pos));
                level.setBlock(pos,Blocks.WATER.defaultBlockState(),2);
            }
            level.setBlock(pilotLight, Blocks.AIR.defaultBlockState(), 3);
            for (var pos : BlockPos.betweenClosed(rim,last)) {
                before.put(pos.immutable(),level.getBlockState(pos));
                level.setBlock(pos,pos.getX()==rim.getX() ? Blocks.STRIPPED_WARPED_HYPHAE.defaultBlockState() : Blocks.WATER.defaultBlockState(),2);
            }
            storage.set("stardew_festival_world", new FestivalWorldData());
            clock.setCurrentYear(1); clock.setCurrentSeason(3); clock.setCurrentDay(15); clock.setCurrentTime(19 * 60);
            var data = FestivalWorldData.get(level);
            var definition = FestivalRegistry.get("NightMarket").orElseThrow();
            data.getOrCreateOverlayState(definition.mapOverlayId()).begin(definition.id(),1,3,15,FestivalMapOverlayPhase.APPLIED);
            var session = data.getOrCreateSession(definition,1,3,15);
            session.setPhase(FestivalSessionPhase.OPEN);
            NightMarketSubmarineService.tick(level,session);
            h.assertTrue(NightMarketSubmarineService.onGangway(new BlockPos(32, 60, 159))
                    && !NightMarketSubmarineService.onGangway(new BlockPos(33, 60, 159)),
                    "Festival cleanup must stop at the permanent pier");
            for (var p : java.util.List.of(payer,guest)) {
                PlayerStardewDataAPI.setMoney(p,1200);
                p.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(NightMarketSubmarineService.BEACH_RETURN_POS));
                h.assertTrue(NightMarketSubmarineService.canCross(p, true, false), "Boarding was locked at the pier");
                NightMarketSubmarineService.crossed(p, true);
                h.assertTrue(PlayerStardewDataAPI.getMoney(p)==1200, "Boarding must be free");
                p.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(NightMarketSubmarineService.CAPTAIN_POS.east()));
                NightMarketSubmarineService.openCaptain(p);
            }
            NightMarketSubmarineService.handleQuestionResponse(payer,"yes");
            NightMarketSubmarineService.handleQuestionResponse(guest,"yes");
            NightMarketSubmarineService.handleQuestionResponse(payer,"yes");
            h.assertTrue(PlayerStardewDataAPI.getMoney(payer)==200 && PlayerStardewDataAPI.getMoney(guest)==1200,"Shared trip charged twice");
            h.assertTrue(session.submarine().depth(start+200.5) == 200.5/400
                    && session.submarine().signal(start+499) == SubmarineVoyage.Signal.RED
                    && level.getBlockState(pilotLight).getLightEmission() == 10, "Travel lamp or interpolated depth missing");
            var center=NightMarketSubmarineService.POOL_MIN.east(4);
            h.assertTrue(level.getBlockState(center).is(com.stardew.craft.block.ModBlocks.SUBMARINE_HULL.get("shutter").get()),"Pool not closed for descent");
            guest.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(NightMarketSubmarineService.EXIT_BOTTOM_POS));
            h.assertTrue(!NightMarketSubmarineService.canCross(guest, false, false), "Underwater exit enabled");
            var late=passenger(level,"LateRider");
            late.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(NightMarketSubmarineService.BEACH_RETURN_POS));
            h.assertTrue(!NightMarketSubmarineService.canCross(late, true, false), "Underwater boarding enabled");
            serverClock.setGameTime(start+450);
            NightMarketSubmarineService.tick(level,session);
            h.assertTrue(level.getBlockState(center).isAir() && level.getBlockState(last).is(com.stardew.craft.block.ModBlocks.SUBMARINE_HULL.get("shutter").get())
                    && !NightMarketSubmarineService.fishingAllowed(level),"Half-open floor must not permit fishing");
            serverClock.setGameTime(start+500);
            NightMarketSubmarineService.tick(level,session);
            h.assertTrue(session.submarine().signal(start+500) == SubmarineVoyage.Signal.GREEN
                    && session.submarine().depth(start+500) == 1, "Ready lamp signalled the wrong depth");
            h.assertTrue(level.getBlockState(last).isAir() && NightMarketSubmarineService.fishingAllowed(level),"Floor did not unlock");
            h.assertTrue(!NightMarketSubmarineService.atFishingPool(level,NightMarketSubmarineService.SUBMARINE_ARRIVAL_POS)
                    && NightMarketSubmarineService.atFishingPool(level,center),"Catch area leaked onto the gangway");
            verifyCatches(h, level, guest, center);
            var underRim = rim.below();
            h.assertTrue(NightMarketSubmarineService.isInsideSubmarineBounds(underRim)
                    && !NightMarketSubmarineService.atFishingPool(level, underRim), "Under-deck swimmers lost passenger status");
            payer.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(underRim));
            var splashes = com.stardew.craft.fishing.splash.FishSplashState.get(level);
            for (int minute = 17 * 60; minute < 25 * 60 && splashes.get("Submarine") == null; minute += 10) {
                clock.setCurrentTime(minute);
                NightMarketSubmarineService.updateFishingSplash(level, minute);
            }
            var splash = splashes.get("Submarine");
            h.assertTrue(splash != null && NightMarketSubmarineService.atFishingPool(level, splash.pos()), "Missing deep-water splash");
            guest.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(NightMarketSubmarineService.CAPTAIN_POS.east()));
            NightMarketSubmarineService.openCaptain(guest);
            NightMarketSubmarineService.handleQuestionResponse(guest,"yes");
            h.assertTrue(session.submarine().returning() && !NightMarketSubmarineService.fishingAllowed(level)
                    && PlayerStardewDataAPI.getMoney(guest)==1200,"Guest could not bring everyone back for free");
            h.assertTrue(session.submarine().depth(start+700) == .5 && session.submarine().signal(start+700) == SubmarineVoyage.Signal.RED, "Returning gauge did not rise");
            h.assertTrue(splashes.get("Submarine") == null, "Returning submarine kept its fishing splash");
            serverClock.setGameTime(start+899);
            NightMarketSubmarineService.tick(level,session);
            h.assertTrue(!session.submarine().docked(),"Returned early");
            serverClock.setGameTime(start+900);
            NightMarketSubmarineService.tick(level,session);
            for (var p : java.util.List.of(payer,guest)) {
                p.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(NightMarketSubmarineService.EXIT_BOTTOM_POS));
                h.assertTrue(NightMarketSubmarineService.canCross(p, false, false), "Surface exit locked");
                NightMarketSubmarineService.crossed(p, false);
            }
            h.assertTrue(level.getBlockState(pilotLight).isAir() && session.submarine().signal(start+900) == SubmarineVoyage.Signal.OFF, "Lamp stayed on at the dock");
            clock.setCurrentTime(23*60);
            var outer = new BlockPos(26,60,157);
            var inner = new BlockPos(28,44,163);
            for (var base : java.util.List.of(outer,inner)) for (var pos : java.util.List.of(base,base.above())) {
                before.put(pos,level.getBlockState(pos));
                level.setBlock(pos,Blocks.AIR.defaultBlockState(),2);
            }
            NightMarketSubmarineService.updateHatches(level,true);
            h.assertTrue(level.getBlockState(inner).isAir() && level.getBlockState(outer)
                    .is(com.stardew.craft.block.ModBlocks.SUBMARINE_HULL.get("hatch").get()),"23:00 must close only boarding");
            var slab=level.getBlockState(outer).getCollisionShape(level,outer).bounds();
            h.assertTrue(slab.maxZ<=.18,"Closed boarding hatch must not intersect a returning passenger");
            NightMarketSubmarineService.updateHatches(level,false);
            h.assertTrue(level.getBlockState(inner).is(com.stardew.craft.block.ModBlocks.SUBMARINE_HULL.get("hatch").get()),
                    "Underwater passage must have a physical seal");
            h.assertTrue(!NightMarketSubmarineService.canCross(guest, true, false)
                    && NightMarketSubmarineService.canCross(guest, false, false), "23:00 must allow only departure");
            guest.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(NightMarketSubmarineService.BEACH_RETURN_POS));
            NightMarketSubmarineService.onLogout(new net.minecraftforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent(guest));
            clock.setCurrentDay(18);
            NightMarketSubmarineService.onLogin(new net.minecraftforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent(guest));
            h.assertTrue(guest.blockPosition().equals(new BlockPos(35, 60, 159)),
                    "A passenger who logged off on the temporary gangway returned over the ocean");
        } finally {
            level.setBlock(pilotLight, oldLight, 3);
            serverClock.setGameTime(start);
            storage.set("stardew_festival_world",previous);
            clock.setCurrentYear(year); clock.setCurrentSeason(season); clock.setCurrentDay(day); clock.setCurrentTime(hour);
            before.forEach((pos,state)->level.setBlock(pos,state,2));
        }
    }

    private static void verifyCatches(GameTestHelper h, ServerLevel level, ServerPlayer guest, BlockPos water) {
        var fishing = com.stardew.craft.fishing.data.FishingDataManager.get();
        var data = com.stardew.craft.player.PlayerDataManager.getPlayerData(guest);
        var rng = net.minecraft.util.RandomSource.create(1199L);
        guest.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(NightMarketSubmarineService.SUBMARINE_ARRIVAL_POS));
        var landed = new java.util.HashSet<String>();
        for (int i = 0; i < 256; i++) {
            var stack = fishing.selectFish(guest, level, water, 2, rng).orElseThrow().stack();
            landed.add(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath());
        }
        h.assertTrue(landed.equals(java.util.Set.of("sunfish", "octopus")),
                "First catch should be the tutorial octopus or the sunfish fallback: " + landed);
        data.addFishCatchCount("stardewcraft:sunfish", 1);
        landed.clear();
        for (int i = 0; i < 2400; i++) {
            var selection = fishing.selectFish(guest, level, water, 2, rng).orElseThrow();
            String id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(selection.stack().getItem()).getPath();
            landed.add(id);
            if (id.equals("pearl")) h.assertTrue(selection.skipMinigame(), "Pearl opened the fish minigame");
            if (landed.containsAll(java.util.Set.of("blobfish", "spook_fish", "midnight_squid", "pearl"))) return;
        }
        h.fail("Missing deep-sea catches: " + landed);
    }

    private static FakePlayer passenger(ServerLevel level,String name) {
        return new FakePlayer(level,new GameProfile(UUID.randomUUID(),name)) {
            @Override public void teleportTo(ServerLevel world,double x,double y,double z,float yaw,float pitch) {
                setServerLevel(world);
                setPos(x,y,z);
            }
        };
    }
}
