package com.stardew.craft.model.nativebb;

import com.google.gson.JsonParser;
import com.stardew.craft.client.gingerisland.MusicCrystalRenderer;
import java.io.InputStreamReader;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CrystalCaveVisualTest {
    @Test void sourceGlowRetainsSoftAlphaAndTilesOneGroundFootprintWithoutGaps() throws Exception {
        var patches=MusicCrystalRenderer.glowPatches();
        double area=0;
        for(var p:patches) {
            assertTrue(p.x0()>=p.cellX() && p.x1()<=p.cellX()+1 && p.z0()>=p.cellZ() && p.z1()<=p.cellZ()+1);
            assertTrue(p.u0()>=188F/256 && p.u1()<=240F/256 && p.v0()>=228F/320 && p.v1()<=256F/320);
            assertEquals((p.x1()-p.x0())/3.25,(p.u1()-p.u0())/(52F/256),1e-6);
            assertEquals((p.z1()-p.z0())/3.25,(p.v1()-p.v0())/(28F/320),1e-6);
            area+=(p.x1()-p.x0())*(p.z1()-p.z0());
        }
        assertEquals(3.25*3.25,area,1e-6);
        try(var stream=getClass().getResourceAsStream("/assets/stardewcraft/textures/gui/mouse_cursors2.png")) {
            var image=javax.imageio.ImageIO.read(stream);
            assertEquals(256,image.getWidth());assertEquals(320,image.getHeight());
            assertEquals(142,image.getRGB(214,242)>>>24);
            assertEquals(0,image.getRGB(188,228)>>>24);
        }
    }
    @Test void fiveSourceColorsFadeFromWhiteWithoutMakingFiveItemsOrRepaintingMesh() throws Exception {
        int[] colors={0xDC00FF,0x00FF00,0xFF3264,0x00C8FF,0xFFB400};
        for(int index=0;index<5;index++) {
            var base=new float[]{(colors[index]>>16&255)/255F,(colors[index]>>8&255)/255F,(colors[index]&255)/255F};
            assertArrayEquals(base,MusicCrystalRenderer.color(index,20),1e-6F);
            assertArrayEquals(base,MusicCrystalRenderer.color(index,200),1e-6F);
            assertArrayEquals(new float[]{1,1,1},MusicCrystalRenderer.color(index,0),1e-6F);
            var mid=MusicCrystalRenderer.color(index,10);
            for(int channel=0;channel<3;channel++)assertEquals((1+base[channel])/2,mid[channel],1e-6F);
        }
        assertArrayEquals(new float[]{1,1,1},MusicCrystalRenderer.color(-1,100),1e-6F);
        try(var reader=new InputStreamReader(getClass().getResourceAsStream("/assets/stardewcraft/models/block/ginger_island/music_crystal.json"))) {
            var model=JsonParser.parseReader(reader).getAsJsonObject();
            assertFalse(model.getAsJsonArray("quads").isEmpty());
            for(var quad:model.getAsJsonArray("quads"))assertEquals(0,quad.getAsJsonObject().get("tintindex").getAsInt());
            assertEquals(1,model.getAsJsonObject("stardewcraft:collision").getAsJsonArray("boxes").size());
            assertNotNull(model.getAsJsonObject("textures").get("particle"));
        }
    }
}
