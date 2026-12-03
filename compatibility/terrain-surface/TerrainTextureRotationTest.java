package com.stardew.craft.client.model.terrain;

import com.mojang.blaze3d.platform.NativeImage;
import java.util.List;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.metadata.animation.FrameSize;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceMetadata;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class TerrainTextureRotationTest {
    static class Sprite extends TextureAtlasSprite {
        Sprite(String name) { super(ResourceLocation.withDefaultNamespace("test_atlas"), contents(name),128,64,32,16); }
        static SpriteContents contents(String name) {
            NativeImage image=new NativeImage(16,16,false);
            image.fillRect(0,0,16,16,0xFFFFFFFF);
            return new SpriteContents(ResourceLocation.withDefaultNamespace(name),new FrameSize(16,16),image,ResourceMetadata.EMPTY);
        }
    }
    static BakedQuad quad(TextureAtlasSprite sprite, float x0, float x1, float z0, float z1) {
        float[][] xyz={{x0,1,z0},{x0,1,z1},{x1,1,z1},{x1,1,z0}};
        int[] data=new int[32];
        for(int i=0;i<4;i++){
            for(int c=0;c<3;c++)data[i*8+c]=Float.floatToRawIntBits(xyz[i][c]);
            data[i*8+3]=-1;
            data[i*8+4]=Float.floatToRawIntBits(sprite.getU(xyz[i][0]));
            data[i*8+5]=Float.floatToRawIntBits(sprite.getV(xyz[i][2]));
            data[i*8+7]=0x7f00;
        }
        return new BakedQuad(data,-1,Direction.UP,sprite,true,true);
    }
    static float number(BakedQuad q,int i){return Float.intBitsToFloat(q.getVertices()[i]);}
    @Test void quarterTurnsPreserveGeometryAndPixelScaleInsideNonSquareAtlas() {
        var sprite=new Sprite("soil");
        try {
            var source=quad(sprite,0,1,0,1);int[] before=source.getVertices().clone();
            for(int turns=0;turns<4;turns++){
                var result=TerrainTextureRotation.rotate(source,turns);
                assertSame(result,TerrainTextureRotation.rotate(source,turns));
                for(int i=0;i<4;i++)for(int c=0;c<8;c++)if(c!=4&&c!=5)assertEquals(before[i*8+c],result.getVertices()[i*8+c]);
                for(int i=0;i<4;i++) {
                    float u=number(source,i*8),v=number(source,i*8+2);
                    for(int t=0;t<turns;t++){float old=u;u=1-v;v=old;}
                    assertEquals(sprite.getU(u),number(result,i*8+4),1e-6);
                    assertEquals(sprite.getV(v),number(result,i*8+5),1e-6);
                }
            }
            assertArrayEquals(before,source.getVertices());
            var cycle=source;for(int i=0;i<4;i++)cycle=TerrainTextureRotation.rotate(cycle,1);
            assertArrayEquals(before,cycle.getVertices());
        } finally {sprite.contents().close();}
    }
    @Test void positionsStayStableAcrossRebuildsAndUseAllFourOrientations() {
        int[] counts=new int[4];
        for(int x=-32;x<32;x++)for(int z=-32;z<32;z++){
            BlockPos p=new BlockPos(x,64,z);
            int turn=TerrainTextureRotation.turns(p,Direction.UP);counts[turn]++;
            assertEquals(turn,TerrainTextureRotation.turns(new BlockPos(x,64,z),Direction.UP));
        }
        for(int count:counts)assertTrue(count>850&&count<1200,java.util.Arrays.toString(counts));
    }
    @Test void connectedEdgeAndSlabCropKeepGeometryWhileSamplingRotatedMaterial() {
        var soil=new Sprite("soil");var edge=new Sprite("edge");
        try {
            var original=quad(soil,0,1,0,1);
            var rotated=TerrainTextureRotation.rotate(original,1);
            var fringe=quad(edge,0,.125F,0,1);
            var result=new ConnectedTopQuads().compose(List.of(rotated),List.of(fringe));
            double area=0;
            for(var q:result){
                double loX=1,hiX=0,loZ=1,hiZ=0;
                for(int i=0;i<4;i++){
                    float x=number(q,i*8),z=number(q,i*8+2);
                    loX=Math.min(loX,x);hiX=Math.max(hiX,x);loZ=Math.min(loZ,z);hiZ=Math.max(hiZ,z);
                    assertEquals(q.getSprite().getU(q.getSprite()==edge?x:1-z),number(q,i*8+4),1e-6);
                    assertEquals(q.getSprite().getV(q.getSprite()==edge?z:x),number(q,i*8+5),1e-6);
                }
                if(q.getSprite()==edge)assertTrue(hiX<=.1250001,"Fringe rotated away from its neighbour");
                else assertTrue(loX>=.1249999);
                area+=(hiX-loX)*(hiZ-loZ);
            }
            assertEquals(1,area,1e-6);
            var half=quad(soil,0,.5F,0,1);
            var clipped=ShapedMaterialQuads.map(half,List.of(half),false,List.of(),List.of(),(p,f)->List.of(rotated));
            assertEquals(1,clipped.size());
            for(int i=0;i<4;i++){
                var q=clipped.getFirst();float x=number(q,i*8),z=number(q,i*8+2);
                assertTrue(x>=0&&x<=.5F);
                assertEquals(soil.getU(1-z),number(q,i*8+4),1e-6);
                assertEquals(soil.getV(x),number(q,i*8+5),1e-6);
            }
        } finally {soil.contents().close();edge.contents().close();}
    }
}
