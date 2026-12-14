package com.stardew.craft.npc.runtime;

import com.stardew.craft.casino.CasinoAccessService;
import com.stardew.craft.communitycenter.AbandonedJojaMart;
import com.stardew.craft.communitycenter.CinemaBoxOfficeView;
import com.stardew.craft.communitycenter.TownExterior;
import com.stardew.craft.communitycenter.state.CCStoryFlags;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.interior.door.TownDoorNetwork;
import com.stardew.craft.interior.door.TownDoorRuntime;
import com.stardew.craft.item.PowerSpecialItemService;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.world.PlayerAreaEvictionService;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("stardewcraft_joja_entry")
@PrefixGameTestTemplate(false)
public final class TownPassageGameTests {
    @GameTest(templateNamespace="stardewcraft_joja_entry", template="ring_utilities")
    public static void casinoStairsAllowReturnToOasis(GameTestHelper h) {
        var level = h.getLevel().getServer().getLevel(ModDimensions.STARDEW_VALLEY);
        level.getChunkAt(new BlockPos(-245, 30, -150));
        for (boolean member : new boolean[]{false, true}) {
            var player = MarriageHouseholdGameTests.recordingPlayer(level, UUID.randomUUID(), "ClubGuest", packet -> {});
            var tick = new PlayerTickEvent.Post(player);
            try {
                var data = PlayerDataManager.getPlayerData(player);
                if (member) {
                    data.addMailFlag(PowerSpecialItemService.CLUB_CARD_FLAG);
                    data.addMailFlag(CasinoAccessService.BOUNCER_GONE_FLAG);
                }
                player.setPos(-239, 30, -151.3);
                CasinoAccessService.onPlayerTick(tick);
                h.assertTrue(member == CasinoAccessService.isCasinoPosition(player.getX(), player.getY(), player.getZ()),
                        "Club Card must gate entry only");
                if (member) h.assertTrue(level.noCollision(player), "Arrival intersects the upper stairs");
                // A returning visitor can have lost their card while upstairs.
                player.setPos(-239, 34, -155.5);
                CasinoAccessService.onPlayerTick(tick);
                player.setPos(-239, 33.5, -155);
                CasinoAccessService.onPlayerTick(tick);
                h.assertTrue(player.getZ() == -155, "Guard pushed the descending visitor back upstairs");
                player.setPos(-239, 33, -154.2);
                CasinoAccessService.onPlayerTick(tick);
                var landing = player.position();
                h.assertTrue(landing.y == 30 && player.getDirection() == Direction.WEST
                        && landing.distanceToSqr(CasinoAccessService.BOUNCER_POSITION) > 1, "Exit faces wall or overlaps guard");
                CasinoAccessService.onPlayerTick(tick);
                h.assertTrue(player.position().equals(landing), "Stairs triggered again on landing");
                for (int i = 0; i <= 8; i++) {
                    var body = player.getBoundingBox().move(-i * .5, 0, 0);
                    h.assertTrue(level.noCollision(player, body), "Obstruction on path to Oasis at " + body);
                    h.assertTrue(!level.noCollision(player, body.move(0, -.05, 0)), "Missing Oasis floor at " + body);
                }
            } finally {
                PlayerAreaEvictionService.clearPlayer(player);
                PlayerDataManager.get().removePlayerData(player.getUUID());
            }
        }
        h.succeed();
    }

    @GameTest(templateNamespace="stardewcraft_joja_entry", template="ring_utilities")
    public static void ruinsDoorFitsBothOpenings(GameTestHelper h) {
        var level = h.getLevel().getServer().getLevel(ModDimensions.STARDEW_VALLEY);
        var player = MarriageHouseholdGameTests.recordingPlayer(level, UUID.randomUUID(), "BundleGuest", packet -> {});
        var door = AbandonedJojaMart.DOOR;
        try {
            player.setPos(109, 65, -15);
            CCStoryFlags.addFarmFlag(player, CCStoryFlags.ABANDONED_OPEN);
            level.addNewPlayer(player);
            h.assertTrue(AbandonedJojaMart.prepareView(player), "Missing bundle room unavailable");
            var view = CinemaBoxOfficeView.resolve(player);
            var sealed = new TownExterior.View(view.center(), TownExterior.STORE_RUINS, false, false, false, 0, 0);
            for (int x : new int[]{108, 109}) {
                var board = new BlockPos(x, 66, -17);
                h.assertTrue(!sealed.state(board).isAir() && !sealed.state(board.south()).isAir(), "Premature opening");
                h.assertTrue(view.state(board).isAir() && view.state(board.below()).isAir()
                        && view.state(board.south()).isAir(), "Debris in struck doorway");
            }
            h.assertTrue(door.outside().equals(new Vec3(109, 66, -16)) && door.inside().equals(new Vec3(109, -40, -15))
                    && door.width() == 2 && door.height() == 2, "Portal not flush with both openings");
            int sequence = 0;
            for (double x : new double[]{108.32, 109, 109.68}) {
                for (boolean entering : new boolean[]{true, false}) {
                    var at = door.origin(entering).add(x - 109, -1, 0);
                    var step = door.direction(entering).scale(.12);
                    player.setPos(at.subtract(step));
                    TownDoorRuntime.cross(player, new TownDoorNetwork.Cross(++sequence, AbandonedJojaMart.PORTAL, 1,
                            entering, player.position(), at.add(step)));
                    h.assertTrue(player.position().distanceToSqr(door.mapPoint(at.add(step), entering)) < .0001
                            && level.noCollision(player), "Crossing failed at " + at + " entering=" + entering);
                }
            }
            player.setPos(109, -41, -21);
            h.assertTrue(AbandonedJojaMart.canOpenNote(player), "Lost bundle note unavailable after opening");
        } finally {
            level.removePlayerImmediately(player, Entity.RemovalReason.DISCARDED);
            PlayerDataManager.get().removePlayerData(player.getUUID());
        }
        h.succeed();
    }
}
