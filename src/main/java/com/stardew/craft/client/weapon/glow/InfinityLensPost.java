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
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

import com.stardew.craft.port.PortVertex;
/**
 * The eternal collapse's gravitational lens: the world behind the nearest black hole is pushed out
 * into a ring round its horizon. Drawn before the hole, so only the world bends; the frame is
 * copied first so the pass never reads what it writes.
 */
public final class InfinityLensPost {
    private static final ResourceLocation SHADER = new ResourceLocation(StardewCraft.MODID, "infinity_lens");
    /** The lens reaches past the horizon, as in the preview. */
    private static final float REACH = 1.26f, STRENGTH = 1.1f;
    @Nullable private static ShaderInstance shader;
    private static boolean failed;
    @Nullable private static TextureTarget copy;

    private InfinityLensPost() {}

    /** {@code holes}: world centre x y z, horizon radius in blocks, strength 0–1 (see {@link InfinityCollapseFx#lenses}). */
    public static void render(Camera camera, Matrix4f view, Matrix4f proj, List<float[]> holes) {
        if (holes.isEmpty()) return;
        float[] best = null;
        float bu = 0, bv = 0, bw = Float.MAX_VALUE;
        for (float[] hl : holes) {
            Vector4f p = new Vector4f((float) (hl[0] - camera.getPosition().x), (float) (hl[1] - camera.getPosition().y),
                    (float) (hl[2] - camera.getPosition().z), 1).mul(view).mul(proj);
            if (p.w <= 0.5f || p.w >= bw) continue;
            best = hl;
            bw = p.w;
            bu = p.x / p.w * 0.5f + 0.5f;
            bv = p.y / p.w * 0.5f + 0.5f;
        }
        if (best == null || best[4] <= 0.01f) return;
        float rs = best[3] * REACH * proj.m11() / bw * 0.5f;
        if (bu < -1 || bu > 2 || bv < -1 || bv > 2) return;
        Minecraft mc = Minecraft.getInstance();
        ShaderInstance program = shader(mc);
        if (program == null) return;
        mc.renderBuffers().bufferSource().endBatch();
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
        program.safeGetUniform("Lens").set(bu, bv, rs, STRENGTH * best[4]);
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
            StardewCraft.LOGGER.error("Could not load the infinity lens shader; the black hole is drawn without it", error);
            failed = true;
        }
        return shader;
    }
}
