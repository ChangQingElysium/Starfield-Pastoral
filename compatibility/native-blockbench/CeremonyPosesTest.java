package com.stardew.craft.client.cutscene;

import com.google.gson.Gson;
import com.stardew.craft.client.npcnative.NativeNpcModel;
import com.stardew.craft.client.npcnative.NativeNpcPose;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CeremonyPosesTest {
    private static NativeNpcModel load(String id) throws Exception {
        try (var stream = CeremonyPosesTest.class.getResourceAsStream("/assets/stardewcraft/npc_native/" + id + ".json")) {
            assertNotNull(stream, id);
            return new Gson().fromJson(new InputStreamReader(stream, java.nio.charset.StandardCharsets.UTF_8), NativeNpcModel.class);
        }
    }

    private record Bounds(Vector3f min, Vector3f max) {
        Bounds() { this(new Vector3f(Float.POSITIVE_INFINITY), new Vector3f(Float.NEGATIVE_INFINITY)); }
        void include(Vector3f v) { min.min(v); max.max(v); }
        boolean overlaps(Bounds b) {
            return min.x < b.max.x && max.x > b.min.x && min.y < b.max.y && max.y > b.min.y
                    && min.z < b.max.z && max.z > b.min.z;
        }
    }

    @Test void staffClapInFrontWithSeparatedPalmsUntilContact() throws Exception {
        var model = load("joja_ceremony_staff");
        var pose = new NativeNpcPose(model);
        for (int staff = 0; staff < 6; staff++) {
            double period = Math.PI * 2 / (.52 + .015 * staff);
            double closest = 100, widest = 0;
            for (int frame = 0; frame <= 480; frame++) {
                double age = frame * period / 160;
                pose.reset();
                JojaCeremonyStaff.clap(pose, age, staff);
                Bounds left = new Bounds(), right = new Bounds();
                var matrices = pose.matrices();
                for (var quad : model.quads()) {
                    String part = model.bones().get(quad.bone()).name();
                    if (!part.startsWith("palm_")) continue;
                    var bounds = part.equals("palm_left") ? left : right;
                    for (var v : quad.vertices())
                        bounds.include(matrices[quad.bone()].transformPosition(v[0],v[1],v[2],new Vector3f()));
                }
                double gap = left.min.x - right.max.x;
                assertTrue(gap >= -.005, "Palms crossed at age " + age);
                if (age >= 10) {
                    assertTrue(Math.max(left.max.z,right.max.z) < -2.0, "Clap behind shirt");
                    closest = Math.min(closest,gap);
                    widest = Math.max(widest,gap);
                }
            }
            assertTrue(closest < .015 && widest > 4, "Missing contact or release: " + closest + ", " + widest);
        }
    }

    @Test void jasSwingsTheRopeForwardAndClearsItWithBothFeet() throws Exception {
        for (String id : new String[]{"jas","jas_winter","jas_action_library","jas_action_library_winter"}) {
            var model = load(id);
            var pose = new NativeNpcPose(model);
            String clip = "animation.jas." + (id.contains("library") ? "jumprope" : "park_skip");
            double period = model.clips().get(clip).length();
            for (int frame = 0; frame <= 100; frame++) {
                pose.reset();
                pose.apply(clip, period * frame / 100);
                var matrices = pose.matrices();
                var centerCord = new Bounds();
                float sole = Float.POSITIVE_INFINITY;
                for (var q : model.quads()) {
                    String bone = model.bones().get(q.bone()).name();
                    boolean middle = "rope_cord_6".equals(q.sourcePart()) || "rope_cord_7".equals(q.sourcePart());
                    if (!middle && !bone.startsWith("foot_")) continue;
                    for (var v : q.vertices()) {
                        var point = matrices[q.bone()].transformPosition(v[0], v[1], v[2], new Vector3f());
                        if (middle) centerCord.include(point);
                        else sole = Math.min(sole, point.y);
                    }
                }
                assertTrue(centerCord.min.y >= 0, id + " rope below ground");
                if (frame == 25) assertTrue(centerCord.max.z < -10, id + " rope must descend in front");
                if (frame == 50) assertTrue(sole > centerCord.max.y, id + " rope hits feet");
                if (frame == 75) assertTrue(centerCord.min.z > 6, id + " rope must rise behind");
            }
        }
    }

    @Test void fieldTripHandsClearFaceHairAndTorsoDuringRaiseHoldAndReturn() throws Exception {
        for (String id : new String[]{"jas","jas_winter","vincent","vincent_winter"}) {
            String name = id.split("_")[0];
            var model = load(id);
            var pose = new NativeNpcPose(model);
            for (String action : new String[]{"field_hand_up","field_hand_down"}) {
                String clip = "animation." + name + "." + action;
                double length = model.clips().get(clip).length();
                for (int t = 0; t <= 60; t++) {
                    pose.reset();
                    pose.apply(clip, length*t/60);
                    var matrices = pose.matrices();
                    var skin = pose.surfaceVertices(matrices);
                    var obstacles = new HashMap<String, Bounds>();
                    var arm = new ArrayList<Bounds>();
                    float palmTop = -100;
                    for (int i = 0; i < model.quads().size(); i++) {
                        var q = model.quads().get(i);
                        String bone = model.bones().get(q.bone()).name();
                        boolean sleeve = bone.equals("forearm_left");
                        boolean head = false;
                        for (int b = q.bone(); b >= 0; b = model.bones().get(b).parent())
                            if (model.bones().get(b).name().equals("head")) head = true;
                        if (!head && !sleeve && !bone.equals("body") && !bone.equals("chest_breath")) continue;
                        var bounds = sleeve ? new Bounds() : obstacles.computeIfAbsent(q.sourcePart(), k -> new Bounds());
                        for (int j = 0; j < 4; j++) {
                            var v = q.vertices()[j];
                            var point = skin == null || skin[i] == null ? matrices[q.bone()].transformPosition(v[0],v[1],v[2],new Vector3f())
                                    : new Vector3f(skin[i][j]);
                            bounds.include(point);
                            if (sleeve && v[1] < 10) palmTop = Math.max(palmTop,point.y);
                        }
                        if (sleeve) arm.add(bounds);
                    }
                    for (Bounds face : arm) for (Map.Entry<String,Bounds> obstacle : obstacles.entrySet())
                        assertFalse(face.overlaps(obstacle.getValue()), id+" "+action+" "+t+" "+obstacle.getKey());
                    if (action.endsWith("_up") && t == 60) assertTrue(palmTop > 19.5, id+" hand never rises");
                }
            }
        }
    }
}
