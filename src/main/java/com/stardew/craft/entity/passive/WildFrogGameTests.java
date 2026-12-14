package com.stardew.craft.entity.passive;

import com.stardew.craft.entity.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("stardewcraft_wildlife")
@PrefixGameTestTemplate(false)
public final class WildFrogGameTests {
    @GameTest(template="empty")
    public static void findBankAndSplash(GameTestHelper test) {
        var world=test.getLevel();
        var water=test.absolutePos(new BlockPos(2,2,2));
        var bank=water.east(2).above();
        for (int i=-1; i<=1; i++) {
            for (var tile : new BlockPos[]{water.east(i),water.east(i).north()}) {
                world.setBlock(tile.below(),Blocks.STONE.defaultBlockState(),2);
                world.setBlock(tile,Blocks.WATER.defaultBlockState(),2);
                world.setBlock(tile.above(),Blocks.AIR.defaultBlockState(),2);
            }
        }
        world.setBlock(bank.below(),Blocks.DIRT.defaultBlockState(),2);
        world.setBlock(bank,Blocks.AIR.defaultBlockState(),2);
        test.assertTrue(bank.equals(FrogHabitat.shore(world,water,1)),"Wrong bank for double water tile");
        var green=ModEntities.WILD_FROG.get().create(world);
        green.arrive(bank,-1,false);
        for (int i=0; i<10 && !green.isRemoved(); i++) green.tick();
        test.assertTrue(green.isRemoved(),"Weed frog did not splash on reaching water");
        var shore=ModEntities.WILD_FROG.get().create(world);
        shore.arrive(bank,-1,true);
        test.assertTrue(!shore.save(new CompoundTag()) && shore.modelAnimation(false,0).clip().equals("listen"),
                "Waiting frog persisted or jumped without anyone nearby");
        test.succeed();
    }

    @GameTest(template="empty")
    public static void weedFrogFadesOnLand(GameTestHelper test) {
        var world=test.getLevel();
        var frog=ModEntities.WILD_FROG.get().create(world);
        var start=test.absolutePos(new BlockPos(1,6,1));
        frog.arrive(start,1,false);
        var late=ModEntities.WILD_FROG.get().create(world);
        late.getEntityData().assignValues(frog.getEntityData().getNonDefaultValues());
        test.runAfterDelay(30,()->{
            test.assertTrue(frog.opacity(0)>.35F && frog.opacity(0)<.65F && late.opacity(0)==frog.opacity(0),
                    "Late observer disagrees about fade");
        });
        test.runAfterDelay(41,()->{frog.tick();test.assertTrue(frog.isRemoved(),"Weed frog survived fade");test.succeed();});
    }
}
