package com.stardew.craft.gametest;

import com.stardew.craft.port.PortGameTests;
import com.mojang.authlib.GameProfile;
import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.gingerisland.GingerIslandBlocks;
import com.stardew.craft.gingerisland.IslandFlameBlock;
import java.util.ArrayList;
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
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("stardewcraft_island_flames")
@PrefixGameTestTemplate(false)
public final class IslandFlameGameTests {
    private static final String[] IDS={"ginger_jungle_torch","ginger_island_torch_unlit","ginger_crystal_cave_brazier"};
    private static BlockHitResult top(BlockPos pos) {
        return new BlockHitResult(Vec3.atCenterOf(pos).add(0,.5,0),Direction.UP,pos,false);
    }

    /**
     * Scene lamps are map fixtures (deco/map_only_blocks.json) and intentionally have no player item,
     * so only the furniture torch goes through its BlockItem; scene lamps use the same block placement rules.
     */
    private static boolean place(net.minecraft.server.level.ServerLevel level,net.minecraft.world.entity.player.Player player,
                                 IslandFlameBlock block,BlockHitResult hit) {
        var context=new BlockPlaceContext(new UseOnContext(player,InteractionHand.MAIN_HAND,hit));
        if (block.asItem() instanceof BlockItem item) return item.place(context).consumesAction();
        var state=block.getStateForPlacement(context);
        var pos=context.getClickedPos();
        if (state==null || !context.canPlace() || !level.setBlock(pos,state,3)) return false;
        block.setPlacedBy(level,pos,state,player,ItemStack.EMPTY);
        return true;
    }

    @GameTest(templateNamespace="stardewcraft_island_flames",template="empty",timeoutTicks=120)
    public static void realPlacementTogglesFurnitureButNeverBypassesPuzzleCompletion(GameTestHelper h) {
        var level=h.getLevel();
        var player=FakePlayerFactory.get(level,new GameProfile(UUID.randomUUID(),"Island lamps"));
        player.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
        var roots=new ArrayList<BlockPos>();int index=0;
        for(String id:IDS)for(var facing:Direction.Plane.HORIZONTAL) {
            var root=h.absolutePos(new BlockPos(5+(index%4)*10,2,5+(index/4)*10));index++;
            roots.add(root);var block=(IslandFlameBlock)GingerIslandBlocks.get(id);
            level.setBlock(root.below(),Blocks.STONE.defaultBlockState(),3);
            player.setPos(Vec3.atCenterOf(root.north(3)));player.setYRot(facing.getOpposite().toYRot());
            var stack=new ItemStack(block);player.setItemInHand(InteractionHand.MAIN_HAND,stack);
            h.assertTrue(place(level,player,block,top(root.below()))
                    &&stack.isEmpty(),"Real lamp placement failed");
            var state=level.getBlockState(root);
            h.assertTrue(state.is(block)&&state.getValue(MapDecorStaticBlock.FACING)==facing&&!state.getValue(IslandFlameBlock.LIT),"Wrong default/facing");
            var originalBounds=state.getShape(level,root).bounds();
            player.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
            player.gameMode.useItemOn(player,level,ItemStack.EMPTY,InteractionHand.MAIN_HAND,top(root.above()));
            h.assertTrue(level.getBlockState(root).getValue(IslandFlameBlock.LIT)==id.equals(IDS[0]),"Upper-half click bypassed puzzle gate or failed furniture toggle");
            block.setLit(level,root,true); // Explicitly tests the scene callback, not the unfinished puzzle itself.
            for(var cell:block.placementPositions(root,facing)) {
                var part=level.getBlockState(cell);
                h.assertTrue(part.getValue(IslandFlameBlock.LIT),"Lamp parts desynchronized");
                var tag=NbtUtils.writeBlockState(part);
                h.assertTrue(NbtUtils.readBlockState(level.holderLookup(Registries.BLOCK),tag).equals(part),"Save/load loses light state");
                tag.getCompound("Properties").remove("lit");
                h.assertTrue(!NbtUtils.readBlockState(level.holderLookup(Registries.BLOCK),tag).getValue(IslandFlameBlock.LIT),"Old unlit scene lights itself on load");
            }
            h.assertTrue(originalBounds.equals(level.getBlockState(root).getShape(level,root).bounds()),"Flame expanded physical/selection footprint");
        }
        h.runAfterDelay(20,()->{
            for(int i=0;i<roots.size();i++) {
                var root=roots.get(i);var block=(IslandFlameBlock)level.getBlockState(root).getBlock();
                h.assertTrue(level.getBrightness(LightLayer.BLOCK,root.above(2))>0,"Lit lamp emits no propagated block light");
                player.setPos(Vec3.atCenterOf(root.north(3)));player.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
                player.gameMode.useItemOn(player,level,ItemStack.EMPTY,InteractionHand.MAIN_HAND,top(root));
                h.assertTrue(level.getBlockState(root).getValue(IslandFlameBlock.LIT)==(i>=4),"Furniture fails off toggle or scene lamp accepts manual toggle");
                block.setLit(level,root,false);
                for(var cell:block.placementPositions(root,level.getBlockState(root).getValue(MapDecorStaticBlock.FACING)))
                    h.assertTrue(!level.getBlockState(cell).getValue(IslandFlameBlock.LIT),"Extinguishing left a lit part");
            }
            // The threaded light engine can finish after a fixed tick delay in
            // the accelerated test server. Await its actual propagated result.
            h.succeedWhen(()->{
                for(var root:roots) h.assertTrue(level.getBrightness(LightLayer.BLOCK,root.above(2))==0,
                        "Extinguished light remains at "+root+": "+level.getBrightness(LightLayer.BLOCK,root.above(2)));
            });
        });
    }

    @GameTest(templateNamespace="stardewcraft_island_flames",template="empty",timeoutTicks=100)
    public static void upperBreakDropsOnceAndSubmergedPlacementIsRejected(GameTestHelper h) {
        var level=h.getLevel();var player=PortGameTests.makeMockPlayer(h, GameType.SURVIVAL);
        var root=h.absolutePos(new BlockPos(10,2,10));level.setBlock(root.below(),Blocks.STONE.defaultBlockState(),3);
        player.setPos(Vec3.atCenterOf(root.north(3)));
        for(String id:IDS) {
            var block=(IslandFlameBlock)GingerIslandBlocks.get(id);
            var stack=new ItemStack(block);player.setItemInHand(InteractionHand.MAIN_HAND,stack);
            boolean item=block.asItem() instanceof BlockItem;
            h.assertTrue(place(level,player,block,top(root.below())),"Cannot place lamp "+id+" root="+level.getBlockState(root)+" above="+level.getBlockState(root.above())+" fluid="+level.getFluidState(root));
            block.setLit(level,root,true);level.destroyBlock(root.above(),true);
            h.assertTrue(!level.getBlockState(root).is(block)&&!level.getBlockState(root.above()).is(block),"Lamp left orphan part");
            var drops=level.getEntitiesOfClass(ItemEntity.class,new AABB(root).inflate(3),e->e.getItem().is(block.asItem()));
            // Map fixtures drop nothing; the furniture torch drops exactly itself.
            h.assertTrue(drops.stream().mapToInt(e->e.getItem().getCount()).sum()==(item?1:0),"Upper break duplicated/lost lamp");
            drops.forEach(ItemEntity::discard);
            level.setBlock(root.above(),Blocks.WATER.defaultBlockState(),3);
            var retry=new ItemStack(block);player.setItemInHand(InteractionHand.MAIN_HAND,retry);
            h.assertTrue(!place(level,player,block,top(root.below()))
                    &&(!item||retry.getCount()==1)&&!level.getBlockState(root).is(block)&&!level.getFluidState(root.above()).isEmpty(),"Wet lamp placement consumed item or replaced water");
            // removeBlock preserves a block's fluid; explicitly clear this test's water.
            level.setBlock(root.above(),Blocks.AIR.defaultBlockState(),3);
        }
        h.succeed();
    }
}
