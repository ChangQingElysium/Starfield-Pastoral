package com.stardew.craft.entity.passive;

import com.stardew.craft.entity.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("stardewcraft_wildlife")
@PrefixGameTestTemplate(false)
public final class CoastalGullGameTests {
    @GameTest(template = "empty")
    public static void shoreBandsAndActualWaterline(GameTestHelper test) {
        test.assertTrue(BeachGulls.eligibleCell(22,11) && !BeachGulls.eligibleCell(23,12)
                && !BeachGulls.eligibleCell(46,49) && BeachGulls.eligibleCell(47,49)
                && !BeachGulls.eligibleCell(104,49) && !BeachGulls.eligibleCell(47,50), "Shoreline mask or cluster edge changed");
        var level = test.getLevel();
        var base = test.absolutePos(new BlockPos(2,2,2));
        var pos = base.atY(level.getHeight(Heightmap.Types.WORLD_SURFACE,base.getX(),base.getZ())+1);
        var original = level.getBlockState(pos);
        try {
            for (var block : new net.minecraft.world.level.block.Block[]{Blocks.SAND,Blocks.SPRUCE_PLANKS,Blocks.WATER,Blocks.STONE}) {
                level.setBlock(pos,block.defaultBlockState(),2);
                var site = BeachGulls.surface(level,pos.getX(),pos.getZ());
                if (block == Blocks.STONE) test.assertTrue(site == null,"Gull perched on unsuitable scenery");
                else {
                    boolean wet = block == Blocks.WATER;
                    double height = wet ? level.getFluidState(pos).getHeight(level,pos) : 1;
                    test.assertTrue(site != null && site.water() == wet && site.feet().y == pos.getY()+height,"Bad shore surface "+block+" at "+pos+", got "+site+", expected "+(pos.getY()+height));
                }
            }
        } finally { level.setBlock(pos, original, 2); }
        test.succeed();
    }

    @GameTest(template = "empty")
    public static void npcFlushesFloatingGullAndLateViewerKeepsPhase(GameTestHelper test) {
        var level = test.getLevel();
        var feet = net.minecraft.world.phys.Vec3.atBottomCenterOf(test.absolutePos(new BlockPos(3,2,3)));
        var bird = ModEntities.COASTAL_GULL.get().create(level);
        bird.arrive(new BeachGulls.Surface(feet, true));
        var viewer = ModEntities.COASTAL_GULL.get().create(level);
        viewer.setPos(feet);
        viewer.getEntityData().assignValues(bird.getEntityData().getNonDefaultValues());
        test.assertTrue(viewer.floating() && bird.modelAnimation(false,.5F).equals(viewer.modelAnimation(false,.5F))
                && !bird.save(new CompoundTag()), "Float phase or unload persistence changed");
        var npc = test.spawn(ModEntities.STARDEW_NPC.get(), new BlockPos(5,2,3));
        npc.setPos(feet.add(2,0,0));
        bird.tickCount = 4;
        bird.tick();
        test.assertTrue(bird.action()==CoastalGull.Action.ESCAPE && bird.getYRot()==90 && bird.modelAnimation(false,0).clip().equals("takeoff"),
                "Approaching NPC did not send the gull away from the east");
        var late = ModEntities.COASTAL_GULL.get().create(level);
        late.getEntityData().assignValues(bird.getEntityData().getNonDefaultValues());
        test.assertTrue(late.modelAnimation(false,.5F).equals(bird.modelAnimation(false,.5F)), "Late viewer missed flight transition");
        test.succeed();
    }
}
