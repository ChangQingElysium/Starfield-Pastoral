package com.stardew.craft.gametest;

import com.mojang.authlib.GameProfile;
import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.gingerisland.GingerIslandBlocks;
import com.stardew.craft.gingerisland.QiRoomPropBlock;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("stardewcraft_qi_props")
@PrefixGameTestTemplate(false)
public final class QiRoomPropGameTests {
    private static final String[] IDS={"ginger_qi_computer_desk","ginger_qi_challenge_board"};
    private static BlockHitResult top(BlockPos pos) {
        return new BlockHitResult(Vec3.atCenterOf(pos).add(0,.5,0),Direction.UP,pos,false);
    }

    @GameTest(templateNamespace="stardewcraft_qi_props",template="empty",timeoutTicks=120)
    public static void realItemsFitTightWallsInFourFacingsAndBreakOnce(GameTestHelper h) {
        var level=h.getLevel();
        var player=FakePlayerFactory.get(level,new GameProfile(UUID.randomUUID(),"Qi prop fitting"));
        player.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
        int index=0;
        for(String id:IDS)for(var facing:Direction.Plane.HORIZONTAL) {
            var root=h.absolutePos(new BlockPos(7+(index%4)*10,2,7+(index/4)*14));index++;
            var block=(QiRoomPropBlock)GingerIslandBlocks.get(id);
            var cells=block.placementPositions(root,facing);
            h.assertTrue(cells.size()==(id.equals(IDS[0])?20:6),"Incorrect revised occupied cell count");
            level.setBlock(root.below(),Blocks.STONE.defaultBlockState(),3);
            // Every empty horizontal neighbour may be a wall: no tiny overhang can reserve it.
            var walls=new java.util.LinkedHashSet<BlockPos>();
            for(var cell:cells)for(var side:Direction.Plane.HORIZONTAL) {
                var next=cell.relative(side);if(!cells.contains(next))walls.add(next);
            }
            for(var wall:walls)level.setBlock(wall,Blocks.STONE.defaultBlockState(),3);
            player.setPos(Vec3.atCenterOf(root.above(6)));player.setYRot(facing.getOpposite().toYRot());
            var stack=PlayerFurnitureGameTests.savedBlockStack(h,block,1);player.setItemInHand(InteractionHand.MAIN_HAND,stack);
            var context=new BlockPlaceContext(new UseOnContext(player,InteractionHand.MAIN_HAND,top(root.below())));
            h.assertTrue(((BlockItem)stack.getItem()).place(context).consumesAction()&&stack.isEmpty(),"Tight-wall real item placement failed: "+id+facing);
            for(var cell:cells) {
                var state=level.getBlockState(cell);
                h.assertTrue(state.is(block)&&state.getValue(QiRoomPropBlock.FITTED)&&state.getValue(MapDecorStaticBlock.FACING)==facing,"Bad extension state");
                var shape=state.getCollisionShape(level,cell).bounds();
                h.assertTrue(shape.minX>=-1e-8&&shape.minY>=-1e-8&&shape.minZ>=-1e-8
                        &&shape.maxX<=1+1e-8&&shape.maxY<=1+1e-8&&shape.maxZ<=1+1e-8,"Collision not clipped to its own cell");
                h.assertTrue(NbtUtils.readBlockState(level.holderLookup(Registries.BLOCK),NbtUtils.writeBlockState(state)).equals(state),"Palette roundtrip changed layout");
            }
            var far=cells.stream().filter(p->!p.equals(root)).findFirst().orElseThrow();
            h.assertTrue(player.gameMode.destroyBlock(far),"Survival cannot break extension");
            for(var cell:cells)h.assertTrue(!level.getBlockState(cell).is(block),"Orphan after upper/side break");
            for(var wall:walls)h.assertTrue(level.getBlockState(wall).is(Blocks.STONE),"Destroyed neighbouring construction");
            var drops=level.getEntitiesOfClass(ItemEntity.class,new AABB(root).inflate(7),e->e.getItem().is(com.stardew.craft.item.ModItems.LEGACY_MAP_FIXTURE));
            h.assertTrue(drops.isEmpty(),"Map fixture must not drop its prop");
            drops.forEach(ItemEntity::discard);
            level.setBlock(far,Blocks.WATER.defaultBlockState(),3);
            var retry=PlayerFurnitureGameTests.savedBlockStack(h,block,1);player.setItemInHand(InteractionHand.MAIN_HAND,retry);
            h.assertTrue(!((BlockItem)retry.getItem()).place(new BlockPlaceContext(new UseOnContext(player,InteractionHand.MAIN_HAND,top(root.below())))).consumesAction()
                    &&retry.getCount()==1&&!level.getFluidState(far).isEmpty(),"Submerged electronics placement must fail without consuming item/water");
        }
        h.succeed();
    }

    @GameTest(templateNamespace="stardewcraft_qi_props",template="empty",timeoutTicks=120)
    public static void oldPaletteKeepsItsFootprintAndNeighbourChest(GameTestHelper h) {
        var level=h.getLevel();int index=0;
        for(String id:IDS) {
            var root=h.absolutePos(new BlockPos(8+index++*18,2,12));
            var block=(QiRoomPropBlock)GingerIslandBlocks.get(id);
            var tag=NbtUtils.writeBlockState(block.defaultBlockState());tag.getCompound("Properties").remove("fitted");
            var state=NbtUtils.readBlockState(level.holderLookup(Registries.BLOCK),tag);
            h.assertTrue(!state.getValue(QiRoomPropBlock.FITTED),"Old palette silently expanded");
            var bounds=state.getShape(level,root).bounds();
            var cells=new java.util.ArrayList<BlockPos>();
            for(int x=(int)Math.floor(bounds.minX);x<Math.ceil(bounds.maxX);x++)
                for(int y=0;y<Math.ceil(bounds.maxY);y++)
                    for(int z=(int)Math.floor(bounds.minZ);z<Math.ceil(bounds.maxZ);z++)cells.add(root.offset(x,y,z));
            for(var cell:cells)level.setBlock(cell,state.setValue(MapDecorStaticBlock.PART,cell.equals(root)?MapDecorStaticBlock.Part.MAIN:MapDecorStaticBlock.Part.EXTENSION),2|16);
            var neighbour=root.east(id.equals(IDS[0])?4:3);
            level.setBlock(neighbour,Blocks.CHEST.defaultBlockState(),3);
            ((ChestBlockEntity)level.getBlockEntity(neighbour)).setItem(0,new ItemStack(Items.DIAMOND,3));
            level.destroyBlock(root.above(),true);
            for(var cell:cells)h.assertTrue(!level.getBlockState(cell).is(block),"Legacy footprint retained orphan");
            h.assertTrue(level.getBlockEntity(neighbour) instanceof ChestBlockEntity chest&&chest.getItem(0).getCount()==3,"Legacy removal touched neighbouring chest");
        }
        h.succeed();
    }
}
