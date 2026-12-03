package com.stardew.craft.gametest;

import com.mojang.authlib.GameProfile;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.communitycenter.block.CommunityFireplaceBlock;
import com.stardew.craft.communitycenter.block.CommunityFireplaceBlockEntity;
import com.stardew.craft.item.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import java.util.UUID;

@GameTestHolder("stardewcraft_community_fireplace")
@PrefixGameTestTemplate(false)
public final class CommunityFireplaceGameTests {
    private CommunityFireplaceGameTests() {}
    private static CommunityFireplaceBlock block() { return (CommunityFireplaceBlock) ModBlocks.COMMUNITY_FIREPLACE.get(); }
    private static BlockHitResult top(BlockPos pos) { return new BlockHitResult(Vec3.atCenterOf(pos).add(0,.5,0), Direction.UP, pos, false); }
    private static FakePlayer player(GameTestHelper h, BlockPos pos, Direction facing) {
        var p = FakePlayerFactory.get(h.getLevel(), new GameProfile(UUID.randomUUID(), "Fireplace test"));
        p.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);p.setShiftKeyDown(false);
        p.setPos(Vec3.atCenterOf(pos.north(6)));p.setYRot(facing.getOpposite().toYRot());
        return p;
    }
    private static void floor(GameTestHelper h, BlockPos pos) {
        for (BlockPos p : BlockPos.betweenClosed(pos.offset(-5,-1,-5),pos.offset(7,-1,7))) h.getLevel().setBlock(p,Blocks.STONE.defaultBlockState(),3);
    }
    private static void place(GameTestHelper h, FakePlayer player, BlockPos pos) {
        var stack = new ItemStack(ModItems.COMMUNITY_FIREPLACE.get(),2);player.setItemInHand(InteractionHand.MAIN_HAND,stack);
        var result = player.gameMode.useItemOn(player,h.getLevel(),stack,InteractionHand.MAIN_HAND,top(pos.below()));
        var context = new net.minecraft.world.item.context.BlockPlaceContext(player,InteractionHand.MAIN_HAND,stack,top(pos.below()));
        StringBuilder detail = new StringBuilder("Real fireplace placement failed: ").append(result).append(" count=").append(stack.getCount()).append(" root=").append(h.getLevel().getBlockState(pos)).append(" candidate=").append(block().getStateForPlacement(context));
        if (!result.consumesAction() || stack.getCount()!=1) for (var cell:block().placementPositions(pos,player.getDirection().getOpposite())) {
            var state=h.getLevel().getBlockState(cell);
            if (!state.isAir()) detail.append(" occupied ").append(cell.subtract(pos)).append('=').append(state);
        }
        h.assertTrue(result.consumesAction() && stack.getCount()==1,detail.toString());
    }
    private static void clearDrops(GameTestHelper h,BlockPos pos) { for(var e:h.getLevel().getEntitiesOfClass(ItemEntity.class,new AABB(pos).inflate(8))) e.discard(); }
    private static int drops(GameTestHelper h,BlockPos pos) { return h.getLevel().getEntitiesOfClass(ItemEntity.class,new AABB(pos).inflate(8)).stream().filter(e->e.getItem().is(ModItems.COMMUNITY_FIREPLACE.get())).mapToInt(e->e.getItem().getCount()).sum(); }

    private static final class OwnedPlaque extends com.stardew.craft.communitycenter.block.StarPlaqueBlockEntity {
        private final UUID owner;
        OwnedPlaque(BlockPos pos, UUID owner) { super(pos, ModBlocks.STAR_PLAQUE.get().defaultBlockState()); this.owner=owner; }
        @Override protected UUID progressOwner(net.minecraft.server.level.ServerLevel level) { return owner; }
    }

    @GameTest(templateNamespace="stardewcraft_community_fireplace",template="ring_utilities",timeoutTicks=100)
    public static void allocatedCenterCoordinatesResolveTheirOwnProgress(GameTestHelper h) {
        var level=h.getLevel();
        var original=com.stardew.craft.interior.PlayerInteriorAllocator.get(level);
        var storage=level.getServer().overworld().getDataStorage();
        var tag=new net.minecraft.nbt.CompoundTag();var entries=new net.minecraft.nbt.ListTag();
        UUID[] owners={UUID.randomUUID(),UUID.randomUUID(),UUID.randomUUID()};
        for(int i=0;i<owners.length;i++) {
            var entry=new net.minecraft.nbt.CompoundTag();entry.putUUID("uuid",owners[i]);entry.putInt("index",i);
            entry.putBoolean("ccPlaced",i<2);entries.add(entry);
        }
        tag.put("players",entries);tag.putInt("nextIndex",3);
        var fixture=com.stardew.craft.interior.PlayerInteriorAllocator.load(tag,level.registryAccess());
        var data=com.stardew.craft.communitycenter.state.CommunityCenterSavedData.get(level);
        for(int i=0;i<5;i++)data.markAreaComplete(owners[0],i);
        for(int i=0;i<2;i++)data.markAreaComplete(owners[1],i);
        data.markAreaComplete(owners[2],0);
        // Synchronous fixture only: restore the original allocator before yielding to any server tick.
        // No CC structures or blocks are placed, and no formal/player save is accessed.
        storage.set("stardew_player_interior_alloc",fixture);
        try {
            for(int i=0;i<3;i++) {
                var pos=fixture.getCCOrigin(owners[i]).offset(4,1,4);
                var be=new CommunityFireplaceBlockEntity(pos,block().defaultBlockState());
                for(int t=0;t<100;t++)com.stardew.craft.communitycenter.block.StarPlaqueBlockEntity.serverTick(level,pos,be.getBlockState(),be);
                h.assertTrue(be.getNumberOfStars()==(i==0?5:i==1?2:0),"Allocated center read another owner's progress or an unbuilt room");
            }
            var base=fixture.getCCOrigin(owners[0]);
            for(BlockPos outside:new BlockPos[]{base.west(),base.above(8),base.south(69)})
                h.assertTrue(fixture.findCCOwner(outside)==null,"Center ownership leaked outside its room bounds");
        } finally { storage.set("stardew_player_interior_alloc",original); }
        h.succeed();
    }

    @GameTest(templateNamespace="stardewcraft_community_fireplace",template="ring_utilities",timeoutTicks=100)
    public static void flowingWaterPreservesAllTwentyCells(GameTestHelper h) {
        var level=h.getLevel();var pos=h.absolutePos(new BlockPos(8,1,8));floor(h,pos);
        place(h,player(h,pos,Direction.NORTH),pos);
        var lower=pos.west();var upper=pos.offset(3,4,-1);
        for(BlockPos source:new BlockPos[]{lower,upper}) {
            level.setBlock(source.below(),Blocks.STONE.defaultBlockState(),3);
            for(Direction side:Direction.Plane.HORIZONTAL) {
                var neighbor=source.relative(side);
                if(!level.getBlockState(neighbor).is(block()))level.setBlock(neighbor,Blocks.STONE.defaultBlockState(),3);
            }
            level.setBlock(source,Blocks.WATER.defaultBlockState(),3);
            level.scheduleTick(source,net.minecraft.world.level.material.Fluids.WATER,1);
        }
        h.runAfterDelay(25,()->{
            for(var cell:block().placementPositions(pos,Direction.NORTH)) {
                var state=level.getBlockState(cell);
                h.assertTrue(state.is(block())&&state.getFluidState().isEmpty(),"Flowing water removed or waterlogged a fireplace part");
            }
            h.assertTrue(level.getBlockEntity(pos) instanceof CommunityFireplaceBlockEntity,"Water removed the shared plaque entity");
            h.succeed();
        });
    }

    @GameTest(templateNamespace="stardewcraft_community_fireplace",template="ring_utilities",timeoutTicks=100)
    public static void creativeRemovalAndExplosionLeaveNoOrphansOrDuplicates(GameTestHelper h) {
        var level=h.getLevel();var pos=h.absolutePos(new BlockPos(8,1,8));floor(h,pos);
        for(Direction facing:Direction.Plane.HORIZONTAL)for(int index:new int[]{0,3,8,19}) {
            var player=player(h,pos,facing);place(h,player,pos);clearDrops(h,pos);
            player.gameMode.changeGameModeForPlayer(GameType.CREATIVE);player.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
            var cell=pos.offset(CommunityFireplaceBlock.rotateOffset(CommunityFireplaceBlock.localOffset(index),facing));
            h.assertTrue(player.gameMode.destroyBlock(cell),"Creative could not remove fireplace part");
            for(var owned:block().placementPositions(pos,facing))h.assertTrue(!level.getBlockState(owned).is(block()),"Creative removal left an orphan");
            h.assertTrue(drops(h,pos)==0,"Creative removal generated an item");
        }
        var player=player(h,pos,Direction.NORTH);place(h,player,pos);clearDrops(h,pos);
        level.explode(null,pos.getX()+3.5,pos.getY()+4.5,pos.getZ()-.2,3,net.minecraft.world.level.Level.ExplosionInteraction.TNT);
        for(var owned:block().placementPositions(pos,Direction.NORTH))h.assertTrue(!level.getBlockState(owned).is(block()),"Explosion left an orphan fireplace part");
        h.assertTrue(drops(h,pos)==1,"Explosion of the chimney duplicated or lost the packed fireplace");
        h.succeed();
    }

    @GameTest(templateNamespace="stardewcraft_community_fireplace",template="ring_utilities",timeoutTicks=100)
    public static void starCarriersOnlySuppressTheirOwnCenter(GameTestHelper h) {
        var level=h.getLevel();var pos=h.absolutePos(new BlockPos(8,1,8));
        UUID ownerA=UUID.randomUUID(),ownerB=UUID.randomUUID();
        var a=new OwnedPlaque(pos,ownerA);var b=new OwnedPlaque(pos.east(),ownerB);a.setLevel(level);b.setLevel(level);
        var data=com.stardew.craft.communitycenter.state.CommunityCenterSavedData.get(level);
        data.markAreaComplete(ownerA,0);data.markAreaComplete(ownerA,1);
        data.markAreaComplete(ownerB,2);data.markAreaComplete(ownerB,3);data.markAreaComplete(ownerB,4);
        com.stardew.craft.communitycenter.block.StarPlaqueBlockEntity.suppressSyncUntil(level,ownerA,level.getGameTime()+600);
        try {
            for(int i=0;i<100;i++) {
                com.stardew.craft.communitycenter.block.StarPlaqueBlockEntity.serverTick(level,pos,a.getBlockState(),a);
                com.stardew.craft.communitycenter.block.StarPlaqueBlockEntity.serverTick(level,pos.east(),b.getBlockState(),b);
            }
            h.assertTrue(a.getNumberOfStars()==0&&b.getNumberOfStars()==3,"One player's star carrier stalled another center");
            com.stardew.craft.communitycenter.block.StarPlaqueBlockEntity.clearSyncSuppression(level,ownerA);
            for(int i=0;i<100;i++)com.stardew.craft.communitycenter.block.StarPlaqueBlockEntity.serverTick(level,pos,a.getBlockState(),a);
            h.assertTrue(a.getNumberOfStars()==2,"Completed carrier did not resume its own center");
            var ordinary=new CommunityFireplaceBlockEntity(pos,block().defaultBlockState());ordinary.setLevel(level);ordinary.setNumberOfStars(6);
            for(int i=0;i<100;i++)com.stardew.craft.communitycenter.block.StarPlaqueBlockEntity.serverTick(level,pos,ordinary.getBlockState(),ordinary);
            h.assertTrue(ordinary.getNumberOfStars()==0,"Furniture outside a CC retained unrelated completion stars");
        } finally { com.stardew.craft.communitycenter.block.StarPlaqueBlockEntity.clearSyncSuppression(level,ownerA); }
        h.succeed();
    }

    @GameTest(templateNamespace="stardewcraft_community_fireplace",template="ring_utilities",timeoutTicks=100)
    public static void fourFacingsWholePlacementInteractionAndSavedPlaque(GameTestHelper h) {
        var level=h.getLevel();var pos=h.absolutePos(new BlockPos(8,1,8));floor(h,pos);
        for(Direction facing:Direction.Plane.HORIZONTAL) {
            var player=player(h,pos,facing);place(h,player,pos);
            int entities=0;
            for(int i=0;i<20;i++) {
                var cell=pos.offset(CommunityFireplaceBlock.rotateOffset(CommunityFireplaceBlock.localOffset(i),facing));var state=level.getBlockState(cell);
                h.assertTrue(state.is(block()) && state.getValue(CommunityFireplaceBlock.CELL)==i && state.getValue(CommunityFireplaceBlock.FACING)==facing,"Missing or wrongly oriented part "+i);
                h.assertTrue(pos.equals(block().findMainPos(level,cell,state)),"Part belongs to wrong root");
                var box=state.getCollisionShape(level,cell).bounds();h.assertTrue(box.minX>=0&&box.minY>=0&&box.minZ>=0&&box.maxX<=1&&box.maxY<=1&&box.maxZ<=1,"Collision leaks outside its occupied cell");
                if(level.getBlockEntity(cell)!=null)entities++;
            }
            h.assertTrue(entities==1,"Extensions created extra block entities");
            var hit=pos.offset(CommunityFireplaceBlock.rotateOffset(CommunityFireplaceBlock.localOffset(19),facing));
            player.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
            h.assertTrue(player.gameMode.useItemOn(player,level,ItemStack.EMPTY,InteractionHand.MAIN_HAND,top(hit)).consumesAction(),"Upper plaque did not forward interaction");
            for(var cell:block().placementPositions(pos,facing)) {
                var state=level.getBlockState(cell);int index=state.getValue(CommunityFireplaceBlock.CELL);
                h.assertTrue(state.getValue(CommunityFireplaceBlock.LIT),"Fire state not propagated");
                h.assertTrue(state.getLightEmission(level,cell)==(index==1||index==2?15:0),"Light emitted from the chimney instead of the firebox");
            }
            var be=(CommunityFireplaceBlockEntity)level.getBlockEntity(pos);be.setNumberOfStars(4);
            try {
                var callback=com.stardew.craft.communitycenter.junimo.StarPlacementAnimator.class.getDeclaredMethod("placeStar",net.minecraft.server.level.ServerLevel.class,BlockPos.class,int.class,UUID.class);
                callback.setAccessible(true);callback.invoke(null,level,hit,0,UUID.randomUUID());
            } catch(ReflectiveOperationException failure) { throw new AssertionError("Star carrier callback failed",failure); }
            h.assertTrue(be.getNumberOfStars()==5,"Carrier could not resolve upper chimney part to its integral plaque");
            var saved=be.saveWithFullMetadata(level.registryAccess());var restored=new CommunityFireplaceBlockEntity(pos,level.getBlockState(pos));restored.loadWithComponents(saved,level.registryAccess());
            h.assertTrue(restored.getNumberOfStars()==5&&restored.getUpdateTag(level.registryAccess()).getInt("Stars")==5,"Plaque lost saved/synchronized progress");
            player.gameMode.useItemOn(player,level,ItemStack.EMPTY,InteractionHand.MAIN_HAND,top(hit));
            h.assertTrue(!level.getBlockState(pos).getValue(CommunityFireplaceBlock.LIT),"Fire could not be extinguished");
            level.destroyBlock(pos,true);
        }
        h.succeed();
    }

    @GameTest(templateNamespace="stardewcraft_community_fireplace",template="ring_utilities",timeoutTicks=100)
    public static void rejectsUpperObstructionWaterAndMissingFoundation(GameTestHelper h) {
        var level=h.getLevel();var pos=h.absolutePos(new BlockPos(8,1,8));
        for(Direction facing:Direction.Plane.HORIZONTAL)for(int scenario=0;scenario<3;scenario++) {
            floor(h,pos);var topCell=pos.offset(CommunityFireplaceBlock.rotateOffset(new BlockPos(3,4,0),facing));var floorCell=pos.offset(CommunityFireplaceBlock.rotateOffset(new BlockPos(3,-1,0),facing));
            if(scenario<2)level.setBlock(topCell,scenario==0?Blocks.STONE.defaultBlockState():Blocks.WATER.defaultBlockState(),3);else level.setBlock(floorCell,Blocks.AIR.defaultBlockState(),3);
            var before=level.getBlockState(topCell);var player=player(h,pos,facing);var stack=new ItemStack(ModItems.COMMUNITY_FIREPLACE.get(),2);player.setItemInHand(InteractionHand.MAIN_HAND,stack);
            player.gameMode.useItemOn(player,level,stack,InteractionHand.MAIN_HAND,top(pos.below()));
            h.assertTrue(stack.getCount()==2&&level.getBlockState(topCell)==before,"Rejected placement changed inventory or obstruction");
            for(var cell:block().placementPositions(pos,facing))h.assertTrue(!level.getBlockState(cell).is(block()),"Rejected placement left partial fireplace");
            level.setBlock(topCell,Blocks.AIR.defaultBlockState(),3);
        }
        h.succeed();
    }

    @GameTest(templateNamespace="stardewcraft_community_fireplace",template="ring_utilities",timeoutTicks=100)
    public static void arbitraryPartRemovalDropsOnceAndProtectsNeighbor(GameTestHelper h) {
        var level=h.getLevel();var pos=h.absolutePos(new BlockPos(8,1,8));floor(h,pos);
        for(Direction facing:Direction.Plane.HORIZONTAL)for(int index:new int[]{0,3,8,19}) {
            var player=player(h,pos,facing);place(h,player,pos);clearDrops(h,pos);player.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
            var cell=pos.offset(CommunityFireplaceBlock.rotateOffset(CommunityFireplaceBlock.localOffset(index),facing));
            h.assertTrue(player.gameMode.destroyBlock(cell),"Survival could not break part "+index);
            for(var owned:block().placementPositions(pos,facing))h.assertTrue(!level.getBlockState(owned).is(block()),"Orphan part after breaking "+index);
            h.assertTrue(drops(h,pos)==1,"Breaking part dropped more or less than one fireplace: "+index);
        }
        var player=player(h,pos,Direction.NORTH);place(h,player,pos);var neighbor=pos.east(4);place(h,player,neighbor);clearDrops(h,pos);
        level.destroyBlock(pos.east(3).below(),true);
        for(var owned:block().placementPositions(pos,Direction.NORTH))h.assertTrue(!level.getBlockState(owned).is(block()),"Unsupported fireplace did not come down");
        for(var owned:block().placementPositions(neighbor,Direction.NORTH))h.assertTrue(level.getBlockState(owned).is(block()),"Cleanup removed adjacent fireplace");
        h.assertTrue(drops(h,pos)==1,"Foundation removal duplicated or lost fireplace");h.succeed();
    }
}
