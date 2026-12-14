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
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.stardew.craft.port.PortVertex;
/**
 * A hand-built effect model (Blockbench, exported by {@code java_port/export_parts.py} to
 * {@code effect_mesh/<name>.json} and {@code textures/effect/<name>.png}): quads in blocks, one list
 * per part, each part with its pivot so it can move, turn and scale on its own.
 */
public final class FxMesh {
    private static final List<FxMesh> ALL = new ArrayList<>();

    /** One part: its quads (4 × x y z u v, then the face shade) and its pivot. */
    public record Part(float[][] quads, Vector3f pivot) {}

    private final ResourceLocation mesh, texture;
    @Nullable private Map<String, Part> parts;
    private boolean tried;

    public FxMesh(String name) {
        this(name, name);
    }

    /** The model {@code name} painted with another texture of the same layout (a cracked state, say). */
    public FxMesh(String name, String textureName) {
        mesh = new ResourceLocation(StardewCraft.MODID, "effect_mesh/" + name + ".json");
        texture = new ResourceLocation(StardewCraft.MODID, "textures/effect/" + textureName + ".png");
        ALL.add(this);
    }

    /** Drops every loaded model, for a resource reload. */
    public static void reloadAll() {
        for (FxMesh m : ALL) {
            m.tried = false;
            m.parts = null;
        }
        DendriteMesh.reloadAll();
    }

    @Nullable
    public Map<String, Part> parts() {
        if (tried) return parts;
        tried = true;
        try {
            var resource = Minecraft.getInstance().getResourceManager().getResource(mesh);
            if (resource.isEmpty()) return null;
            try (var reader = resource.get().openAsReader()) {
                JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
                JsonObject ps = root.getAsJsonObject("parts"), origins = root.getAsJsonObject("origins");
                Map<String, Part> out = new HashMap<>();
                for (var e : ps.entrySet()) {
                    JsonArray quads = e.getValue().getAsJsonArray();
                    float[][] q = new float[quads.size()][];
                    for (int i = 0; i < quads.size(); i++) {
                        JsonObject o = quads.get(i).getAsJsonObject();
                        float[] f = new float[21];
                        int k = 0;
                        for (JsonElement v : o.getAsJsonArray("v")) f[k++] = v.getAsFloat();
                        f[20] = o.get("s").getAsFloat();
                        q[i] = f;
                    }
                    JsonArray o = origins.getAsJsonArray(e.getKey());
                    out.put(e.getKey(), new Part(q, new Vector3f(o.get(0).getAsFloat(), o.get(1).getAsFloat(), o.get(2).getAsFloat())));
                }
                parts = out;
            }
        } catch (Exception error) {
            StardewCraft.LOGGER.error("Could not read {}; that effect is not drawn", mesh, error);
        }
        return parts;
    }

    /** The model's frame: {@code pos} relative to the eye, model x→{@code r}, y→{@code u}, z→{@code f}, a model block {@code s} blocks. */
    public static Matrix4f frame(Vector3f pos, Vector3f r, Vector3f u, Vector3f f, float s) {
        return new Matrix4f(r.x, r.y, r.z, 0, u.x, u.y, u.z, 0, f.x, f.y, f.z, 0, pos.x, pos.y, pos.z, 1).scale(s);
    }

    public VertexConsumer begin(MultiBufferSource buffers) {
        return buffers.getBuffer(RenderType.text(texture));
    }

    public void end(MultiBufferSource buffers) {
        InfinityFx.end(buffers, RenderType.text(texture));
    }

    /**
     * Draws {@code name} through {@code frame}: the part moved so its pivot sits at {@code at} (model
     * blocks; null keeps it), turned {@code q} and scaled {@code sx sy sz} about the pivot.
     */
    public void part(VertexConsumer out, Matrix4f m, Matrix4f frame, String name, @Nullable Vector3f at, @Nullable Quaternionf q,
            float sx, float sy, float sz) {
        part(out, m, frame, name, at, q, sx, sy, sz, 0xFFFFFF);
    }

    /** As above, every texel multiplied by {@code tint} (0xRRGGBB). */
    public void part(VertexConsumer out, Matrix4f m, Matrix4f frame, String name, @Nullable Vector3f at, @Nullable Quaternionf q,
            float sx, float sy, float sz, int tint) {
        part(out, m, frame, name, at, q, sx, sy, sz, tint, 255);
    }

    /** As above, every texel's opacity also multiplied by {@code alpha} (0–255). */
    public void part(VertexConsumer out, Matrix4f m, Matrix4f frame, String name, @Nullable Vector3f at, @Nullable Quaternionf q,
            float sx, float sy, float sz, int tint, int alpha) {
        int tr = tint >> 16 & 255, tg = tint >> 8 & 255, tb = tint & 255;
        Map<String, Part> ps = parts();
        if (ps == null || sx <= 0.001f || sy <= 0.001f || sz <= 0.001f) return;
        Part p = ps.get(name);
        if (p == null) return;
        Vector3f c = at == null ? p.pivot : at, v = new Vector3f();
        for (float[] quad : p.quads) {
            float shade = quad[20];
            int cr = Math.round(shade * tr), cg = Math.round(shade * tg), cb = Math.round(shade * tb);
            for (int i = 0; i < 4; i++) {
                v.set(quad[i * 5] - p.pivot.x, quad[i * 5 + 1] - p.pivot.y, quad[i * 5 + 2] - p.pivot.z).mul(sx, sy, sz);
                if (q != null) q.transform(v);
                v.add(c);
                frame.transformPosition(v);
                PortVertex.of(out).addVertex(m, v.x, v.y, v.z).setColor(cr, cg, cb, alpha).setUv(quad[i * 5 + 3], quad[i * 5 + 4]).setLight(0xF000F0).endVertex();
            }
        }
    }

    public void part(VertexConsumer out, Matrix4f m, Matrix4f frame, String name) {
        part(out, m, frame, name, null, null, 1, 1, 1);
    }

    @Nullable
    public Vector3f pivot(String name) {
        Map<String, Part> ps = parts();
        Part p = ps == null ? null : ps.get(name);
        return p == null ? null : p.pivot;
    }
}
