package com.stardew.craft.client.gingerisland;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.stardew.craft.client.hud.StardewTimeHud;
import com.stardew.craft.gingerisland.CalderaTerrain;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.material.FogType;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

import com.stardew.craft.port.PortVertex;
/** Caldera.DrawParallaxHorizon: a distant ocean cloud bank, fixed as the player walks. */
@EventBusSubscriber(modid = "stardewcraft", value = Dist.CLIENT)
public final class CalderaHorizon {
    private static final ResourceLocation DAY = texture("day");
    private static final ResourceLocation NIGHT = texture("night");
    private static final int SEGMENTS = 40;
    private static final float RADIUS = 32;
    private CalderaHorizon() {}

    private static ResourceLocation texture(String phase) {
        return new ResourceLocation("stardewcraft", "textures/environment/caldera/" + phase + ".png");
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_SKY) return;
        var level = Minecraft.getInstance().level;
        if (level == null || !com.stardew.craft.gingerisland.VolcanoPassages.calderaAt(level, event.getCamera().getBlockPosition())
                || event.getCamera().getFluidInCamera() != FogType.NONE) return;
        if (event.getCamera().getEntity() instanceof net.minecraft.world.entity.LivingEntity viewer
                && (viewer.hasEffect(net.minecraft.world.effect.MobEffects.BLINDNESS)
                        || viewer.hasEffect(net.minecraft.world.effect.MobEffects.DARKNESS))) return;
        var clock = StardewTimeHud.getClientTimeCache();
        int minutes = clock == null ? (int)((level.getDayTime() + 6000) % 24000 * .06) : clock.getCurrentTime();
        float night = minutes < 360 ? 1 : Mth.clamp((minutes - 1080) / 120f, 0, 1);
        // At a finite view distance the visible ocean edge lies below eye level.
        // Ease the low cloud bank toward it while the real water renders below.
        double seaDrop = CalderaTerrain.SEA_LEVEL - event.getCamera().getPosition().y;
        float reach = Math.max(32, Minecraft.getInstance().gameRenderer.getRenderDistance());
        float offset = 2.55f + Mth.clamp((float)(RADIUS * seaDrop / (1.8 * reach)), -6, 3);
        RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        try {
            // The cropped night panorama has transparent sky. Fade the day clouds beneath it.
            if (night < 1) draw(event.getPoseStack().last().pose(), DAY, 1 - night, offset);
            if (night > 0) draw(event.getPoseStack().last().pose(), NIGHT, night, offset);
        } finally {
            RenderSystem.enableCull();
            RenderSystem.depthMask(true);
            RenderSystem.disableBlend();
        }
    }

    /** Complementary ray-marches its own clouds and shadows independently of the native cloud pass. */
    public static String complementaryClouds(String source) {
        if (!source.contains("#version") || !source.contains("GetRoundedCloudCoord")
                && !source.contains("InterleavedGradientNoiseForClouds")) return source;
        source = summitReturn(source, "vec4 GetClouds(inout float cloudLinearDepth,", "vec4(0.0)");
        return summitReturn(source, "float GetCloudShadow(vec3 playerPos)", "1.0");
    }

    private static String summitReturn(String source, String function, String value) {
        int start = source.indexOf(function);
        if (start < 0) return source;
        int body = source.indexOf('{', start);
        if (body < 0 || source.indexOf(';', start) < body) return source;
        String guard = "\n    if (stardewCaldera) return " + value + ";";
        if (source.startsWith(guard, body + 1)) return source;
        return source.substring(0, start) + CalderaMelt.SUMMIT_UNIFORM
                + source.substring(start, body + 1) + guard + source.substring(body + 1);
    }

    private static void draw(Matrix4f view, ResourceLocation texture, float opacity, float offset) {
        RenderSystem.setShaderTexture(0, texture);
        var vertices = Tesselator.getInstance().getBuilder();
        vertices.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        int alpha = Math.round(255 * opacity);
        int light = texture.equals(DAY) ? 218 : 255;
        // Mirror the panorama on the southern half. Both meeting edges share a source column.
        for (int i = 0; i < SEGMENTS; i++) {
            double a = i * (2 * Math.PI / SEGMENTS);
            double b = (i + 1) * (2 * Math.PI / SEGMENTS);
            float x0 = RADIUS * (float)Math.cos(a), z0 = RADIUS * (float)Math.sin(a);
            float x1 = RADIUS * (float)Math.cos(b), z1 = RADIUS * (float)Math.sin(b);
            float u0 = Math.abs(1 - 2f * i / SEGMENTS), u1 = Math.abs(1 - 2f * (i + 1) / SEGMENTS);
            PortVertex.of(vertices).addVertex(view,x0,10 + offset,z0).setUv(u0,0).setColor(light,light,light,alpha).endVertex();
            PortVertex.of(vertices).addVertex(view,x1,10 + offset,z1).setUv(u1,0).setColor(light,light,light,alpha).endVertex();
            PortVertex.of(vertices).addVertex(view,x1,-5 + offset,z1).setUv(u1,1).setColor(light,light,light,alpha).endVertex();
            PortVertex.of(vertices).addVertex(view,x0,-5 + offset,z0).setUv(u0,1).setColor(light,light,light,alpha).endVertex();
        }
        BufferUploader.drawWithShader(vertices.end());
    }
}
