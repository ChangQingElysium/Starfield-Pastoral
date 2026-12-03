package com.stardew.craft.festival.squid;

import com.mojang.authlib.GameProfile;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.cutscene.runtime.EventActorEntity;
import com.stardew.craft.festival.FestivalMapOverlayPhase;
import com.stardew.craft.festival.FestivalRegistry;
import com.stardew.craft.festival.FestivalWorldData;
import com.stardew.craft.festival.FishingFestivalBooths;
import com.stardew.craft.festival.trout.DerbyAttendant;
import com.stardew.craft.gametest.PetRefinementGameTests;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.time.StardewTimeManager;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

@GameTestHolder("stardewcraft_source_tiles")
@PrefixGameTestTemplate(false)
public final class SquidFestBoothGameTests {
    @GameTest(template = "ring_utilities", timeoutTicks = 200)
    public static void twoAnglersClaimAtTheAttendantAcrossBothDays(GameTestHelper h) {
        var level = h.getLevel();
        var west = FishingFestivalBooths.SQUID.westEnd();
        var spawn = west.offset(2, 0, -1);
        boolean forced = level.setChunkForced(spawn.getX() >> 4, spawn.getZ() >> 4, true);
        h.startSequence().thenWaitUntil(() -> h.assertTrue(level.isPositionEntityTicking(spawn), "Waiting for the booth chunk")).thenExecute(() -> {
            try {
                checkVisit(h, west, spawn);
            } catch (ReflectiveOperationException ex) {
                throw new IllegalStateException(ex);
            } finally {
                if (forced) level.setChunkForced(spawn.getX() >> 4, spawn.getZ() >> 4, false);
            }
        }).thenSucceed();
    }

    private static FakePlayer angler(net.minecraft.server.level.ServerLevel level, String name) {
        return new FakePlayer(level, new GameProfile(UUID.randomUUID(), name)) {
            @Override public java.util.OptionalInt openMenu(net.minecraft.world.MenuProvider provider) {
                containerMenu = provider.createMenu(1, getInventory(), this);
                return java.util.OptionalInt.of(1);
            }
        };
    }

    private static void checkVisit(GameTestHelper h, BlockPos west, BlockPos spawn) throws ReflectiveOperationException {
        var level = h.getLevel();
        var clock = StardewTimeManager.get();
        int season = clock.getCurrentSeason(), day = clock.getCurrentDay();
        var previous = FestivalWorldData.get(level);
        var storage = level.getServer().overworld().getDataStorage();
        var counter = west.east(2);
        var oldTable = level.getBlockState(counter);
        try (var valley = new PetRefinementGameTests.FarmLevel(h)) {
            clock.setCurrentSeason(FestivalRegistry.WINTER);
            clock.setCurrentDay(12);
            var world = new FestivalWorldData();
            storage.set("stardew_festival_world", world);
            world.getOrCreateOverlayState("Beach-SquidFest").begin("SquidFest", clock.getCurrentYear(),
                    FestivalRegistry.WINTER, 12, FestivalMapOverlayPhase.APPLIED);
            level.setBlockAndUpdate(counter, ModBlocks.BIRCH_TABLE.get().defaultBlockState());
            var booth = DerbyAttendant.SQUID;
            booth.refresh(level);
            booth.refresh(level);
            var attendants = level.getEntitiesOfClass(EventActorEntity.class, new AABB(spawn).inflate(1),
                    actor -> DerbyAttendant.MODEL.equals(actor.getNpcId()));
            h.assertTrue(attendants.size() == 1, "Repeated refresh must leave one attendant");
            var clerk = com.stardew.craft.port.PortJava.getFirst(attendants);
            h.assertTrue(clerk.getName().equals(net.minecraft.network.chat.Component.translatable(
                    "entity.stardewcraft.npc.squid_fest_attendant")), "Winter clerk has the summer event name");
            var first = angler(level, "SquidFirst");
            var second = angler(level, "SquidSecond");
            var bait = ModItems.DELUXE_BAIT.get();
            var prize = ModItems.TRAP_BOBBER.get();
            var squid = ModItems.SQUID.toStack();
            String claim = "SquidFestBooth_Rewards";
            second.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(counter.south()));
            SquidFestService.onFishCaught(first, squid, 1);
            first.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(counter.north()));
            h.assertTrue(clerk.mobInteract(first, InteractionHand.MAIN_HAND).consumesAction(), "Rear interaction failed");
            SquidFestService.handleQuestionResponse(first, claim);
            h.assertTrue(first.getInventory().countItem(bait) == 0, "Rear interaction allowed a claim");
            first.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(counter.south()));
            h.assertTrue(clerk.mobInteract(first, InteractionHand.MAIN_HAND).consumesAction(), "Front interaction failed");
            SquidFestService.handleQuestionResponse(first, claim);
            h.assertTrue(first.containerMenu instanceof SquidFestRewards, "Expected personal prize selection");
            first.containerMenu.quickMoveStack(first, 0);
            h.assertTrue("hand_over".equals(clerk.getCustomAnimationName()), "No handover on payment");
            SquidFestService.handleQuestionResponse(first, claim);
            SquidFestService.handleQuestionResponse(second, claim);
            h.assertTrue(first.getInventory().countItem(bait) == 20 && second.getInventory().countItem(bait) == 0,
                    "First prize duplicated or leaked to another angler");
            SquidFestService.onFishCaught(second, squid, 1);
            SquidFestService.handleQuestionResponse(second, claim);
            second.containerMenu.quickMoveStack(second, 0);
            h.assertTrue(second.getInventory().countItem(bait) == 20, "Second angler could not claim independently");
            clock.setCurrentDay(13);
            SquidFestService.onFishCaught(first, squid, 1);
            SquidFestService.handleQuestionResponse(first, claim);
            h.assertTrue(first.getInventory().countItem(prize) == 0, "Yesterday's squid carried over");
            SquidFestService.onFishCaught(first, squid, 1);
            SquidFestService.handleQuestionResponse(first, claim);
            first.containerMenu.quickMoveStack(first, 0);
            h.assertTrue(first.getInventory().countItem(prize) == 1 && second.getInventory().countItem(prize) == 0,
                    "Wrong second day reward or recipient");
            SquidFestService.onFishCaught(second, squid, 2);
            SquidFestService.handleQuestionResponse(second, claim);
            second.containerMenu.removed(second);
            var leftovers = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                    second.getBoundingBox().inflate(.2), drop -> drop.getItem().is(prize));
            h.assertTrue(leftovers.size() == 1 && com.stardew.craft.port.PortJava.getFirst(leftovers).getDeltaMovement().lengthSqr() == 0,
                    "Uncollected reward must stay at the angler's feet on the public side of the counter");
            com.stardew.craft.port.PortJava.getFirst(leftovers).discard();
            booth.clear(level);
            h.assertTrue(clerk.isRemoved(), "Attendant survived teardown");
        } finally {
            DerbyAttendant.SQUID.clear(level);
            level.setBlockAndUpdate(counter, oldTable);
            storage.set("stardew_festival_world", previous);
            clock.setCurrentSeason(season);
            clock.setCurrentDay(day);
        }
    }
}
