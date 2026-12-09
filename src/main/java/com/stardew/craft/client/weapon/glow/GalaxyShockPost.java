package com.stardew.craft.client.weapon.glow;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.stardew.craft.StardewCraft;
import java.io.IOException;
import java.util.List;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

import com.stardew.craft.port.PortVertex;
/**
 * The judgement's landing shock on the screen: up to three rings running out from where the stars
 * struck push the frame outward with red and blue split at their edge, and a pale flash washes over
 * the newest landing. The frame is copied first so the pass never reads what it writes.
 * Mirrors {@code postFx} in {@code build/work/weapon-vfx-craft/preview/motion.html}.
 */
public final class GalaxyShockPost {
    private static final ResourceLocation SHADER = new ResourceLocation(StardewCraft.MODID, "galaxy_shock");
    private static final String[] WAVES = {"Wave0", "Wave1", "Wave2"};
    @Nullable private static ShaderInstance shader;
    private static boolean failed;
    @Nullable private static TextureTarget copy;

    /** A landing: where, ms since it struck, and the star's size. */
    public record Shock(Vec3 at, float age, float size) {}

    private GalaxyShockPost() {}

    public static void render(Camera camera, Matrix4f view, Matrix4f proj, List<Shock> shocks) {
        if (shocks.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        ShaderInstance program = shader(mc);
        if (program == null) return;
        float[][] waves = new float[3][];
        float[] flash = {0.5f, 0.5f, 0};
        int n = 0;
        float newest = Float.MAX_VALUE;
        for (Shock s : shocks) {
            Vector4f p = new Vector4f((float) (s.at.x - camera.getPosition().x), (float) (s.at.y - camera.getPosition().y),
                    (float) (s.at.z - camera.getPosition().z), 1).mul(view).mul(proj);
            if (p.w <= 0.05f) continue;
            float u = p.x / p.w * 0.5f + 0.5f, v = p.y / p.w * 0.5f + 0.5f;
            // The ring reaches the impact's 3·size blocks, measured in screen heights.
            float q = s.age / 420, full = 1.5f * s.size * proj.m11() / p.w;
            if (s.age < 420 && n < 3) {
                float r = full * (0.15f + 0.85f * (1 - (float) Math.pow(1 - q, 2.4)));
                float k = (float) Math.pow(1 - q, 1.6) * (0.6f + 0.25f * s.size);
                waves[n++] = new float[] {u, v, r, k};
            }
            if (s.age < 90 && s.age < newest) {
                newest = s.age;
                flash = new float[] {u, v, Math.min(0.3f, (1 - s.age / 90) * 0.16f * s.size)};
            }
        }
        if (n == 0 && flash[2] <= 0) return;
        RenderTarget main = mc.getMainRenderTarget();
        int w = main.width, h = main.height;
        if (copy == null) copy = new TextureTarget(w, h, false, Minecraft.ON_OSX);
        else if (copy.width != w || copy.height != h) copy.resize(w, h, Minecraft.ON_OSX);
        GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, main.frameBufferId);
        GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, copy.frameBufferId);
        GlStateManager._glBlitFrameBuffer(0, 0, w, h, 0, 0, w, h, GL11.GL_COLOR_BUFFER_BIT, GL11.GL_NEAREST);
        main.bindWrite(true);

        program.setSampler("DiffuseSampler", copy.getColorTextureId());
        program.safeGetUniform("ScreenSize").set((float) w, (float) h);
        for (int i = 0; i < 3; i++) {
            float[] wv = i < n ? waves[i] : new float[] {0.5f, 0.5f, 0, 0};
            program.safeGetUniform(WAVES[i]).set(wv[0], wv[1], wv[2], wv[3]);
        }
        program.safeGetUniform("Flash").set(flash[0], flash[1], flash[2]);
        RenderSystem.setShader(() -> program);
        RenderSystem.disableBlend();
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        BufferBuilder buffer = Tesselator.getInstance().getBuilder(); buffer.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION);
        PortVertex.of(buffer).addVertex(-1, -1, 0).endVertex();
        PortVertex.of(buffer).addVertex(1, -1, 0).endVertex();
        PortVertex.of(buffer).addVertex(1, 1, 0).endVertex();
        PortVertex.of(buffer).addVertex(-1, 1, 0).endVertex();
        BufferUploader.drawWithShader(buffer.end());
        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
    }

    @Nullable
    private static ShaderInstance shader(Minecraft mc) {
        if (shader != null || failed) return shader;
        try {
            shader = new ShaderInstance(mc.getResourceManager(), SHADER, DefaultVertexFormat.POSITION);
        } catch (IOException | RuntimeException error) {
            StardewCraft.LOGGER.error("Could not load the galaxy shock shader; the judgement lands without it", error);
            failed = true;
        }
        return shader;
    }
}
