package com.stardew.craft.client.weapon.glow;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.stardew.craft.StardewCraft;
import java.util.Locale;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import com.stardew.craft.port.PortVertex;
/**
 * Smooth, filtered sprites for weapon effects. Each texture is white with its shape in alpha,
 * so the vertex colour sets the hue. Light adds onto the scene; smoke and the dark shards
 * blend over it.
 */
public final class SoftFx {
    public enum Sprite {
        GLOW, FLASH, SPIKES, STAR, STREAK, RING, SMOKE, HALO;

        final RenderType add, over, addTop, overTop;

        Sprite() {
            String name = name().toLowerCase(Locale.ROOT);
            ResourceLocation texture = new ResourceLocation(StardewCraft.MODID,
                    "textures/effect/soft/" + name + ".png");
            add = type("stardewcraft_soft_add_" + name, texture, ADD, true);
            over = type("stardewcraft_soft_over_" + name, texture, com.stardew.craft.port.PortRenderShards.TRANSLUCENT_TRANSPARENCY, true);
            addTop = type("stardewcraft_soft_add_top_" + name, texture, ADD, false);
            overTop = type("stardewcraft_soft_over_top_" + name, texture, com.stardew.craft.port.PortRenderShards.TRANSLUCENT_TRANSPARENCY,
                    false);
        }

        /** Light added onto the scene; {@code top} skips the depth test, for layering by draw order. */
        public RenderType add(boolean top) {
            return top ? addTop : add;
        }

        public RenderType add() {
            return add;
        }

        /** Colour blended over the scene. */
        public RenderType over(boolean top) {
            return top ? overTop : over;
        }

        public RenderType over() {
            return over;
        }
    }

    private static final RenderStateShard.TransparencyStateShard ADD = new RenderStateShard.TransparencyStateShard(
            "stardewcraft_soft_additive", () -> {
                RenderSystem.enableBlend();
                RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
            }, () -> {
                RenderSystem.disableBlend();
                RenderSystem.defaultBlendFunc();
            });

    private SoftFx() {}

    private static RenderType type(String name, ResourceLocation texture, RenderStateShard.TransparencyStateShard blend,
            boolean depthTest) {
        return RenderType.create(name, DefaultVertexFormat.POSITION_TEX_COLOR, VertexFormat.Mode.QUADS, 1536, false, true,
                RenderType.CompositeState.builder()
                        .setShaderState(new RenderStateShard.ShaderStateShard(GameRenderer::getPositionTexColorShader))
                        .setTextureState(new RenderStateShard.TextureStateShard(texture, true, false))
                        .setTransparencyState(blend)
                        .setCullState(com.stardew.craft.port.PortRenderShards.NO_CULL)
                        .setWriteMaskState(com.stardew.craft.port.PortRenderShards.COLOR_WRITE)
                        .setDepthTestState(depthTest ? com.stardew.craft.port.PortRenderShards.LEQUAL_DEPTH_TEST : com.stardew.craft.port.PortRenderShards.NO_DEPTH_TEST)
                        .createCompositeState(false));
    }

    /** A sprite centred on {@code c}; {@code right} and {@code up} are half extents, already rotated. */
    public static void quad(VertexConsumer out, Matrix4f m, Vector3f c, Vector3f right, Vector3f up, int rgb, float alpha) {
        int a = Math.round(Math.max(0, Math.min(1, alpha)) * 255);
        if (a == 0) return;
        int r = rgb >> 16 & 0xFF, g = rgb >> 8 & 0xFF, b = rgb & 0xFF;
        vertex(out, m, c.x - right.x - up.x, c.y - right.y - up.y, c.z - right.z - up.z, 0, 1, r, g, b, a);
        vertex(out, m, c.x + right.x - up.x, c.y + right.y - up.y, c.z + right.z - up.z, 1, 1, r, g, b, a);
        vertex(out, m, c.x + right.x + up.x, c.y + right.y + up.y, c.z + right.z + up.z, 1, 0, r, g, b, a);
        vertex(out, m, c.x - right.x + up.x, c.y - right.y + up.y, c.z - right.z + up.z, 0, 0, r, g, b, a);
    }

    /** Camera-facing sprite of half size {@code size}, turned by {@code angle} in the view plane. */
    public static void billboard(VertexConsumer out, Matrix4f m, Vector3f c, Vector3f camRight, Vector3f camUp,
            float size, float angle, int rgb, float alpha) {
        float cos = (float) Math.cos(angle) * size, sin = (float) Math.sin(angle) * size;
        Vector3f right = new Vector3f(camRight).mul(cos).add(new Vector3f(camUp).mul(sin));
        Vector3f up = new Vector3f(camUp).mul(cos).sub(new Vector3f(camRight).mul(sin));
        quad(out, m, c, right, up, rgb, alpha);
    }

    /** Streak from {@code tail} to {@code head}, {@code width} across, facing {@code view} (towards the eye). */
    public static void streak(VertexConsumer out, Matrix4f m, Vector3f tail, Vector3f head, Vector3f view,
            float width, int rgb, float alpha) {
        Vector3f along = new Vector3f(head).sub(tail);
        if (along.lengthSquared() < 1.0E-10f) return;
        Vector3f across = new Vector3f(along).cross(view);
        if (across.lengthSquared() < 1.0E-10f) return;
        across.normalize(width * 0.5f);
        Vector3f c = new Vector3f(tail).add(head).mul(0.5f);
        quad(out, m, c, along.mul(0.5f), across, rgb, alpha);
    }

    public static void vertex(VertexConsumer out, Matrix4f m, float x, float y, float z, float u, float v,
            int r, int g, int b, int a) {
        PortVertex.of(out).addVertex(m, x, y, z).setUv(u, v).setColor(r, g, b, a).endVertex();
    }

    /** Colour along a ramp of {@code stops} at {@code f} in [0, 1]. */
    public static int ramp(float f, int... stops) {
        f = Math.max(0, Math.min(1, f)) * (stops.length - 1);
        int i = Math.min(stops.length - 2, (int) f);
        float k = f - i;
        int a = stops[i], b = stops[i + 1];
        int r = Math.round((a >> 16 & 0xFF) * (1 - k) + (b >> 16 & 0xFF) * k);
        int g = Math.round((a >> 8 & 0xFF) * (1 - k) + (b >> 8 & 0xFF) * k);
        int bl = Math.round((a & 0xFF) * (1 - k) + (b & 0xFF) * k);
        return r << 16 | g << 8 | bl;
    }
}
