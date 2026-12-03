package com.stardew.craft.festival.nightmarket;

import com.mojang.authlib.GameProfile;
import com.stardew.craft.cutscene.runtime.EventActorEntity;
import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.festival.FestivalRegistry;
import com.stardew.craft.festival.FestivalSessionPhase;
import com.stardew.craft.festival.FestivalWorldData;
import com.stardew.craft.gametest.PetRefinementGameTests;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.time.StardewTimeManager;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

@GameTestHolder("stardewcraft_coffee")
@PrefixGameTestTemplate(false)
public final class NightMarketCoffeeGameTests {
    @GameTest(template = "empty")
    public static void cupIsDeliveredAfterPourAndOnlyOnce(GameTestHelper h) throws ReflectiveOperationException {
        var clock = StardewTimeManager.get();
        int year = clock.getCurrentYear(), season = clock.getCurrentSeason(), day = clock.getCurrentDay(), time = clock.getCurrentTime();
        try (var alias = new PetRefinementGameTests.FarmLevel(h)) {
            clock.setCurrentSeason(3);
            clock.setCurrentDay(15);
            clock.setCurrentTime(1080);
            var festival = FestivalRegistry.get("NightMarket").orElseThrow();
            var session = FestivalWorldData.get(h.getLevel()).getOrCreateSession(festival,year,3,15);
            var previous = session.phase();
            try {
                session.setPhase(FestivalSessionPhase.OPEN);
                var guest = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(),"CoffeeGuest"));
                h.assertTrue(collectForTailoring(h,guest).is(ModItems.COFFEE.get()),"Wrong gift");
            } finally {
                session.setPhase(previous);
            }
        } finally {
            clock.setCurrentYear(year);
            clock.setCurrentSeason(season);
            clock.setCurrentDay(day);
            clock.setCurrentTime(time);
        }
        h.succeed();
    }

    /** Drive the ordinary seller through its milestones within the tailoring test's synchronous acquisition. */
    public static ItemStack collectForTailoring(GameTestHelper h, FakePlayer guest) {
        var level = h.getLevel();
        var seller = ModEntities.EVENT_ACTOR.get().create(level);
        if (seller == null) throw new AssertionError("Missing event actor");
        var origin = net.minecraft.world.phys.Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(3,2,3)));
        seller.setUUID(NightMarketCoffeeService.SELLER);
        seller.setNpcId(NightMarketCoffeeService.MODEL);
        seller.setPos(origin);
        guest.setPos(origin.add(0,0,1));
        h.assertTrue(level.addFreshEntity(seller),"Couldn't place the coffee giver");
        try {
            NightMarketCoffeeService.interact(guest,seller);
            NightMarketCoffeeService.handleQuestionResponse(guest,"yes");
            NightMarketCoffeeService.handleQuestionResponse(guest,"yes");
            NightMarketCoffeeService.advance(level,seller,1000);
            NightMarketCoffeeService.advance(level,seller,1057);
            h.assertTrue(guest.getInventory().countItem(ModItems.COFFEE.get())==0,"Coffee arrived before the last drop");
            NightMarketCoffeeService.advance(level,seller,1058);
            NightMarketCoffeeService.advance(level,seller,1075);
            NightMarketCoffeeService.interact(guest,seller);
            NightMarketCoffeeService.handleQuestionResponse(guest,"yes");
            NightMarketCoffeeService.advance(level,seller,1100);
            NightMarketCoffeeService.advance(level,seller,1175);
            h.assertTrue(guest.getInventory().countItem(ModItems.COFFEE.get())==1,"Wrong nightly allowance");
            return guest.getInventory().removeItem(guest.getInventory().findSlotMatchingItem(ModItems.COFFEE.toStack()),1);
        } finally {
            seller.discard();
        }
    }
}
