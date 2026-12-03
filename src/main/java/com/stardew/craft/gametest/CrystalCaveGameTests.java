package com.stardew.craft.gametest;

import com.mojang.authlib.GameProfile;
import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.blockentity.CrystalCaveBlockEntity;
import com.stardew.craft.blockentity.MusicCrystalBlockEntity;
import com.stardew.craft.gingerisland.CrystalCavePuzzle;
import com.stardew.craft.gingerisland.CrystalCaveStatueBlock;
import com.stardew.craft.gingerisland.GingerIslandBlocks;
import com.stardew.craft.gingerisland.GingerIslandStateDecorBlock;
import com.stardew.craft.gingerisland.IslandFlameBlock;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.mining.GoldenWalnutData;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import com.stardew.craft.port.PortBlockInteraction;

@GameTestHolder("stardewcraft_crystal_cave")
@PrefixGameTestTemplate(false)
public final class CrystalCaveGameTests {
    private static BlockHitResult hit(BlockPos pos) { return new BlockHitResult(Vec3.atCenterOf(pos).add(0,.5,0),Direction.UP,pos,false); }
    private static void place(GameTestHelper h,FakePlayer player,MapDecorStaticBlock block,BlockPos pos,Direction facing) {
        h.getLevel().setBlock(pos.below(),Blocks.STONE.defaultBlockState(),3);
        player.setPos(Vec3.atCenterOf(pos));player.setYRot(facing.getOpposite().toYRot());
        var stack=new ItemStack(block);player.setItemInHand(InteractionHand.MAIN_HAND,stack);
        h.assertTrue(((BlockItem)block.asItem()).place(new BlockPlaceContext(new UseOnContext(player,InteractionHand.MAIN_HAND,hit(pos.below())))).consumesAction()
                && stack.isEmpty(),"Cannot place "+block+" at "+pos+" facing "+facing);
    }
    @GameTest(templateNamespace="stardewcraft_crystal_cave",template="empty",timeoutTicks=1400)
    public static void fourFacingRealAssemblyFailureCompletionAndReload(GameTestHelper h) {
        var level=h.getLevel();
        var player=new FakePlayer(level,new GameProfile(UUID.randomUUID(),"Crystal cave"));player.setGameMode(GameType.SURVIVAL);
        var statues=new ArrayList<CrystalCaveBlockEntity>();int i=0;
        var statue=(CrystalCaveStatueBlock)GingerIslandBlocks.get("ginger_crystal_cave_statue");
        var crystal=(MapDecorStaticBlock)GingerIslandBlocks.get("ginger_music_crystal");
        var brazier=(IslandFlameBlock)GingerIslandBlocks.get("ginger_crystal_cave_brazier");
        for(Direction facing:Direction.Plane.HORIZONTAL) {
            var pos=h.absolutePos(new BlockPos(12+(i%2)*22,4,12+(i/2)*22));i++;
            place(h,player,statue,pos,facing);
            var cave=(CrystalCaveBlockEntity)level.getBlockEntity(pos);statues.add(cave);
            h.assertTrue(!cave.start(),"Incomplete scene started");
            for(int n=0;n<2;n++) place(h,player,brazier,cave.brazier(n),facing);
            for(int n=0;n<5;n++) place(h,player,crystal,cave.crystal(n),facing);
            h.assertTrue(cave.ready(),"Complete source arrangement cannot bind");
            for(int n=0;n<5;n++) h.assertTrue(((MusicCrystalBlockEntity)level.getBlockEntity(cave.crystal(n))).index()==n,"Crystal color follows placement order instead of source cell");
            h.assertTrue(!statue.canDiscardOrphan(level,pos,level.getBlockState(pos)),"Migration would delete MAIN");
        }
        player.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
        var cave=com.stardew.craft.port.PortJava.getFirst(statues);player.setPos(Vec3.atCenterOf(cave.crystal(2)).add(2,0,0));level.addNewPlayer(player);
        var cell=statue.placementPositions(cave.getBlockPos(),cave.getBlockState().getValue(MapDecorStaticBlock.FACING)).stream()
                .filter(p->!p.equals(cave.getBlockPos())).findFirst().orElseThrow();
        h.assertTrue(PortBlockInteraction.stateUseWithoutItem(level.getBlockState(cell), level,player,hit(cell)).consumesAction(),"Statue extension failed to start puzzle");
        h.assertTrue(cave.getBlockState().getValue(GingerIslandStateDecorBlock.ACTIVE),"Statue eyes not active during introduction");
        h.assertTrue(!level.getBlockState(cave.brazier(0)).getValue(IslandFlameBlock.LIT),"Brazier lit before winning");
        boolean[] failed={false},done={false};
        h.onEachTick(()->{
            if(done[0]) return;
            if(cave.puzzle().phase()==CrystalCavePuzzle.Phase.INPUT) {
                int[] sequence=cave.puzzle().sequence();
                if(!failed[0]) {
                    int wrong=(sequence[0]+1)%5;var pos=cave.crystal(wrong);
                    PortBlockInteraction.stateUseWithoutItem(level.getBlockState(pos.above()), level,player,hit(pos.above()));
                    h.assertTrue(cave.puzzle().phase()==CrystalCavePuzzle.Phase.IDLE && cave.puzzle().failures()==1,"Wrong note did not reset and count failure");
                    h.assertTrue(!cave.getBlockState().getValue(GingerIslandStateDecorBlock.ACTIVE),"Eyes stayed lit on failure");
                    failed[0]=true;h.assertTrue(cave.start(),"Failure prevents retry");
                } else for(int note:sequence) {
                    var pos=cave.crystal(note);
                    h.assertTrue(PortBlockInteraction.stateUseWithoutItem(level.getBlockState(pos), level,player,hit(pos)).consumesAction(),"Correct note rejected");
                }
            }
            if(cave.puzzle().phase()==CrystalCavePuzzle.Phase.COMPLETE) {
                done[0]=true;
                h.assertTrue(GoldenWalnutData.at(level,cave.getBlockPos()).isCollected(CrystalCaveBlockEntity.REWARD),"Completion not persisted");
                int count=level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,com.stardew.craft.port.PortGameTests.getBounds(h).inflate(2),e->e.getItem().is(ModItems.GOLDEN_WALNUT.get()))
                        .stream().mapToInt(e->e.getItem().getCount()).sum();
                h.assertTrue(count==3,"Wrong walnut reward count "+count);
                var tag=cave.saveWithFullMetadata();var pos=cave.getBlockPos();level.removeBlockEntity(pos);
                var restored=net.minecraft.world.level.block.entity.BlockEntity.loadStatic(pos,level.getBlockState(pos),tag);level.setBlockEntity(restored);
                h.runAfterDelay(25,()->{
                    for(var other:statues) for(int n=0;n<2;n++)
                        h.assertTrue(level.getBlockState(other.brazier(n)).getValue(IslandFlameBlock.LIT),"Completed farm failed to restore both fire basins in every facing");
                    h.assertTrue(!((CrystalCaveBlockEntity)restored).start(),"Reload allowed repeated reward run");
                    h.assertTrue(GoldenWalnutData.at(level,pos).found()==0,"Reward counted before pickup");
                    level.destroyBlock(pos,false);
                    for(int n=0;n<5;n++) h.assertTrue(((MusicCrystalBlockEntity)level.getBlockEntity(cave.crystal(n))).index()==-1,"Removed controller left stale colored crystals");
                    player.discard();h.succeed();
                });
            }
        });
    }

    @GameTest(templateNamespace="stardewcraft_crystal_cave",template="empty",timeoutTicks=40)
    public static void originalDifficultyThresholdsNoteDelaysAndWholeSequences(GameTestHelper h) {
        var id=UUID.randomUUID();var data=GoldenWalnutData.get(h.getLevel().getServer(),id);
        for(int n=0;n<8;n++)data.recordCrystalCaveFailure();
        h.assertTrue(GoldenWalnutData.get(h.getLevel().getServer(),id).crystalCaveFailures()==8,"Live farm lost failure count between scene instances");
        h.assertTrue(GoldenWalnutData.load(data.save(new net.minecraft.nbt.CompoundTag()),
                h.getLevel().registryAccess()).crystalCaveFailures()==0,"XmlIgnore failure count incorrectly persisted through server restart");
        var puzzle=new CrystalCavePuzzle();
        var notes=new ArrayList<Integer>();int[] completed={0},failures={0},passes={0};
        var effects=new CrystalCavePuzzle.Effects() {
            public void note(int id){ notes.add(id); }
            public void failed(){failures[0]++;}
            public void roundPassed(boolean last){passes[0]++;}
            public void completed(){completed[0]++;}
        };
        double now=0;
        for(int fail=0;fail<8;fail++) {
            h.assertTrue(puzzle.start(now),"Cannot restart");
            puzzle.tick(now+1199,b->0,effects);h.assertTrue(notes.isEmpty(),"Introduction too short");
            puzzle.tick(now+1200,b->0,effects);puzzle.tick(now+1799,b->0,effects);
            h.assertTrue(notes.isEmpty(),"First note not delayed 600ms");
            for(double t=now+1800;t<=now+2800;t+=500)puzzle.tick(t,b->0,effects);
            h.assertTrue(notes.equals(List.of(0,0,0)),"Three-note first round malformed");
            puzzle.enter(1,now+2800,effects);h.assertTrue(puzzle.phase()==CrystalCavePuzzle.Phase.IDLE,"Wrong input not reset");
            notes.clear();now+=3000;
        }
        h.assertTrue(failures[0]==8 && puzzle.failures()==8,"Failure thresholds lost");
        h.assertTrue(CrystalCavePuzzle.noteInterval(5,0)==300 && CrystalCavePuzzle.noteInterval(5,4)==375
                && CrystalCavePuzzle.noteInterval(6,4)==375 && CrystalCavePuzzle.noteInterval(6,6)==500
                && CrystalCavePuzzle.noteInterval(7,8)==500,"Source accessibility slowdown differs");
        puzzle.start(now);var rounds=new ArrayList<Integer>();
        for(int ticks=0;ticks<1200 && completed[0]==0;ticks++) {
            now+=50;puzzle.tick(now,b->(int)(completed[0]%5),effects);
            if(puzzle.phase()==CrystalCavePuzzle.Phase.INPUT) {
                rounds.add(puzzle.difficulty());
                for(int note:puzzle.sequence()) puzzle.enter(note,now,effects);
            }
        }
        h.assertTrue(rounds.equals(List.of(3,4,5,6)) && completed[0]==1 && passes[0]==4,"Eighth failure should shorten to four complete rounds");
        puzzle.tick(now+10000,b->0,effects);h.assertTrue(completed[0]==1 && !puzzle.start(now),"Completion repeated");
        h.succeed();
    }

    @GameTest(templateNamespace="stardewcraft_crystal_cave",template="empty",timeoutTicks=120)
    public static void legacySideCellsRetireWithoutTouchingOwnerOrBuilderBlocks(GameTestHelper h) {
        var level=h.getLevel();
        var block=(CrystalCaveStatueBlock)GingerIslandBlocks.get("ginger_crystal_cave_statue");
        var main=h.absolutePos(new BlockPos(16,3,16));var state=block.defaultBlockState();
        level.setBlock(main.below(),Blocks.STONE.defaultBlockState(),3);
        level.setBlock(main,state,3);h.assertTrue(block.placeExtensions(level,main,state),"Cannot create migrated statue owner");
        var ghost=main.east();level.setBlock(ghost,state.setValue(MapDecorStaticBlock.PART,MapDecorStaticBlock.Part.EXTENSION),3);
        var user=main.west();level.setBlock(user,Blocks.DIAMOND_BLOCK.defaultBlockState(),3);
        h.assertTrue(block.canDiscardOrphan(level,ghost,level.getBlockState(ghost)),"Legacy lateral overhang still reserves brazier cell");
        com.stardew.craft.gingerisland.ParrotPlatformFootprintMigration.loaded(
                new net.minecraftforge.event.level.ChunkEvent.Load(level.getChunkAt(main),false));
        h.succeedWhen(()->{
            h.assertTrue(level.isEmptyBlock(ghost),"Old side extension not retired");
            h.assertTrue(level.getBlockState(user).is(Blocks.DIAMOND_BLOCK),"Migration overwrote builder block");
            for(var cell:block.placementPositions(main,Direction.NORTH))
                h.assertTrue(level.getBlockState(cell).is(block),"Migration damaged legitimate footprint");
        });
    }
}
