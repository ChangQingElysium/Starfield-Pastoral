package com.stardew.craft.gametest;

import com.mojang.authlib.GameProfile;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.blockentity.PortalTriggerBlockEntity;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.sewer.SewerAccessManager;
import com.stardew.craft.sewer.SewerService;
import com.stardew.craft.sewer.SewerStoryFlags;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

@GameTestHolder("stardewcraft_entrances")
@PrefixGameTestTemplate(false)
public final class SewerRouteGameTests {
    private static final BlockPos TOWN_ENTRANCE = new BlockPos(14, 64, 49);
    private static final BlockPos TOWN_EXIT = new BlockPos(14, 51, 49);
    private static final BlockPos FOREST_ENTRANCE = new BlockPos(-100, 62, 132);
    private static final BlockPos FOREST_EXIT = new BlockPos(1, 51, 78);

    private SewerRouteGameTests() {}

    @GameTest(templateNamespace = "stardewcraft_entrances", template = "ring_utilities", timeoutTicks = 100)
    public static void legacySewerGetsTwoWayRoutes(GameTestHelper h) {
        ServerLevel level = h.getLevel().getServer().getLevel(ModDimensions.STARDEW_VALLEY);
        h.assertTrue(level != null, "Missing Stardew Valley dimension");
        for (BlockPos portal : new BlockPos[]{TOWN_ENTRANCE, TOWN_EXIT, FOREST_ENTRANCE, FOREST_EXIT, FOREST_EXIT.west(2)}) {
            level.getChunkAt(portal);
        }
        level.setBlockAndUpdate(FOREST_ENTRANCE, ModBlocks.PORTAL_TRIGGER.get().defaultBlockState());
        ((PortalTriggerBlockEntity) level.getBlockEntity(FOREST_ENTRANCE))
                .configure(SewerAccessManager.TOWN_ENTRY_TARGET, "sdv_portal_marker:sewer_access");

        CompoundTag legacy = new CompoundTag();
        legacy.putInt("PlacedVersion", 2);
        SewerAccessManager access = SewerAccessManager.factory().deserializer().apply(legacy, level.registryAccess());
        access.ensurePlaced(level);

        var town = visitor(level);
        var forest = visitor(level);
        var townOutside = SewerAccessManager.TOWN_OUTSIDE_LANDING;
        var forestOutside = SewerAccessManager.FOREST_OUTSIDE_LANDING;
        var townInside = SewerAccessManager.TOWN_INSIDE_LANDING;
        var forestInside = SewerAccessManager.FOREST_INSIDE_LANDING;
        h.startSequence().thenIdle(10).thenExecute(() -> {
            h.assertTrue(level.getBlockEntity(FOREST_ENTRANCE) instanceof PortalTriggerBlockEntity entry
                            && SewerAccessManager.FOREST_ENTRY_TARGET.equals(entry.getTargetId()),
                    "Old forest entrance still uses the town target");
            verifyLegacyPadConflict(h, level, access);
            click(town, TOWN_ENTRANCE, townOutside);
            click(forest, FOREST_ENTRANCE, forestOutside);
            expectPosition(h, town, townOutside);
            expectPosition(h, forest, forestOutside);
            h.assertTrue(!PlayerDataManager.getPlayerData(forest).hasMailFlag(SewerStoryFlags.OPENED_SEWER),
                    "Locked entrance marked the sewer as open");
            SewerService.grantRustyKey(town, false);
            SewerService.grantRustyKey(forest, false);
        }).thenIdle(9).thenExecute(() -> {
            BlockPos floor = forestInside.below();
            var savedFloor = level.getBlockState(floor);
            level.setBlockAndUpdate(floor, Blocks.AIR.defaultBlockState());
            try {
                click(forest, FOREST_ENTRANCE, forestOutside);
                expectPosition(h, forest, forestOutside);
            } finally {
                level.setBlockAndUpdate(floor, savedFloor);
            }
            click(forest, FOREST_ENTRANCE, forestOutside);
            click(town, TOWN_ENTRANCE, townOutside);
            expectPosition(h, forest, forestInside);
            expectPosition(h, town, townOutside);
            h.assertTrue(PlayerDataManager.getPlayerData(town).hasMailFlag(SewerStoryFlags.OPENED_SEWER), "First key use did not unlock the town cover");
            h.assertTrue(PlayerDataManager.getPlayerData(forest).hasMailFlag(SewerStoryFlags.OPENED_SEWER),
                    "Successful forest entry did not open the sewer");
        }).thenIdle(9).thenExecute(() -> {
            click(town, TOWN_ENTRANCE, townOutside);
            expectPosition(h, town, townInside);
        }).thenIdle(9).thenExecute(() -> {
            click(town, FOREST_EXIT, forestInside);
            click(forest, TOWN_EXIT, townInside);
            expectPosition(h, town, forestOutside);
            var floor = level.getBlockState(townOutside);
            double top = floor.is(ModBlocks.MANHOLE.get()) ? floor.getCollisionShape(level, townOutside).max(Direction.Axis.Y) : 0;
            h.assertTrue(forest.position().distanceToSqr(net.minecraft.world.phys.Vec3.atBottomCenterOf(townOutside).add(0, top, 0)) < 1.0E-6, "Town return is not on top of its cover");
        }).thenSucceed();
    }

    private static void verifyLegacyPadConflict(GameTestHelper h, ServerLevel level, SewerAccessManager access) {
        var cover = ModBlocks.MANHOLE.get();
        var oldStates = new java.util.LinkedHashMap<BlockPos, net.minecraft.world.level.block.state.BlockState>();
        for (var pos : cover.placementPositions(TOWN_ENTRANCE, Direction.NORTH)) {
            var state = level.getBlockState(pos);
            h.assertTrue(state.is(cover), "Town site has an invisible trigger instead of its nine-cell cover");
            oldStates.put(pos, state);
        }
        var corner = TOWN_ENTRANCE.north().east();
        var button = Blocks.POLISHED_BLACKSTONE_BUTTON.defaultBlockState()
                .setValue(net.minecraft.world.level.block.FaceAttachedHorizontalDirectionalBlock.FACE,
                        net.minecraft.world.level.block.state.properties.AttachFace.FLOOR)
                .setValue(net.minecraft.world.level.block.FaceAttachedHorizontalDirectionalBlock.FACING, Direction.NORTH);
        try {
            com.stardew.craft.block.decor.MapDecorStaticBlock.runWithDropsSuppressed(() -> level.removeBlock(TOWN_ENTRANCE, false));
            level.setBlockAndUpdate(TOWN_ENTRANCE.north(), button);
            level.setBlockAndUpdate(TOWN_ENTRANCE.south(), button);
            level.setBlockAndUpdate(corner, Blocks.COBBLESTONE.defaultBlockState());
            access.ensurePlaced(level);
            h.assertTrue(level.getBlockState(corner).is(Blocks.COBBLESTONE)
                    && level.getBlockEntity(TOWN_ENTRANCE) instanceof PortalTriggerBlockEntity fallback
                    && SewerAccessManager.TOWN_ENTRY_TARGET.equals(fallback.getTargetId()),
                    "An edited legacy hatch lost its access trigger or its neighboring block");
            access.ensurePlaced(level);
            h.assertTrue(level.getBlockState(corner).is(Blocks.COBBLESTONE), "Rechecking the hatch overwrote the edited corner");
            level.setBlockAndUpdate(corner, Blocks.AIR.defaultBlockState());
            access.ensurePlaced(level);
            h.assertTrue(oldStates.entrySet().stream().allMatch(e -> level.getBlockState(e.getKey()).equals(e.getValue())),
                    "Vacating the edited cell did not restore the full hatch");
        } finally {
            oldStates.forEach((pos, state) -> level.setBlock(pos, state, 2 | 16));
        }
    }

    private static ServerPlayer visitor(ServerLevel level) {
        var player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "Sewer visitor")) {
            @Override
            public void teleportTo(ServerLevel target, double x, double y, double z, float yaw, float pitch) {
                setServerLevel(target);
                setPos(x, y, z);
                setYRot(yaw);
                setXRot(pitch);
            }
        };
        player.setGameMode(GameType.SURVIVAL);
        return player;
    }

    private static void click(ServerPlayer player, BlockPos portal, BlockPos from) {
        player.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(from));
        var level = player.serverLevel();
        var hit = new BlockHitResult(portal.getCenter(), Direction.UP, portal, false);
        player.gameMode.useItemOn(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
    }

    private static void expectPosition(GameTestHelper h, ServerPlayer player, BlockPos pos) {
        h.assertTrue(player.position().distanceToSqr(net.minecraft.world.phys.Vec3.atBottomCenterOf(pos)) < 1.0E-6,
                "Expected sewer landing " + pos + ", got " + player.position());
    }
}
