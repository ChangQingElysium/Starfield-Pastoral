package com.stardew.craft.client.weapon.glow;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.stardew.craft.StardewCraft;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntPredicate;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import com.stardew.craft.port.PortVertex;
/**
 * A hand-built effect model that keeps its Blockbench bone tree and animations ({@code 矮人匕首/export_game.py} writes
 * {@code effect_mesh/<name>.json}): each node has its pivot offset from its parent, its rest turn and its quads in its
 * own space; each animation has linear position, rotation and scale keys per node. The pose is worked out exactly as
 * Blockbench shows it (translate, turn Z·Y·X, scale; animated x position and x/y turns mirrored), which the exporter
 * checks against corner positions read back from Blockbench. Several textures share one layout (one per colour state).
 */
public final class DendriteMesh {
    private static final List<DendriteMesh> ALL = new ArrayList<>();

    private record Node(String name, int parent, Vector3f pos, Vector3f rot, float[][] quads) {}

    private record Track(int node, char channel, float[][] keys) {}

    private record Anim(float length, Track[] tracks) {}

    private final ResourceLocation mesh;
    private final RenderType[] types;
    @Nullable private Node[] nodes;
    private final Map<String, Anim> anims = new HashMap<>();
    private boolean tried;

    public DendriteMesh(String name, String... textures) {
        mesh = new ResourceLocation(StardewCraft.MODID, "effect_mesh/" + name + ".json");
        types = new RenderType[textures.length];
        for (int i = 0; i < textures.length; i++)
            types[i] = RenderType.text(new ResourceLocation(StardewCraft.MODID, "textures/effect/" + textures[i] + ".png"));
        ALL.add(this);
    }

    public static void reloadAll() {
        for (DendriteMesh m : ALL) {
            m.tried = false;
            m.nodes = null;
            m.anims.clear();
        }
    }

    @Nullable
    private Node[] nodes() {
        if (tried) return nodes;
        tried = true;
        try {
            var resource = Minecraft.getInstance().getResourceManager().getResource(mesh);
            if (resource.isEmpty()) return null;
            try (var reader = resource.get().openAsReader()) {
                JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
                JsonArray ns = root.getAsJsonArray("nodes");
                Node[] out = new Node[ns.size()];
                for (int i = 0; i < out.length; i++) {
                    JsonObject n = ns.get(i).getAsJsonObject();
                    JsonArray qs = n.getAsJsonArray("quads");
                    float[][] q = new float[qs.size()][];
                    for (int j = 0; j < q.length; j++) {
                        JsonObject o = qs.get(j).getAsJsonObject();
                        float[] f = new float[21];
                        int k = 0;
                        for (JsonElement v : o.getAsJsonArray("v")) f[k++] = v.getAsFloat();
                        f[20] = o.get("s").getAsFloat();
                        q[j] = f;
                    }
                    out[i] = new Node(n.get("name").getAsString(), n.get("parent").getAsInt(), vec(n.getAsJsonArray("pos")),
                            vec(n.getAsJsonArray("rot")), q);
                }
                for (var e : root.getAsJsonObject("anims").entrySet()) {
                    JsonObject a = e.getValue().getAsJsonObject();
                    JsonArray ts = a.getAsJsonArray("tracks");
                    Track[] tracks = new Track[ts.size()];
                    for (int i = 0; i < tracks.length; i++) {
                        JsonObject t = ts.get(i).getAsJsonObject();
                        JsonArray ks = t.getAsJsonArray("keys");
                        float[][] keys = new float[ks.size()][4];
                        for (int j = 0; j < keys.length; j++) {
                            JsonArray k = ks.get(j).getAsJsonArray();
                            for (int c = 0; c < 4; c++) keys[j][c] = k.get(c).getAsFloat();
                        }
                        tracks[i] = new Track(t.get("node").getAsInt(), t.get("ch").getAsString().charAt(0), keys);
                    }
                    anims.put(e.getKey(), new Anim(a.get("length").getAsFloat(), tracks));
                }
                nodes = out;
            }
        } catch (Exception error) {
            StardewCraft.LOGGER.error("Could not read {}; that effect is not drawn", mesh, error);
        }
        return nodes;
    }

    private static Vector3f vec(JsonArray a) {
        return new Vector3f(a.get(0).getAsFloat(), a.get(1).getAsFloat(), a.get(2).getAsFloat());
    }

    private static void sample(float[][] keys, float t, Vector3f out) {
        if (t <= keys[0][0]) {
            out.set(keys[0][1], keys[0][2], keys[0][3]);
            return;
        }
        for (int i = 1; i < keys.length; i++) {
            float[] a = keys[i - 1], b = keys[i];
            if (t <= b[0]) {
                float u = b[0] > a[0] ? (t - a[0]) / (b[0] - a[0]) : 1;
                out.set(a[1] + (b[1] - a[1]) * u, a[2] + (b[2] - a[2]) * u, a[3] + (b[3] - a[3]) * u);
                return;
            }
        }
        float[] l = keys[keys.length - 1];
        out.set(l[1], l[2], l[3]);
    }

    /** Every node's model-space matrix at {@code t} seconds into {@code anim}; null if the model is missing. */
    @Nullable
    public Matrix4f[] pose(String anim, float t) {
        Node[] ns = nodes();
        if (ns == null) return null;
        Vector3f[] p = new Vector3f[ns.length], r = new Vector3f[ns.length], s = new Vector3f[ns.length];
        for (int i = 0; i < ns.length; i++) {
            p[i] = new Vector3f(ns[i].pos);
            r[i] = new Vector3f(ns[i].rot);
            s[i] = new Vector3f(1);
        }
        Anim a = anims.get(anim);
        Vector3f v = new Vector3f();
        if (a != null) {
            for (Track tr : a.tracks) {
                sample(tr.keys, t, v);
                int i = tr.node;
                switch (tr.channel) {
                    case 'p' -> p[i].add(-v.x, v.y, v.z);
                    case 'r' -> r[i].add(-v.x, -v.y, v.z);
                    default -> s[i].set(v);
                }
            }
        }
        Matrix4f[] out = new Matrix4f[ns.length];
        for (int i = 0; i < ns.length; i++) {
            Matrix4f m = ns[i].parent < 0 ? new Matrix4f() : new Matrix4f(out[ns[i].parent]);
            m.translate(p[i]).rotateZ((float) Math.toRadians(r[i].z)).rotateY((float) Math.toRadians(r[i].y))
                    .rotateX((float) Math.toRadians(r[i].x)).scale(s[i]);
            out[i] = m;
        }
        return out;
    }

    public int nodeCount() {
        Node[] ns = nodes();
        return ns == null ? 0 : ns.length;
    }

    public String nodeName(int i) {
        Node[] ns = nodes();
        return ns == null ? "" : ns[i].name;
    }

    /** Where a node's origin sits: through {@code frame} (camera-relative blocks) after the node's pose. */
    public Vector3f origin(Matrix4f frame, Matrix4f[] pose, int node) {
        return new Matrix4f(frame).mul(pose[node]).transformPosition(new Vector3f());
    }

    /**
     * Draws the nodes {@code which} accepts with texture {@code tex}, through {@code frame} (model units to
     * camera-relative blocks), every texel multiplied by {@code tint} and its opacity by {@code alpha}.
     */
    public void draw(MultiBufferSource buffers, int tex, Matrix4f m, Matrix4f frame, Matrix4f[] pose, IntPredicate which, int tint,
            int alpha) {
        Node[] ns = nodes();
        if (ns == null || pose == null || alpha <= 0) return;
        RenderType type = types[tex];
        VertexConsumer out = buffers.getBuffer(type);
        int tr = tint >> 16 & 255, tg = tint >> 8 & 255, tb = tint & 255;
        Matrix4f full = new Matrix4f();
        Vector3f v = new Vector3f();
        for (int i = 0; i < ns.length; i++) {
            if (ns[i].quads.length == 0 || !which.test(i)) continue;
            frame.mul(pose[i], full);
            for (float[] quad : ns[i].quads) {
                float shade = quad[20];
                int cr = Math.round(shade * tr), cg = Math.round(shade * tg), cb = Math.round(shade * tb);
                for (int k = 0; k < 4; k++) {
                    full.transformPosition(v.set(quad[k * 5], quad[k * 5 + 1], quad[k * 5 + 2]));
                    PortVertex.of(out).addVertex(m, v.x, v.y, v.z).setColor(cr, cg, cb, alpha).setUv(quad[k * 5 + 3], quad[k * 5 + 4]).setLight(0xF000F0).endVertex();
                }
            }
        }
        InfinityFx.end(buffers, type);
    }
}
