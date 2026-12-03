package com.stardew.craft.gametest;

import com.stardew.craft.port.PortItemStacks;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.authlib.GameProfile;
import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.gingerisland.GingerIslandBlocks;
import com.stardew.craft.gingerisland.GourmandEntity;
import com.stardew.craft.gingerisland.GourmandPlacementItem;
import com.stardew.craft.gingerisland.IslandContext;
import com.stardew.craft.interior.InteriorRegionRegistry;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.item.catalog.StardewCatalogTab;
import com.stardew.craft.item.catalog.StardewItemCatalog;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("stardewcraft_gourmand_builder")
@PrefixGameTestTemplate(false)
public final class GourmandPlacementGameTests {
    private static ServerPlayer builder(GameTestHelper h) {
        var player=FakePlayerFactory.get(h.getLevel(),new GameProfile(UUID.randomUUID(),"Frog builder"));
        player.gameMode.changeGameModeForPlayer(GameType.CREATIVE);
        player.setPos(Vec3.atCenterOf(h.absolutePos(new BlockPos(2,3,2))));
        player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(ModItems.GOURMAND_PLACER.get()));
        return player;
    }
    private static void ground(GameTestHelper h,BlockPos root) {
        for(int x=0;x<2;x++) for(int z=0;z<2;z++) h.getLevel().setBlock(root.offset(x,0,z),Blocks.STONE.defaultBlockState(),3);
    }
    private static boolean use(ServerPlayer player,BlockPos ground,double top) {
        var ctx=new UseOnContext(player,InteractionHand.MAIN_HAND,
                new BlockHitResult(new Vec3(ground.getX()+.5,ground.getY()+top,ground.getZ()+.5),Direction.UP,ground,false));
        return player.getMainHandItem().getItem().useOn(ctx).consumesAction();
    }
    private static GourmandEntity frog(GameTestHelper h,BlockPos ground) {
        return com.stardew.craft.port.PortJava.getFirst(h.getLevel().getEntitiesOfClass(GourmandEntity.class,new AABB(ground).inflate(2)));
    }

    @GameTest(templateNamespace="stardewcraft_gourmand_builder",template="empty")
    public static void fourFacingsThinFloorsAndPersistentSingleActor(GameTestHelper h) {
        var player=builder(h);
        try {
            h.assertTrue(StardewItemCatalog.tabForItem(ModItems.GOURMAND_PLACER.get())==StardewCatalogTab.BUILDING
                    && StardewItemCatalog.visibleItems().contains(ModItems.GOURMAND_PLACER.get()),"Tool missing from building tab");
            int i=0;
            for(Direction facing:Direction.Plane.HORIZONTAL) {
                var base=h.absolutePos(new BlockPos(8+i++*8,3,12));ground(h,base);
                player.setYRot(facing.getOpposite().toYRot());
                h.assertTrue(use(player,base,1),"Ground placement failed");
                var actor=frog(h,base);
                h.assertTrue(actor.getDirection()==facing && actor.getX()==base.getX()+1 && actor.getZ()==base.getZ()+1
                        && actor.getY()==base.getY()+1,"Facing/grid anchor wrong");
                h.assertTrue(!use(player,base,1),"Duplicate actor overlapped");
                actor.setCustomName(Component.literal("Retained name"));actor.react();
                var saved=actor.saveWithoutId(new CompoundTag());
                var restored=new GourmandEntity(ModEntities.GINGER_GOURMAND.get(),h.getLevel());restored.load(saved);
                h.assertTrue(restored.getUUID().equals(actor.getUUID()) && restored.position().equals(actor.position())
                        && restored.getDirection()==facing && restored.getCustomName().equals(actor.getCustomName())
                        && restored.saveWithoutId(new CompoundTag()).getLong("ReactionStart")==saved.getLong("ReactionStart"),"Actor data lost on reload");
                actor.discard();
                for(int x=0;x<2;x++) for(int z=0;z<2;z++)
                    h.assertTrue(h.getLevel().getBlockState(base.offset(x,0,z)).is(Blocks.STONE),"Placement rewrote floor");
                // A single 1-pixel carpet plus the lower neighbouring floor is supported, not raised a full block.
                var carpet=base.above();h.getLevel().setBlock(carpet,Blocks.GREEN_CARPET.defaultBlockState(),3);
                h.assertTrue(use(player,carpet,1.0/16),"Thin carpet rejected");
                h.assertTrue(frog(h,base).getY()==base.getY()+1+1.0/16,"Thin floor floated actor");
            }
            h.assertTrue(player.getMainHandItem().getCount()==1,"Creative handle consumed");
        } finally { player.discard(); }
        h.succeed();
    }

    @GameTest(templateNamespace="stardewcraft_gourmand_builder",template="empty")
    public static void authoredWovenMatSupportsActorWithoutChangingDecor(GameTestHelper h) {
        var player=builder(h);var level=h.getLevel();
        try {
            var base=h.absolutePos(new BlockPos(8,3,12));ground(h,base);
            var mat=(MapDecorStaticBlock)GingerIslandBlocks.get("ginger_gourmand_woven_mat");
            var state=mat.defaultBlockState().setValue(MapDecorStaticBlock.FACING,Direction.NORTH);
            var pos=base.above();level.setBlock(pos,state,3);
            h.assertTrue(mat.placeExtensions(level,pos,state),"Mat setup failed");
            double top=state.getCollisionShape(level,pos).max(Direction.Axis.Y);
            var neighbour=level.getBlockState(pos.east());
            h.assertTrue(use(player,pos,top),"Existing woven mat rejects frog placement");
            h.assertTrue(frog(h,base).getY()==pos.getY()+top && level.getBlockState(pos).equals(state)
                    && level.getBlockState(pos.east()).equals(neighbour),"Placement changed/ignored mat height or parts");
        } finally { player.discard(); }
        h.succeed();
    }

    @GameTest(templateNamespace="stardewcraft_gourmand_builder",template="empty")
    public static void moveRotateRemovePreserveIdentityAndRejectSurvival(GameTestHelper h) {
        var player=builder(h);var level=h.getLevel();
        try {
            var a=h.absolutePos(new BlockPos(8,3,10));var b=a.east(7);ground(h,a);ground(h,b);
            h.assertTrue(use(player,a,1),"Initial placement failed");var actor=frog(h,a);var id=actor.getUUID();
            Direction before=actor.getDirection();
            h.assertTrue(player.interactOn(actor,InteractionHand.MAIN_HAND).consumesAction()
                    && actor.getDirection()==before.getClockWise(),"Entity interaction did not rotate");
            player.setShiftKeyDown(true);player.interactOn(actor,InteractionHand.MAIN_HAND);player.setShiftKeyDown(false);
            var stack=player.getMainHandItem();
            player.setItemInHand(InteractionHand.MAIN_HAND,PortItemStacks.parseOptional(level.registryAccess(),(CompoundTag)com.stardew.craft.port.PortItemStacks.save(stack, level.registryAccess())));
            level.setBlock(b.above(),Blocks.STONE.defaultBlockState(),3);
            h.assertTrue(!use(player,b,1) && actor.position().equals(new Vec3(a.getX()+1,a.getY()+1,a.getZ()+1)),"Blocked move altered source actor");
            level.removeBlock(b.above(),false);
            h.assertTrue(use(player,b,1) && frog(h,b).getUUID().equals(id)
                    && level.getEntitiesOfClass(GourmandEntity.class,com.stardew.craft.port.PortGameTests.getBounds(h)).size()==1,"Move duplicated actor or lost saved selection");
            player.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
            before=actor.getDirection();
            h.assertTrue(!player.interactOn(actor,InteractionHand.MAIN_HAND).consumesAction()
                    && actor.getDirection()==before && !actor.hurt(level.damageSources().playerAttack(player),100),"Survival changed actor");
            h.assertTrue(!use(player,a,1),"Survival created actor");
            player.gameMode.changeGameModeForPlayer(GameType.CREATIVE);
            player.setShiftKeyDown(true);player.interactOn(actor,InteractionHand.MAIN_HAND);player.setShiftKeyDown(false);
            h.assertTrue(actor.hurt(level.damageSources().playerAttack(player),1) && actor.isRemoved(),"Creative tool removal failed");
            h.assertTrue(level.getEntitiesOfClass(ItemEntity.class,com.stardew.craft.port.PortGameTests.getBounds(h)).isEmpty(),"Actor removal produced drops");
            h.assertTrue(use(player,a,1),"Removal left stale selection");
            // Cancelling a selection creates a second actor rather than moving the previously selected one.
            var second=frog(h,a);player.setShiftKeyDown(true);player.interactOn(second,InteractionHand.MAIN_HAND);
            player.getMainHandItem().getItem().use(level,player,InteractionHand.MAIN_HAND);player.setShiftKeyDown(false);
            h.assertTrue(use(player,b,1) && level.getEntitiesOfClass(GourmandEntity.class,com.stardew.craft.port.PortGameTests.getBounds(h)).size()==2,"Air deselect failed");
        } finally { player.discard(); }
        h.succeed();
    }

    @GameTest(templateNamespace="stardewcraft_gourmand_builder",template="empty")
    public static void waterUnsupportedProtectedAndUnloadedSpaceFailWithoutWrites(GameTestHelper h) {
        var player=builder(h);var level=h.getLevel();var root=h.absolutePos(new BlockPos(8,3,12));ground(h,root);
        String previous=InteriorRegionRegistry.getCachedJson();
        try {
            level.setBlock(root.above().east(),Blocks.WATER.defaultBlockState(),3);
            h.assertTrue(!use(player,root,1) && level.getBlockState(root.above().east()).is(Blocks.WATER),"Water replaced by frog");
            level.removeBlock(root.above().east(),false);level.removeBlock(root.south().east(),false);
            h.assertTrue(!use(player,root,1),"Missing corner support accepted");ground(h,root);
            JsonObject all=JsonParser.parseString(previous).getAsJsonObject();JsonObject region=new JsonObject(),properties=new JsonObject();
            region.addProperty("dimension",level.dimension().location().toString());region.addProperty("priority",1000000);
            region.addProperty("ledger_id","IslandWest");
            JsonArray min=new JsonArray(),max=new JsonArray();var protectedCell=root.above().east();
            for(int v:new int[]{protectedCell.getX(),protectedCell.getY(),protectedCell.getZ()}) min.add(v);
            for(int v:new int[]{protectedCell.getX()+1,protectedCell.getY()+2,protectedCell.getZ()+1}) max.add(v);
            region.add("min",min);region.add("max",max);properties.addProperty(IslandContext.FARM_INSTANCE.toString(),"invalid-binding");region.add("properties",properties);
            all.add("stardewcraft:gourmand_builder_test",region);InteriorRegionRegistry.applyFromJson(all.toString());
            h.assertTrue(!use(player,root,1),"Placement crossed protected footprint");
            InteriorRegionRegistry.applyFromJson(previous);
            var actor=new GourmandEntity(ModEntities.GINGER_GOURMAND.get(),level);
            var far=new Vec3(20000001,root.getY()+1,20000001);
            h.assertTrue(!level.hasChunk(1250000,1250000) && !GourmandPlacementItem.canPlace(player,actor,far)
                    && !level.hasChunk(1250000,1250000),"Placement loaded a remote chunk");
            h.assertTrue(level.getEntitiesOfClass(GourmandEntity.class,com.stardew.craft.port.PortGameTests.getBounds(h)).isEmpty(),"Failed placement left an actor");
        } finally { InteriorRegionRegistry.applyFromJson(previous);player.discard(); }
        h.succeed();
    }
}
