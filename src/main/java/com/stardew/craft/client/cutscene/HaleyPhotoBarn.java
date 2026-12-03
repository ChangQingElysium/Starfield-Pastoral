package com.stardew.craft.client.cutscene;

import com.stardew.craft.block.utility.FeedTroughBlock;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import java.util.LinkedHashMap;
import java.util.Map;

import com.stardew.craft.port.PortVertex;
/** The little temporary cattle barn from the photos. Only occupies empty client-side space. */
final class HaleyPhotoBarn {
    private final ClientLevel level;
    private final Map<BlockPos,BlockState> blocks=new LinkedHashMap<>();
    final int floor;

    HaleyPhotoBarn(ClientLevel level) {
        this.level=level;
        int y=96;
        while (y+6<level.getMaxBuildHeight() && !BlockPos.betweenClosedStream(-88,y-1,17,-73,y+6,33)
                .allMatch(level::isEmptyBlock)) y+=9;
        floor=y;
        if (floor+6>=level.getMaxBuildHeight()) throw new IllegalStateException("No empty photo set above the ranch");
        build();
    }

    private void build() {
        BlockState earth=modBlock("yellow_dirt"), oak=Blocks.OAK_PLANKS.defaultBlockState();
        BlockState timber=Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState();
        BlockState rail=timber.setValue(BlockStateProperties.AXIS,Direction.Axis.X);
        for (int x=-88;x<=-73;x++) for (int z=17;z<=33;z++) put(x,-1,z,earth);
        // Recessed stall to the left, window over the trough, and a rail-fronted bay to the right.
        for (int x=-88;x<=-73;x++) for (int h=0;h<=5;h++) {
            if (x < -83 || x > -80 || h < 2)
                put(x,h,17,Blocks.DARK_OAK_PLANKS.defaultBlockState());
            boolean doorway=x<=-85 || x>=-78;
            boolean window=(x==-82 || x==-81) && (h==2 || h==3);
            if (!doorway && !window) put(x,h,21, (x==-84 || x==-79) ? timber : oak);
        }
        BlockState glass=Blocks.GLASS_PANE.defaultBlockState()
                .setValue(BlockStateProperties.EAST,true).setValue(BlockStateProperties.WEST,true);
        for (int x=-82;x<=-81;x++) for (int h=2;h<=3;h++) put(x,h,21,glass);
        for (int x=-88;x<=-73;x++) {
            put(x,4,22,rail);
            for (int z=17;z<=21;z++)
                if (x<=-85 || x>=-78) put(x,5,z,Blocks.SPRUCE_PLANKS.defaultBlockState());
        }
        for (int z=17;z<=25;z++) for (int h=0;h<5;h++) {
            put(-88,h,z, h==2 && z>=22 ? Blocks.GLASS.defaultBlockState():oak);
            put(-73,h,z,oak);
        }
        BlockState shutter=Blocks.SPRUCE_TRAPDOOR.defaultBlockState().setValue(BlockStateProperties.OPEN,true)
                .setValue(BlockStateProperties.HORIZONTAL_FACING,Direction.SOUTH);
        for (int h=2;h<=3;h++) {put(-83,h,22,shutter);put(-80,h,22,shutter);}
        // A two-light window with sky beyond; the deep sill is part of the rear wall.
        BlockState sill=Blocks.SPRUCE_TRAPDOOR.defaultBlockState().setValue(BlockStateProperties.HALF,
                net.minecraft.world.level.block.state.properties.Half.TOP);
        put(-82,1,22,sill);put(-81,1,22,sill);
        BlockState fence=Blocks.SPRUCE_FENCE.defaultBlockState().setValue(BlockStateProperties.EAST,true)
                .setValue(BlockStateProperties.WEST,true);
        put(-78,0,22,fence);
        put(-77,0,22,fence);
        put(-76,0,22,timber);
        put(-76,1,22,timber);
        put(-77,0,20,Blocks.HAY_BLOCK.defaultBlockState());
        put(-77,1,20,Blocks.HAY_BLOCK.defaultBlockState().setValue(BlockStateProperties.AXIS,Direction.Axis.X));
        put(-84,0,22,Blocks.HAY_BLOCK.defaultBlockState());
        put(-83,0,22,Blocks.HAY_BLOCK.defaultBlockState().setValue(BlockStateProperties.AXIS,Direction.Axis.Z));
        BlockState trough=modBlock("feed_trough").setValue(FeedTroughBlock.FACING,Direction.SOUTH);
        for (int x=-82;x<=-80;x++)
            put(x,0,22,trough.setValue(FeedTroughBlock.LEFT_CONNECTED,x<-80).setValue(FeedTroughBlock.RIGHT_CONNECTED,x>-82));
    }

    private static BlockState modBlock(String id) {
        return BuiltInRegistries.BLOCK.get(new ResourceLocation("stardewcraft",id)).defaultBlockState();
    }

    private void put(int x,int h,int z,BlockState state) {
        BlockPos pos=new BlockPos(x,floor+h,z);
        level.setBlock(pos,state,Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        blocks.put(pos,state);
    }

    void water(net.minecraftforge.client.event.RenderLevelStageEvent event) {
        var mc=net.minecraft.client.Minecraft.getInstance();
        var atlas=net.minecraft.client.renderer.texture.TextureAtlas.LOCATION_BLOCKS;
        var water=mc.getTextureAtlas(atlas).apply(new ResourceLocation("block/water_still"));
        var type=net.minecraft.client.renderer.RenderType.entityTranslucent(atlas);
        var buffers=mc.renderBuffers().bufferSource();
        var out=buffers.getBuffer(type);
        var camera=event.getCamera().getPosition();
        var stack=event.getPoseStack();
        stack.pushPose();
        stack.translate(-82-camera.x,floor+4.88/16-camera.y,22-camera.z);
        var pose=stack.last();
        for (int bay=0;bay<3;bay++) {
            float left=bay+(bay==0 ? .065f : 0),right=bay+(bay==2 ? .935f : 1);
            float[] xs={left,left,right,right},zs={.314f,.747f,.747f,.314f};
            for (int i=0;i<4;i++)
                PortVertex.of(out).addVertex(pose,xs[i],0,zs[i]).setColor(100,180,188,233)
                        .setUv(i<2 ? water.getU0():water.getU1(),i==0 || i==3 ? water.getV0():water.getV(.5f))
                        .setOverlay(net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY)
                        .setLight(net.minecraft.client.renderer.LightTexture.FULL_BRIGHT).setNormal(pose,0,1,0).endVertex();
        }
        buffers.endBatch(type);
        stack.popPose();
    }

    void close() {
        blocks.forEach((pos,state)->{
            if (level.hasChunkAt(pos) && level.getBlockState(pos).is(state.getBlock()))
                level.setBlock(pos,Blocks.AIR.defaultBlockState(),Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        });
        blocks.clear();
    }
}
