package com.stardew.craft.gingerisland;

import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.mining.GoldenWalnutData;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("stardewcraft_ginger_east")
@PrefixGameTestTemplate(false)
public final class NorthTurtlePassageGameTests {
    @GameTest(templateNamespace = "stardewcraft_ginger_east", template = "empty")
    public static void northApproachIncludesShouldersAndReceivingPath(GameTestHelper h) {
        for (int y : new int[]{55,60,68,85}) {
            h.assertTrue(NorthTurtlePassage.obstructed(new Vec3(170,y,1868))
                    && NorthTurtlePassage.obstructed(new Vec3(182,y,1868))
                    && NorthTurtlePassage.obstructed(new Vec3(190,y,1852))
                    && NorthTurtlePassage.obstructed(new Vec3(187,y,1840)), "Approach bypass at y="+y);
        }
        for (var farBank : new Vec3[]{new Vec3(142,62,1835),new Vec3(131,65,1849)}) {
            h.assertTrue(NorthDigSiteBridge.locked(farBank) && NorthTurtlePassage.obstructed(farBank),
                    "Far bank inside the excavation bypassed the preceding north gate");
        }
        h.assertTrue(!NorthTurtlePassage.obstructed(Vec3.atBottomCenterOf(NorthTurtlePassage.SOUTH_EXIT))
                && !NorthTurtlePassage.obstructed(new Vec3(221,63,1859))
                && !NorthTurtlePassage.obstructed(new Vec3(159,60,1878)), "Beach, east jungle or west exit included");
        h.succeed();
    }

    @GameTest(templateNamespace = "stardewcraft_ginger_east", template = "empty")
    public static void firstWalnutOpensOnlyTheVisitedNorthPassage(GameTestHelper h) {
        var level = h.getLevel();
        var feet = h.absolutePos(new BlockPos(3, 2, 3));
        var actorId = UUID.randomUUID();
        level.setBlock(feet.below(), Blocks.SANDSTONE.defaultBlockState(), 2);
        var west = ModEntities.GINGER_GIANT_TURTLE.get().create(level);
        west.setGateKey("IslandSouth.west_turtle");
        west.moveTo(feet.getX()+4, feet.getY(), feet.getZ(), 90, 0);
        level.addFreshEntity(west);
        var farm = GoldenWalnutData.get(level.getServer(),UUID.randomUUID());
        var visitorsFarm = GoldenWalnutData.get(level.getServer(),UUID.randomUUID());
        visitorsFarm.discover(1);
        visitorsFarm.beginFirstParrot(1);
        visitorsFarm.finishFirstParrot(61);
        var playerBox = AABB.ofSize(Vec3.atBottomCenterOf(feet).add(0,.9,0),.6,1.8,.6);
        var walker = net.neoforged.neoforge.common.util.FakePlayerFactory.get(level,
                new com.mojang.authlib.GameProfile(UUID.randomUUID(), "NorthPassage"));
        walker.moveTo(feet.getX()+.5,feet.getY(),feet.getZ()+3.6,180,0);
        try {
            NorthTurtlePassage.reconcileActor(level,feet,actorId,NorthTurtlePassage.open(farm,70));
            var turtle = level.getEntity(actorId);
            h.assertTrue(turtle instanceof GiantTurtleEntity && !level.noCollision(null,playerBox), "Locked gate has no solid turtle");
            NorthTurtlePassage.reconcileActor(level,feet,actorId,false);
            h.assertTrue(level.getEntity(actorId)==turtle, "A second observer replaced the turtle");
            var step = new Vec3(0,0,-.25);
            for (int i=0;i<22;i++) walker.move(net.minecraft.world.entity.MoverType.SELF,step);
            h.assertTrue(walker.getZ() > feet.getZ()+2, "A player walked through the resting turtle");
            farm.discover(1);
            h.assertTrue(farm.beginFirstParrot(80) && !NorthTurtlePassage.open(farm,139), "Route opened during the toss");
            var restored = GoldenWalnutData.load(farm.save(new CompoundTag(),level.registryAccess()),level.registryAccess());
            boolean open = NorthTurtlePassage.open(restored,140);
            NorthTurtlePassage.reconcileActor(level,feet,actorId,open);
            h.assertTrue(open && turtle.isRemoved() && level.noCollision(null,playerBox), "First feeding did not clear the physical road");
            for (int i=0;i<22;i++) walker.move(net.minecraft.world.entity.MoverType.SELF,step);
            h.assertTrue(walker.getZ() < feet.getZ()-1, "Player could not walk north after the turtle was removed");
            var revisit = GoldenWalnutData.load(restored.save(new CompoundTag(),level.registryAccess()),level.registryAccess());
            NorthTurtlePassage.reconcileActor(level,feet,actorId,NorthTurtlePassage.open(revisit,240));
            h.assertTrue(level.getEntity(actorId)==null && !west.isRemoved() && revisit.found()==1 && revisit.balance()==0,
                    "Return trip spawned the north turtle, moved the west turtle or charged the farm again");
            h.succeed();
        } finally {
            var remaining = level.getEntity(actorId);
            if (remaining != null) remaining.discard();
            west.discard();
        }
    }
}
