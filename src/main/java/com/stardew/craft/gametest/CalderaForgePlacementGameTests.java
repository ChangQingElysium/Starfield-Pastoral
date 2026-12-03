package com.stardew.craft.gametest;

import com.stardew.craft.port.PortGameTests;
import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.gingerisland.GingerIslandBlocks;
import com.stardew.craft.gingerisland.IslandWorkstationBlock;
import com.stardew.craft.gingerisland.ParrotPlatformFootprintMigration;
import java.util.LinkedHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.level.ChunkEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("stardewcraft_caldera_forge")
@PrefixGameTestTemplate(false)
public final class CalderaForgePlacementGameTests {
    private static Vec3 rotate(Vec3 p, Direction facing) {
        return switch (facing) {
            case EAST -> new Vec3(1-p.z,p.y,p.x);
            case SOUTH -> new Vec3(1-p.x,p.y,1-p.z);
            case WEST -> new Vec3(p.z,p.y,1-p.x);
            default -> p;
        };
    }

    @GameTest(templateNamespace="stardewcraft_caldera_forge",template="empty",timeoutTicks=100)
    public static void realItemRestsOnFloorAndPlayerCanEnterInFourDirections(GameTestHelper h) {
        var level=h.getLevel();
        var block=(IslandWorkstationBlock)GingerIslandBlocks.get("ginger_caldera_forge");
        var player=PortGameTests.makeMockPlayer(h, GameType.SURVIVAL);
        int index=0;
        for (var facing:Direction.Plane.HORIZONTAL) {
            var root=h.absolutePos(new BlockPos(12+(index%2)*20,3,12+(index/2)*20));index++;
            var below=new LinkedHashMap<BlockPos,BlockState>();
            for(int x=-4;x<=7;x++)for(int z=-4;z<=7;z++) {
                var pos=root.offset(x,-1,z);
                var state=Blocks.STONE.defaultBlockState();
                // The submerged pipe ends are not physical cells of the forge.
                if(Math.abs(x)>4) state=Blocks.LAVA.defaultBlockState();
                level.setBlock(pos,state,2|16);below.put(pos,state);
            }
            player.setPos(root.getX()+8,root.getY(),root.getZ()+8);
            player.setYRot(facing.getOpposite().toYRot());
            var stack=new ItemStack(block);player.setItemInHand(InteractionHand.MAIN_HAND,stack);
            var hit=new BlockHitResult(Vec3.atCenterOf(root.below()).add(0,.5,0),Direction.UP,root.below(),false);
            var context=new BlockPlaceContext(new UseOnContext(player,InteractionHand.MAIN_HAND,hit));
            h.assertTrue(((BlockItem)block.asItem()).place(context).consumesAction()&&stack.isEmpty(),"Real forge item failed "+facing);
            var state=level.getBlockState(root);
            h.assertTrue(state.is(block)&&state.getValue(MapDecorStaticBlock.PART)==MapDecorStaticBlock.Part.MAIN,
                    "Forge still lifts its anchor above the clicked floor");
            h.assertTrue(state.getValue(MapDecorStaticBlock.FACING)==facing,"Forge facing lost");
            var cells=block.placementPositions(root,facing);
            for(var cell:cells) {
                var part=level.getBlockState(cell);
                h.assertTrue(cell.getY()>=root.getY()&&part.is(block)&&root.equals(block.findMainPos(level,cell,part)),"Wrong owned cell");
                for(var box:part.getCollisionShape(level,cell).toAabbs())
                    h.assertTrue(box.minX>=0&&box.minY>=0&&box.minZ>=0&&box.maxX<=1&&box.maxY<=1&&box.maxZ<=1,
                            "A cell submits the entire forge collision");
            }
            for(var entry:below.entrySet()) h.assertTrue(level.getBlockState(entry.getKey()).equals(entry.getValue()),"Forge replaced foundation/lava");
            // Walk from the front, over the thin step, onto the inset iron plate.
            player.setPos(Vec3.atLowerCornerOf(root).add(rotate(new Vec3(2,.3,-2),facing)));
            var delta=rotate(new Vec3(0,0,.2),facing).subtract(rotate(Vec3.ZERO,facing));
            for(int i=0;i<10;i++) player.move(MoverType.SELF,delta.add(0,-.2,0));
            var target=Vec3.atLowerCornerOf(root).add(rotate(new Vec3(2,3D/16,0),facing));
            h.assertTrue(player.position().distanceTo(target)<.025,"Player cannot walk onto the working plate: "+player.position()+" target "+target);
            h.assertTrue(level.noCollision(new AABB(target.x-.29,target.y+.001,target.z-.29,
                    target.x+.29,target.y+1.8,target.z+.29)),"Standing area blocked above plate");
            // A genuinely obstructed cell rejects placement and leaves the item intact.
            MapDecorStaticBlock.runWithDropsSuppressed(()->level.removeBlock(root,false));
            for(var cell:cells) h.assertTrue(!level.getBlockState(cell).is(block),"Extension left after removal");
            player.setPos(root.getX()+8,root.getY(),root.getZ()+8);
            var obstruction=cells.stream().filter(p->!p.equals(root)).findFirst().orElseThrow();
            level.setBlock(obstruction,Blocks.STONE.defaultBlockState(),3);
            var retry=new ItemStack(block);player.setItemInHand(InteractionHand.MAIN_HAND,retry);
            h.assertTrue(!((BlockItem)block.asItem()).place(new BlockPlaceContext(new UseOnContext(player,InteractionHand.MAIN_HAND,hit))).consumesAction()
                    &&retry.getCount()==1&&!level.getBlockState(root).is(block),"Blocked forge placement partially installed or consumed item");
            level.removeBlock(obstruction,false);
        }
        h.succeed();
    }

    @GameTest(templateNamespace="stardewcraft_caldera_forge",template="empty",timeoutTicks=160)
    public static void legacyEnvelopeCleanupPreservesMainNeighbourAndContainer(GameTestHelper h) {
        var level=h.getLevel();var root=h.absolutePos(new BlockPos(16,4,16));
        var block=(IslandWorkstationBlock)GingerIslandBlocks.get("ginger_caldera_forge");
        var main=block.defaultBlockState();var extension=main.setValue(MapDecorStaticBlock.PART,MapDecorStaticBlock.Part.EXTENSION);
        // Old authored AABB spans x=-2..5, y=-1..1, z=-2..1.
        for(int x=-2;x<=5;x++)for(int y=-1;y<=1;y++)for(int z=-2;z<=1;z++)
            level.setBlock(root.offset(x,y,z),extension,2|16);
        level.setBlock(root,main,2|16);
        var kept=block.placementPositions(root,Direction.NORTH);
        var chest=root.offset(2,1,-1);level.setBlock(chest,Blocks.CHEST.defaultBlockState(),2|16);
        ((ChestBlockEntity)level.getBlockEntity(chest)).setItem(0,new ItemStack(Items.DIAMOND,3));
        var neighbour=root.offset(10,0,0);level.setBlock(neighbour,main,2|16);
        h.assertTrue(block.placeExtensions(level,neighbour,main),"Neighbour installation failed");
        for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++)
            ParrotPlatformFootprintMigration.loaded(new ChunkEvent.Load(level.getChunk(root.offset(x*16,0,z*16)),false));
        h.runAfterDelay(60,()->{
            h.assertTrue(level.getBlockState(root).equals(main)&&level.getBlockState(neighbour).equals(main),"Migration moved or removed MAIN");
            for(int x=-2;x<=5;x++)for(int y=-1;y<=1;y++)for(int z=-2;z<=1;z++) {
                var cell=root.offset(x,y,z);
                if(cell.equals(chest)) continue;
                h.assertTrue(kept.contains(cell)?level.getBlockState(cell).is(block):!level.getBlockState(cell).is(block),"Legacy occupancy incorrect at "+cell);
            }
            h.assertTrue(level.getBlockEntity(chest) instanceof ChestBlockEntity be&&be.getItem(0).is(Items.DIAMOND)
                    &&be.getItem(0).getCount()==3,"Migration touched user's container");
            h.succeed();
        });
    }
}
