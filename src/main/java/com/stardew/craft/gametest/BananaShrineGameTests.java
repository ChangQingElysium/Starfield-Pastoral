package com.stardew.craft.gametest;

import com.mojang.authlib.GameProfile;
import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.blockentity.BananaShrineBlockEntity;
import com.stardew.craft.gingerisland.BananaShrineBlock;
import com.stardew.craft.gingerisland.BananaShrineMotion;
import com.stardew.craft.gingerisland.GingerIslandBlocks;
import com.stardew.craft.gingerisland.IslandFlameBlock;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.mining.GoldenWalnutData;
import com.stardew.craft.sound.ModSounds;
import java.util.ArrayList;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.PlayLevelSoundEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import com.stardew.craft.port.PortBlockInteraction;

@GameTestHolder("stardewcraft_banana_shrine")
@PrefixGameTestTemplate(false)
public final class BananaShrineGameTests {
    @GameTest(templateNamespace="stardewcraft_banana_shrine",template="empty",timeoutTicks=440)
    public static void sourceSoundsEmitAtPhaseBoundariesAndDoNotReplayAfterLoad(GameTestHelper h) {
        h.runAfterDelay(350,()->checkSourceSoundBoundaries(h));
    }

    private static void checkSourceSoundBoundaries(GameTestHelper h) {
        var level=h.getLevel();
        var pos=h.absolutePos(new BlockPos(4,3,4));
        var state=GingerIslandBlocks.get("ginger_banana_altar_assembly").defaultBlockState();
        var heard=new ArrayList<PlayLevelSoundEvent.AtPosition>();
        Consumer<PlayLevelSoundEvent.AtPosition> listener=e->{
            if(e.getLevel()==level && e.getPosition().equals(Vec3.atCenterOf(pos)) && e.getSound()!=null
                    && (e.getSound().value()==ModSounds.GORILLA_INTRO.get()
                    || e.getSound().value()==ModSounds.GORILLA_GRUNT.get())) heard.add(e);
        };
        MinecraftForge.EVENT_BUS.addListener(listener);
        try {
            long reward=Math.round(BananaShrineMotion.REWARD*20);
            // Restoring a past phase must not replay it; test the actual server emission path.
            for(long age:new long[]{-1,39,40,41,reward-1,reward,reward+1}) {
                int before=heard.size();
                var tag=new CompoundTag();
                tag.putLong("ShrineStart",age<0 ? -1 : level.getGameTime()-age);
                var be=new BananaShrineBlockEntity(pos,state);be.setLevel(level);
                be.load(tag);
                be.serverTick();
                h.assertTrue(heard.size()-before==(age==40 || age==reward ? 1 : 0),"Wrong sound boundary at age "+age);
            }
            h.assertTrue(heard.size()==2,"Expected one intro and one grunt, got "+heard.size());
            h.assertTrue(heard.get(0).getSound().value()==ModSounds.GORILLA_INTRO.get()
                    && heard.get(0).getOriginalPitch()==1F,"Wrong intro cue/pitch");
            h.assertTrue(heard.get(1).getSound().value()==ModSounds.GORILLA_GRUNT.get()
                    && heard.get(1).getOriginalPitch()>=1F
                    && heard.get(1).getOriginalPitch()<=Math.pow(2,.465),"Wrong grunt cue/pitch range");
            for(var event:heard) h.assertTrue(event.getSource()==net.minecraft.sounds.SoundSource.BLOCKS
                    && event.getOriginalVolume()==.7F,"Cue bypassed block audio settings");
        } finally { MinecraftForge.EVENT_BUS.unregister(listener); }
        h.succeed();
    }

    private static BlockHitResult hit(BlockPos pos) {
        return new BlockHitResult(Vec3.atCenterOf(pos).add(0,.5,0),Direction.UP,pos,false);
    }

    @GameTest(templateNamespace="stardewcraft_banana_shrine",template="empty",timeoutTicks=520)
    public static void realFourFacingAltarsShareOneOfferingAndRestoreWithoutRestart(GameTestHelper h) {
        var level=h.getLevel();
        var block=(BananaShrineBlock)GingerIslandBlocks.get("ginger_banana_altar_assembly");
        var torch=(IslandFlameBlock)GingerIslandBlocks.get("ginger_island_torch_unlit");
        var player=FakePlayerFactory.get(level,new GameProfile(UUID.randomUUID(),"Banana offering"));
        player.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
        var roots=new ArrayList<BlockPos>();
        int i=0;
        for(Direction facing:Direction.Plane.HORIZONTAL) {
            var root=h.absolutePos(new BlockPos(8+i++*10,3,20));roots.add(root);
            level.setBlock(root.below(),Blocks.STONE.defaultBlockState(),3);
            player.setPos(Vec3.atCenterOf(root));player.setYRot(facing.getOpposite().toYRot());
            var stack=new ItemStack(block);player.setItemInHand(InteractionHand.MAIN_HAND,stack);
            h.assertTrue(((BlockItem)block.asItem()).place(new BlockPlaceContext(new UseOnContext(player,
                    InteractionHand.MAIN_HAND,hit(root.below())))).consumesAction() && stack.isEmpty(),"Altar item placement failed");
            var be=(BananaShrineBlockEntity)level.getBlockEntity(root);
            h.assertTrue(be!=null && level.getBlockState(root).getValue(MapDecorStaticBlock.FACING)==facing,"Wrong facing or missing altar BE");
            for(int n=0;n<2;n++) {
                BlockPos lamp=be.torch(n);
                level.setBlock(lamp.below(),Blocks.STONE.defaultBlockState(),3);
                var state=torch.defaultBlockState().setValue(MapDecorStaticBlock.FACING,facing);
                level.setBlock(lamp,state,3);h.assertTrue(torch.placeExtensions(level,lamp,state),"Torch overlap");
            }
        }
        var data=GoldenWalnutData.get(level.getServer());
        h.assertTrue(data.bananaOfferingStart()<0 && !data.isCollected(BananaShrineBlockEntity.REWARD),"Test requires fresh private test world");
        var hand=new ItemStack(BuiltInRegistries.ITEM.get(BananaShrineBlock.BANANA),3);
        player.setItemInHand(InteractionHand.MAIN_HAND,hand);
        var first=com.stardew.craft.port.PortJava.getFirst(roots);
        var facing=level.getBlockState(first).getValue(MapDecorStaticBlock.FACING);
        var extension=block.placementPositions(first,facing).stream().filter(p->!p.equals(first)).findFirst().orElseThrow();
        h.assertTrue(PortBlockInteraction.stateUseItemOn(level.getBlockState(extension), hand,level,player,InteractionHand.MAIN_HAND,hit(extension)).consumesAction()
                && hand.getCount()==2,"Extension failed to consume exactly one banana");
        for(var root:roots) PortBlockInteraction.stateUseItemOn(level.getBlockState(root), hand,level,player,InteractionHand.MAIN_HAND,hit(root));
        h.assertTrue(hand.getCount()==2,"Another altar or repeated click consumed another banana");
        var rules=level.getGameRules();boolean previous=rules.getBoolean(GameRules.RULE_DOBLOCKDROPS);
        rules.getRule(GameRules.RULE_DOBLOCKDROPS).set(false,level.getServer());
        h.runAfterDelay(500,()->{rules.getRule(GameRules.RULE_DOBLOCKDROPS).set(previous,level.getServer());player.discard();});
        h.runAfterDelay(14,()->{
            var be=(BananaShrineBlockEntity)level.getBlockEntity(first);
            h.assertTrue(!level.getBlockState(be.torch(0)).getValue(IslandFlameBlock.LIT),"Torches lit before 0.8 seconds");
            h.assertTrue(!data.isCollected(BananaShrineBlockEntity.REWARD),"Idle duplicate altar issued reward early");
        });
        h.runAfterDelay(40,()->{
            for(var root:roots) {
                var be=(BananaShrineBlockEntity)level.getBlockEntity(root);
                for(int n=0;n<2;n++) for(var part:torch.placementPositions(be.torch(n),level.getBlockState(root).getValue(MapDecorStaticBlock.FACING)))
                    h.assertTrue(level.getBlockState(part).getValue(IslandFlameBlock.LIT),"Shared progress failed to light all owned torch parts");
            }
            var old=(BananaShrineBlockEntity)level.getBlockEntity(first);
            double before=old.elapsed(0);
            var tag=old.saveWithFullMetadata();
            level.removeBlockEntity(first);
            var restored=(BananaShrineBlockEntity)BlockEntity.loadStatic(first,level.getBlockState(first),tag);
            level.setBlockEntity(restored);
            h.assertTrue(restored.elapsed(0)==before,"Save/load restarted actor motion");
            h.assertTrue(!restored.offer(),"Reload allowed another offering");
            h.assertTrue(!data.isCollected(BananaShrineBlockEntity.REWARD),"Reload awarded before gesture");
        });
        h.runAfterDelay((int)Math.ceil(BananaShrineMotion.END*20)+5,()->{
            int count=level.getEntitiesOfClass(ItemEntity.class,com.stardew.craft.port.PortGameTests.getBounds(h).inflate(1),e->e.getItem().is(ModItems.GOLDEN_WALNUT.get()))
                    .stream().mapToInt(e->e.getItem().getCount()).sum();
            h.assertTrue(count==3 && data.isCollected(BananaShrineBlockEntity.REWARD),"Expected exactly three actual walnuts, got "+count);
            h.assertTrue(data.found()==0 && data.balance()==0,"Currency increased before pickup");
            for(var root:roots) level.destroyBlock(root,false);
            int after=level.getEntitiesOfClass(ItemEntity.class,com.stardew.craft.port.PortGameTests.getBounds(h).inflate(1),e->e.getItem().is(ModItems.GOLDEN_WALNUT.get()))
                    .stream().mapToInt(e->e.getItem().getCount()).sum();
            h.assertTrue(after==3,"Removal duplicated rewards");
            rules.getRule(GameRules.RULE_DOBLOCKDROPS).set(previous,level.getServer());player.discard();h.succeed();
        });
    }

    @GameTest(templateNamespace="stardewcraft_banana_shrine",template="empty",timeoutTicks=40)
    public static void farmProgressPersistsAndMotionUsesAuthoredStrideAndHandoff(GameTestHelper h) {
        var a=new GoldenWalnutData();var b=new GoldenWalnutData();
        var pos=h.absolutePos(new BlockPos(4,3,4));
        h.assertTrue(a.beginBananaOffering(42,h.getLevel(),pos) && !a.beginBananaOffering(44,h.getLevel(),pos)
                && b.beginBananaOffering(80,h.getLevel(),pos.east()),"Farm offering reservation is not independent and single-shot");
        var restored=GoldenWalnutData.load(a.save(new CompoundTag()),h.getLevel().registryAccess());
        h.assertTrue(restored.bananaOfferingStart()==42 && !restored.beginBananaOffering(99,h.getLevel(),pos)
                && restored.isBananaAltar(h.getLevel(),pos) && !restored.isBananaAltar(h.getLevel(),pos.east()),"Paid offering or original reward anchor lost on load");
        h.assertTrue(restored.markCollectedNut("BananaShrine") && !restored.markCollectedNut("BananaShrine") && !b.isCollected("BananaShrine"),"Single issuance or farm isolation failed");
        for(int cycle=0;cycle<9;cycle++) {
            double start=BananaShrineMotion.WALK_START+cycle*.8;
            h.assertTrue(Math.abs(BananaShrineMotion.sample(start).distance()-BananaShrineMotion.sample(start+.8).distance()
                    -BananaShrineMotion.STRIDE)<1e-6,"Walk speed does not match native gait stride");
        }
        h.assertTrue(BananaShrineMotion.sample(BananaShrineMotion.HANDOFF-.001).offeringVisible()
                && !BananaShrineMotion.sample(BananaShrineMotion.HANDOFF).offeringVisible(),"Offering handoff wrong");
        h.assertTrue(!BananaShrineMotion.sample(.99).actorVisible() && BananaShrineMotion.sample(1).actorVisible()
                && !BananaShrineMotion.sample(BananaShrineMotion.END).actorVisible(),"Actor lifecycle wrong");
        h.succeed();
    }
}
