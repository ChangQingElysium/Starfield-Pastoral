package com.stardew.craft.communitycenter;

import com.mojang.authlib.GameProfile;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.block.utility.FriendshipDoorBlock;
import com.stardew.craft.blockentity.FriendshipDoorBlockEntity;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.player.PlayerDataManager;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("stardewcraft_play_fixes")
@PrefixGameTestTemplate(false)
public final class TownInteriorGameTests {
    @GameTest(templateNamespace = "stardewcraft_play_fixes", template = "empty")
    public static void cinemaOffersFiveOfTwentyFour(GameTestHelper test) {
        var level = test.getLevel();
        var menu = CinemaMenu.load(level.getServer());
        for (int slot = 0; slot < 24; slot++) {
            test.assertTrue(menu.food(CinemaMenu.itemId(slot)) != null, "Missing concession " + slot);
        }
        for (int day = 1; day <= 28; day++) {
            var offers = menu.offers(456L, day, "krobus", false);
            test.assertTrue(offers.size() == 5 && offers.stream().distinct().count() == 5, "Expected five choices");
        }
        test.succeed();
    }

    @GameTest(templateNamespace = "stardewcraft_play_fixes", template = "empty")
    public static void bothCinemaFoyersRepairOnlyMissingCells(GameTestHelper test) {
        var level = test.getLevel().getServer().getLevel(ModDimensions.STARDEW_VALLEY);
        for (var venue : CinemaAdmission.values()) {
            var base = venue.lobbyDoor();
            var origin = base.offset(-8, -1, -14);
            var name = venue == CinemaAdmission.STORE ? "arcade_foyer" : "timber_foyer";
            var room = level.getStructureManager().get(ResourceLocation.fromNamespaceAndPath("stardewcraft", "cinema/" + name)).orElseThrow();
            test.assertTrue(room.placeInWorld(level, origin, origin, new StructurePlaceSettings().setKnownShape(true),
                    level.random, 2), "Could not load " + name);
            var extension = origin.offset(5, 2, 1);
            var machine = level.getBlockState(extension.east());
            test.assertTrue(machine.is(ModBlocks.CINEMA_SODA_FOUNTAIN.get()), "Missing main in " + name + " " + machine);
            var expected = machine.setValue(MapDecorStaticBlock.PART, MapDecorStaticBlock.Part.EXTENSION);
            if (level.getBlockState(extension) == expected)
                MapDecorStaticBlock.replaceStructureCell(level, extension, Blocks.AIR.defaultBlockState(), 18);
            var edited = base.offset(1, 3, 1);
            level.setBlock(edited, Blocks.GLASS.defaultBlockState(), 2);
            venue.finishLobby(level);
            venue.finishLobby(level);
            test.assertTrue(level.getBlockState(extension) == expected && expected.canSurvive(level, extension),
                    "Missing soda fountain half in " + name + " " + level.getBlockState(extension) + " " + level.getBlockState(origin));
            test.assertTrue(level.getBlockState(base.offset(0, 3, 1)) == level.getBlockState(base.offset(-1, 3, 1))
                    && level.getBlockState(base.offset(1, 2, 1)) == level.getBlockState(base.offset(2, 2, 1))
                    && level.getBlockState(edited).is(Blocks.GLASS)
                    && level.isEmptyBlock(base.above().south()), "Exit repair affected passage or custom finish");
        }
        test.succeed();
    }

    @GameTest(templateNamespace = "stardewcraft_play_fixes", template = "empty")
    public static void haleyDarkroomIgnoresLegacyUnlock(GameTestHelper test) {
        var level = test.getLevel().getServer().getLevel(ModDimensions.STARDEW_VALLEY);
        var pos = new BlockPos(-8, 24, 20);
        var door = (FriendshipDoorBlock) ModBlocks.FRIENDSHIP_DOOR.get();
        var state = door.defaultBlockState().setValue(DoorBlock.FACING, Direction.SOUTH);
        level.setBlock(pos, state, 18);
        level.setBlock(pos.above(), state.setValue(DoorBlock.HALF,
                DoubleBlockHalf.UPPER), 18);
        var player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "Darkroom"));
        ((FriendshipDoorBlockEntity) level.getBlockEntity(pos)).setBinding("haley", 2500);
        PlayerDataManager.getPlayerData(player).addMailFlag("doorUnlockHaley_2500");
        var context = CollisionContext.of(player);
        player.setPos(-7.5, 24, 20.49);
        test.assertTrue(!door.canOpen(player, pos) && !door.canOpen(player, pos.above())
                && !door.getCollisionShape(state, level, pos, context).isEmpty(), "Legacy mail flag opened the darkroom");
        player.setPos(-7.5, 24, 19.5);
        test.assertTrue(door.getCollisionShape(state, level, pos, context).isEmpty(), "Returning player trapped inside");
        test.succeed();
    }
}
