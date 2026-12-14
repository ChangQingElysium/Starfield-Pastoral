package com.stardew.craft.entity.passive;

import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.tree.prefab.PrefabTreeRegistry;
import java.util.HashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("stardewcraft_wildlife")
@PrefixGameTestTemplate(false)
public final class SquirrelGameTests {
    @GameTest(template="empty",timeoutTicks=120)
    public static void npcStartlesSquirrelIntoMatureTree(GameTestHelper test) {
        var world=test.getLevel();
        var root=test.absolutePos(new BlockPos(1,2,3));
        var members=new HashSet<BlockPos>();
        world.setBlock(root,ModBlocks.OAK_ROOT.get().defaultBlockState(),2);
        members.add(root);
        for (int i=1;i<=3;i++) {
            var log=root.above(i);
            world.setBlock(log,(i==3 ? ModBlocks.OAK_BRANCH : ModBlocks.OAK_LOG).get().defaultBlockState(),2);
            members.add(log);
        }
        var registry=PrefabTreeRegistry.get(world);
        registry.register(root,"oak",1,members);
        var tree=registry.getByRoot(root);
        for (int i=1;i<=6;i++) {
            world.setBlock(root.east(i).below(),Blocks.DIRT.defaultBlockState(),2);
            world.setBlock(root.east(i),Blocks.AIR.defaultBlockState(),2);
        }
        var route=SquirrelHabitat.route(world,tree,1,6);
        test.assertTrue(route!=null,"No clear six-tile route");
        world.setBlock(root.east(2),Blocks.STONE.defaultBlockState(),2);
        test.assertTrue(SquirrelHabitat.route(world,tree,1,6)==null,"Spawn path crossed wall");
        world.removeBlock(root.east(2),false);
        var squirrel=ModEntities.WOODLAND_SQUIRREL.get().create(world);
        squirrel.arrive(route);
        world.addFreshEntity(squirrel);
        test.assertTrue(!squirrel.save(new CompoundTag()),"Ambient squirrel persisted");
        var npc=test.spawn(ModEntities.STARDEW_NPC.get(),new BlockPos(3,2,3));
        npc.setNoAi(true);
        npc.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(root.east(6)).add(0,0,3));
        boolean[] run={false},climb={false};
        test.onEachTick(() -> {
            if (squirrel.action()==WoodlandSquirrel.Action.RUN) run[0]=true;
            if (squirrel.climbing() && !squirrel.isRemoved()) {
                var late=ModEntities.WOODLAND_SQUIRREL.get().create(world);
                late.getEntityData().assignValues(squirrel.getEntityData().getNonDefaultValues());
                test.assertTrue(late.modelAnimation(false,.5F).equals(squirrel.modelAnimation(false,.5F)),"Late watcher missed climb phase");
                test.assertTrue(Math.abs(squirrel.getX()-route.faceX())<.001,"Animal entered trunk");
                climb[0]=true;
            }
            if (squirrel.isRemoved()) {
                registry.unregister(tree);
                test.assertTrue(run[0] && climb[0] && Math.abs(squirrel.getY()-root.getY()-14*12.0/64)<.001,"Expected run and 700 ms ascent");
                test.succeed();
            }
        });
    }

    @GameTest(template="empty",timeoutTicks=850)
    public static void unloadedSquirrelDoesNotRespawn(GameTestHelper test) {
        var world=test.getLevel();
        var pos=test.absolutePos(new BlockPos(1204,6,1290));
        var chunk=new ChunkPos(pos);
        var squirrel=ModEntities.WOODLAND_SQUIRREL.get().create(world);
        int[] phase={0};
        test.assertTrue(!world.hasChunk(chunk.x,chunk.z),"Expected an isolated test column");
        test.onEachTick(() -> {
            if (phase[0]==1) {
                if (!squirrel.isRemoved() || world.getChunkSource().getChunkNow(chunk.x,chunk.z)!=null) return;
                test.assertTrue(squirrel.getRemovalReason()==Entity.RemovalReason.UNLOADED_TO_CHUNK,"Unexpected removal");
                phase[0]=2;
            }
            world.getChunkSource().addRegionTicket(TicketType.POST_TELEPORT,chunk,2,squirrel.getId());
            world.getChunkAt(pos);
            if (!world.areEntitiesLoaded(chunk.toLong()) || !world.isPositionEntityTicking(pos)) return;
            if (phase[0]==2) {
                test.assertTrue(world.getEntity(squirrel.getUUID())==null,"Old visitor loaded again");
                test.succeed();
            } else {
                squirrel.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(pos));
                test.assertTrue(world.addFreshEntity(squirrel),"Spawn failed");
                phase[0]=1;
            }
        });
    }
}
