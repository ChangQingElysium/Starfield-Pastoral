package com.stardew.craft.festival.nightmarket;

import com.mojang.authlib.GameProfile;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.festival.FestivalMapOverlayPhase;
import com.stardew.craft.festival.FestivalRegistry;
import com.stardew.craft.festival.FestivalSessionPhase;
import com.stardew.craft.festival.FestivalWorldData;
import com.stardew.craft.gametest.PetRefinementGameTests;
import com.stardew.craft.gingerisland.ParcelOverflowMenu;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.player.PlayerStardewDataAPI;
import com.stardew.craft.time.StardewTimeManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.HashMap;
import java.util.List;
import java.util.OptionalInt;
import java.util.UUID;

@GameTestHolder("stardewcraft_night_market")
@PrefixGameTestTemplate(false)
public final class NightMarketGalleryGameTests {
    @GameTest(template = "empty")
    public static void galleryRotatesSellsAndResets(GameTestHelper h) throws ReflectiveOperationException {
        var level = h.getLevel();
        var at = NightMarketPainterService.INTERACTION_BOTTOM_POS;
        var pier = new net.minecraft.world.level.ChunkPos(at);
        boolean forced = level.setChunkForced(pier.x, pier.z, true);
        h.startSequence().thenWaitUntil(() -> h.assertTrue(level.isPositionEntityTicking(at)
                && level.areEntitiesLoaded(pier.toLong()), "Loading pier actors")).thenExecute(() -> {
            try (var alias = new PetRefinementGameTests.FarmLevel(h)) {
                exercise(h, level);
            } catch (ReflectiveOperationException ex) {
                throw new IllegalStateException(ex);
            } finally {
                if (forced) level.setChunkForced(pier.x, pier.z, false);
            }
        }).thenSucceed();
    }

    private static void exercise(GameTestHelper h, ServerLevel level) {
        var easel = NightMarketPainterService.PAINTING_MAIN_POS;
        var artist = NightMarketPainterService.INTERACTION_BOTTOM_POS;
        var clock = StardewTimeManager.get();
        int year = clock.getCurrentYear(), season = clock.getCurrentSeason(), day = clock.getCurrentDay(), time = clock.getCurrentTime();
        var storage = level.getServer().overworld().getDataStorage();
        var previous = FestivalWorldData.get(level);
        var previousPlayers = PlayerDataManager.get();
        var saved = new HashMap<BlockPos, BlockState>();
        var buyer = shopper(level, "GalleryBuyer");
        var rival = shopper(level, "GalleryVisitor");
        var names = List.of("red_eagle", "portrait_of_a_mermaid", "solar_kingdom", "clouds",
                "1000_years_from_now", "three_trees", "the_serpent", "tropical_fish_173", "land_of_clay");
        try {
            for (var p : BlockPos.betweenClosed(easel.west(), artist.above().south())) {
                saved.put(p.immutable(), level.getBlockState(p));
                level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
            }
            for (var p : BlockPos.betweenClosed(easel, easel.east().above())) {
                level.setBlock(p, NightMarketPainterService.templateSupport(p), 2);
            }
            storage.set("stardew_festival_world", new FestivalWorldData());
            storage.set("stardew_player_data", new PlayerDataManager());
            var data = FestivalWorldData.get(level);
            var definition = FestivalRegistry.get("NightMarket").orElseThrow();
            clock.setCurrentSeason(3);
            buyer.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(artist.south()));
            rival.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(artist.south()));
            // An already-applied save has the invisible artist west of a wall painting.
            var oldActor = easel.west().south();
            var oldPicture = easel.above().south();
            com.stardew.craft.festival.FestivalInteractionBlocks.install(level, oldActor,
                    NightMarketPainterService.TARGET_ID, NightMarketPainterService.MARKER_TAG);
            com.stardew.craft.festival.FestivalInteractionBlocks.install(level, artist,
                    NightMarketPainterService.TARGET_ID, NightMarketPainterService.MARKER_TAG);
            com.stardew.craft.festival.FestivalInteractionBlocks.install(level, artist.above(),
                    NightMarketPainterService.TARGET_ID, NightMarketPainterService.MARKER_TAG);
            level.setBlock(oldPicture, ModBlocks.RED_EAGLE.get().defaultBlockState()
                    .setValue(com.stardew.craft.block.decor.MapDecorStaticBlock.FACING, net.minecraft.core.Direction.SOUTH), 2);
            for (int night = 0; night < 10; night++) {
                int y = 1 + night / 3, d = 15 + night % 3;
                clock.setCurrentYear(y);
                clock.setCurrentDay(d);
                clock.setCurrentTime(16 * 60 + 50);
                data.getOrCreateOverlayState(definition.mapOverlayId()).begin(definition.id(), y, 3, d, FestivalMapOverlayPhase.APPLIED);
                var session = data.getOrCreateSession(definition, y, 3, d);
                session.setPhase(FestivalSessionPhase.SCHEDULED);
                NightMarketPainterService.install(level);
                if (night == 0) {
                    h.assertTrue(level.getBlockState(oldActor).isAir() && level.getBlockState(oldPicture).isAir(),
                            "Old actor or old sale painting still on the pier");
                    h.assertTrue(level.getBlockState(artist).isAir() && level.getBlockState(artist.above()).isAir(),
                            "An invisible block still intercepts clicks on the painter");
                }
                var painter = (com.stardew.craft.cutscene.runtime.EventActorEntity) level.getEntity(NightMarketPainterService.ARTIST);
                h.assertTrue(painter != null && painter.getNpcId().equals(NightMarketPainterService.MODEL)
                        && painter.blockPosition().equals(artist) && painter.getYRot() == 0, "Painter missing or facing away from pier");
                int picture = night % 9 + 1;
                for (var p : BlockPos.betweenClosed(easel, easel.east().above())) {
                    h.assertTrue(level.getBlockState(p).is(ModBlocks.NIGHT_MARKET_PAINTING_EASEL.get())
                            && level.getBlockState(p).getValue(NightMarketEaselBlock.PAINTING) == picture,
                            "Wrong or incomplete daytime display on night " + night);
                    h.assertTrue(NightMarketPainterService.isProtectedDisplayPosition(level, p), "Unprotected artwork");
                }
                PlayerStardewDataAPI.setMoney(buyer, 1200);
                PlayerStardewDataAPI.setMoney(rival, 1300);
                h.assertTrue(painter.mobInteract(buyer, net.minecraft.world.InteractionHand.MAIN_HAND).consumesAction(), "Artist ignored buyer");
                clock.setCurrentTime(17 * 60);
                session.setPhase(FestivalSessionPhase.OPEN);
                NightMarketPainterService.handleQuestionResponse(buyer, "yes");
                NightMarketPainterService.handleQuestionResponse(rival, "yes");
                h.assertTrue(PlayerStardewDataAPI.getMoney(buyer) == 1200 && PlayerStardewDataAPI.getMoney(rival) == 1300,
                        "Closed or stale question bought a different night's picture");
                if (night == 4) {
                    for (int i = 0; i < 36; i++) buyer.getInventory().setItem(i, new ItemStack(Items.COBBLESTONE, 64));
                }
                h.assertTrue(painter.mobInteract(rival, net.minecraft.world.InteractionHand.MAIN_HAND).consumesAction(), "Artist ignored second buyer");
                h.assertTrue(painter.mobInteract(buyer, net.minecraft.world.InteractionHand.MAIN_HAND).consumesAction(), "Artist ignored buyer");
                NightMarketPainterService.handleQuestionResponse(buyer, "yes");
                h.assertTrue(PlayerStardewDataAPI.getMoney(buyer) == 0, "Buyer was not charged 1,200g");
                if (night != 0) NightMarketPainterService.handleQuestionResponse(rival, "yes");
                h.assertTrue(PlayerStardewDataAPI.getMoney(rival) == 1300, "Charged both shoppers");
                ItemStack received;
                if (night == 4) {
                    h.assertTrue(buyer.containerMenu instanceof ParcelOverflowMenu, "Full backpack did not open collection menu");
                    var parcel = (ParcelOverflowMenu) buyer.containerMenu;
                    received = parcel.getContainer().removeItemNoUpdate(0);
                    buyer.containerMenu = buyer.inventoryMenu;
                } else {
                    received = buyer.getInventory().getItem(0);
                }
                h.assertTrue(BuiltInRegistries.ITEM.getKey(received.getItem()).getPath().equals(names.get(picture - 1))
                        && received.getCount() == 1, "Wrong picture delivered on night " + night);
                buyer.getInventory().clearContent();
                NightMarketPainterService.install(level);
                h.assertTrue(level.getEntity(NightMarketPainterService.ARTIST) == painter, "Reinstall replaced the actor");
                h.assertTrue("present".equals(painter.getCustomAnimationName()), "Painter failed to present the canvas");
                h.assertTrue(level.getBlockState(easel).getValue(NightMarketEaselBlock.PAINTING) == 0,
                        "Sold canvas disappeared or restocked during reinstall");
            }
            NightMarketPainterService.cleanup(level);
            h.assertTrue(level.getEntity(NightMarketPainterService.ARTIST) == null, "Painter remained after closing");
            for (var p : BlockPos.betweenClosed(easel, easel.east().above())) {
                h.assertTrue(level.getBlockState(p).equals(NightMarketPainterService.templateSupport(p)), "Pier restoration at " + p + ": " + level.getBlockState(p) + " expected " + NightMarketPainterService.templateSupport(p));
            }
        } finally {
            NightMarketPainterService.cleanup(level);
            saved.forEach((p, state) -> level.setBlock(p, state, 2));
            storage.set("stardew_festival_world", previous);
            storage.set("stardew_player_data", previousPlayers);
            clock.setCurrentYear(year); clock.setCurrentSeason(season); clock.setCurrentDay(day); clock.setCurrentTime(time);
        }
    }

    private static FakePlayer shopper(ServerLevel level, String name) {
        return new FakePlayer(level, new GameProfile(UUID.randomUUID(), name)) {
            @Override public OptionalInt openMenu(MenuProvider provider) {
                containerMenu = provider.createMenu(1, getInventory(), this);
                return OptionalInt.of(1);
            }
        };
    }
}
