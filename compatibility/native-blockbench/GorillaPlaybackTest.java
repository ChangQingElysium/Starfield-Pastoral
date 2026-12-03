package com.stardew.craft.model.nativebb;

import com.google.gson.Gson;
import com.google.gson.JsonParser;
import com.stardew.craft.client.model.nativebb.BlockbenchPlayback;
import com.stardew.craft.client.npcnative.NativeNpcModel;
import com.stardew.craft.model.ModelAnimation;
import org.joml.Matrix4f;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class GorillaPlaybackTest {
    @Test void nativePlayerMatchesSixtyRealBlockbenchPosesWithoutSingularVisibilityScale() throws Exception {
        var gson=new Gson();
        com.google.gson.JsonObject fixture;
        try(var reader=new java.io.InputStreamReader(getClass().getResourceAsStream("/gorilla-editor-poses.json"))) {
            fixture=JsonParser.parseReader(reader).getAsJsonObject();
        }
        NativeNpcModel model;
        try(var reader=new java.io.InputStreamReader(getClass().getResourceAsStream("/assets/stardewcraft/island_actor_native/gorilla.json"))) {
            model=gson.fromJson(reader,NativeNpcModel.class);
        }
        var origins=new java.util.HashMap<String,float[]>();
        for(var entry:fixture.getAsJsonArray("origins")) {
            var o=entry.getAsJsonObject();origins.put(o.get("name").getAsString(),gson.fromJson(o.get("origin"),float[].class));
        }
        var playback=new BlockbenchPlayback(model);
        int samples=0,matrices=0;
        for(var entry:fixture.getAsJsonArray("poses")) {
            var sample=entry.getAsJsonObject();String clip=sample.get("clip").getAsString();double time=sample.get("time").getAsDouble();
            var pose=playback.sample(ModelAnimation.at(clip,time),time,0);
            var actual=pose.matrices();
            for(var boneEntry:sample.getAsJsonArray("bones")) {
                var bone=boneEntry.getAsJsonObject();String name=bone.get("name").getAsString();
                int index=java.util.stream.IntStream.range(0,model.bones().size()).filter(i->model.bones().get(i).name().equals(name)).findFirst().orElseThrow();
                assertTrue(actual[index].isFinite(),clip+" "+name+" has invalid native matrix");
                assertTrue(Math.abs(actual[index].determinant())>1e-5,clip+" "+name+" still hides using singular scale");
                var origin=origins.get(name);
                var expected=new Matrix4f().set(gson.fromJson(bone.get("matrix"),float[].class)).translate(-origin[0],-origin[1],-origin[2]);
                if(name.equals("held_banana") && Math.abs(expected.determinant())<1e-5) continue;
                assertTrue(expected.equals(actual[index],1e-4F),clip+" t="+time+" bone="+name+" diverged from editor");
                matrices++;
            }
            samples++;
        }
        assertEquals(60,samples);assertTrue(matrices>1080,"Visible held-prop matrices were not compared");
    }
}
