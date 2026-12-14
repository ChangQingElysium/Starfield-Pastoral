package com.stardew.craft.entity.passive;

import com.mojang.authlib.GameProfile;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.farm.FarmInstance;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("stardewcraft_wildlife")
@PrefixGameTestTemplate(false)
public final class OpossumGameTests {
    @GameTest(template = "empty")
    public static void visibleOpossumJumpsBeforeRunning(GameTestHelper test) {
        var world = test.getLevel();
        var bush = test.absolutePos(new BlockPos(1,2,2));
        var map = new OutdoorHabitat(null, new FarmInstance(UUID.randomUUID(),"test","test",0,bush.offset(-1,0,-1),
                new ResourceLocation("stardewcraft:test_opossum_bounds")));
        for (int i = 0; i <= 5; i++) {
            world.setBlock(bush.east(i).below(),Blocks.DIRT.defaultBlockState(),2);
            world.setBlock(bush.east(i),Blocks.AIR.defaultBlockState(),2);
        }
        world.setBlock(bush,ModBlocks.SMALL_BUSH.get().defaultBlockState(),2);
        var animal = ModEntities.OPOSSUM.get().create(world);
        var start = bush.east(5);
        animal.arrive(map,start,-1);
        var viewer = new FakePlayer(world,new GameProfile(UUID.randomUUID(),"OpossumObserver"));
        viewer.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(start).add(0,0,2));
        for (int i = 0; i < 61; i++) animal.tick();
        test.assertTrue(!animal.running() && !animal.save(new CompoundTag()),"Unseen animal fled or persisted");
        animal.sightedBy(viewer);
        double x = animal.getX();
        test.assertTrue(animal.modelAnimation(false,0).clip().equals("startle"),"Missed startle");
        test.runAfterDelay(6, () -> {
            animal.tick();
            var late = ModEntities.OPOSSUM.get().create(world);
            late.getEntityData().assignValues(animal.getEntityData().getNonDefaultValues());
            test.assertTrue(x == animal.getX() && late.modelAnimation(false,.25F).equals(animal.modelAnimation(false,.25F)),
                    "Moved during jump or new viewer missed jump phase");
        });
        test.runAfterDelay(13, () -> {
            test.assertTrue(animal.modelAnimation(false,0).clip().equals("scurry"),"Did not land");
            animal.tick();
            test.assertTrue(Math.abs(x-animal.getX()-18.0/64)<.0001,"Wrong landing speed");
            for (int i=0; i<20 && !animal.isRemoved(); i++) animal.tick();
            test.assertTrue(animal.isRemoved(), "Did not leave at the bush");
            test.succeed();
        });
    }
}
