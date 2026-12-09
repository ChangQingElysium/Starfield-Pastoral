package com.stardew.craft.client.weapon.vfx;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.stardew.craft.Config;
import com.stardew.craft.StardewCraft;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;

import java.io.IOException;
import java.lang.reflect.Method;

/**
 * Chooses between the two rendering tiers. The base tier only uses vanilla emissive programs,
 * which Iris remaps to shader-pack programs. The enhanced tier uses our own shader, which Iris
 * blanks while a pack is active, so it runs only without a pack and when post effects are on.
 */
@EventBusSubscriber(modid = StardewCraft.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class WeaponVfxTier {
    private static final ResourceLocation GLOW_SHADER = new ResourceLocation(StardewCraft.MODID, "weapon_vfx_glow");
    /** Shape updates step at this rate; position and rotation stay smooth. */
    public static final float SHAPE_FPS = 15.0F;

    private static ShaderInstance glowShader;
    private static boolean glowShaderFailed;
    private static float shaderTime;

    private static boolean irisChecked;
    private static Object irisApi;
    private static Method irisPackInUse;
    private static Method irisShadowPass;

    private WeaponVfxTier() {}

    @SubscribeEvent
    public static void register(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener((ResourceManagerReloadListener) manager -> {
            Runnable release = () -> {
                if (glowShader != null) glowShader.close();
                glowShader = null;
                glowShaderFailed = false;
            };
            if (RenderSystem.isOnRenderThread()) release.run();
            else RenderSystem.recordRenderCall(release::run);
        });
    }

    public static boolean enhanced() {
        return Config.ENABLE_WEAPON_POST_EFFECTS.get() && !shaderPackInUse() && glowShader() != null;
    }

    /** Iris draws the world again from the sun; effects stay out of that pass. */
    public static boolean shadowPass() {
        return irisCall(irisShadowPass);
    }

    public static boolean shaderPackInUse() {
        return irisCall(irisPackInUse);
    }

    /** Quantised seconds fed to the enhanced shader so its noise steps with the shape frames. */
    static void setShaderTime(double seconds) {
        shaderTime = (float) (Math.floor(seconds * SHAPE_FPS) / SHAPE_FPS % 3600.0);
    }

    static ShaderInstance glowShader() {
        if (glowShader == null && !glowShaderFailed) {
            try {
                glowShader = new ShaderInstance(Minecraft.getInstance().getResourceManager(), GLOW_SHADER, DefaultVertexFormat.NEW_ENTITY);
            } catch (IOException | RuntimeException error) {
                StardewCraft.LOGGER.error("Failed to load weapon VFX shader; keeping the base tier", error);
                glowShaderFailed = true;
            }
        }
        if (glowShader != null) glowShader.safeGetUniform("VfxTime").set(shaderTime);
        return glowShader;
    }

    private static boolean irisCall(Method method) {
        if (!irisChecked) {
            irisChecked = true;
            try {
                Class<?> api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
                irisApi = api.getMethod("getInstance").invoke(null);
                irisPackInUse = api.getMethod("isShaderPackInUse");
                irisShadowPass = api.getMethod("isRenderingShadowPass");
            } catch (ReflectiveOperationException | LinkageError absent) {
                irisApi = null;
            }
        }
        if (irisApi == null || method == null) return false;
        try {
            return Boolean.TRUE.equals(method.invoke(irisApi));
        } catch (ReflectiveOperationException error) {
            return false;
        }
    }
}
