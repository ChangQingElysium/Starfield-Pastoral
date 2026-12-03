package com.stardew.craft.gametest;

import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.gingerisland.GingerIslandBlocks;
import com.stardew.craft.gingerisland.GourmandEntity;
import com.stardew.craft.gingerisland.GourmandHangingLightBlock;
import com.stardew.craft.gingerisland.GourmandCavePlacement;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("stardewcraft_gourmand_scene")
@PrefixGameTestTemplate(false)
public final class GourmandCaveSceneGameTests {
    private static final BlockPos PIVOT = new BlockPos(7, 0, 8);
    // Last value is the map's alternate rhythm: local199 and local230, respectively.
    private static final int[][] LAMPS = {{4,7,5,1},{7,8,4,0},{5,7,6,1},{9,7,6,0},{3,6,7,0},{10,6,7,0}};
    private static final BlockPos[] ORIGINS = {new BlockPos(4,5,4),new BlockPos(26,5,4),
            new BlockPos(4,5,26),new BlockPos(26,5,26)};

    private static BlockPos at(BlockPos origin, StructurePlaceSettings settings, int x, int y, int z) {
        return origin.offset(StructureTemplate.calculateRelativePosition(settings, new BlockPos(x,y,z)));
    }

    @GameTest(templateNamespace="stardewcraft_gourmand_scene",template="empty",timeoutTicks=100)
    public static void fullRoomSurvivesAllRotationsWithContainedWaterAndClearRoutes(GameTestHelper h) {
        var level=h.getLevel();
        var template=level.getStructureManager().get(new ResourceLocation(
                "stardewcraft","ginger_island/gourmand_cave")).orElseThrow();
        h.assertTrue(template.getSize().equals(new BlockPos(14,12,17)),"Unexpected room dimensions");
        for(int i=0;i<Rotation.values().length;i++) {
            var origin=h.absolutePos(ORIGINS[i]);
            var settings=new StructurePlaceSettings().setRotation(Rotation.values()[i]).setRotationPivot(PIVOT);
            var box=GourmandCavePlacement.protectedBounds(origin,Rotation.values()[i]);
            int qx=(box.minX()>>2)-1,qy=box.minY()>>2,qz=box.minZ()>>2;
            var outside=level.getNoiseBiome(qx,qy,qz);
            if(i==0) {
                try {
                    var source=level.getServer().createCommandSourceStack().withLevel(level).withSuppressedOutput();
                    String command="stardew debug spawn_gourmand_cave "+origin.getX()+" "+origin.getY()+" "+origin.getZ()+" north";
                    h.assertTrue(level.getServer().getCommands().getDispatcher().execute(command,source)==1,
                            "Registered builder command did not install the scene");
                } catch(com.mojang.brigadier.exceptions.CommandSyntaxException error) {
                    throw new IllegalStateException("Builder command unavailable",error);
                }
            } else h.assertTrue(GourmandCavePlacement.place(level,origin,Rotation.values()[i])
                    ==GourmandCavePlacement.Result.PLACED,"Production scene placement failed");
            h.assertTrue(level.getNoiseBiome(qx,qy,qz).equals(outside),"Installer changed a biome outside its checked space");
            var pool=at(origin,settings,4,2,10);
            var waterBiome=level.getNoiseBiome(pool.getX()>>2,pool.getY()>>2,pool.getZ()>>2);
            h.assertTrue(waterBiome.is(GourmandCavePlacement.BIOME)
                    &&waterBiome.value().getWaterColor()==0x0AFA78,"Original cave water color missing");
            h.assertTrue(GourmandCavePlacement.place(level,origin,Rotation.values()[i])
                    ==GourmandCavePlacement.Result.BLOCKED,"Repeated install must not duplicate/replace the scene");
        }
        h.runAfterDelay(40,()->{
            for(int i=0;i<Rotation.values().length;i++) {
                var origin=h.absolutePos(ORIGINS[i]);
                var settings=new StructurePlaceSettings().setRotation(Rotation.values()[i]).setRotationPivot(PIVOT);
                var lamp=(GourmandHangingLightBlock)GingerIslandBlocks.get("ginger_gourmand_hanging_globe");
                for(var local:LAMPS) {
                    var pos=at(origin,settings,local[0],local[1],local[2]);var state=level.getBlockState(pos);
                    h.assertTrue(state.is(lamp)&&state.getValue(MapDecorStaticBlock.PART)==MapDecorStaticBlock.Part.MAIN,
                            "Missing lamp after template neighbour updates "+pos);
                    h.assertTrue(state.canSurvive(level,pos),"Unattached lamp "+pos);
                    h.assertTrue(state.getValue(GourmandHangingLightBlock.PULSE)==local[3],"Source lamp rhythm lost in template");
                    for(var cell:lamp.suspensionPositions(pos,state))
                        h.assertTrue(lamp.findMainPos(level,cell,level.getBlockState(cell)).equals(pos),"Broken cord ownership");
                }
                for(int x:new int[]{5,8}) {
                    var pos=at(origin,settings,x,4,6);var state=level.getBlockState(pos);
                    h.assertTrue(state.is(GingerIslandBlocks.get("ginger_gourmand_cave_plant"))
                            &&state.canSurvive(level,pos)&&state.getCollisionShape(level,pos).isEmpty(),"Plant invalid");
                }
                for(int x:new int[]{4,9}) {
                    var pos=at(origin,settings,x,4,7);
                    var block=(MapDecorStaticBlock)GingerIslandBlocks.get("ginger_gourmand_incense_burner");
                    h.assertTrue(level.getBlockState(pos).is(block),"Missing incense");
                    h.assertTrue(pos.equals(block.findMainPos(level,pos.above(),level.getBlockState(pos.above()))),
                            "Incense extension ownership broken");
                }
                var mat=(MapDecorStaticBlock)GingerIslandBlocks.get("ginger_gourmand_woven_mat");
                var matRoot=at(origin,settings,6,4,7);var matOther=at(origin,settings,7,4,7);
                h.assertTrue(level.getBlockState(matRoot).is(mat)&&matRoot.equals(
                        mat.findMainPos(level,matOther,level.getBlockState(matOther))),"Mat second half missing/misoriented");
                for(int z=9;z<=16;z++) for(int x:new int[]{6,7}) {
                    var pos=at(origin,settings,x,4,z);
                    h.assertTrue(level.getBlockState(pos.below()).isFaceSturdy(level,pos.below(),Direction.UP),"Route floor missing");
                    h.assertTrue(level.noCollision(new AABB(pos.getX()+.15,pos.getY(),pos.getZ()+.15,
                            pos.getX()+.85,pos.getY()+1.85,pos.getZ()+.85)),"Two-wide route blocked "+pos);
                    h.assertTrue(level.getFluidState(pos).isEmpty(),"Pool leaked into walking path");
                }
                int water=0;
                for(int x=0;x<14;x++)for(int y=0;y<12;y++)for(int z=0;z<17;z++) {
                    var pos=at(origin,settings,x,y,z);
                    if(!level.getFluidState(pos).isEmpty())water++;
                }
                h.assertTrue(water==10,"Basin water escaped or disappeared: "+water);
                var centre=at(origin,settings,7,5,8);
                var actors=level.getEntitiesOfClass(GourmandEntity.class,new AABB(centre).inflate(5));
                h.assertTrue(actors.size()==1,"Expected exactly one cave actor");
                var actor=com.stardew.craft.port.PortJava.getFirst(actors);
                h.assertTrue(level.noCollision(actor,actor.getBoundingBox()),"Frog intersects scenery");
                h.assertTrue(Math.abs(actor.getY()-(origin.getY()+4.125))<.001,"Frog no longer rests on mat");
            }
            h.succeed();
        });
    }

    @GameTest(templateNamespace="stardewcraft_gourmand_scene",template="empty",timeoutTicks=100)
    public static void installationProtectsExistingContentsEntitiesAndUnloadedSpace(GameTestHelper h) {
        var level=h.getLevel();var origin=h.absolutePos(new BlockPos(8,5,8));
        var chest=origin.offset(6,4,9);
        level.setBlock(chest,Blocks.CHEST.defaultBlockState(),3);
        var be=(ChestBlockEntity)level.getBlockEntity(chest);
        be.setItem(0,new ItemStack(Items.DIAMOND,3));
        var box=GourmandCavePlacement.protectedBounds(origin,Rotation.NONE);
        var previousBiome=level.getNoiseBiome(box.minX()>>2,box.minY()>>2,box.minZ()>>2);
        h.assertTrue(GourmandCavePlacement.place(level,origin,Rotation.NONE)==GourmandCavePlacement.Result.BLOCKED,
                "Existing container must block the complete install");
        h.assertTrue(level.getBlockEntity(chest)==be&&be.getItem(0).is(Items.DIAMOND)&&be.getItem(0).getCount()==3,
                "Installation modified a container or its inventory");
        h.assertTrue(level.getBlockState(origin.offset(4,4,7)).isAir(),"Rejected install partially placed scenery");
        h.assertTrue(level.getNoiseBiome(box.minX()>>2,box.minY()>>2,box.minZ()>>2).equals(previousBiome),
                "Rejected install recolored the site");
        be.clearContent();level.setBlock(chest,Blocks.AIR.defaultBlockState(),3);
        var actor=new ArmorStand(level,origin.getX()+7,origin.getY()+4,origin.getZ()+10);
        actor.setNoGravity(true);level.addFreshEntity(actor);
        h.assertTrue(GourmandCavePlacement.place(level,origin,Rotation.NONE)==GourmandCavePlacement.Result.BLOCKED,
                "Installer must not bury another entity");
        actor.discard();
        BlockPos far=new BlockPos(1000000,80,1000000);
        h.assertTrue(!level.hasChunkAt(far),"Unloaded-site fixture is already loaded");
        h.assertTrue(GourmandCavePlacement.place(level,far,Rotation.NONE)==GourmandCavePlacement.Result.UNLOADED
                &&!level.hasChunkAt(far),"Installer loaded an absent site");
        h.assertTrue(GourmandCavePlacement.place(level,new BlockPos(origin.getX(),level.getMaxBuildHeight()-5,origin.getZ()),
                Rotation.NONE)==GourmandCavePlacement.Result.OUTSIDE_WORLD,"Invalid height must fail before writing");
        h.succeed();
    }
}
