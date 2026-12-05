package com.stardew.craft.entity.passive;

import com.mojang.authlib.GameProfile;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.nature.BerryBushBlock;
import com.stardew.craft.time.StardewTimeManager;
import com.stardew.craft.blockentity.BushBlockEntity;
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
public final class WildRabbitGameTests {
    @GameTest(template = "empty")
    public static void ripeBushDropsOnlyOnce(GameTestHelper test) {
        var world = test.getLevel();
        var clock = StardewTimeManager.get();
        int oldSeason = clock.getCurrentSeason(), oldDay = clock.getCurrentDay();
        try {
            clock.setCurrentSeason(0);
            clock.setCurrentDay(16);
            var root = test.absolutePos(new BlockPos(2,3,2));
            var base = root;
            root = BlockPos.betweenClosedStream(base,base.offset(4,0,4)).filter(pos ->
                    BerryBushBlock.hasBerriesToday(pos,BerryBushBlock.BerryKind.SALMONBERRY,clock.getAbsoluteDay()))
                    .findFirst().orElseThrow().immutable();
            var block = (BerryBushBlock)ModBlocks.BERRY_BUSH.get();
            world.setBlock(root,block.defaultBlockState(),2);
            test.assertTrue(world.getBlockEntity(root) instanceof BushBlockEntity,"Missing bush root at "+root);
            var viewer = new FakePlayer(world,new GameProfile(UUID.randomUUID(),"BerryObserver"));
            test.assertTrue(block.harvestIfRipe(world,root,viewer,true), "Ripe bush retained its berries");
            test.assertTrue(!block.harvestIfRipe(world,root,viewer,true), "Same bush dropped twice");
            var fruit = world.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,new net.minecraft.world.phys.AABB(root).inflate(1));
            test.assertTrue(fruit.stream().anyMatch(e -> e.getItem().is(com.stardew.craft.item.ModItems.VANILLA_CATEGORY_ITEMS.get("salmonberry").get()))
                    && viewer.getInventory().isEmpty(), "Berries should land under the bush");
            world.removeBlock(root,false);
        } finally {
            clock.setCurrentSeason(oldSeason);
            clock.setCurrentDay(oldDay);
        }
        test.succeed();
    }

    @GameTest(template = "empty")
    public static void visibleRabbitReturnsToBush(GameTestHelper test) {
        var world = test.getLevel();
        var root = test.absolutePos(new BlockPos(1,2,2));
        // A synthetic location boundary lets the ordinary return path run in the test dimension.
        var map = new OutdoorHabitat(null,new FarmInstance(UUID.randomUUID(),"test","test",0,root.offset(-1,0,-1),
                new ResourceLocation("stardewcraft:test_rabbit_bounds")));
        for (int i=0; i<=5; i++) {
            world.setBlock(root.east(i).below(),Blocks.DIRT.defaultBlockState(),2);
            world.setBlock(root.east(i),Blocks.AIR.defaultBlockState(),2);
        }
        world.setBlock(root,ModBlocks.SMALL_BUSH.get().defaultBlockState(),2);
        var start = root.east(5);
        test.assertTrue(start.equals(RabbitHabitat.route(world,root,1,5)), "Clear corridor rejected");
        world.setBlock(root.east(3),Blocks.STONE.defaultBlockState(),2);
        test.assertTrue(RabbitHabitat.route(world,root,1,5)==null,"Route crossed a solid wall");
        world.setBlock(root.east(3),Blocks.AIR.defaultBlockState(),2);
        var rabbit = ModEntities.WILD_RABBIT.get().create(world);
        rabbit.arrive(map,start,-1,true);
        var viewer = new FakePlayer(world,new GameProfile(UUID.randomUUID(),"RabbitObserver"));
        viewer.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(start).add(0,0,1));
        test.assertTrue(rabbit.winter() && !rabbit.running() && !rabbit.save(new CompoundTag()),"Wrong initial appearance or persistence");
        rabbit.sightedBy(viewer);
        var late = ModEntities.WILD_RABBIT.get().create(world);
        late.getEntityData().assignValues(rabbit.getEntityData().getNonDefaultValues());
        test.assertTrue(late.winter() && late.running() && late.modelAnimation(false,.5F).equals(rabbit.modelAnimation(false,.5F)),
                "Second observer missed coat or bound phase");
        double x = rabbit.getX();
        rabbit.tick();
        test.assertTrue(Math.abs(x-rabbit.getX()-18.0/64)<.0001, "Wrong horizontal speed");
        for (int i=0; i<20 && !rabbit.isRemoved(); i++) rabbit.tick();
        test.assertTrue(rabbit.isRemoved() && rabbit.getBlockX()==root.getX()+1,"Rabbit did not enter the first bush");
        test.runAfterDelay(2, () -> {
            var bush = (BushBlockEntity)world.getBlockEntity(root);
            test.assertTrue(bush.presentationTilt(world.getGameTime(),.25F)!=0 && bush.getLastHarvestAbsoluteDay()==Integer.MIN_VALUE,
                    "Missing shake or unintended harvest");
            test.succeed();
        });
    }
}
