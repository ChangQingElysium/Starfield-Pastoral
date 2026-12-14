package com.stardew.craft.client.weapon.vfx;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.Util;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;

import java.util.function.Function;

/** Render states for weapon effects. All share the NEW_ENTITY vertex layout written by {@link WeaponVfxMesh}. */
public final class WeaponVfxRenderTypes extends RenderType {
    /** Base glow: the vanilla eyes program is unlit and additive, and Iris feeds it to its bloom. */
    private static final Function<ResourceLocation, RenderType> GLOW = Util.memoize(texture -> create(
            "stardewcraft_weapon_vfx_glow", DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, 1536, false, false,
            CompositeState.builder()
                    .setShaderState(RENDERTYPE_EYES_SHADER)
                    .setTextureState(new TextureStateShard(texture, false, false))
                    .setTransparencyState(ADDITIVE_TRANSPARENCY)
                    .setCullState(NO_CULL)
                    .setWriteMaskState(COLOR_WRITE)
                    .createCompositeState(false)));

    /** Enhanced glow: same atlas plus the shared noise, driven by our own program. */
    private static final Function<ResourceLocation, RenderType> GLOW_ENHANCED = Util.memoize(texture -> create(
            "stardewcraft_weapon_vfx_glow_enhanced", DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, 1536, false, false,
            CompositeState.builder()
                    .setShaderState(new ShaderStateShard(WeaponVfxTier::glowShader))
                    .setTextureState(MultiTextureStateShard.builder()
                            .add(texture, false, false)
                            .add(WeaponVfxElement.NOISE, false, false)
                            .build())
                    .setTransparencyState(ADDITIVE_TRANSPARENCY)
                    .setCullState(NO_CULL)
                    .setWriteMaskState(COLOR_WRITE)
                    .createCompositeState(false)));

    /** Dark backing keeps the silhouette readable on bright sky and pale targets. */
    private static final Function<ResourceLocation, RenderType> BACKING = Util.memoize(texture -> create(
            "stardewcraft_weapon_vfx_backing", DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, 1536, false, false,
            CompositeState.builder()
                    .setShaderState(RENDERTYPE_ENTITY_TRANSLUCENT_EMISSIVE_SHADER)
                    .setTextureState(new TextureStateShard(texture, false, false))
                    .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                    .setCullState(NO_CULL)
                    .setOverlayState(OVERLAY)
                    .setWriteMaskState(COLOR_WRITE)
                    .createCompositeState(false)));

    private WeaponVfxRenderTypes(String name, VertexFormat format, VertexFormat.Mode mode, int bufferSize,
                                 boolean affectsCrumbling, boolean sortOnUpload, Runnable setup, Runnable clear) {
        super(name, format, mode, bufferSize, affectsCrumbling, sortOnUpload, setup, clear);
    }

    public static RenderType glow(ResourceLocation texture, boolean enhanced) {
        return enhanced ? GLOW_ENHANCED.apply(texture) : GLOW.apply(texture);
    }

    public static RenderType backing(ResourceLocation texture) {
        return BACKING.apply(texture);
    }
}
