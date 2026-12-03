package com.stardew.craft.gametest;

import com.mojang.authlib.GameProfile;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.communitycenter.block.CommunityBulletinBoardBlock;
import com.stardew.craft.communitycenter.block.CommunityBulletinBoardBlock.Phase;
import com.stardew.craft.communitycenter.block.CommunityBulletinBoardBlockEntity;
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
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import java.util.*;

@GameTestHolder("stardewcraft_community_board")
@PrefixGameTestTemplate(false)
public final class CommunityBulletinBoardGameTests {
    private CommunityBulletinBoardGameTests() {}
    private static CommunityBulletinBoardBlock board() { return (CommunityBulletinBoardBlock)ModBlocks.COMMUNITY_BULLETIN_BOARD.get(); }
    private static FakePlayer player(GameTestHelper h,BlockPos root,Direction facing) {
        var p=FakePlayerFactory.get(h.getLevel(),new GameProfile(UUID.randomUUID(),"CC board test"));p.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
        p.setPos(Vec3.atCenterOf(root.relative(facing,4)));p.setYRot(facing.getOpposite().toYRot());p.setShiftKeyDown(false);return p;
    }
    private static void wall(GameTestHelper h,BlockPos root,Direction facing) {
        for(int i=0;i<6;i++)h.getLevel().setBlock(root.offset(CommunityBulletinBoardBlock.rotateOffset(CommunityBulletinBoardBlock.localOffset(i),facing)).relative(facing.getOpposite()),Blocks.STONE.defaultBlockState(),3);
    }
    private static BlockHitResult hit(BlockPos root,Direction facing) {
        var wall=root.relative(facing.getOpposite());return new BlockHitResult(Vec3.atCenterOf(wall).add(Vec3.atLowerCornerOf(facing.getNormal()).scale(.5)),facing,wall,false);
    }
    private static void place(GameTestHelper h,BlockPos root,Direction facing,FakePlayer p) {
        var stack=new ItemStack(ModItems.COMMUNITY_BULLETIN_BOARD.get(),2);p.setItemInHand(InteractionHand.MAIN_HAND,stack);
        var result=p.gameMode.useItemOn(p,h.getLevel(),stack,InteractionHand.MAIN_HAND,hit(root,facing));
        h.assertTrue(result.consumesAction()&&stack.getCount()==1&&h.getLevel().getBlockState(root).is(board()),"Wall placement failed "+facing+" "+result+" cells="+board().placementPositions(root,facing,Phase.RESTORED).stream().map(pos->pos+"="+h.getLevel().getBlockState(pos)+" support="+h.getLevel().getBlockState(pos.relative(facing.getOpposite()))).toList());
    }
    private static void clearDrops(GameTestHelper h,BlockPos root) { h.getLevel().getEntitiesOfClass(ItemEntity.class,new AABB(root).inflate(8)).forEach(ItemEntity::discard); }
    private static int drops(GameTestHelper h,BlockPos root) { return h.getLevel().getEntitiesOfClass(ItemEntity.class,new AABB(root).inflate(8)).stream().filter(e->e.getItem().is(ModItems.COMMUNITY_BULLETIN_BOARD.get())).mapToInt(e->e.getItem().getCount()).sum(); }
    private static void clearWall(GameTestHelper h,BlockPos root,Direction facing) {
        for(int i=0;i<6;i++)h.getLevel().removeBlock(root.offset(CommunityBulletinBoardBlock.rotateOffset(CommunityBulletinBoardBlock.localOffset(i),facing)).relative(facing.getOpposite()),false);
    }
    private static void assertWhole(GameTestHelper h,BlockPos root,Direction facing,Phase phase) {
        int entities=0;
        for(int i=0;i<phase.cells();i++) {
            var pos=root.offset(CommunityBulletinBoardBlock.rotateOffset(CommunityBulletinBoardBlock.localOffset(i),facing));var state=h.getLevel().getBlockState(pos);
            h.assertTrue(state.is(board())&&state.getValue(CommunityBulletinBoardBlock.CELL)==i&&state.getValue(CommunityBulletinBoardBlock.PHASE)==phase,"Missing/wrong part "+i);
            h.assertTrue(root.equals(board().findMainPos(h.getLevel(),pos,state)),"Part resolves to another board");
            var box=state.getCollisionShape(h.getLevel(),pos).bounds();h.assertTrue(box.minX>=0&&box.minY>=0&&box.minZ>=0&&box.maxX<=1&&box.maxY<=1&&box.maxZ<=1,"Collision exceeds cell");
            if(h.getLevel().getBlockEntity(pos)!=null)entities++;
            h.assertTrue(state.getLightEmission(h.getLevel(),pos)==(phase==Phase.TASK&&(i==1||i==4)?10:0),"Incorrect marker light source");
        }
        h.assertTrue(entities==1&&h.getLevel().getBlockEntity(root) instanceof CommunityBulletinBoardBlockEntity,"Board has missing/duplicate root BE");
    }

    @GameTest(templateNamespace="stardewcraft_community_board",template="ring_utilities")
    public static void restorationInstallsOnlyOnAnUnoccupiedWall(GameTestHelper h) {
        var level = h.getLevel();
        var root = h.absolutePos(new BlockPos(8, 1, 8));
        var facing = Direction.SOUTH;
        wall(h, root, facing);
        var obstruction = root.east().above();
        var stone = Blocks.STONE.defaultBlockState();
        level.setBlockAndUpdate(obstruction, stone);
        h.assertTrue(!board().installRestored(level, root, facing)
                        && level.isEmptyBlock(root) && level.getBlockState(obstruction).equals(stone),
                "Restoration modified an occupied placement");
        level.removeBlock(obstruction, false);
        h.assertTrue(board().installRestored(level, root, facing), "Restoration could not install a complete board");
        h.assertTrue(board().installRestored(level, root, facing), "Repeated installation did not retain its original board");
        assertWhole(h, root, facing, Phase.RESTORED);
        h.succeed();
    }

    @GameTest(templateNamespace="stardewcraft_community_board",template="ring_utilities",timeoutTicks=100)
    public static void fourFacingsGrowAndShrinkWithoutGhostCells(GameTestHelper h) {
        var root=h.absolutePos(new BlockPos(8,1,8));
        for(Direction facing:Direction.Plane.HORIZONTAL) {
            wall(h,root,facing);var p=player(h,root,facing);place(h,root,facing,p);
            for(Phase phase:new Phase[]{Phase.RESTORED,Phase.RUINED,Phase.TASK,Phase.RESTORED}) {
                h.assertTrue(board().setPhase(h.getLevel(),root,phase),"Phase change refused in clear space");assertWhole(h,root,facing,phase);
                if(phase==Phase.RESTORED)for(int i=6;i<9;i++)h.assertTrue(h.getLevel().isEmptyBlock(root.offset(CommunityBulletinBoardBlock.rotateOffset(CommunityBulletinBoardBlock.localOffset(i),facing))),"Restored board still reserves title air");
            }
            h.getLevel().destroyBlock(root,true);clearWall(h,root,facing);
        }
        h.succeed();
    }

    @GameTest(templateNamespace="stardewcraft_community_board",template="ring_utilities",timeoutTicks=100)
    public static void obstructedWetAndUnsupportedPlacementAndGrowthAreAtomic(GameTestHelper h) {
        var level=h.getLevel();var root=h.absolutePos(new BlockPos(8,1,8));
        for(int scenario=0;scenario<3;scenario++) {
            wall(h,root,Direction.NORTH);var obstruction=root.east().above();var support=root.west().south();
            if(scenario<2)level.setBlock(obstruction,scenario==0?Blocks.STONE.defaultBlockState():Blocks.WATER.defaultBlockState(),3);else level.removeBlock(support,false);
            var p=player(h,root,Direction.NORTH);var stack=new ItemStack(ModItems.COMMUNITY_BULLETIN_BOARD.get(),2);p.setItemInHand(InteractionHand.MAIN_HAND,stack);
            p.gameMode.useItemOn(p,level,stack,InteractionHand.MAIN_HAND,hit(root,Direction.NORTH));
            h.assertTrue(stack.getCount()==2,"Rejected placement consumed item");
            for(var cell:board().placementPositions(root,Direction.NORTH,Phase.RUINED))h.assertTrue(!level.getBlockState(cell).is(board()),"Rejected placement left pieces");
            level.setBlock(obstruction,Blocks.AIR.defaultBlockState(),3);
        }
        wall(h,root,Direction.NORTH);place(h,root,Direction.NORTH,player(h,root,Direction.NORTH));
        var upper=root.above(2);level.setBlock(upper,Blocks.CHEST.defaultBlockState(),3);
        var chest=(net.minecraft.world.level.block.entity.ChestBlockEntity)level.getBlockEntity(upper);chest.setItem(0,new ItemStack(net.minecraft.world.item.Items.DIAMOND,3));
        h.assertTrue(!board().setPhase(level,root,Phase.TASK),"Progress expansion overwrote player container");
        h.assertTrue(level.getBlockEntity(upper)==chest&&chest.getItem(0).getCount()==3,"Rejected expansion damaged container");assertWhole(h,root,Direction.NORTH,Phase.RESTORED);
        level.removeBlock(upper,false);h.assertTrue(board().setPhase(level,root,Phase.TASK),"Expansion did not recover after space cleared");assertWhole(h,root,Direction.NORTH,Phase.TASK);h.succeed();
    }

    @GameTest(templateNamespace="stardewcraft_community_board",template="ring_utilities",timeoutTicks=100)
    public static void arbitraryPartMiningCreativeAndAdjacentCleanup(GameTestHelper h) {
        var level=h.getLevel();var root=h.absolutePos(new BlockPos(8,1,8));
        for(Direction facing:Direction.Plane.HORIZONTAL) {
            wall(h,root,facing);
            for(Phase phase:Phase.values())for(int index:new int[]{0,1,4,8}) {
                if(index>=phase.cells())continue;
                var p=player(h,root,facing);place(h,root,facing,p);h.assertTrue(board().setPhase(level,root,phase),"Could not prepare phase");clearDrops(h,root);p.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
                var cell=root.offset(CommunityBulletinBoardBlock.rotateOffset(CommunityBulletinBoardBlock.localOffset(index),facing));var state=level.getBlockState(cell);
                h.assertTrue(state.getDestroyProgress(p,level,cell)>0&&p.hasCorrectToolForDrops(state),"Bare-hand recovery blocked");
                h.assertTrue(p.gameMode.destroyBlock(cell),"Cannot mine part");
                for(var owned:board().placementPositions(root,facing,phase))h.assertTrue(!level.getBlockState(owned).is(board()),"Mining left orphan");
                h.assertTrue(drops(h,root)==1,"Mining did not return exactly one board");
            }
            clearWall(h,root,facing);
        }
        wall(h,root,Direction.NORTH);wall(h,root.east(3),Direction.NORTH);
        var p=player(h,root,Direction.NORTH);place(h,root,Direction.NORTH,p);place(h,root.east(3),Direction.NORTH,p);clearDrops(h,root);
        p.gameMode.changeGameModeForPlayer(GameType.CREATIVE);p.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);p.gameMode.destroyBlock(root.west().above());
        h.assertTrue(drops(h,root)==0,"Creative generated recovery item");assertWhole(h,root.east(3),Direction.NORTH,Phase.RESTORED);h.succeed();
    }

    @GameTest(templateNamespace="stardewcraft_community_board",template="ring_utilities",timeoutTicks=100)
    public static void waterAndLostWallAndExplosionHaveOneOwner(GameTestHelper h) {
        var level=h.getLevel();var root=h.absolutePos(new BlockPos(8,1,8));wall(h,root,Direction.NORTH);place(h,root,Direction.NORTH,player(h,root,Direction.NORTH));
        var source=root.north();level.setBlock(source.below(),Blocks.STONE.defaultBlockState(),3);
        for(Direction side:new Direction[]{Direction.NORTH,Direction.WEST,Direction.EAST})level.setBlock(source.relative(side),Blocks.STONE.defaultBlockState(),3);
        level.setBlock(source,Blocks.WATER.defaultBlockState(),3);level.scheduleTick(source,Fluids.WATER,1);
        h.runAfterDelay(25,()->{
            assertWhole(h,root,Direction.NORTH,Phase.RESTORED);
            for(var cell:board().placementPositions(root,Direction.NORTH,Phase.RESTORED))h.assertTrue(level.getFluidState(cell).isEmpty(),"Waterlogged board");
            level.setBlock(source,Blocks.AIR.defaultBlockState(),3);clearDrops(h,root);level.destroyBlock(root.east().above().south(),true);
            h.assertTrue(drops(h,root)==1,"Lost wall did not return one board");
            for(var cell:board().placementPositions(root,Direction.NORTH,Phase.RESTORED))h.assertTrue(!level.getBlockState(cell).is(board()),"Lost wall left orphan");
            wall(h,root,Direction.NORTH);place(h,root,Direction.NORTH,player(h,root,Direction.NORTH));board().setPhase(level,root,Phase.TASK);clearDrops(h,root);
            level.explode(null,root.getX()+.5,root.getY()+2.5,root.getZ()+.5,3,Level.ExplosionInteraction.TNT);
            for(var cell:board().placementPositions(root,Direction.NORTH,Phase.TASK))h.assertTrue(!level.getBlockState(cell).is(board()),"Explosion left orphan");
            h.assertTrue(drops(h,root)==1,"Explosion duplicated/lost board");h.succeed();
        });
    }

    @GameTest(templateNamespace="stardewcraft_community_board",template="ring_utilities",timeoutTicks=100)
    public static void sourceProgressKeepsAttachedNoteInsteadOfReplacingFurniture(GameTestHelper h) {
        var level=h.getLevel();var root=h.absolutePos(new BlockPos(8,1,8));wall(h,root,Direction.NORTH);place(h,root,Direction.NORTH,player(h,root,Direction.NORTH));
        var origin=root.subtract(com.stardew.craft.communitycenter.restore.CCAreaRegistry.getArea(5).noteOffset());
        var old=new LinkedHashMap<BlockPos,BlockState>();
        for(var area:com.stardew.craft.communitycenter.restore.CCAreaRegistry.ALL_AREAS.values())if(area.areaId()!=5)old.put(area.noteWorldPos(origin),level.getBlockState(area.noteWorldPos(origin)));
        UUID owner=UUID.randomUUID(),other=UUID.randomUUID();var data=com.stardew.craft.communitycenter.state.CommunityCenterSavedData.get(level);
        try {
            com.stardew.craft.communitycenter.JunimoNotePlacer.ensureJunimoNotes(level,owner,origin);assertWhole(h,root,Direction.NORTH,Phase.RUINED);
            int done=0;for(var bundle:com.stardew.craft.communitycenter.data.BundleDataManager.getAllBundles()) {
                data.markBundleAllSlotsComplete(owner,bundle.bundleId());if(++done==3)break;
            }
            h.assertTrue(CommunityBulletinBoardBlock.phaseForOwner(level,other)==Phase.RUINED,"Progress leaked between centers");
            var added=com.stardew.craft.communitycenter.JunimoNotePlacer.ensureJunimoNotes(level,owner,origin);assertWhole(h,root,Direction.NORTH,Phase.TASK);
            h.assertTrue(!added.contains(5),"Placed duplicate loose note on board");
            data.markAreaComplete(owner,5);com.stardew.craft.communitycenter.JunimoNotePlacer.ensureJunimoNotes(level,owner,origin);assertWhole(h,root,Direction.NORTH,Phase.RESTORED);
            h.assertTrue(level.isEmptyBlock(root.above(2)),"Completed board left title footprint");
            h.assertTrue(CommunityBulletinBoardBlock.owner(level,root)==null,"Ordinary world unexpectedly supplies a CC owner");
        } finally { old.forEach((pos,state)->level.setBlock(pos,state,3)); }
        h.succeed();
    }
}
