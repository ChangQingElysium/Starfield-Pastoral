package com.stardew.craft.entity.projectile;

import com.stardew.craft.port.PortGameTests;
import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.mining.MineFloorAddress;
import com.stardew.craft.mining.MineFloorData;
import com.stardew.craft.mining.MineFloorDataManager;
import com.stardew.craft.mining.MiningCoordinates;
import com.stardew.craft.monster.MonsterProjectileMovement;
import com.stardew.craft.monster.MonsterSpawnContext;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.List;

@GameTestHolder("stardewcraft_bug")
@PrefixGameTestTemplate(false)
@SuppressWarnings("null")
public final class MineProjectileRoomGameTests {
    @GameTest(templateNamespace = "stardewcraft_bug", template = "ring_utilities", timeoutTicks = 30)
    public static void fourProjectilesKeepTheirWingAfterReload(GameTestHelper helper) {
        var level = helper.getLevel();
        int floor = 95;
        var room = new MineFloorAddress(1, floor);
        var origin = new Vec3(room.x() + 8.5, 300, floor * MiningCoordinates.FLOOR_SPACING + 14.5);
        level.getChunkAt(BlockPos.containing(origin));
        var manager = MineFloorDataManager.get(level);
        var data = new MineFloorData();
        manager.setFloorData(room, data);
        manager.setFloorData(floor, new MineFloorData());
        var context = new MonsterSpawnContext(MonsterSpawnContext.Source.ORDINARY_MINE,
                floor, false, data.generationId(), room.wing(), 1);
        var target = PortGameTests.makeMockPlayer(helper, GameType.SURVIVAL);
        target.setPos(origin.add(5, 0, 0));

        var squid = ModEntities.SQUID_KID.get().create(level);
        var shaman = ModEntities.SHADOW_SHAMAN.get().create(level);
        var skeleton = ModEntities.SKELETON.get().create(level);
        var rex = ModEntities.PEPPER_REX.get().create(level);
        for (var shooter : List.of(squid, shaman, skeleton, rex)) {
            shooter.setPos(origin);
            shooter.initialize(context);
        }
        var ball = ModEntities.SQUID_FIREBALL.get().create(level);
        ball.launch(squid, target);
        helper.assertTrue(ball.bouncesLeft() == 2, "Dangerous or normal bounce count was selected incorrectly");
        var curse = ModEntities.SHAMAN_CURSE.get().create(level);
        curse.launch(shaman, target);
        var bone = ModEntities.SKELETON_BONE.get().create(level);
        bone.launch(skeleton, target);
        var breath = ModEntities.REX_BREATH.get().create(level);
        breath.launch(rex, origin, 0);

        var restoredShots = new java.util.ArrayList<Projectile>();
        for (var shot : List.of(ball, curse, bone, breath)) {
            var saved = new CompoundTag();
            shot.saveWithoutId(saved);
            helper.assertTrue(saved.getInt("MineWing") == 1 && saved.getInt("MineFloor") == floor
                    && data.generationId().equals(saved.getUUID("MineGeneration")), "Wrong launch room: " + shot.getType());
            for (boolean legacy : new boolean[]{false, true}) {
                var tag = saved.copy();
                if (legacy) tag.remove("MineWing");
                var copy = (Projectile) shot.getType().create(level);
                copy.load(tag);
                var start = copy.position();
                copy.tick();
                helper.assertTrue(!copy.isRemoved() && copy.position().distanceTo(start) > .05,
                        "Shot stopped in its own mine wing after reload: " + shot.getType());
                restoredShots.add(copy);
            }
        }
        manager.setFloorData(room, new MineFloorData());
        for (var shot : restoredShots) {
            shot.tick();
            helper.assertTrue(shot.isRemoved(), "Old projectile survived a new generation: " + shot.getType());
        }
        manager.clearFloorData(floor);
        helper.succeed();
    }

    @GameTest(templateNamespace = "stardewcraft_bug", template = "ring_utilities")
    public static void projectileCannotLeaveItsOriginalRoom(GameTestHelper helper) {
        var level = helper.getLevel();
        var room = new MineFloorAddress(1, 95);
        // The last tenth of the last block before the address switches to floor 96.
        double boundary = 95.5 * MiningCoordinates.FLOOR_SPACING + 14;
        var origin = new Vec3(room.x() + 8.5, 300, boundary - .1);
        helper.assertTrue(room.equals(MineFloorAddress.at(BlockPos.containing(origin))), "Invalid room fixture");
        level.getChunkAt(BlockPos.containing(origin));
        var shot = ModEntities.SKELETON_BONE.get().create(level);
        shot.setPos(origin);
        MonsterProjectileMovement.step(shot, new Vec3(0, 0, .25), false, room, player -> false);
        helper.assertTrue(shot.isRemoved() && shot.position().equals(origin), "Projectile escaped the room");
        helper.succeed();
    }
}
