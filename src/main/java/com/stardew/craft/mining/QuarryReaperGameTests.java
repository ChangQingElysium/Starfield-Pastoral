package com.stardew.craft.mining;

import com.mojang.authlib.GameProfile;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.mine.DiggableMineSoilBlock;
import com.stardew.craft.communitycenter.state.CCStoryFlags;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.player.PlayerDataManager;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.block.mine.QuarryReaperBlock;
import com.stardew.craft.block.mine.QuarryReliefBlock;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.player.PlayerStardewData;
import java.util.HashSet;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import com.stardew.craft.port.PortBlockInteraction;

@GameTestHolder("stardewcraft_quarry_reaper")
@PrefixGameTestTemplate(false)
public final class QuarryReaperGameTests {
    @GameTest(templateNamespace="stardewcraft_quarry_reaper",template="ring_utilities")
    public static void claimSurvivesReloadAndDoesNotConsumeAnotherFarmersReward(GameTestHelper h) {
        var first = new FakePlayer(h.getLevel(),new GameProfile(UUID.randomUUID(),"QuarryOne"));
        var data = new PlayerStardewData(first.getUUID());
        var inv = first.getInventory();
        for (int i=0;i<36;i++) inv.setItem(i,new ItemStack(Items.STONE,64));
        h.assertTrue(QuarryReaper.claim(first,data)==QuarryReaper.Result.FULL && !data.hasMailFlag(QuarryReaper.CLAIM),
                "Full inventory consumed the reward");
        inv.setItem(0,ItemStack.EMPTY);
        h.assertTrue(QuarryReaper.claim(first,data)==QuarryReaper.Result.RECEIVED
                && inv.getItem(0).is(ModItems.GOLDEN_SCYTHE.get()),"First interaction did not deliver the scythe");
        inv.setItem(0,ItemStack.EMPTY);
        var restored = PlayerStardewData.fromNBT(data.toNBT(),first.getUUID());
        h.assertTrue(QuarryReaper.claim(first,restored)==QuarryReaper.Result.RETURN && inv.getItem(0).isEmpty(),
                "Reloading or putting the scythe away reset the reward");
        var second = new FakePlayer(h.getLevel(),new GameProfile(UUID.randomUUID(),"QuarryTwo"));
        h.assertTrue(QuarryReaper.claim(second,new PlayerStardewData(second.getUUID()))==QuarryReaper.Result.RECEIVED,
                "Second farmer could not claim independently");
        h.succeed();
    }

    @GameTest(templateNamespace="stardewcraft_quarry_reaper",template="ring_utilities")
    public static void assemblyFacesAndRemoval(GameTestHelper h) {
        var level=h.getLevel();
        var origin=h.absolutePos(new BlockPos(3,2,3));
        var block=ModBlocks.QUARRY_REAPER.get();
        for (Direction face:Direction.Plane.HORIZONTAL) {
            var parts=new HashSet<BlockPos>();
            for (int i=0;i<12;i++) {
                var pos=origin.offset(QuarryReaperBlock.offset(face,i));
                var state=block.defaultBlockState().setValue(QuarryReaperBlock.FACING,face).setValue(QuarryReaperBlock.SECTION,i);
                h.assertTrue(parts.add(pos),"Overlapping sections");
                level.setBlockAndUpdate(pos,state);
                var collision=state.getCollisionShape(level,pos);
                h.assertTrue(!collision.isEmpty() && collision==state.setValue(QuarryReaperBlock.CLAIMED,true).getCollisionShape(level,pos),
                        "Claim changed physical footprint");
            }
            level.removeBlock(origin.offset(QuarryReaperBlock.offset(face,3)),false);
            h.assertTrue(parts.stream().noneMatch(p->level.getBlockState(p).is(block)),"Orphaned statue section");
        }
        h.succeed();
    }

    @GameTest(templateNamespace="stardewcraft_quarry_reaper",template="ring_utilities")
    public static void warningHasASelectableUpperBoard(GameTestHelper h) {
        var level=h.getLevel();
        var base=h.absolutePos(new BlockPos(2,2,2));
        var block=ModBlocks.QUARRY_WARNING.get();
        for (Direction face:Direction.Plane.HORIZONTAL) {
            var main=block.defaultBlockState().setValue(MapDecorStaticBlock.FACING,face);
            var upper=main.setValue(MapDecorStaticBlock.PART,MapDecorStaticBlock.Part.EXTENSION);
            level.setBlockAndUpdate(base,main);
            level.setBlockAndUpdate(base.above(),upper);
            h.assertTrue(level.getBlockState(base.above()).is(block),"Sign lost its upper section");
            h.assertTrue(!main.getCollisionShape(level,base).isEmpty(),"Missing post collision");
            h.assertTrue(!upper.getShape(level,base.above()).isEmpty()
                    && !upper.getCollisionShape(level,base.above()).isEmpty(),"Missing board shape");
            level.removeBlock(base.above(),false);
            h.assertTrue(!level.getBlockState(base).is(block),"Orphaned post");
        }
        h.succeed();
    }

    @GameTest(templateNamespace="stardewcraft_quarry_reaper",template="ring_utilities")
    public static void removingReliefKeepsTheWallAndAdjacentAssembly(GameTestHelper h) {
        var level=h.getLevel();
        var origin=h.absolutePos(new BlockPos(4,2,4));
        var block=ModBlocks.MINE_QUARRY_RELIEF.get();
        for (Direction facing:Direction.Plane.HORIZONTAL) {
            Direction right=facing.getCounterClockWise();
            BlockPos[] cells=new BlockPos[10];
            for (int i=0;i<10;i++) {
                cells[i]=i<6 ? origin.relative(right,i%2).above(i/2) : origin.relative(right,2).above(i-6);
                var state=block.defaultBlockState().setValue(QuarryReliefBlock.FACING,facing).setValue(QuarryReliefBlock.SECTION,i);
                level.setBlockAndUpdate(cells[i],state);
                h.assertTrue(state.isCollisionShapeFullBlock(level,cells[i]),"Wall no longer solid");
            }
            level.removeBlock(cells[3],false);
            for (int i=0;i<10;i++) {
                if (i==3) continue;
                h.assertTrue(level.getBlockState(cells[i]).is(i<6 ? ModBlocks.MINE_QUARRY_WALL.get() : block),
                        "Web removal changed the wrong section");
            }
            level.removeBlock(cells[8],false);
            for (int i=6;i<10;i++) if (i!=8)
                h.assertTrue(level.getBlockState(cells[i]).is(ModBlocks.MINE_QUARRY_WALL.get()),"Orphaned strand");
        }
        h.succeed();
    }

    @GameTest(templateNamespace="stardewcraft_quarry_reaper",template="ring_utilities")
    public static void valleySoilUsesSourceFootprintAndFarmAccess(GameTestHelper h) {
        var level = h.getLevel().getServer().getLevel(ModDimensions.STARDEW_VALLEY);
        h.assertTrue(level != null, "Missing valley dimension");
        var pos = new BlockPos(136,70,-224);
        var old = level.getBlockState(pos);
        var above = level.getBlockState(pos.above());
        h.assertTrue(!old.hasBlockEntity() && !above.hasBlockEntity(), "Test would replace a block entity");
        var farmer = new FakePlayer(level,new GameProfile(UUID.randomUUID(),"QuarrySoil"));
        farmer.setPos(Vec3.atBottomCenterOf(pos.above()));
        var data = PlayerDataManager.getPlayerData(farmer);
        var soil = ModBlocks.MINE_QUARRY_LOOSE_SOIL.get().defaultBlockState();
        try {
            level.setBlockAndUpdate(pos,soil);
            level.setBlockAndUpdate(pos.above(),Blocks.AIR.defaultBlockState());
            h.assertTrue(!DiggableMineSoilBlock.canDig(level,pos,soil,farmer),"Closed bridge allowed digging");
            data.addMailFlag(CCStoryFlags.CC_CRAFTS_ROOM);
            h.assertTrue(DiggableMineSoilBlock.canDig(level,pos,soil,farmer),"Source soil rejected");
            h.assertTrue(!DiggableMineSoilBlock.canDig(level,pos.below(),soil,farmer)
                    && !DiggableMineSoilBlock.canDig(level,new BlockPos(153,70,-157),soil,farmer),
                    "Loose soil escaped source footprint");
            level.setBlockAndUpdate(pos.above(),Blocks.STONE.defaultBlockState());
            h.assertTrue(!DiggableMineSoilBlock.canDig(level,pos,soil,farmer),"Dug through obstruction");
            level.setBlockAndUpdate(pos.above(),Blocks.AIR.defaultBlockState());
            farmer.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(ModItems.HOE.get()));
            var hit = new BlockHitResult(Vec3.atBottomCenterOf(pos.above()),Direction.UP,pos,false);
            ModItems.HOE.get().useOn(new UseOnContext(farmer,InteractionHand.MAIN_HAND,hit));
            var dug = level.getBlockState(pos);
            h.assertTrue(dug == soil.setValue(DiggableMineSoilBlock.DUG,true)
                    && !DiggableMineSoilBlock.canDig(level,pos,dug,farmer),"Wrong tilled state or repeat dig");
            farmer.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(ModItems.PICKAXE.get()));
            var click = new PlayerInteractEvent.LeftClickBlock(farmer,pos,Direction.UP,PlayerInteractEvent.LeftClickBlock.Action.START);
            OrdinaryMineRuntime.protectArchitectureClick(click);
            h.assertTrue(click.isCanceled() && level.getBlockState(pos)==soil,"Pickaxe did not restore soil");
        } finally {
            data.removeMailFlag(CCStoryFlags.CC_CRAFTS_ROOM);
            level.setBlockAndUpdate(pos,old);
            level.setBlockAndUpdate(pos.above(),above);
        }
        h.succeed();
    }
    @GameTest(templateNamespace="stardewcraft_quarry_reaper",template="ring_utilities")
    public static void fixedRocksPersistUntilNextDay(GameTestHelper h) {
        var level = h.getLevel().getServer().getLevel(ModDimensions.STARDEW_VALLEY);
        var block = ModBlocks.MINE_ROCK_CLUMP_148.get();
        var old = new java.util.LinkedHashMap<BlockPos,net.minecraft.world.level.block.state.BlockState>();
        var floor = ModBlocks.MINE_QUARRY_FLOOR.get().defaultBlockState();
        for (var root : QuarryMine.ROCKS) {
            var cells = block.placementPositions(root,Direction.NORTH);
            h.assertTrue(cells.size()==8,"Unexpected C148 footprint "+cells);
            for (var p : BlockPos.betweenClosed(root.below(),root.offset(1,1,1))) {
                var pos=p.immutable();
                h.assertTrue(pos.getY()<root.getY() || cells.contains(pos),"C148 anchor offset "+cells);
                h.assertTrue(!level.getBlockState(pos).hasBlockEntity(),"Test site occupied");
                old.put(pos,level.getBlockState(pos));
            }
        }
        try {
            old.keySet().forEach(pos->level.setBlock(pos,pos.getY()==70 ? floor : Blocks.AIR.defaultBlockState(),2));
            var mine = new QuarryMine();
            mine.prepare(level,31);
            for (var root : QuarryMine.ROCKS) {
                double height=0;
                for (var pos : block.placementPositions(root,Direction.NORTH)) {
                    h.assertTrue(QuarryMine.fixedRock(level,pos),"Unbound C148 cell "+pos);
                    var shape=level.getBlockState(pos).getCollisionShape(level,pos);
                    if (!shape.isEmpty()) height=Math.max(height,pos.getY()-root.getY()+shape.max(Direction.Axis.Y));
                }
                h.assertTrue(height>1.25,"Normal jump clears fixed rock "+height);
            }
            var root = com.stardew.craft.port.PortJava.getFirst(QuarryMine.ROCKS);
            level.removeBlock(root.offset(1,1,1),false);
            var restored=QuarryMine.load(mine.save(new net.minecraft.nbt.CompoundTag()),level.registryAccess());
            restored.prepare(level,31);
            h.assertTrue(level.isEmptyBlock(root),"Same-day reload respawned a rock");
            restored.prepare(level,32);
            h.assertTrue(QuarryMine.fixedRock(level,root),"Next day did not restore C148");
            level.removeBlock(root,false);
            level.setBlockAndUpdate(root.east(),Blocks.GLASS.defaultBlockState());
            restored.prepare(level,33);
            h.assertTrue(level.isEmptyBlock(root) && level.getBlockState(root.east()).is(Blocks.GLASS),"Overwrote occupied cell");
        } finally {
            for (var root : QuarryMine.ROCKS) if (level.getBlockState(root).is(block)) level.removeBlock(root,false);
            old.forEach((pos,state)->level.setBlock(pos,state,2));
        }
        h.succeed();
    }
    @GameTest(templateNamespace="stardewcraft_quarry_reaper",template="ring_utilities")
    public static void valleyLaddersRespectBridgeAndReturnToLobby(GameTestHelper h) {
        var level=h.getLevel().getServer().getLevel(ModDimensions.STARDEW_VALLEY);
        var player=traveler(level,"QuarryTravel");
        var data=PlayerDataManager.getPlayerData(player);
        h.assertTrue(QuarryMine.get(level).installed(),"Fresh pregen did not install the cave");
        var head=level.getBlockState(QuarryMine.ENTRY.above());
        try {
            // A fake player has no view-distance ticket. Load the same chunks a walking client sees.
            for (int cx=7;cx<=12;cx++) for (int cz=-16;cz<=-8;cz++) level.getChunk(cx,cz);
            player.setPos(153.5,81,-122.5);
            h.assertTrue(!level.noCollision(player,player.getBoundingBox().move(0,-0.1,0)),"No support at mountain entrance");
            for (int z=-124;z>=-130;z--) walk(h,player,new BlockPos(153,Math.max(76,205+z),z));
            follow(h,player,new BlockPos(153,76,-130),QuarryReaper.RETURN);
            PortBlockInteraction.stateUseWithoutItem(level.getBlockState(QuarryMine.DOWN), level,player,
                    new BlockHitResult(Vec3.atCenterOf(QuarryMine.DOWN),Direction.UP,QuarryMine.DOWN,false));
            h.assertTrue(player.blockPosition().equals(QuarryReaper.RETURN),"Entered before bridge repair");
            data.addMailFlag(CCStoryFlags.CC_CRAFTS_ROOM);
            level.setBlock(QuarryMine.ENTRY.above(),Blocks.STONE.defaultBlockState(),2);
            PortBlockInteraction.stateUseWithoutItem(level.getBlockState(QuarryMine.DOWN), level,player,
                    new BlockHitResult(Vec3.atCenterOf(QuarryMine.DOWN),Direction.UP,QuarryMine.DOWN,false));
            h.assertTrue(!data.hasMailFlagForTomorrow(QuarryMine.VISITED),"Blocked arrival counted as visit");
            level.setBlock(QuarryMine.ENTRY.above(),Blocks.AIR.defaultBlockState(),2);
            PortBlockInteraction.stateUseWithoutItem(level.getBlockState(QuarryMine.DOWN), level,player,
                    new BlockHitResult(Vec3.atCenterOf(QuarryMine.DOWN),Direction.UP,QuarryMine.DOWN,false));
            h.assertTrue(player.blockPosition().equals(QuarryMine.ENTRY),"Did not descend to 77377, position "+player.position());
            h.assertTrue(data.hasMailFlagForTomorrow(QuarryMine.VISITED),"Missing tomorrow flag");
            h.assertTrue(QuarryMine.exit(level,QuarryMine.UP.above(3)),"Upper segment not interactive");
            verifyPopulation(h,player);
            int distance=follow(h,player,QuarryMine.ENTRY,QuarryReaper.ROOT.south(2));
            h.assertTrue(distance==204,"Unexpected route length "+distance);
            var statue=QuarryReaper.ROOT.south();
            PortBlockInteraction.stateUseWithoutItem(level.getBlockState(statue), level,player,
                    new BlockHitResult(Vec3.atCenterOf(statue),Direction.SOUTH,statue,false));
            h.assertTrue(data.hasMailFlag(QuarryReaper.CLAIM)
                    && player.getInventory().contains(new ItemStack(ModItems.GOLDEN_SCYTHE.get())),"Statue did not award golden scythe");
            follow(h,player,QuarryReaper.ROOT.south(2),QuarryMine.ENTRY);
            QuarryMine.leave(player);
            h.assertTrue(player.blockPosition().equals(QuarryReaper.RETURN),"Did not return to lobby");
            follow(h,player,QuarryReaper.RETURN,new BlockPos(153,76,-130));
            for (int z=-129;z<=-123;z++) walk(h,player,new BlockPos(153,Math.min(81,205+z),z));
            player.setPos(153.5,81,-144.5);
            QuarryInstallation.recoverLogin(player);
            h.assertTrue(player.blockPosition().equals(new BlockPos(153,81,-123)),"Old tunnel login was not rescued");
        } finally {
            data.removeMailFlag(CCStoryFlags.CC_CRAFTS_ROOM);
            data.removeMailFlagForTomorrow(QuarryMine.VISITED);
            data.removeMailFlag(QuarryReaper.CLAIM);
            level.setBlock(QuarryMine.ENTRY.above(),head,2);
        }
        h.succeed();
    }

    @GameTest(templateNamespace="stardewcraft_quarry_reaper",template="ring_utilities")
    public static void ordinaryQuarryRollAndPersistence(GameTestHelper h) {
        var rng=new net.minecraft.world.level.levelgen.LegacyRandomSource(1) {
            int calls;
            @Override public double nextDouble() { return calls++==0 ? .5 : .04399; }
        };
        h.assertTrue(MineFloorEncounter.choose(18,18,false,rng,true)==MineFloorEncounter.QUARRY && rng.calls==2,
                "Quarry must use the second roll after the normal encounter misses");
        h.assertTrue(MineFloorEncounter.choose(18,18,false,rng,true)!=MineFloorEncounter.QUARRY,"Infestation has priority");
        h.assertTrue(MineFloorEncounter.choose(19,19,true,rng,true)==MineFloorEncounter.QUARRY,"Garlic does not veto the quarry roll");
        for(int map:new int[]{1,5,40,41,55})
            h.assertTrue(MineFloorEncounter.choose(19,map,true,rng,true)!=MineFloorEncounter.QUARRY,"Forbidden map "+map);
        h.assertTrue(MineFloorEncounter.choose(121,19,true,rng,true)!=MineFloorEncounter.QUARRY
                && MineFloorEncounter.choose(19,19,true,rng,false)!=MineFloorEncounter.QUARRY,"Locked quarry roll");
        var data=new MineFloorData();
        data.setEncounter(MineFloorEncounter.QUARRY);
        var restored=MineFloorData.fromNBT(data.toNBT());
        h.assertTrue(restored.quarry() && !restored.isMonsterArea() && !restored.usesColdHoeDirt(59),
                "Quarry lost on reload or became a combat gate");
        h.succeed();
    }

    private static void verifyPopulation(GameTestHelper h,FakePlayer player) {
        var level=player.serverLevel();
        var mine=QuarryMine.get(level);
        var tag=mine.save(new net.minecraft.nbt.CompoundTag());
        var nodes=tag.getList("nodes",net.minecraft.nbt.Tag.TAG_COMPOUND);
        h.assertTrue(!nodes.isEmpty(),"No quarry stones");
        BlockPos paved=null;
        for (var value:nodes) {
            var cell=(net.minecraft.nbt.CompoundTag)value;
            var pos=BlockPos.of(cell.getLong("pos"));
            h.assertTrue(QuarryMineGround.stoneTile(pos.below()) && !pos.equals(QuarryMine.ENTRY)
                    && MineStoneMining.floor(level,pos)==77377,"Invalid node location "+pos);
            if (QuarryMine.mineRock(level,pos)) {
                h.assertTrue(!QuarryMine.node(level,pos),"Clump treated as a small stone");
                continue;
            }
            if (cell.getCompound("surface").getString("Name").endsWith("mine_masonry")) paved=pos;
        }
        h.assertTrue(paved!=null,"No nodes over the stone paving");
        h.assertTrue(QuarryMine.canMine(player,paved) && !QuarryMine.canMine(player,paved.below()),
                "Mining permission must stop at the generated node");
        QuarryMine.restoreSurface(level,paved);
        h.assertTrue(QuarryMine.node(level,paved),"A stale floor tick forgot the new node");
        level.removeBlock(paved,false);
        QuarryMine.restoreSurface(level,paved);
        h.assertTrue(level.getBlockState(paved).is(ModBlocks.MINE_MASONRY.get()),"Lost paving under node");
        mine.ensurePopulation(level);
        h.assertTrue(level.getBlockState(paved).is(ModBlocks.MINE_MASONRY.get()),"Same-day node respawn");
        var rng=net.minecraft.util.RandomSource.create(119);
        h.assertTrue(QuarryPopulation.reinforce(level,java.util.List.of(player),rng),"No reachable reinforcement");
        var skulls=level.getEntitiesOfClass(com.stardew.craft.entity.monster.HauntedSkullEntity.class,
                player.getBoundingBox().inflate(30),e->e.getTags().contains("sd_focused_on_farmers")
                        && e.distanceToSqr(player)>100);
        h.assertTrue(!skulls.isEmpty(),"Missing pursuing skull");
        // The geometry test measures the original unobstructed route. Remove only the
        // generated nodes through the same saved ownership table used on day change.
        var restored=QuarryMine.load(mine.save(new net.minecraft.nbt.CompoundTag()),level.registryAccess());
        restored.prepare(level,tag.getInt("day")+1);
        for (var value:nodes) {
            var pos=BlockPos.of(((net.minecraft.nbt.CompoundTag)value).getLong("pos"));
            h.assertTrue(!(level.getBlockState(pos).getBlock() instanceof com.stardew.craft.block.mine.MineStoneBlock)
                    && !(level.getBlockState(pos).getBlock() instanceof com.stardew.craft.block.mine.MineRockClumpBlock),
                    "Stale node after reload and day change "+pos);
        }
    }

    @GameTest(templateNamespace="stardewcraft_quarry_reaper",template="ring_utilities")
    public static void quarryOreBandsAndRewards(GameTestHelper h) {
        var rng=net.minecraft.util.RandomSource.create(77377);
        var tile=new BlockPos(50,0,30);
        h.assertTrue(QuarryStones.select(tile,new BlockPos[]{tile.west(4),tile},true,0,rng)==null,
                "First outer halo must remain empty");
        var found=new java.util.HashSet<String>();
        for (int i=0;i<2000;i++) {
            for (int band=0;band<3;band++) {
                var node=QuarryStones.select(band==2?tile.east():tile,
                        band==0?new BlockPos[]{tile}:new BlockPos[0],true,0,rng);
                if (node==null) continue;
                var id=node.source();
                boolean ore=id.equals("751") || id.equals("290");
                h.assertTrue(node.health()==(ore?3:5) && switch(band) {
                    case 0 -> java.util.Set.of("32","38","751").contains(id);
                    case 1 -> java.util.Set.of("34","36","290").contains(id);
                    default -> java.util.Set.of("668","670","BasicCoalNode0","BasicCoalNode1").contains(id);
                },"Incorrect quarry node "+node);
                MineStoneMining.stateForSource(id,node.health()).orElseThrow();
                found.add(id);
            }
        }
        h.assertTrue(found.size()==10,"Missing node variants "+found);
        var context=new MineStoneMining.Context("32",77377,0,0,0,false,false,false,false,false,false,0,0,false);
        boolean iron=false;
        for (int i=0;i<1500;i++) for (var drop:MineStoneMining.roll(context,rng).drops()) {
            h.assertTrue(!drop.is(ModItems.IRIDIUM_ORE.get()),"Quarry treated as deep skull cavern");
            iron|=drop.is(ModItems.IRON_ORE.get());
        }
        h.assertTrue(iron,"Missing quarry iron bonus");
        h.succeed();
    }

    // Find the route using the installed collision shapes, without the source map's walk mask.
    private static int follow(GameTestHelper h, FakePlayer player, BlockPos start, BlockPos end) {
        var level=player.serverLevel();
        var prev=new java.util.HashMap<BlockPos,BlockPos>();
        var queue=new java.util.ArrayDeque<BlockPos>();
        prev.put(start,start);
        queue.add(start);
        while (!queue.isEmpty() && !prev.containsKey(end)) {
            var here=queue.remove();
            for (var face:Direction.Plane.HORIZONTAL) {
                var next=here.relative(face);
                if (prev.containsKey(next) || next.distManhattan(start)>180) continue;
                var below=next.below();
                if (!level.getBlockState(below).isFaceSturdy(level,below,Direction.UP)) continue;
                var shape=level.getBlockState(next).getCollisionShape(level,next);
                double rise=shape.isEmpty()?0:shape.max(Direction.Axis.Y);
                if (rise>0.5) continue;
                var feet=Vec3.atBottomCenterOf(next).add(0,rise,0);
                if (!level.noCollision(player,player.getBoundingBox().move(feet.subtract(player.position())))) continue;
                prev.put(next,here);
                queue.add(next);
            }
        }
        h.assertTrue(prev.containsKey(end),"No physical route from "+start+" to "+end+", reached "+prev.size());
        var route=new java.util.ArrayDeque<BlockPos>();
        for (var pos=end;!pos.equals(start);pos=prev.get(pos)) route.addFirst(pos);
        for (var pos:route) walk(h,player,pos);
        return route.size();
    }

    private static void walk(GameTestHelper h, FakePlayer player, BlockPos pos) {
        var target=Vec3.atBottomCenterOf(pos);
        for (int i=0;i<6;i++) {
            var delta=target.subtract(player.position());
            double scale=Math.min(1,0.2/Math.max(0.001,delta.horizontalDistance()));
            player.move(net.minecraft.world.entity.MoverType.SELF,new Vec3(delta.x*scale,-0.5,delta.z*scale));
            var box=player.getBoundingBox();
            var clearance=new net.minecraft.world.phys.AABB(box.minX,box.minY+0.001,box.minZ,
                    box.maxX,box.minY+3.999,box.maxZ);
            h.assertTrue(!player.level().getBlockCollisions(player,clearance).iterator().hasNext(),"Less than four blocks clear at "+player.position());
        }
        h.assertTrue(player.position().subtract(target).horizontalDistance()<0.02
                && Math.abs(player.getY()-pos.getY())<=0.51,"Blocked approaching "+pos+" at "+player.position());
    }

    @GameTest(templateNamespace="stardewcraft_quarry_reaper",template="ring_utilities")
    public static void conflictingEditsKeepWholeRouteIntact(GameTestHelper h) {
        var level=h.getLevel();
        var first=h.absolutePos(new BlockPos(2,2,2));
        var second=first.east();
        var stone=Blocks.STONE.defaultBlockState();
        var air=Blocks.AIR.defaultBlockState();
        level.setBlockAndUpdate(first,stone);
        level.setBlockAndUpdate(second,Blocks.CHEST.defaultBlockState());
        var chest=level.getBlockEntity(second);
        var route=new QuarryInstallation.Cell(first,stone,air,false);
        h.assertTrue(!QuarryInstallation.apply(level,java.util.List.of(route,new QuarryInstallation.Cell(second,stone,air,false)))
                && level.getBlockState(first)==stone && level.getBlockEntity(second)==chest,"Partial carve or lost container");
        h.assertTrue(QuarryInstallation.apply(level,java.util.List.of(route,new QuarryInstallation.Cell(second,stone,air,true)))
                && level.isEmptyBlock(first) && level.getBlockEntity(second)==chest,"Edited retired room was not preserved");
        h.succeed();
    }

    private static FakePlayer traveler(net.minecraft.server.level.ServerLevel level,String name) {
        // MinecraftForge's fake connection deliberately ignores teleport packets.
        return new FakePlayer(level,new GameProfile(UUID.randomUUID(),name)) {
            @Override public void teleportTo(net.minecraft.server.level.ServerLevel target, double x, double y,
                                             double z, float yaw, float pitch) {
                setServerLevel(target);
                setPos(x,y,z);
                setYRot(yaw);
                setXRot(pitch);
            }
        };
    }

    @GameTest(templateNamespace="stardewcraft_quarry_reaper",template="ring_utilities")
    public static void emptyHandedStatueReturnsToActualPaving(GameTestHelper h) {
        var level=h.getLevel().getServer().getLevel(ModDimensions.STARDEW_VALLEY);
        var player=traveler(level,"QuarryReturn");
        var data=PlayerDataManager.getPlayerData(player);
        data.addMailFlag(CCStoryFlags.CC_CRAFTS_ROOM);
        data.addMailFlag(QuarryReaper.CLAIM);
        var front=QuarryReaper.ROOT.south().east();
        level.getChunkAt(front);
        player.setPos(Vec3.atBottomCenterOf(front.south()));
        PortBlockInteraction.stateUseWithoutItem(level.getBlockState(front), level,player,
                new BlockHitResult(Vec3.atCenterOf(front),Direction.SOUTH,front,false));
        // No connected clients normally freezes valley simulation, including the eight-tick warp.
        String key="stardewcraft.npcHeadlessScheduleTest";
        String prior=System.setProperty(key,"true");
        h.runAfterDelay(14,()->{
            if (prior==null) System.clearProperty(key); else System.setProperty(key,prior);
            h.assertTrue(player.blockPosition().equals(QuarryReaper.RETURN)
                    && Math.abs(player.getY()-76.0625)<0.001,"Magic return missed lobby paving "+player.position());
            h.assertTrue(player.getInventory().isEmpty(),"Return gave another scythe");
            data.removeMailFlag(CCStoryFlags.CC_CRAFTS_ROOM);
            data.removeMailFlag(QuarryReaper.CLAIM);
            h.succeed();
        });
    }

    @GameTest(templateNamespace="stardewcraft_quarry_reaper",template="ring_utilities")
    public static void quarryMonsterBands(GameTestHelper h) {
        var level=h.getLevel().getServer().getLevel(ModDimensions.STARDEW_VALLEY);
        var rng=net.minecraft.util.RandomSource.create(77377);
        var copper=(com.stardew.craft.entity.monster.GreenSlimeEntity)QuarryPopulation.create(level,30,60,true,rng);
        var iron=(com.stardew.craft.entity.monster.GreenSlimeEntity)QuarryPopulation.create(level,30,60,false,rng);
        int red=copper.color()>>16;
        h.assertTrue(red>=120 && red<200 && (copper.color()&65535)==(red/2*256+red/4),"Copper slime tint");
        h.assertTrue(iron.color()==(iron.color()&255)*0x010101 && !iron.getTags().contains("sd_tier_skull"),"Iron slime got cavern stats");
        var hunter=QuarryPopulation.create(level,70,51,false,rng);
        h.assertTrue(hunter instanceof com.stardew.craft.entity.monster.HauntedSkullEntity
                && hunter.getTags().contains("sd_focused_on_farmers"),"Middle band must pursue");
        var west=QuarryPopulation.create(level,69,50,false,rng);
        h.assertTrue(west instanceof com.stardew.craft.entity.monster.HauntedSkullEntity
                && !west.getTags().contains("sd_focused_on_farmers"),"West skull must wait");
        var east=QuarryPopulation.create(level,70,50,false,rng);
        h.assertTrue(east instanceof com.stardew.craft.entity.monster.MineSkeletonEntity
                && east.monsterState().stats().isDangerous(),"Eastern skeleton must be dangerous");
        h.succeed();
    }
}
