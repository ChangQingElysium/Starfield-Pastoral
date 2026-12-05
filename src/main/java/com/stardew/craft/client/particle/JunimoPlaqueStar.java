package com.stardew.craft.client.particle;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.client.renderer.LightTexture;

/** The eight 40 ms frames from Junimo.placeStar, drifting up to the fireplace. */
public final class JunimoPlaqueStar extends TextureSheetParticle {
    private final SpriteSet frames;
    private final double stepX, stepY, stepZ;

    public JunimoPlaqueStar(ClientLevel level, double x, double y, double z,
                            double dx, double dy, double dz, SpriteSet frames) {
        super(level, x, y, z);
        this.frames = frames;
        lifetime = 64;
        stepX = dx / lifetime;
        stepY = dy / lifetime;
        stepZ = dz / lifetime;
        quadSize = 19F / 32;
        hasPhysics = false;
        setSprite(frames.get(0, 7));
    }

    @Override public void tick() {
        xo = x;
        yo = y;
        zo = z;
        if (++age >= lifetime) remove();
        else move(stepX, stepY + .9 * (1 - (2.0 * age - 1) / lifetime) / lifetime, stepZ);
    }

    @Override public void render(VertexConsumer buffer, Camera camera, float partial) {
        setSprite(frames.get((int)((age + partial) * 1.25F) % 8, 7));
        super.render(buffer, camera, partial);
    }

    @Override public ParticleRenderType getRenderType() { return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT; }
    @Override protected int getLightColor(float partial) { return LightTexture.FULL_BRIGHT; }
}
