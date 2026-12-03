package com.stardew.craft.gametest;

import com.mojang.authlib.GameProfile;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.communitycenter.block.JunimoNoteBlock;
import com.stardew.craft.communitycenter.menu.BundleMenu;
import com.stardew.craft.communitycenter.state.CCStoryFlags;
import com.stardew.craft.item.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import java.util.UUID;

@GameTestHolder("stardewcraft_junimo_note")
@PrefixGameTestTemplate(false)
public final class JunimoNoteGameTests {
    private JunimoNoteGameTests() {}
    private static FakePlayer player(GameTestHelper h, BlockPos pos) {
        var player=FakePlayerFactory.get(h.getLevel(),new GameProfile(UUID.randomUUID(),"Note test"));
        player.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);player.setPos(Vec3.atCenterOf(pos.north(3)));
        player.setShiftKeyDown(false);player.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);return player;
    }
    private static BlockHitResult top(BlockPos pos) { return new BlockHitResult(Vec3.atCenterOf(pos).add(0,.5,0),Direction.UP,pos,false); }

    @GameTest(templateNamespace="stardewcraft_junimo_note",template="ring_utilities",timeoutTicks=100)
    public static void allAreaShapesAndProtectedSceneLifecycle(GameTestHelper h) {
        var level=h.getLevel();var pos=h.absolutePos(new BlockPos(8,2,8));var player=player(h,pos);
        level.setBlock(pos.below(),Blocks.STONE.defaultBlockState(),3);
        for(int area=0;area<7;area++)for(Direction facing:Direction.Plane.HORIZONTAL) {
            var state=ModBlocks.JUNIMO_NOTE.get().defaultBlockState().setValue(JunimoNoteBlock.AREA,area).setValue(JunimoNoteBlock.FACING,facing);
            level.setBlock(pos,state,3);var box=state.getShape(level,pos).bounds();
            h.assertTrue(box.minX==(area==5?1.0/16:0)&&box.maxX==(area==5?15.0/16:1)&&box.minY==0&&box.maxY==2.0/16,"Note shape mismatches grounded normal/bulletin variant");
            h.assertTrue(state.getCollisionShape(level,pos).isEmpty(),"Quest panel blocks room movement");
            h.assertTrue(state.getDestroyProgress(player,level,pos)==0&&state.getPistonPushReaction()==PushReaction.BLOCK,"Protected note became mineable or movable");
            h.assertTrue(state.getLightEmission(level,pos)==10,"Note lost its existing quest light");
        }
        level.explode(null,pos.getX()+.5,pos.getY()+.5,pos.getZ()+.5,3,Level.ExplosionInteraction.TNT);
        h.assertTrue(level.getBlockState(pos).is(ModBlocks.JUNIMO_NOTE.get()),"Explosion destroyed quest entry");
        player.gameMode.changeGameModeForPlayer(GameType.CREATIVE);
        h.assertTrue(player.gameMode.destroyBlock(pos)&&level.isEmptyBlock(pos),"Creative cannot edit protected scene note");
        h.assertTrue(level.getEntitiesOfClass(ItemEntity.class,new AABB(pos).inflate(4)).stream().noneMatch(e->e.getItem().is(ModItems.JUNIMO_NOTE.get())),"Quest note dropped a collectible item");h.succeed();
    }

    @GameTest(templateNamespace="stardewcraft_junimo_note",template="ring_utilities",timeoutTicks=100)
    public static void placementOrientationAndWetUnsupportedRejection(GameTestHelper h) {
        var level=h.getLevel();var pos=h.absolutePos(new BlockPos(8,2,8));var player=player(h,pos);
        for(Direction facing:Direction.Plane.HORIZONTAL) {
            level.setBlock(pos.below(),Blocks.STONE.defaultBlockState(),3);player.setYRot(facing.getOpposite().toYRot());
            var stack=new ItemStack(ModItems.JUNIMO_NOTE.get());player.setItemInHand(InteractionHand.MAIN_HAND,stack);
            player.gameMode.useItemOn(player,level,stack,InteractionHand.MAIN_HAND,top(pos.below()));
            h.assertTrue(stack.isEmpty()&&level.getBlockState(pos).getValue(JunimoNoteBlock.FACING)==facing,"Placed note ignored orientation or item cost");
            level.removeBlock(pos,false);
        }
        for(int scenario=0;scenario<2;scenario++) {
            level.setBlock(pos.below(),scenario==0?Blocks.AIR.defaultBlockState():Blocks.STONE.defaultBlockState(),3);
            level.setBlock(pos,scenario==0?Blocks.AIR.defaultBlockState():Blocks.WATER.defaultBlockState(),3);
            var stack=new ItemStack(ModItems.JUNIMO_NOTE.get());player.setItemInHand(InteractionHand.MAIN_HAND,stack);
            var context=new net.minecraft.world.item.context.BlockPlaceContext(player,InteractionHand.MAIN_HAND,stack,top(pos.below()));
            h.assertTrue(ModBlocks.JUNIMO_NOTE.get().getStateForPlacement(context)==null,"Wet/unsupported placement accepted");
            h.assertTrue(stack.getCount()==1,"Failed placement consumed item");
        }
        h.succeed();
    }

    @GameTest(templateNamespace="stardewcraft_junimo_note",template="ring_utilities",timeoutTicks=100)
    public static void waterFlowCannotReplaceQuestEntry(GameTestHelper h) {
        var level=h.getLevel();var pos=h.absolutePos(new BlockPos(8,2,8));var source=pos.west();
        for(var cell:BlockPos.betweenClosed(pos.offset(-2,-1,-2),pos.offset(2,-1,2)))level.setBlock(cell,Blocks.STONE.defaultBlockState(),3);
        level.setBlock(pos,ModBlocks.JUNIMO_NOTE.get().defaultBlockState(),3);
        for(var direction:new Direction[]{Direction.NORTH,Direction.SOUTH,Direction.WEST})level.setBlock(source.relative(direction),Blocks.STONE.defaultBlockState(),3);
        level.setBlock(source,Blocks.WATER.defaultBlockState(),3);level.scheduleTick(source,Fluids.WATER,1);
        h.runAfterDelay(25,()->{h.assertTrue(level.getBlockState(pos).is(ModBlocks.JUNIMO_NOTE.get())&&level.getFluidState(pos).isEmpty(),"Water removed or waterlogged quest note");h.succeed();});
    }

    @GameTest(templateNamespace="stardewcraft_junimo_note",template="ring_utilities",timeoutTicks=100)
    public static void existingBundleAndStoryInteractionIsPreserved(GameTestHelper h) {
        var level=h.getLevel();var pos=h.absolutePos(new BlockPos(8,2,8));
        // NeoForge FakePlayer deliberately ignores openMenu; capture the real provider's menu instead.
        var player=new FakePlayer(level,new GameProfile(UUID.randomUUID(),"Note menu test")) {
            @Override public java.util.OptionalInt openMenu(net.minecraft.world.MenuProvider provider) {
                containerMenu=provider.createMenu(1,getInventory(),this);return java.util.OptionalInt.of(1);
            }
        };
        player.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);player.setPos(Vec3.atCenterOf(pos.north(3)));
        for(int area:new int[]{1,5,6}) {
            level.setBlock(pos,ModBlocks.JUNIMO_NOTE.get().defaultBlockState().setValue(JunimoNoteBlock.AREA,area),3);
            player.gameMode.useItemOn(player,level,ItemStack.EMPTY,InteractionHand.MAIN_HAND,top(pos));
            h.assertTrue(player.containerMenu instanceof BundleMenu menu&&menu.getAreaId()==area,"Note opened wrong bundle area");
            h.assertTrue(CCStoryFlags.hasSeenJunimoNote(player),"First note read lost its story flag");player.closeContainer();
        }
        CCStoryFlags.addFlag(player,CCStoryFlags.JOJA_MEMBER);
        player.gameMode.useItemOn(player,level,ItemStack.EMPTY,InteractionHand.MAIN_HAND,top(pos));
        h.assertTrue(!(player.containerMenu instanceof BundleMenu),"Joja membership guard was bypassed");h.succeed();
    }
}
